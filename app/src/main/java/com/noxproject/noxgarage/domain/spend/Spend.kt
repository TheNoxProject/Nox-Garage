package com.noxproject.noxgarage.domain.spend

import java.time.YearMonth
import java.time.LocalDate

enum class SpendType { FUEL, SERVICE, CHANGE }

/** One payment. [what] is the words shown for it. */
data class Expense(val vehicleId: Long, val day: LocalDate, val type: SpendType, val what: String, val amount: Double)

/** The home total and the spending page are both worked out from here, so they always agree. */
object Spend {
    /** [month] null means every month; [vehicleId] 0 means every vehicle. Newest first. */
    fun filter(all: List<Expense>, month: YearMonth?, vehicleId: Long = 0): List<Expense> = all
        .filter { (month == null || YearMonth.from(it.day) == month) && (vehicleId == 0L || it.vehicleId == vehicleId) }
        .sortedByDescending { it.day }

    fun total(list: List<Expense>, type: SpendType? = null): Double =
        list.filter { type == null || it.type == type }.sumOf { it.amount }

    /** Months that have a payment, plus the current one, newest first. */
    fun months(all: List<Expense>, current: YearMonth): List<YearMonth> =
        (all.map { YearMonth.from(it.day) } + current).distinct().sortedDescending()
}
