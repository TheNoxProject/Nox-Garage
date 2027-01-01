package com.noxproject.noxgarage

import com.noxproject.noxgarage.domain.spend.Expense
import com.noxproject.noxgarage.domain.spend.Spend
import com.noxproject.noxgarage.domain.spend.SpendType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SpendTest {
    private val all = listOf(
        Expense(1, LocalDate.of(2026, 12, 31), SpendType.FUEL, "Petrol", 500.0),
        Expense(1, LocalDate.of(2027, 1, 1), SpendType.FUEL, "Petrol", 300.0),
        Expense(2, LocalDate.of(2027, 1, 1), SpendType.SERVICE, "Service", 1200.0),
    )
    private val january = YearMonth.of(2027, 1)

    @Test fun monthTotalCoversEveryVehicleAndNothingOlder() {
        assertEquals(1500.0, Spend.total(Spend.filter(all, january)), 1e-9)
    }

    @Test fun filtersByVehicleAndKind() {
        assertEquals(800.0, Spend.total(Spend.filter(all, null, 1)), 1e-9)
        assertEquals(1200.0, Spend.total(Spend.filter(all, null), SpendType.SERVICE), 1e-9)
    }

    @Test fun listsMonthsNewestFirstWithTheCurrentOne() {
        assertEquals(listOf(YearMonth.of(2027, 2), january, YearMonth.of(2026, 12)), Spend.months(all, YearMonth.of(2027, 2)))
    }
}
