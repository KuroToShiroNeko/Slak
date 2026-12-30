package `in`.slak.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import `in`.slak.app.data.SlakDatabase
import `in`.slak.app.ui.screens.ForecastScreen
import `in`.slak.app.ui.screens.OnboardingScreen
import `in`.slak.app.ui.screens.PrivacyScreen
import `in`.slak.app.ui.screens.PulseScreen
import `in`.slak.app.ui.screens.SplitScreen
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.app.ui.theme.SlakTheme
import `in`.slak.app.widget.SlakGlanceWidget

class MainActivity : ComponentActivity() {
    private lateinit var holder: SlakStateHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appCtx = applicationContext
        holder = SlakStateHolder(
            db = SlakDatabase(appCtx),
            onDataChanged = { SlakGlanceWidget().updateAll(appCtx) },
        )
        if (intent?.getStringExtra(SlakGlanceWidget.EXTRA_START_TAB) == "SPLIT") {
            holder.selectTab(SlakTab.SPLIT)
        }

        setContent {
            SlakTheme {
                val state by holder.state.collectAsState()
                var editingBudget by rememberSaveable { mutableStateOf(false) }
                val snackbars = remember { SnackbarHostState() }

                LaunchedEffect(state.statusMessage) {
                    state.statusMessage?.let {
                        snackbars.showSnackbar(it)
                        holder.clearMessage()
                    }
                }

                when {
                    state.isLoading -> {
                        Scaffold(containerColor = SlakColors.BgScreen) { innerPadding ->
                            Box(
                                modifier = Modifier.fillMaxSize().padding(innerPadding),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = SlakColors.AccentLime,
                                    modifier = Modifier.semantics { contentDescription = "Loading local ledger" },
                                )
                            }
                        }
                    }
                    state.profile == null || editingBudget -> {
                        Scaffold(
                            containerColor = SlakColors.BgScreen,
                            snackbarHost = { SnackbarHost(snackbars) },
                        ) { innerPadding ->
                            Box(Modifier.fillMaxSize().padding(innerPadding)) {
                                OnboardingScreen(
                                    holder = holder,
                                    state = state,
                                    onSaved = { editingBudget = false },
                                )
                            }
                        }
                    }
                    else -> {
                        Scaffold(
                            containerColor = SlakColors.BgScreen,
                            snackbarHost = { SnackbarHost(snackbars) },
                            floatingActionButton = {
                                if (state.activeTab != SlakTab.SPLIT) {
                                    FloatingActionButton(
                                        onClick = { holder.selectTab(SlakTab.SPLIT) },
                                        containerColor = SlakColors.AccentLime,
                                        contentColor = SlakColors.BgCanvas,
                                        modifier = Modifier.semantics { contentDescription = "Add and split expense" },
                                    ) {
                                        Text("+", modifier = Modifier.clearAndSetSemantics {})
                                    }
                                }
                            },
                            bottomBar = {
                                NavigationBar(containerColor = SlakColors.Surface1) {
                                    listOf(
                                        SlakTab.PULSE to "Pulse",
                                        SlakTab.SPLIT to "Split",
                                        SlakTab.FORECAST to "Forecast",
                                        SlakTab.PRIVACY to "Privacy",
                                    ).forEach { (tab, label) ->
                                        NavigationBarItem(
                                            selected = state.activeTab == tab,
                                            onClick = { holder.selectTab(tab) },
                                            icon = {
                                                Text(
                                                    label.first().toString(),
                                                    modifier = Modifier.clearAndSetSemantics {},
                                                )
                                            },
                                            label = { Text(label) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = SlakColors.BgCanvas,
                                                selectedTextColor = SlakColors.AccentLime,
                                                indicatorColor = SlakColors.AccentLime,
                                                unselectedIconColor = SlakColors.TextMuted,
                                                unselectedTextColor = SlakColors.TextMuted,
                                            ),
                                        )
                                    }
                                }
                            },
                        ) { innerPadding ->
                            Box(Modifier.fillMaxSize().padding(innerPadding)) {
                                when (state.activeTab) {
                                    SlakTab.PULSE -> PulseScreen(holder, state)
                                    SlakTab.SPLIT -> SplitScreen(holder, state)
                                    SlakTab.FORECAST -> ForecastScreen(holder, state)
                                    SlakTab.PRIVACY -> PrivacyScreen(holder, state) { editingBudget = true }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::holder.isInitialized) {
            holder.refresh()
        }
    }

    override fun onDestroy() {
        if (::holder.isInitialized) {
            holder.close()
        }
        super.onDestroy()
    }
}
