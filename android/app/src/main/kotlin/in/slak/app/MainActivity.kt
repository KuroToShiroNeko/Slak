package `in`.slak.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import `in`.slak.app.data.SlakDatabase
import `in`.slak.app.ui.components.SlakAuroraBackdrop
import `in`.slak.app.ui.components.SlakIcons
import `in`.slak.app.ui.components.SlakSnackbarHost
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
import `in`.slak.app.ui.screens.WelcomeScreen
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
            var showWelcome by rememberSaveable { mutableStateOf(!uiPrefs.getBoolean(KEY_WELCOME_SEEN, false)) }
            var replayWelcome by rememberSaveable { mutableStateOf(false) }
            val reducedMotion = rememberReducedMotion()
            val wipeScope = rememberCoroutineScope()
            val wipeProgress = remember { Animatable(0f) }
            var wipeColor by remember { mutableStateOf(Color.Transparent) }
            var wipeOrigin by remember { mutableStateOf<Offset?>(null) }

            val toggleThemeWithWipe: (Offset?) -> Unit = { origin ->
                val targetDark = !isDarkTheme
                if (reducedMotion) {
                    isDarkTheme = targetDark
                    uiPrefs.edit().putBoolean(KEY_DARK_THEME, targetDark).apply()
                } else {
                    wipeOrigin = origin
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
                    // Ambient botanical aurora backdrop behind every screen
                    SlakAuroraBackdrop()

                    when {
                        state.isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    SlakIcons.BrandLogo(
                                        bgColor = SlakColors.AccentLime,
                                        leafColor = SlakColors.OnAccent,
                                        size = 56.dp,
                                    )
                                    CircularProgressIndicator(
                                        color = SlakColors.AccentLime,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp).semantics { contentDescription = "Loading local ledger" },
                                    )
                                }
                            }
                        }
                        (state.profile == null && showWelcome) || (replayWelcome && !editingBudget) -> {
                            Scaffold(
                                containerColor = Color.Transparent,
                                snackbarHost = { SlakSnackbarHost(snackbars) },
                            ) { innerPadding ->
                                Box(Modifier.fillMaxSize().padding(innerPadding)) {
                                    WelcomeScreen(
                                        onGetStarted = {
                                            uiPrefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
                                            showWelcome = false
                                            replayWelcome = false
                                        },
                                    )
                                }
                            }
                        }
                        state.profile == null || editingBudget -> {
                            Scaffold(
                                containerColor = Color.Transparent,
                                snackbarHost = { SlakSnackbarHost(snackbars) },
                            ) { innerPadding ->
                                Box(Modifier.fillMaxSize().padding(innerPadding)) {
                                    OnboardingScreen(
                                        holder = holder,
                                        state = state,
                                        onBackToWelcome = if (state.profile == null) {
                                            { showWelcome = true }
                                        } else null,
                                        onSaved = {
                                            editingBudget = false
                                            uiPrefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
                                        },
                                    )
                                }
                            }
                        }
                        else -> {
                            Scaffold(
                                containerColor = Color.Transparent,
                                snackbarHost = { SlakSnackbarHost(snackbars) },
                                bottomBar = {
                                    SlakFloatingNavBar(
                                        activeTab = state.activeTab,
                                        pendingCount = state.pendingAlerts.size,
                                        onSelect = { holder.selectTab(it) },
                                    )
                                },
                            ) { innerPadding ->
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
                                            onReplayWelcome = {
                                                replayWelcome = true
                                            },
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
                            val origin = wipeOrigin ?: Offset(size.width * 0.85f, size.height * 0.35f)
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::holder.isInitialized && intent.getStringExtra(SlakGlanceWidget.EXTRA_START_TAB) == "SPLIT") {
            holder.selectTab(SlakTab.SPLIT)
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
        private const val KEY_WELCOME_SEEN = "welcome_seen"
    }
}

/**
 * Floating glass capsule bottom navigation bar with crisp custom vector icons,
 * centered lime `+` split trigger, unread badge pop, and tactile press scaling.
 */
@Composable
private fun SlakFloatingNavBar(
    activeTab: SlakTab,
    pendingCount: Int,
    onSelect: (SlakTab) -> Unit,
) {
    val isDark = SlakColors.palette.isDark
    val barBg = if (isDark) Color(0xEB132B1E) else Color(0xF0FFFFFF)
    val rimTop = if (isDark) Color(0x38D5E8D5) else Color(0x281B5E3A)
    val fabInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(barBg)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(colors = listOf(rimTop, SlakColors.Border)),
                    shape = RoundedCornerShape(30.dp),
                )
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingNavItem(
                label = "Pulse",
                isActive = activeTab == SlakTab.PULSE,
                badgeCount = pendingCount,
                onClick = { onSelect(SlakTab.PULSE) },
                icon = { c -> SlakIcons.Pulse(c, 21.dp) },
                modifier = Modifier.weight(1f),
            )
            FloatingNavItem(
                label = "Forecast",
                isActive = activeTab == SlakTab.FORECAST,
                badgeCount = 0,
                onClick = { onSelect(SlakTab.FORECAST) },
                icon = { c -> SlakIcons.Forecast(c, 21.dp) },
                modifier = Modifier.weight(1f),
            )
            // Centered Elevated Split Action Button
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .slakPressScale(fabInteraction, 0.92f)
                    .clip(CircleShape)
                    .background(SlakColors.AccentLime)
                    .clickable(
                        interactionSource = fabInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = { onSelect(SlakTab.SPLIT) },
                    )
                    .semantics { contentDescription = "Add and split expense" },
                contentAlignment = Alignment.Center,
            ) {
                SlakIcons.Plus(color = SlakColors.OnAccent, size = 22.dp)
            }
            FloatingNavItem(
                label = "Split",
                isActive = activeTab == SlakTab.SPLIT,
                badgeCount = 0,
                onClick = { onSelect(SlakTab.SPLIT) },
                icon = { c -> SlakIcons.Split(c, 21.dp) },
                modifier = Modifier.weight(1f),
            )
            FloatingNavItem(
                label = "Privacy",
                isActive = activeTab == SlakTab.PRIVACY,
                badgeCount = 0,
                onClick = { onSelect(SlakTab.PRIVACY) },
                icon = { c -> SlakIcons.Shield(c, 21.dp) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FloatingNavItem(
    label: String,
    isActive: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val tint = if (isActive) SlakColors.AccentLime else SlakColors.TextMuted

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .slakPressScale(interaction, 0.94f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { selected = isActive }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box {
            icon(tint)
            if (badgeCount > 0) {
                SlakBadgePop(
                    count = badgeCount,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-3).dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(SlakColors.AccentLime),
                    )
                }
            }
        }
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
