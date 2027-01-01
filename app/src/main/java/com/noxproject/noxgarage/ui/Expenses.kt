package com.noxproject.noxgarage.ui

import com.noxproject.noxgarage.domain.spend.Expense
import com.noxproject.noxgarage.domain.spend.SpendType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Every payment on record, archived vehicles included. */
fun GarageState.expenses(): List<Expense> {
    val zone = ZoneId.systemDefault()
    return (
        logs.map {
            Expense(it.vehicleId, Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate(), SpendType.FUEL, it.fuel.label, it.amount)
        } + care.services.map {
            Expense(it.vehicleId, LocalDate.ofEpochDay(it.day), SpendType.SERVICE, it.kind.label, it.cost)
        } + care.mods.map {
            Expense(it.vehicleId, LocalDate.ofEpochDay(it.day), SpendType.CHANGE, it.name, it.price)
        }
    ).filter { it.amount > 0 }
}
