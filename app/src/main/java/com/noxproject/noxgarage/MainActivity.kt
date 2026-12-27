package com.noxproject.noxgarage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.screens.cockpit.CockpitScreen
import com.noxproject.noxgarage.ui.screens.cockpit.FillScreen
import com.noxproject.noxgarage.ui.screens.home.HomeScreen
import com.noxproject.noxgarage.ui.screens.onboarding.VehicleFormScreen
import com.noxproject.noxgarage.ui.screens.settings.AboutScreen
import com.noxproject.noxgarage.ui.screens.settings.GarageManageScreen
import com.noxproject.noxgarage.ui.screens.settings.PricesScreen
import com.noxproject.noxgarage.ui.screens.settings.SettingsScreen
import com.noxproject.noxgarage.ui.theme.NoxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.BLACK)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            NoxTheme {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding()) { NoxNav() }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun NoxNav() {
    val vm: GarageViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    if (!state.loaded) return
    if (state.active.isEmpty() && state.vehicles.isEmpty()) {
        VehicleFormScreen(vm, null, onDone = {}, onBack = null)
        return
    }
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val idArg = navArgument("id") { type = NavType.LongType }
    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(state, onOpen = { nav.navigate("cockpit/$it") }, onSettings = { nav.navigate("settings") })
        }
        composable("cockpit/{id}", listOf(idArg)) {
            val id = it.arguments!!.getLong("id")
            CockpitScreen(vm, state, id, back, onFill = { log -> nav.navigate("fill/$id?log=$log") })
        }
        composable(
            "fill/{id}?log={log}",
            listOf(idArg, navArgument("log") { type = NavType.LongType; defaultValue = 0L }),
        ) {
            FillScreen(vm, state, it.arguments!!.getLong("id"), it.arguments!!.getLong("log"), back)
        }
        composable("vehicle?id={id}", listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) {
            VehicleFormScreen(vm, state.vehicle(it.arguments!!.getLong("id")), onDone = back, onBack = back)
        }
        composable("settings") {
            SettingsScreen(back, onOpen = { nav.navigate(it) })
        }
        composable("garage") {
            GarageManageScreen(vm, state, back, onEdit = { nav.navigate("vehicle?id=$it") })
        }
        composable("prices") { PricesScreen(vm, state, back) }
        composable("about") { AboutScreen(back) }
    }
}
