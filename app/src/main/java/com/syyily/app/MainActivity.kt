package com.syyily.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import com.syyily.app.ui.home.HomeScreen
import com.syyily.app.ui.monitoring.MonitoringScreen
import com.syyily.app.ui.monitoring.MonitoringViewModel
import com.syyily.app.ui.rules.RuleEditorScreen
import com.syyily.app.ui.rules.RuleEditorViewModel
import com.syyily.app.ui.rules.RulesDashboardScreen
import com.syyily.app.ui.rules.RulesViewModel
import com.syyily.app.ui.theme.SyyIlyTheme

class MainActivity : ComponentActivity() {
    private lateinit var monitoringViewModel: MonitoringViewModel
    private lateinit var rulesViewModel: RulesViewModel
    private lateinit var ruleEditorViewModel: RuleEditorViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        monitoringViewModel = ViewModelProvider(this)[MonitoringViewModel::class.java]
        rulesViewModel = ViewModelProvider(this)[RulesViewModel::class.java]
        ruleEditorViewModel = ViewModelProvider(this)[RuleEditorViewModel::class.java]
        setContent {
            SyyIlyTheme {
                var destination by rememberSaveable { mutableStateOf("home") }
                var editingRuleId by rememberSaveable { mutableStateOf<String?>(null) }
                BackHandler(enabled = destination != "home") {
                    if (destination == "editor") ruleEditorViewModel.stopPreview()
                    destination = if (destination == "editor") "rules" else "home"
                }
                when (destination) {
                    "monitoring" -> MonitoringScreen(
                        viewModel = monitoringViewModel,
                        onBack = { destination = "home" },
                    )
                    "rules" -> RulesDashboardScreen(
                        viewModel = rulesViewModel,
                        onCreateRule = {
                            editingRuleId = null
                            destination = "editor"
                        },
                        onEditRule = { id ->
                            editingRuleId = id
                            destination = "editor"
                        },
                        onBack = { destination = "home" },
                    )
                    "editor" -> RuleEditorScreen(
                        ruleId = editingRuleId,
                        viewModel = ruleEditorViewModel,
                        onBack = { destination = "rules" },
                    )
                    else -> HomeScreen(
                        onOpenMonitoring = { destination = "monitoring" },
                        onOpenRules = { destination = "rules" },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::monitoringViewModel.isInitialized) {
            monitoringViewModel.refreshAccessStatus()
        }
    }

    override fun onPause() {
        if (::ruleEditorViewModel.isInitialized) {
            ruleEditorViewModel.stopPreview()
        }
        super.onPause()
    }
}
