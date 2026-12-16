package com.drinkpace.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.glance.appwidget.updateAll
import com.drinkpace.app.notifications.ReminderScheduler
import com.drinkpace.app.ui.DrinkPaceApp
import com.drinkpace.app.ui.DrinkPaceTheme
import com.drinkpace.app.widget.DrinkPaceWidget
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val repository by lazy { (application as DrinkPaceApplication).container.hydrationRepository }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repository.refreshDayBoundary()
            ReminderScheduler.synchronize(this@MainActivity)
        }
        setContent {
            DrinkPaceTheme {
                val drinkPaceViewModel: com.drinkpace.app.ui.DrinkPaceViewModel = viewModel()
                DrinkPaceApp(viewModel = drinkPaceViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            repository.refreshDayBoundary()
            ReminderScheduler.synchronize(this@MainActivity)
            DrinkPaceWidget().updateAll(this@MainActivity)
        }
    }
}
