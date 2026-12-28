package com.noxproject.noxgarage.data.db

import com.noxproject.noxgarage.i18n.tr
import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class VehicleType {
    TWO_WHEELER, FOUR_WHEELER;

    val label get() = if (this == TWO_WHEELER) tr("2-Wheeler", "दोपहिया") else tr("4-Wheeler", "चार पहिया")
}

enum class FuelKind(val unit: String, val feedKey: String?) {
    PETROL("L", "petrol"),
    DIESEL("L", "diesel"),
    CNG("kg", "cng"),
    ELECTRIC("kWh", null);

    val label get() = when (this) {
        PETROL -> tr("Petrol", "पेट्रोल")
        DIESEL -> tr("Diesel", "डीज़ल")
        CNG -> tr("CNG (gas)", "CNG (गैस)")
        ELECTRIC -> tr("Electric", "बिजली")
    }
}

enum class Powertrain(val fuels: List<FuelKind>) {
    PETROL(listOf(FuelKind.PETROL)),
    DIESEL(listOf(FuelKind.DIESEL)),
    CNG(listOf(FuelKind.CNG)),
    ELECTRIC(listOf(FuelKind.ELECTRIC)),
    PETROL_CNG(listOf(FuelKind.PETROL, FuelKind.CNG));

    val label get() = when (this) {
        PETROL -> tr("Petrol", "पेट्रोल")
        DIESEL -> tr("Diesel", "डीज़ल")
        CNG -> tr("CNG (gas)", "CNG (गैस)")
        ELECTRIC -> tr("EV (electric)", "EV (बिजली वाली)")
        PETROL_CNG -> tr("Petrol + CNG", "पेट्रोल + CNG")
    }
}

// Enums are stored by name (Room's built-in handling).
@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val vehicleType: VehicleType,
    val model: String,
    val odometer: Int,
    val powertrain: Powertrain,
    /** Tank litres, CNG kg or battery kWh of the primary fuel. */
    val capacity: Double,
    val accentColor: Int,
    val mediaPath: String? = null,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    /** Attribution for a downloaded photo. */
    val photoCredit: String? = null,
    /** A .glb file for the 3D view. */
    val modelPath: String? = null,
)

@Entity(
    tableName = "fuel_logs",
    foreignKeys = [ForeignKey(
        entity = VehicleEntity::class, parentColumns = ["id"], childColumns = ["vehicleId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("vehicleId")],
)
data class FuelLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val date: Long,
    val odometer: Int,
    val fuel: FuelKind,
    val quantity: Double,
    val amount: Double,
    val rate: Double,
    val isFull: Boolean,
    val missedPrevious: Boolean,
    val midAvg: Double?,
    val note: String,
    val receiptPath: String? = null,
)

@Dao
interface GarageDao {
    @Query("SELECT * FROM vehicles ORDER BY sortOrder, id")
    fun vehicles(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM fuel_logs ORDER BY odometer DESC, date DESC")
    fun fuelLogs(): Flow<List<FuelLogEntity>>

    @Upsert suspend fun save(vehicle: VehicleEntity): Long

    @Upsert suspend fun save(log: FuelLogEntity)

    @Query("UPDATE vehicles SET odometer = MAX(odometer, :odometer) WHERE id = :id")
    suspend fun raiseOdometer(id: Long, odometer: Int)

    @Query("UPDATE vehicles SET odometer = :odometer WHERE id = :id")
    suspend fun setOdometer(id: Long, odometer: Int)

    @Query("DELETE FROM vehicles WHERE id = :id")
    suspend fun deleteVehicle(id: Long)

    @Query("DELETE FROM fuel_logs WHERE id = :id")
    suspend fun deleteLog(id: Long)
}

@Database(
    entities = [VehicleEntity::class, FuelLogEntity::class, ComplianceEntity::class, ServiceLogEntity::class,
        NoteEntity::class, ModEntity::class, PartEntity::class, GloveboxEntity::class],
    version = 5, exportSchema = false,
)
abstract class NoxDatabase : RoomDatabase() {
    abstract fun dao(): GarageDao
    abstract fun care(): CareDao

    companion object {
        fun create(context: Context): NoxDatabase =
            Room.databaseBuilder(context, NoxDatabase::class.java, "nox_garage.db")
                .addMigrations(object : Migration(1, 2) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE vehicles ADD COLUMN photoCredit TEXT")
                    }
                }, object : Migration(2, 3) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        Schema.v3.forEach { db.execSQL(it) }
                    }
                }, object : Migration(3, 4) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE fuel_logs ADD COLUMN receiptPath TEXT")
                    }
                }, object : Migration(4, 5) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE vehicles ADD COLUMN modelPath TEXT")
                    }
                })
                .build()
    }
}
