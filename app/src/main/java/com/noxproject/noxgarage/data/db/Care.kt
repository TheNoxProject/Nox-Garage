package com.noxproject.noxgarage.data.db

import com.noxproject.noxgarage.i18n.tr
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

enum class CareKind {
    SERVICE, PUC, INSURANCE;

    val label get() = when (this) {
        SERVICE -> tr("Service", "सर्विस")
        PUC -> tr("PUC (pollution certificate)", "PUC (प्रदूषण सर्टिफ़िकेट)")
        INSURANCE -> tr("Insurance", "बीमा (इंश्योरेंस)")
    }
    val button get() = when (this) {
        SERVICE -> tr("Service done today", "आज सर्विस हुई")
        PUC -> tr("PUC renewed", "नया PUC बनवाया")
        INSURANCE -> tr("Insurance renewed", "बीमा नया कराया")
    }
}

enum class PartKind {
    TYRE, BATTERY;

    val label get() = if (this == TYRE) tr("Tyres", "टायर") else tr("Battery", "बैटरी")
}

/** The next due point. Dates are epoch days. */
@Entity(
    tableName = "compliance", primaryKeys = ["vehicleId", "kind"],
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
)
data class ComplianceEntity(val vehicleId: Long, val kind: CareKind, val dueDay: Long?, val dueKm: Int?)

/** History: one row per service or renewal. */
@Entity(
    tableName = "service_logs",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class ServiceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long, val kind: CareKind, val day: Long, val odometer: Int, val cost: Double, val note: String,
)

@Entity(
    tableName = "notebook",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long, val text: String, val done: Boolean = false, val position: Int = 0,
)

@Entity(
    tableName = "mods",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class ModEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long, val name: String, val day: Long, val odometer: Int, val price: Double, val warrantyDay: Long?,
)

@Entity(
    tableName = "parts", primaryKeys = ["vehicleId", "kind"],
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
)
data class PartEntity(
    val vehicleId: Long, val kind: PartKind, val installedDay: Long, val installedKm: Int,
    val lifeMonths: Int, val lifeKm: Int,
)

@Entity(
    tableName = "glovebox",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
)
data class GloveboxEntity(
    @PrimaryKey val vehicleId: Long,
    val frontPsi: String = "", val rearPsi: String = "", val oil: String = "",
    val rc: String = "", val chassis: String = "", val engine: String = "",
    val policy: String = "", val roadside: String = "",
)

@Dao
interface CareDao {
    @Query("SELECT * FROM compliance") fun compliance(): Flow<List<ComplianceEntity>>
    @Query("SELECT * FROM service_logs ORDER BY day DESC, id DESC") fun services(): Flow<List<ServiceLogEntity>>
    @Query("SELECT * FROM notebook ORDER BY position, id") fun notes(): Flow<List<NoteEntity>>
    @Query("SELECT * FROM mods ORDER BY day DESC, id DESC") fun mods(): Flow<List<ModEntity>>
    @Query("SELECT * FROM parts") fun parts(): Flow<List<PartEntity>>
    @Query("SELECT * FROM glovebox") fun gloveboxes(): Flow<List<GloveboxEntity>>

    @Upsert suspend fun save(item: ComplianceEntity)
    @Upsert suspend fun save(item: ServiceLogEntity)
    @Upsert suspend fun save(item: NoteEntity)
    @Upsert suspend fun save(item: ModEntity)
    @Upsert suspend fun save(item: PartEntity)
    @Upsert suspend fun save(item: GloveboxEntity)

    @Query("DELETE FROM service_logs WHERE id = :id") suspend fun deleteService(id: Long)
    @Query("DELETE FROM notebook WHERE id = :id") suspend fun deleteNote(id: Long)
    @Query("DELETE FROM mods WHERE id = :id") suspend fun deleteMod(id: Long)
}
