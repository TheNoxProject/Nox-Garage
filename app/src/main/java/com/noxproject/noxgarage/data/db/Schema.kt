package com.noxproject.noxgarage.data.db

/** SQL for database version 3. A unit test checks each line against what Room generates. */
object Schema {
    private const val FK = "FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE "
    private const val ID = "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"

    private fun table(name: String, columns: String) = "CREATE TABLE IF NOT EXISTS `$name` ($columns, $FK)"
    private fun index(name: String) = "CREATE INDEX IF NOT EXISTS `index_${name}_vehicleId` ON `$name` (`vehicleId`)"

    val v3 = listOf(
        table("compliance", "`vehicleId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `dueDay` INTEGER, `dueKm` INTEGER, PRIMARY KEY(`vehicleId`, `kind`)"),
        table("service_logs", "$ID, `vehicleId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `day` INTEGER NOT NULL, `odometer` INTEGER NOT NULL, `cost` REAL NOT NULL, `note` TEXT NOT NULL"),
        index("service_logs"),
        table("notebook", "$ID, `vehicleId` INTEGER NOT NULL, `text` TEXT NOT NULL, `done` INTEGER NOT NULL, `position` INTEGER NOT NULL"),
        index("notebook"),
        table("mods", "$ID, `vehicleId` INTEGER NOT NULL, `name` TEXT NOT NULL, `day` INTEGER NOT NULL, `odometer` INTEGER NOT NULL, `price` REAL NOT NULL, `warrantyDay` INTEGER"),
        index("mods"),
        table("parts", "`vehicleId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `installedDay` INTEGER NOT NULL, `installedKm` INTEGER NOT NULL, `lifeMonths` INTEGER NOT NULL, `lifeKm` INTEGER NOT NULL, PRIMARY KEY(`vehicleId`, `kind`)"),
        table("glovebox", "`vehicleId` INTEGER NOT NULL, `frontPsi` TEXT NOT NULL, `rearPsi` TEXT NOT NULL, `oil` TEXT NOT NULL, `rc` TEXT NOT NULL, `chassis` TEXT NOT NULL, `engine` TEXT NOT NULL, `policy` TEXT NOT NULL, `roadside` TEXT NOT NULL, PRIMARY KEY(`vehicleId`)"),
    )
}
