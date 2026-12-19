package com.syyily.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import com.syyily.app.ui.navigation.TopLevelTab
import com.syyily.app.ui.sound.SoundLibraryScreen
import com.syyily.app.ui.sound.SoundLibraryViewModel
import com.syyily.app.ui.theme.SyyIlyTheme

class MainActivity : ComponentActivity() {
    private lateinit var monitoringViewModel: MonitoringViewModel
    private lateinit var rulesViewModel: RulesViewModel
    private lateinit var ruleEditorViewModel: RuleEditorViewModel
    private lateinit var soundLibraryViewModel: SoundLibraryViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        monitoringViewModel = ViewModelProvider(this)[MonitoringViewModel::class.java]
        rulesViewModel = ViewModelProvider(this)[RulesViewModel::class.java]
        ruleEditorViewModel = ViewModelProvider(this)[RuleEditorViewModel::class.java]
        soundLibraryViewModel = ViewModelProvider(this)[SoundLibraryViewModel::class.java]
        setContent {
            SyyIlyTheme {
                var destination by rememberSaveable { mutableStateOf("home") }
                var editingRuleId by rememberSaveable { mutableStateOf<String?>(null) }
                val selectTab: (TopLevelTab) -> Unit = { tab ->
                    if (destination == "editor") ruleEditorViewModel.stopPreview()
                    if (destination == "sounds") soundLibraryViewModel.stopPreview()
                    destination = when (tab) {
                        TopLevelTab.HOME -> "home"
                        TopLevelTab.RULES -> "rules"
                        TopLevelTab.HISTORY -> "history"
                    }
                }
                BackHandler(enabled = destination != "home") {
                    if (destination == "editor") ruleEditorViewModel.stopPreview()
                    if (destination == "sounds") soundLibraryViewModel.stopPreview()
                    destination = if (destination == "editor") "rules" else "home"
                }
                // Edge-to-edge is enforced at targetSdk 37, so the keyboard does not resize the window.
                Box(modifier = Modifier.fillMaxSize().imePadding()) {
                    when (destination) {
                        "sounds" -> SoundLibraryScreen(
                            viewModel = soundLibraryViewModel,
                            onSelectTab = selectTab,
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
                            onSelectTab = selectTab,
                        )
                        "history" -> MonitoringScreen(
                            viewModel = monitoringViewModel,
                            onSelectTab = selectTab,
                        )
                        "editor" -> RuleEditorScreen(
                            ruleId = editingRuleId,
                            viewModel = ruleEditorViewModel,
                            onBack = { destination = "rules" },
                            onSelectTab = selectTab,
                        )
                        else -> HomeScreen(
                            onOpenRules = { destination = "rules" },
                            onOpenSounds = { destination = "sounds" },
                            onSelectTab = selectTab,
                        )
                    }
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
        if (::soundLibraryViewModel.isInitialized) {
            soundLibraryViewModel.stopPreview()
        }
        super.onPause()
    }
}
