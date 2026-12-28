package com.noxproject.noxgarage.data.backup

import com.noxproject.noxgarage.i18n.tr
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.noxproject.noxgarage.data.db.NoxDatabase
import com.noxproject.noxgarage.domain.backup.MediaName
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A ZIP holding data.json (every table) and the vehicle photos. */
class Backup(private val context: Context, private val database: NoxDatabase) {
    // Vehicles first: the other tables refer to them.
    private val tables = listOf("vehicles", "fuel_logs", "compliance", "service_logs", "notebook", "mods", "parts", "glovebox")

    /** Columns that point at a stored picture. */
    private val files = mapOf("vehicles" to listOf("mediaPath", "modelPath"), "fuel_logs" to listOf("receiptPath"))

    fun export(uri: Uri, settings: JSONObject) {
        val db = database.openHelper.readableDatabase
        val data = JSONObject().put("app", "nox-garage").put("schema", db.version).put("settings", settings)
        val media = mutableListOf<File>()
        database.runInTransaction {
            tables.forEach { table ->
                val rows = JSONArray()
                db.query("SELECT * FROM `$table`").use { cursor ->
                    while (cursor.moveToNext()) {
                        val row = JSONObject()
                        for (i in 0 until cursor.columnCount) {
                            val name = cursor.getColumnName(i)
                            when (cursor.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> Unit
                                Cursor.FIELD_TYPE_INTEGER -> row.put(name, cursor.getLong(i))
                                Cursor.FIELD_TYPE_FLOAT -> row.put(name, cursor.getDouble(i))
                                else -> row.put(name, cursor.getString(i))
                            }
                        }
                        files[table].orEmpty().filter { row.has(it) }.forEach { column ->
                            val file = File(row.getString(column))
                            if (file.isFile) media += file
                            row.put(column, file.name)
                        }
                        rows.put(row)
                    }
                }
                data.put(table, rows)
            }
        }
        context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("data.json"))
                zip.write(data.toString().toByteArray())
                media.distinct().forEach { file ->
                    zip.putNextEntry(ZipEntry("media/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                }
            }
        }
    }

    /** Replaces everything. The file is read in full and checked before anything is touched. */
    fun restore(uri: Uri): JSONObject {
        val staging = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            var json: String? = null
            context.contentResolver.openInputStream(uri)!!.use { input ->
                ZipInputStream(input).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.name == "data.json") json = zip.readBytes().decodeToString()
                        else MediaName.fromEntry(entry.name)?.let { name ->
                            File(staging, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
            val data = JSONObject(requireNotNull(json) { tr("Not a Nox Garage backup", "यह Nox Garage का बैकअप नहीं है") })
            require(data.optString("app") == "nox-garage") { tr("Not a Nox Garage backup", "यह Nox Garage का बैकअप नहीं है") }
            require(data.getInt("schema") <= database.openHelper.readableDatabase.version) { tr("Made by a newer version of the app", "यह ऐप के नए वर्शन से बना है") }
            tables.forEach { data.getJSONArray(it) }

            val oldMedia = mediaFiles()
            write(data)
            val kept = staging.listFiles().orEmpty().map { it.name }.toSet()
            staging.listFiles()?.forEach { it.copyTo(File(context.filesDir, it.name), overwrite = true) }
            oldMedia.filterNot { it.name in kept }.forEach { it.delete() }
            return data.optJSONObject("settings") ?: JSONObject()
        } finally {
            staging.deleteRecursively()
        }
    }

    fun wipe() {
        val media = mediaFiles()
        write(null)
        media.forEach { it.delete() }
    }

    private fun mediaFiles() = context.filesDir.listFiles().orEmpty().filter { it.name.startsWith("media_") }

    /** One transaction: a bad row leaves the old data as it was. */
    private fun write(data: JSONObject?) {
        database.runInTransaction {
            val db = database.openHelper.writableDatabase
            tables.asReversed().forEach { db.execSQL("DELETE FROM `$it`") }
            if (data == null) return@runInTransaction
            tables.forEach { table ->
                val columns = mutableSetOf<String>()
                db.query("PRAGMA table_info(`$table`)").use { while (it.moveToNext()) columns += it.getString(1) }
                val rows = data.getJSONArray(table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val values = ContentValues()
                    row.keys().forEach { key ->
                        if (key !in columns) return@forEach
                        when (val value = row.get(key)) {
                            is Int -> values.put(key, value)
                            is Long -> values.put(key, value)
                            is Number -> values.put(key, value.toDouble())
                            is String -> values.put(
                                key,
                                if (key in files[table].orEmpty()) File(context.filesDir, File(value).name).absolutePath
                                else value,
                            )
                        }
                    }
                    db.insert("`$table`", SQLiteDatabase.CONFLICT_ABORT, values)
                }
            }
        }
    }
}
