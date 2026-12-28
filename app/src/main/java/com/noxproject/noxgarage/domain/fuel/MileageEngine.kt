package com.noxproject.noxgarage.domain.fuel

import com.noxproject.noxgarage.i18n.tr

/** One fill-up or charge. [quantity] is litres, kg or kWh depending on the fuel. */
data class Fill(
    val odometer: Int,
    val quantity: Double,
    val amount: Double,
    val isFull: Boolean,
    val missedPrevious: Boolean = false,
    val midAvg: Double? = null,
)

data class MileageStats(
    val fullToFull: Double? = null,
    val rolling: Double? = null,
    val rollingDistance: Int = 0,
    val midLatest: Double? = null,
    val midAverage: Double? = null,
    /** MID average minus measured mileage. Positive means the cluster is optimistic. */
    val midOffset: Double? = null,
    val costPerKm: Double? = null,
    /** Mileage used for range: recent full-to-full cycles, else the rolling figure. */
    val rangeAverage: Double? = null,
)

object MileageEngine {
    private data class Cycle(val distance: Int, val quantity: Double)

    fun compute(fills: List<Fill>): MileageStats {
        val sorted = fills.sortedBy { it.odometer }
        if (sorted.isEmpty()) return MileageStats()

        val cycles = fullCycles(sorted)
        val last = cycles.lastOrNull()
        val fullToFull = last?.let { it.distance / it.quantity }

        // A missed fill breaks the chain, so rolling figures restart from it.
        val start = sorted.indexOfLast { it.missedPrevious }.coerceAtLeast(0)
        val segment = sorted.subList(start, sorted.size)
        val distance = segment.last().odometer - segment.first().odometer
        // The latest fill has not been burned yet.
        val burned = segment.dropLast(1)
        val rolling = ratio(distance.toDouble(), burned.sumOf { it.quantity })
        val costPerKm = ratio(burned.sumOf { it.amount }, distance.toDouble())

        val mids = sorted.mapNotNull { it.midAvg }
        val midAverage = if (mids.isEmpty()) null else mids.average()
        val measured = fullToFull ?: rolling
        val offset = if (midAverage != null && measured != null) midAverage - measured else null

        val recent = cycles.takeLast(3)
        val rangeAverage = if (recent.isEmpty()) rolling
        else recent.sumOf { it.distance } / recent.sumOf { it.quantity }

        return MileageStats(
            fullToFull, rolling, if (rolling == null) 0 else distance,
            mids.lastOrNull(), midAverage, offset, costPerKm, rangeAverage,
        )
    }

    /** Petrol+CNG: the odometer cannot be split by fuel, so only the combined cost is meaningful. */
    fun combinedCostPerKm(fills: List<Fill>): Double? = compute(fills).costPerKm

    private fun fullCycles(sorted: List<Fill>): List<Cycle> {
        val cycles = mutableListOf<Cycle>()
        var anchor: Fill? = null
        var pooled = 0.0
        for (fill in sorted) {
            if (fill.missedPrevious) anchor = null
            val from = anchor
            if (from == null) {
                if (fill.isFull) { anchor = fill; pooled = 0.0 }
                continue
            }
            pooled += fill.quantity
            if (fill.isFull) {
                val distance = fill.odometer - from.odometer
                if (distance > 0 && pooled > 0) cycles += Cycle(distance, pooled)
                anchor = fill
                pooled = 0.0
            }
        }
        return cycles
    }

    private fun ratio(top: Double, bottom: Double): Double? =
        if (top > 0 && bottom > 0) top / bottom else null

    fun odometerWarning(entered: Int, previous: Int?, unit: String = "km"): String? =
        if (previous != null && entered < previous) tr("Lower than the last reading ($previous $unit). Check it.", "पिछली रीडिंग (${previous} ${unit}) से कम है। जाँच लें।")
        else null

    /** Given the two fields the user typed last, fill in the third. */
    fun solve(quantity: Double?, amount: Double?, rate: Double?, target: Field): Double? = when (target) {
        Field.QUANTITY -> if (amount != null && rate != null && rate > 0) amount / rate else null
        Field.AMOUNT -> if (quantity != null && rate != null) quantity * rate else null
        Field.RATE -> if (amount != null && quantity != null && quantity > 0) amount / quantity else null
    }

    enum class Field { QUANTITY, AMOUNT, RATE }
}
