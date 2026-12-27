package com.noxproject.noxgarage

import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import com.noxproject.noxgarage.ui.screens.onboarding.NameScreen
import com.noxproject.noxgarage.ui.screens.onboarding.PickScreen
import com.noxproject.noxgarage.ui.screens.onboarding.VehicleFormScreen
import com.noxproject.noxgarage.ui.screens.onboarding.WelcomeScreen
import com.noxproject.noxgarage.ui.screens.weather.WeatherScreen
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
    val nav = rememberNavController()
    val start = rememberSaveable { if (state.vehicles.isEmpty()) "welcome" else "home" }
    val back: () -> Unit = { nav.popBackStack() }
    val idArg = navArgument("id") { type = NavType.LongType }
    val optionalId = navArgument("id") { type = NavType.LongType; defaultValue = 0L }

    // Refreshes are cached, so asking on every resume is cheap.
    LifecycleResumeEffect(Unit) {
        vm.refreshOnOpen()
        onPauseOrDispose {}
    }

    NavHost(nav, startDestination = start) {
        composable("welcome") { WelcomeScreen(onStart = { nav.navigate("add") }) }
        composable("add") {
            NameScreen(back) { name, paint -> nav.navigate("pick/$paint?name=${Uri.encode(name)}") }
        }
        composable(
            "pick/{paint}?name={name}",
            listOf(navArgument("paint") { type = NavType.IntType }, navArgument("name") { type = NavType.StringType }),
        ) {
            PickScreen(
                vm, state, it.arguments!!.getString("name")!!, it.arguments!!.getInt("paint"), back,
                onSaved = { id ->
                    nav.navigate("home") { popUpTo(nav.graph.id) { inclusive = true } }
                    nav.navigate("cockpit/$id")
                },
            )
        }
        composable("home") {
            HomeScreen(
                state, onOpen = { nav.navigate("cockpit/$it") }, onSettings = { nav.navigate("settings") },
                onWeather = { nav.navigate("weather") },
            )
        }
        composable("cockpit/{id}", listOf(idArg)) {
            val id = it.arguments!!.getLong("id")
            CockpitScreen(
                vm, state, id, back,
                onFill = { log -> nav.navigate("fill/$id?log=$log") },
                onWeather = { nav.navigate("weather?id=$id") },
                onEdit = { nav.navigate("vehicle?id=$id") },
            )
        }
        composable(
            "fill/{id}?log={log}",
            listOf(idArg, navArgument("log") { type = NavType.LongType; defaultValue = 0L }),
        ) {
            FillScreen(vm, state, it.arguments!!.getLong("id"), it.arguments!!.getLong("log"), back)
        }
        composable("weather?id={id}", listOf(optionalId)) {
            WeatherScreen(vm, state, it.arguments!!.getLong("id"), back)
        }
        composable("vehicle?id={id}", listOf(optionalId)) {
            state.vehicle(it.arguments!!.getLong("id"))?.let { vehicle ->
                VehicleFormScreen(vm, vehicle, onDone = back, onBack = back)
            }
        }
        composable("settings") {
            SettingsScreen(back, onOpen = { nav.navigate(it) })
        }
        composable("garage") {
            GarageManageScreen(
                vm, state, back, onAdd = { nav.navigate("add") }, onEdit = { nav.navigate("vehicle?id=$it") },
                onEmpty = { nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } } },
            )
        }
        composable("prices") { PricesScreen(vm, state, back) }
        composable("about") { AboutScreen(back) }
    }
}
