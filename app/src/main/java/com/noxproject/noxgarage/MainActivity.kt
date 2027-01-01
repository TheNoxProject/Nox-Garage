package com.noxproject.noxgarage

import com.noxproject.noxgarage.ui.components.LocalUnits
import androidx.compose.runtime.CompositionLocalProvider
import com.noxproject.noxgarage.ui.screens.settings.UnitsScreen
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.noxproject.noxgarage.security.LockScreen
import com.noxproject.noxgarage.ui.screens.Splash
import com.noxproject.noxgarage.ui.screens.settings.AlarmsScreen
import com.noxproject.noxgarage.ui.screens.settings.BackupScreen
import com.noxproject.noxgarage.ui.screens.settings.LockSettingsScreen
import kotlinx.coroutines.delay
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
import com.noxproject.noxgarage.ui.screens.spend.SpendScreen
import com.noxproject.noxgarage.ui.screens.onboarding.NameScreen
import com.noxproject.noxgarage.ui.screens.onboarding.VehicleFormScreen
import com.noxproject.noxgarage.ui.screens.onboarding.WelcomeScreen
import com.noxproject.noxgarage.ui.screens.weather.WeatherScreen
import com.noxproject.noxgarage.ui.screens.settings.AboutScreen
import com.noxproject.noxgarage.ui.screens.settings.GarageManageScreen
import com.noxproject.noxgarage.ui.screens.settings.PricesScreen
import com.noxproject.noxgarage.ui.screens.settings.SettingsScreen
import com.noxproject.noxgarage.ui.theme.NoxTheme

/** How long the app may be left before it locks again. */
private const val GRACE = 60_000L

class MainActivity : ComponentActivity() {
    // Per process, so turning the phone doesn't ask for the PIN again.
    private companion object {
        var unlocked by mutableStateOf(false)
        var leftAt = 0L
    }

    override fun onStart() {
        super.onStart()
        if (leftAt != 0L && SystemClock.elapsedRealtime() - leftAt > GRACE) unlocked = false
        leftAt = 0L
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) leftAt = SystemClock.elapsedRealtime()
    }

    /** Shows the lock in place of the app when a PIN is set. */
    @androidx.compose.runtime.Composable
    private fun Gate() {
        val vm: GarageViewModel = viewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        if (!state.loaded) return
        val salt = state.settings.pinSalt
        val hash = state.settings.pinHash
        // Hides the contents from the recent-apps preview and screenshots.
        LaunchedEffect(hash) {
            if (hash != null) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        // Turning the lock on must not lock out the person who just did it.
        var wasOff by remember { mutableStateOf(false) }
        if (hash == null) wasOff = true
        else if (wasOff) { wasOff = false; unlocked = true }
        val pages = rememberSaveableStateHolder()
        when {
            salt == null || hash == null || unlocked || wasOff ->
                pages.SaveableStateProvider("app") {
                    CompositionLocalProvider(LocalUnits provides state.settings.units) { NoxNav() }
                }
            else -> LockScreen(salt, hash, state.settings.biometric) { unlocked = true }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.BLACK)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            NoxTheme {
                Surface(Modifier.fillMaxSize()) {
                    // Once per launch; turning the phone does not replay it.
                    var intro by rememberSaveable { mutableStateOf(true) }
                    if (intro) Splash { intro = false }
                    else Box(Modifier.safeDrawingPadding()) { Gate() }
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
        composable("welcome") { WelcomeScreen(vm::setHindi, onStart = { nav.navigate("add") }) }
        composable("add") {
            NameScreen(vm, back) { id ->
                nav.navigate("home") { popUpTo(nav.graph.id) { inclusive = true } }
                nav.navigate("cockpit/$id")
            }
        }
        composable("home") {
            if (state.vehicles.isEmpty()) LaunchedEffect(Unit) {
                delay(500)
                nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } }
            }
            HomeScreen(
                state, onSpend = { nav.navigate("spend") }, onOpen = { nav.navigate("cockpit/$it") }, onSettings = { nav.navigate("settings") },
                onWeather = { nav.navigate("weather") },
                onPrices = { nav.navigate("prices") },
                onFill = { nav.navigate("fill/$it?log=0") },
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
            SettingsScreen(back, vm::setHindi, onOpen = { nav.navigate(it) })
        }
        composable("garage") {
            GarageManageScreen(
                vm, state, back, onAdd = { nav.navigate("add") }, onEdit = { nav.navigate("vehicle?id=$it") },
                onEmpty = { nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } } },
            )
        }
        composable("spend") { SpendScreen(state, back) }
        composable("prices") { PricesScreen(vm, state, back) }
        composable("about") { AboutScreen(back) }
        composable("units") { UnitsScreen(vm, state, back) }
        composable("alarms") { AlarmsScreen(back) }
        composable("lock") { LockSettingsScreen(vm, state, back) }
        composable("backup") {
            BackupScreen(vm, back) { nav.navigate("home") { popUpTo(nav.graph.id) { inclusive = true } } }
        }
    }
}
