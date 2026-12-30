package `in`.slak.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import `in`.slak.app.SlakStateHolder
import `in`.slak.app.SlakUiState
import `in`.slak.app.ui.components.SlakCard
import `in`.slak.app.ui.components.SlakErrorText
import `in`.slak.app.ui.components.SlakHeroCard
import `in`.slak.app.ui.components.SlakIcons
import `in`.slak.app.ui.components.SlakMorphSubmitButton
import `in`.slak.app.ui.components.slakTextFieldColors
import `in`.slak.app.ui.motion.SlakMotionTokens
import `in`.slak.app.ui.motion.SlakOdometerText
import `in`.slak.app.ui.motion.SlakProgressBar
import `in`.slak.app.ui.motion.rememberReducedMotion
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.core.budget.SafeToSpendCalculator
import `in`.slak.core.ledger.MoneyCodec
import `in`.slak.core.ledger.Paise

/**
 * Guided 3-step Onboarding Wizard (replaces intimidating 6-field wall):
 *   Step 1: Identity (live circular monogram avatar preview)
 *   Step 2: Budget Pool (live animated Safe-to-Spend odometer preview!)
 *   Step 3: Privacy Pact & DPDP 18+ consent
 */
@Composable
fun OnboardingScreen(
    holder: SlakStateHolder,
    state: SlakUiState,
    onBackToWelcome: (() -> Unit)? = null,
    onSaved: () -> Unit = {},
) {
    val existing = state.profile
    val reduced = rememberReducedMotion()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var upi by remember(existing) { mutableStateOf(existing?.upiHandle.orEmpty()) }
    var income by remember(existing) { mutableStateOf(existing?.let { MoneyCodec.paiseToPlainInput(it.incomePaise) }.orEmpty()) }
    var bills by remember(existing) { mutableStateOf(existing?.let { MoneyCodec.paiseToPlainInput(it.fixedBillsPaise) }.orEmpty()) }
    var savings by remember(existing) { mutableStateOf(existing?.let { MoneyCodec.paiseToPlainInput(it.savingsGoalPaise) }.orEmpty()) }
    var days by remember(existing) { mutableStateOf(existing?.remainingDays?.toString() ?: "30") }
    var ageOk by remember(existing) { mutableStateOf(existing?.age18Verified ?: false) }
    var error by remember { mutableStateOf<String?>(null) }
    var justSaved by remember { mutableStateOf(false) }

    LaunchedEffect(justSaved) {
        if (justSaved) {
            delay(360)
            onSaved()
        }
    }

    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { "SL" }

    val liveIncome = MoneyCodec.parseRupeesToPaise(income, allowZero = true) ?: 0L
    val liveBills = MoneyCodec.parseRupeesToPaise(bills, allowZero = true) ?: 0L
    val liveSavings = MoneyCodec.parseRupeesToPaise(savings, allowZero = true) ?: 0L
    val liveDays = (days.toIntOrNull() ?: 30).coerceIn(1, 365)
    val preview = SafeToSpendCalculator.calculate(
        income = Paise(liveIncome),
        fixedBills = Paise(liveBills),
        savingsGoal = Paise(liveSavings),
        spentToDate = Paise.ZERO,
        remainingDays = liveDays,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Step Bar with Back Navigation
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (step > 0 || onBackToWelcome != null) {
                IconButton(
                    onClick = {
                        error = null
                        if (step > 0) step -= 1 else onBackToWelcome?.invoke()
                    },
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Back" },
                ) {
                    SlakIcons.ArrowLeft(color = SlakColors.TextPrimary, size = 20.dp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "STEP ${step + 1} OF 3",
                    color = SlakColors.AccentLime,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
                SlakProgressBar(
                    progress = (step + 1) / 3f,
                    color = SlakColors.AccentLime,
                    contentDesc = "Setup step ${step + 1} of 3",
                )
            }
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState > initialState
                if (reduced) {
                    fadeIn(tween(SlakMotionTokens.REDUCED_FADE_MS)) togetherWith
                        fadeOut(tween(SlakMotionTokens.REDUCED_FADE_MS))
                } else {
                    (slideInHorizontally(tween(260, easing = SlakMotionTokens.EaseOutQuint)) { if (forward) it / 4 else -it / 4 } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(180)) { if (forward) -it / 5 else it / 5 } +
                            fadeOut(tween(140)))
                }
            },
            label = "wizardStep",
        ) { currentStep ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (currentStep) {
                    0 -> {
                        Text(
                            "What should we call you?",
                            color = SlakColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            "Stored strictly on your phone — never uploaded to any server.",
                            color = SlakColors.TextMuted,
                            fontSize = 13.sp,
                        )
                        // Live Monogram Avatar Preview
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(SlakColors.Surface3)
                                    .border(2.dp, SlakColors.AccentLime.copy(alpha = 0.65f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(initials, color = SlakColors.AccentLime, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text(
                                    name.ifBlank { "Your local profile" },
                                    color = SlakColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    upi.ifBlank { "Optional UPI handle for 1-tap settlements" },
                                    color = SlakColors.TextDim,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        SlakCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it; error = null },
                                    label = { Text("Display name") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    colors = slakTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = upi,
                                    onValueChange = { upi = it; error = null },
                                    label = { Text("UPI handle (optional, e.g. you@okaxis)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    colors = slakTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                SlakErrorText(error)
                            }
                        }
                    }
                    1 -> {
                        Text(
                            "Dial in your monthly pool",
                            color = SlakColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        // Live Animated Safe-to-Spend Preview Hero
                        SlakHeroCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("LIVE SAFE-TO-SPEND PREVIEW", color = SlakColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                SlakOdometerText(
                                    text = MoneyCodec.formatInr(preview.dailySafe.value),
                                    color = if (preview.poolPaise < 0L) SlakColors.NegativeCoral else SlakColors.AccentLime,
                                    fontSize = 36.sp,
                                )
                                Text(
                                    "${MoneyCodec.formatInr(preview.poolPaise)} discretionary over $liveDays days",
                                    color = SlakColors.TextDim,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        SlakCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = income,
                                    onValueChange = { income = it; error = null },
                                    label = { Text("Monthly income / allowance (₹)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    colors = slakTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = bills,
                                    onValueChange = { bills = it; error = null },
                                    label = { Text("Fixed bills & rent (₹)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    colors = slakTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = savings,
                                    onValueChange = { savings = it; error = null },
                                    label = { Text("Savings goal (₹)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    colors = slakTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = days,
                                    onValueChange = { days = it; error = null },
                                    label = { Text("Remaining days in cycle") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                    colors = slakTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                SlakErrorText(error)
                            }
                        }
                    }
                    else -> {
                        Text(
                            "One last privacy pact",
                            color = SlakColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        SlakHeroCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SlakIcons.Shield(color = SlakColors.PositiveEmerald, size = 28.dp)
                                    Column {
                                        Text("Zero-cloud-PII guarantee", color = SlakColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text("SQLite double-entry ledger on device only", color = SlakColors.TextMuted, fontSize = 12.sp)
                                    }
                                }
                                Text("• Zero READ_SMS scraping or lending ads\n• Zero READ_CONTACTS upload\n• Zero INTERNET permission in offline build\n• AES-256-GCM .slakbak backups via your Drive", color = SlakColors.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
                            }
                        }
                        SlakCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clickable { ageOk = !ageOk; error = null },
                                ) {
                                    Checkbox(
                                        checked = ageOk,
                                        onCheckedChange = { ageOk = it; error = null },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = SlakColors.AccentLime,
                                            checkmarkColor = SlakColors.OnAccent,
                                        ),
                                    )
                                    Text(
                                        "I confirm I am 18+ (DPDP Act) and understand my ledger stays on this device only.",
                                        color = SlakColors.TextPrimary,
                                        fontSize = 13.sp,
                                    )
                                }
                                SlakErrorText(error)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        if (step < 2) {
            val nextInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    if (step == 0) {
                        val sanitized = `in`.slak.feature.capture.ExpenseNlpParser.sanitizeUnicode(name)
                        if (sanitized.isBlank()) {
                            error = "Enter a display name to continue."
                            return@Button
                        }
                        name = sanitized.take(40)
                        if (upi.isNotBlank() && !Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,32}$").matches(upi.trim())) {
                            error = "Use a valid UPI handle like name@bank (or leave blank)."
                            return@Button
                        }
                        error = null
                        step = 1
                    } else {
                        val incomePaise = if (income.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(income, allowZero = true)
                        val billsPaise = if (bills.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(bills, allowZero = true)
                        val savingsPaise = if (savings.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(savings, allowZero = true)
                        if (incomePaise == null || billsPaise == null || savingsPaise == null) {
                            error = "Enter valid non-negative rupee amounts (max 2 decimal places)."
                            return@Button
                        }
                        if ((days.toIntOrNull() ?: 0) !in 1..365) {
                            error = "Remaining days must be between 1 and 365."
                            return@Button
                        }
                        error = null
                        step = 2
                    }
                },
                interactionSource = nextInteraction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SlakColors.AccentLime,
                    contentColor = SlakColors.OnAccent,
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .slakPressScale(nextInteraction, 0.96f),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (step == 0) "Next: Monthly budget" else "Next: Privacy pact", fontWeight = FontWeight.Bold)
                    SlakIcons.ArrowRight(color = SlakColors.OnAccent, size = 18.dp)
                }
            }
        } else {
            SlakMorphSubmitButton(
                label = "Launch my local ledger",
                confirmedLabel = "Ledger ready",
                isConfirmed = justSaved,
                onClick = {
                    val incomePaise = if (income.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(income, allowZero = true) ?: 0L
                    val billsPaise = if (bills.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(bills, allowZero = true) ?: 0L
                    val savingsPaise = if (savings.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(savings, allowZero = true) ?: 0L
                    error = holder.saveOnboarding(
                        name = name,
                        upiHandle = upi,
                        incomePaise = incomePaise,
                        fixedBillsPaise = billsPaise,
                        savingsGoalPaise = savingsPaise,
                        remainingDays = days.toIntOrNull() ?: 30,
                        age18 = ageOk,
                    )
                    if (error == null) justSaved = true
                },
            )
        }
    }
}
