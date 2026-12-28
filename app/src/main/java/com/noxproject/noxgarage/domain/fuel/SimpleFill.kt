package com.noxproject.noxgarage.domain.fuel

/** Works out a fill from as little typing as possible. All figures are in the units shown on screen. */
object SimpleFill {
    data class Result(val amount: Double, val quantity: Double, val rate: Double)

    /**
     * Normally the person gives the money paid and the price gives the litres. Typed litres win over
     * the price, and litres with a price give the money. Null if there is not enough to go on.
     */
    fun solve(amount: Double?, litres: Double?, rate: Double?): Result? {
        val paid = amount?.takeIf { it > 0 }
        val typed = litres?.takeIf { it > 0 }
        val price = rate?.takeIf { it > 0 }
        return when {
            typed != null && amount != null && amount >= 0 -> Result(amount, typed, amount / typed)
            typed != null && price != null -> Result(typed * price, typed, price)
            paid != null && price != null -> Result(paid, paid / price, price)
            else -> null
        }
    }

    /** A reading worth a second look: lower than last time, or a very big jump. In kilometres. */
    fun unusual(odometer: Int, previous: Int?): Boolean =
        previous != null && (odometer < previous || odometer - previous > 3000)
}
