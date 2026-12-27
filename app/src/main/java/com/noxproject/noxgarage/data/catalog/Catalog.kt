package com.noxproject.noxgarage.data.catalog

import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.data.db.VehicleType.FOUR_WHEELER as CAR
import com.noxproject.noxgarage.data.db.VehicleType.TWO_WHEELER as BIKE

/** [capacity] 0 means "not filled in": only figures that could be checked are listed. */
data class CatalogEntry(
    val name: String,
    val type: VehicleType,
    val wikiTitle: String,
    val powertrain: Powertrain,
    val capacity: Double,
)

object Catalog {
    private fun model(name: String, type: VehicleType, wiki: String, vararg options: Pair<Powertrain, Double>) =
        options.map { CatalogEntry(name, type, wiki, it.first, it.second) }

    private val petrol = Powertrain.PETROL
    private val diesel = Powertrain.DIESEL
    private val cng = Powertrain.PETROL_CNG
    private val ev = Powertrain.ELECTRIC

    val entries: List<CatalogEntry> = listOf(
        model("Maruti Suzuki Swift", CAR, "Suzuki Swift", petrol to 37.0, cng to 37.0),
        model("Maruti Suzuki Baleno", CAR, "Suzuki Baleno", petrol to 37.0, cng to 37.0),
        model("Maruti Suzuki Dzire", CAR, "Suzuki Dzire", petrol to 37.0, cng to 37.0),
        model("Maruti Suzuki Wagon R", CAR, "Suzuki Wagon R", petrol to 32.0, cng to 0.0),
        model("Maruti Suzuki Brezza", CAR, "Maruti Suzuki Brezza", petrol to 0.0, cng to 0.0),
        model("Maruti Suzuki Fronx", CAR, "Suzuki Fronx", petrol to 37.0, cng to 0.0),
        model("Maruti Suzuki Ertiga", CAR, "Suzuki Ertiga", petrol to 0.0, cng to 0.0),
        model("Tata Nexon", CAR, "Tata Nexon", petrol to 44.0, diesel to 44.0, cng to 0.0),
        model("Tata Nexon EV", CAR, "Tata Nexon", ev to 0.0),
        model("Tata Punch", CAR, "Tata Punch", petrol to 37.0, cng to 0.0),
        model("Tata Altroz", CAR, "Tata Altroz", petrol to 37.0, diesel to 0.0, cng to 0.0),
        model("Hyundai Creta", CAR, "Hyundai Creta", petrol to 50.0, diesel to 50.0),
        model("Hyundai i20", CAR, "Hyundai i20", petrol to 0.0),
        model("Hyundai Venue", CAR, "Hyundai Venue", petrol to 0.0, diesel to 0.0),
        model("Mahindra Thar", CAR, "Mahindra Thar", petrol to 0.0, diesel to 0.0),
        model("Mahindra Scorpio-N", CAR, "Mahindra Scorpio-N", petrol to 57.0, diesel to 57.0),
        model("Mahindra XUV700", CAR, "Mahindra XUV700", petrol to 0.0, diesel to 0.0),
        model("Kia Seltos", CAR, "Kia Seltos", petrol to 0.0, diesel to 0.0),
        model("Honda City", CAR, "Honda City", petrol to 0.0),
        model("Toyota Innova", CAR, "Toyota Innova", petrol to 0.0, diesel to 0.0),
        model("Royal Enfield Classic 350", BIKE, "Royal Enfield Classic 350", petrol to 13.0),
        model("Royal Enfield Bullet 350", BIKE, "Royal Enfield Bullet", petrol to 13.0),
        model("Royal Enfield Hunter 350", BIKE, "Royal Enfield Hunter 350", petrol to 13.0),
        model("Hero Splendor Plus", BIKE, "Hero Splendor", petrol to 0.0),
        model("Bajaj Pulsar 150", BIKE, "Bajaj Pulsar", petrol to 0.0),
        model("Honda Activa", BIKE, "Honda Activa", petrol to 5.3),
        model("TVS Jupiter", BIKE, "TVS Jupiter", petrol to 5.1),
        model("Suzuki Access 125", BIKE, "Suzuki Access 125", petrol to 0.0),
        model("Yamaha R15", BIKE, "Yamaha YZF-R15", petrol to 0.0),
        model("TVS Apache", BIKE, "TVS Apache", petrol to 0.0),
        model("Ola S1", BIKE, "Ola S1", ev to 0.0),
        model("Ather 450", BIKE, "Ather 450", ev to 0.0),
    ).flatten()

    /** Every typed word must appear in the model name. */
    fun search(query: String): List<CatalogEntry> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return entries.filter { entry -> words.all { it in entry.name.lowercase() } }
    }
}
