package com.workshop.ledger

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.workshop.ledger.ui.StayarAppRoot
import com.workshop.ledger.ui.StayarViewModel

class MainActivity : FragmentActivity() {
    private var boundViewModel: StayarViewModel? = null

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val vm: StayarViewModel = viewModel()
            boundViewModel = vm
            StayarAppRoot(
                widthSizeClass = windowSizeClass.widthSizeClass,
                vm = vm
            )
        }
    }

    override fun onResume() {
        super.onResume()
        boundViewModel?.clearPickerSuppressionOnResume()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            boundViewModel?.onAppBackgrounded()
        }
    }
}
