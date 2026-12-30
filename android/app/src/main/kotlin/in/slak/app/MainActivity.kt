package `in`.slak.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import `in`.slak.app.data.SlakDatabase
import `in`.slak.app.ui.motion.SlakBadgePop
import `in`.slak.app.ui.motion.SlakFadeThrough
import `in`.slak.app.ui.motion.SlakMotionTokens
import `in`.slak.app.ui.motion.rememberReducedMotion
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.screens.ForecastScreen
import `in`.slak.app.ui.screens.OnboardingScreen
import `in`.slak.app.ui.screens.PrivacyScreen
import `in`.slak.app.ui.screens.PulseScreen
import `in`.slak.app.ui.screens.SplitScreen
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.app.ui.theme.SlakTheme
import `in`.slak.app.widget.SlakGlanceWidget
import kotlinx.coroutines.launch
import kotlin.math.hypot

class MainActivity : ComponentActivity() {
    private lateinit var holder: SlakStateHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appCtx = applicationContext
        val uiPrefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        holder = SlakStateHolder(
            db = SlakDatabase(appCtx),
            onDataChanged = { SlakGlanceWidget().updateAll(appCtx) },
        )
        if (intent?.getStringExtra(SlakGlanceWidget.EXTRA_START_TAB) == "SPLIT") {
            holder.selectTab(SlakTab.SPLIT)
        }

        setContent {
            var isDarkTheme by rememberSaveable { mutableStateOf(uiPrefs.getBoolean(KEY_DARK_THEME, true)) }
            val reducedMotion = rememberReducedMotion()
            val wipeScope = rememberCoroutineScope()
            val wipeProgress = remember { Animatable(0f) }
            var wipeColor by remember { mutableStateOf(Color.Transparent) }

            val toggleThemeWithWipe: () -> Unit = {
                val targetDark = !isDarkTheme
                if (reducedMotion) {
                    isDarkTheme = targetDark
                    uiPrefs.edit().putBoolean(KEY_DARK_THEME, targetDark).apply()
                } else {
                    wipeColor = if (targetDark) Color(0xFF0F2F1F) else Color(0xFFF5F9F6)
                    wipeScope.launch {
                        wipeProgress.snapTo(0f)
                        wipeProgress.animateTo(
                            targetValue = 0.55f,
                            animationSpec = tween(SlakMotionTokens.THEME_WIPE_MS / 2, easing = SlakMotionTokens.EaseOutExpo),
                        )
                        isDarkTheme = targetDark
                        uiPrefs.edit().putBoolean(KEY_DARK_THEME, targetDark).apply()
                        wipeProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(SlakMotionTokens.THEME_WIPE_MS / 2, easing = SlakMotionTokens.EaseOutCubic),
                        )
                        wipeProgress.snapTo(0f)
                    }
                }
            }

            SlakTheme(darkTheme = isDarkTheme) {
                val state by holder.state.collectAsState()
                var editingBudget by rememberSaveable { mutableStateOf(false) }
                val snackbars = remember { SnackbarHostState() }

                LaunchedEffect(state.statusMessage) {
                    state.statusMessage?.let {
                        snackbars.showSnackbar(it)
                        holder.clearMessage()
                    }
                }

                Box(Modifier.fillMaxSize()) {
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
                            val fabInteraction = remember { MutableInteractionSource() }
                            Scaffold(
                                containerColor = SlakColors.BgScreen,
                                snackbarHost = { SnackbarHost(snackbars) },
                                floatingActionButton = {
                                    if (state.activeTab != SlakTab.SPLIT) {
                                        FloatingActionButton(
                                            onClick = { holder.selectTab(SlakTab.SPLIT) },
                                            interactionSource = fabInteraction,
                                            containerColor = SlakColors.AccentLime,
                                            contentColor = SlakColors.OnAccent,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .slakPressScale(fabInteraction, 0.94f)
                                                .semantics { contentDescription = "Add and split expense" },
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
                                            val navInteraction = remember { MutableInteractionSource() }
                                            NavigationBarItem(
                                                selected = state.activeTab == tab,
                                                onClick = { holder.selectTab(tab) },
                                                interactionSource = navInteraction,
                                                icon = {
                                                    if (tab == SlakTab.PULSE && state.pendingAlerts.isNotEmpty()) {
                                                        SlakBadgePop(count = state.pendingAlerts.size) {
                                                            BadgedBox(
                                                                badge = {
                                                                    Badge(
                                                                        containerColor = SlakColors.AccentLime,
                                                                        modifier = Modifier.size(8.dp),
                                                                    )
                                                                },
                                                            ) {
                                                                Text(
                                                                    label.first().toString(),
                                                                    modifier = Modifier.clearAndSetSemantics {},
                                                                )
                                                            }
                                                        }
                                                    } else {
                                                        Text(
                                                            label.first().toString(),
                                                            modifier = Modifier.clearAndSetSemantics {},
                                                        )
                                                    }
                                                },
                                                label = { Text(label) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .slakPressScale(navInteraction, 0.95f),
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = SlakColors.OnAccent,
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
                                // Material 3 Fade-Through + grounded scale on tab switches
                                SlakFadeThrough(
                                    targetState = state.activeTab,
                                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                                ) { tab ->
                                    when (tab) {
                                        SlakTab.PULSE -> PulseScreen(holder, state)
                                        SlakTab.SPLIT -> SplitScreen(holder, state)
                                        SlakTab.FORECAST -> ForecastScreen(holder, state)
                                        SlakTab.PRIVACY -> PrivacyScreen(
                                            holder = holder,
                                            state = state,
                                            isDarkTheme = isDarkTheme,
                                            onToggleTheme = toggleThemeWithWipe,
                                            onEditBudget = { editingBudget = true },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Core Pattern #1 — Circular Theme Wipe overlay
                    if (wipeProgress.value > 0f && wipeProgress.value < 1f) {
                        val p = wipeProgress.value
                        val alpha = if (p <= 0.55f) p / 0.55f else (1f - p) / 0.45f
                        Canvas(modifier = Modifier.fillMaxSize().clearAndSetSemantics {}) {
                            val origin = Offset(size.width * 0.85f, size.height * 0.35f)
                            val maxRadius = hypot(size.width, size.height)
                            drawCircle(
                                color = wipeColor.copy(alpha = alpha * 0.92f),
                                radius = maxRadius * p.coerceAtMost(0.75f) / 0.75f,
                                center = origin,
                            )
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

    companion object {
        private const val PREFS_NAME = "slak_ui_prefs"
        private const val KEY_DARK_THEME = "dark_theme"
    }
}
