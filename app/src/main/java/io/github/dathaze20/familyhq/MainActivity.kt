package io.github.dathaze20.familyhq

import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.dathaze20.familyhq.ui.AppRoot
import io.github.dathaze20.familyhq.ui.AppViewModel
import io.github.dathaze20.familyhq.ui.FamilyHqTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always dark, so the clock and battery icons are always drawn light.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            FamilyHqTheme {
                AppRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        JobAlerts.appVisible = true
        vm.refreshDay()
        vm.refreshWeather()
        vm.loadPhoneEvents()
        vm.checkForUpdate()
    }

    override fun onPause() {
        JobAlerts.appVisible = false
        super.onPause()
    }
}
