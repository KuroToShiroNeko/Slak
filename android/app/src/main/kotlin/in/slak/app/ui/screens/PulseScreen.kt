package `in`.slak.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.SlakStateHolder
import `in`.slak.app.SlakTab
import `in`.slak.app.SlakUiState
import `in`.slak.app.formatPaiseInr
import `in`.slak.app.ui.components.SlakBudgetArcGauge
import `in`.slak.app.ui.components.SlakCard
import `in`.slak.app.ui.components.SlakErrorText
import `in`.slak.app.ui.components.SlakHeroCard
import `in`.slak.app.ui.components.SlakIcons
import `in`.slak.app.ui.components.SlakScreenTitle
import `in`.slak.app.ui.components.SlakStatusBadge
import `in`.slak.app.ui.components.slakTextFieldColors
import `in`.slak.app.ui.motion.SlakBadgePop
import `in`.slak.app.ui.motion.SlakCheckmarkDraw
import `in`.slak.app.ui.motion.SlakCollapsibleSection
import `in`.slak.app.ui.motion.SlakOdometerText
import `in`.slak.app.ui.motion.SlakProgressBar
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.core.budget.BudgetStatus
import `in`.slak.core.ledger.EntryKind
import `in`.slak.core.ledger.MoneyCodec
import `in`.slak.core.split.SplitEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseScreen(holder: SlakStateHolder, state: SlakUiState) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    var showGoalForm by rememberSaveable { mutableStateOf(false) }
    var goalName by rememberSaveable { mutableStateOf("") }
    var goalTarget by rememberSaveable { mutableStateOf("") }
    var goalError by remember { mutableStateOf<String?>(null) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SlakIcons.BrandLogo(
                        bgColor = SlakColors.AccentLime,
                        leafColor = SlakColors.OnAccent,
                        size = 32.dp,
                    )
                    Column {
                        Text("Slak", color = SlakColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
                        Text("${state.safeToSpend.effectiveDays}d left in cycle", color = SlakColors.TextDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                val initials = (state.profile?.name ?: "SL").trim().split(Regex("\\s+"))
                    .filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "SL" }
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(SlakColors.Surface2)
                        .border(1.dp, SlakColors.Border, RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initials, color = SlakColors.AccentLime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Safe-to-Spend Hero Card with Radial Arc Gauge + Number Odometer (#2)
        item {
            val totalPool = ((state.profile?.incomePaise ?: 0L) - (state.profile?.fixedBillsPaise ?: 0L) - (state.profile?.savingsGoalPaise ?: 0L)).coerceAtLeast(1L)
            val remainingRatio = (state.safeToSpend.poolPaise.toFloat() / totalPool.toFloat()).coerceIn(0f, 1f)
            val (statusLabel, statusCol) = when (state.safeToSpend.status) {
                BudgetStatus.OVER_BUDGET -> "Over budget" to SlakColors.NegativeCoral
                BudgetStatus.EXACT_ZERO -> "At zero" to SlakColors.TextMuted
                BudgetStatus.STEADY -> "Steady pace" to SlakColors.PositiveEmerald
            }
            SlakHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SAFE-TO-SPEND TODAY", color = SlakColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.2.sp)
                        SlakOdometerText(
                            text = formatPaiseInr(state.safeToSpend.dailySafe.value),
                            color = if (state.safeToSpend.status == BudgetStatus.OVER_BUDGET) SlakColors.NegativeCoral else SlakColors.AccentLime,
                            fontSize = 36.sp,
                        )
                        SlakStatusBadge(label = statusLabel, accent = statusCol)
                        Text(
                            "${formatPaiseInr(state.safeToSpend.poolPaise)} pool · ${state.safeToSpend.effectiveDays}d left",
                            color = SlakColors.TextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(start = 12.dp)) {
                        SlakBudgetArcGauge(
                            ratio = remainingRatio,
                            color = statusCol,
                            modifier = Modifier.size(78.dp),
                        )
                        Text(
                            "${(remainingRatio * 100f).toInt()}%",
                            color = statusCol,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }

        // Pending UPI Alerts with Swipe-to-Log/Dismiss (#7) + Button equivalents for a11y + Badge Pop
        if (state.pendingAlerts.isNotEmpty()) {
            item {
                SlakCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("PENDING UPI ALERTS", color = SlakColors.AccentLime, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            SlakBadgePop(count = state.pendingAlerts.size) {
                                Surface(
                                    color = SlakColors.AccentLime,
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(
                                        "${state.pendingAlerts.size}",
                                        color = SlakColors.OnAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        state.pendingAlerts.forEach { alert ->
                            key(alert.id) {
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        when (value) {
                                            SwipeToDismissBoxValue.StartToEnd -> {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                holder.approvePendingAlert(alert)
                                                true
                                            }
                                            SwipeToDismissBoxValue.EndToStart -> {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                holder.dismissPendingAlert(alert.id)
                                                true
                                            }
                                            SwipeToDismissBoxValue.Settled -> false
                                        }
                                    },
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    backgroundContent = {
                                        val isLog = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                        val bgColor = if (isLog) SlakColors.PositiveEmerald.copy(alpha = 0.22f) else SlakColors.DangerSurface
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(bgColor)
                                                .padding(horizontal = 16.dp),
                                            contentAlignment = if (isLog) Alignment.CenterStart else Alignment.CenterEnd,
                                        ) {
                                            Text(
                                                if (isLog) "Log entry" else "Dismiss",
                                                color = if (isLog) SlakColors.PositiveEmerald else SlakColors.NegativeCoral,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    },
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(SlakColors.BgCanvas, RoundedCornerShape(14.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(alert.merchant, color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                            Text(formatPaiseInr(alert.amountPaise), color = SlakColors.AccentLime, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            val logInteraction = remember { MutableInteractionSource() }
                                            Button(
                                                onClick = { holder.approvePendingAlert(alert) },
                                                interactionSource = logInteraction,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = SlakColors.AccentLime,
                                                    contentColor = SlakColors.OnAccent,
                                                ),
                                                modifier = Modifier.heightIn(min = 48.dp).slakPressScale(logInteraction),
                                            ) { Text("Log entry", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                                            TextButton(
                                                onClick = { holder.dismissPendingAlert(alert.id) },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) { Text("Dismiss", color = SlakColors.TextMuted, fontSize = 12.sp) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Owed / Owe Strip with Accent Stripes + Odometer Transitions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    modifier = Modifier.weight(1f).border(1.dp, SlakColors.Border, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = SlakColors.Surface1,
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(4.dp).height(38.dp).clip(RoundedCornerShape(999.dp)).background(SlakColors.PositiveEmerald))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Owed to you", color = SlakColors.TextMuted, fontSize = 11.sp, maxLines = 1)
                            SlakOdometerText(formatPaiseInr(state.owedToYouPaise, showPlus = true), SlakColors.PositiveEmerald, 17.sp)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f).border(1.dp, SlakColors.Border, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = SlakColors.Surface1,
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(4.dp).height(38.dp).clip(RoundedCornerShape(999.dp)).background(SlakColors.NegativeCoral))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("You owe", color = SlakColors.TextMuted, fontSize = 11.sp, maxLines = 1)
                            SlakOdometerText(
                                if (state.youOwePaise > 0L) formatPaiseInr(-state.youOwePaise) else "₹0",
                                SlakColors.NegativeCoral,
                                17.sp,
                            )
                        }
                    }
                }
            }
        }

        // Simplified Debts + UPI Deep Link + Guest Link
        item {
            SlakCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SIMPLIFIED BALANCES", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        if (state.simplifiedDebts.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    holder.buildGuestShareUrl()?.let { url ->
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, url)
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(share, "Share guest link")) }
                                            .onFailure {
                                                clipboard.setText(AnnotatedString(url))
                                                holder.notify("Guest link copied to clipboard.")
                                            }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Share link", color = SlakColors.AccentLime, fontSize = 12.sp)
                            }
                        }
                    }
                    if (state.simplifiedDebts.isEmpty()) {
                        Text("No open IOUs. Split a bill in the Split tab.", color = SlakColors.TextDim, fontSize = 12.sp)
                    } else {
                        state.simplifiedDebts.forEach { t ->
                            val settleInteraction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier.fillMaxWidth().background(SlakColors.BgCanvas, RoundedCornerShape(14.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${t.from} → ${t.to}", color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(formatPaiseInr(t.amount.value), color = SlakColors.PositiveEmerald, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { holder.markSettled(t) },
                                        interactionSource = settleInteraction,
                                        modifier = Modifier.heightIn(min = 48.dp).slakPressScale(settleInteraction),
                                    ) {
                                        Text("Mark settled", color = SlakColors.TextPrimary, fontSize = 12.sp)
                                    }
                                    val vpa = state.profile?.upiHandle.orEmpty()
                                    if (vpa.isNotBlank() && t.to == (state.profile?.name ?: "You")) {
                                        TextButton(
                                            onClick = {
                                                runCatching {
                                                    SplitEngine.buildUpiPayUri(vpa, state.profile?.name ?: "Payee", t.amount, "Slak settlement")
                                                }.onSuccess { uri ->
                                                    clipboard.setText(AnnotatedString(uri))
                                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
                                                        .onFailure { holder.notify("Copied UPI pay link to clipboard.") }
                                                }.onFailure {
                                                    holder.notify("Check your UPI handle in Profile.")
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("UPI Pay", color = SlakColors.AccentLime, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Double-Entry Activity
        item {
            Text("RECENT ACTIVITY (${state.entries.size})", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }

        if (state.entries.isEmpty()) {
            item {
                val ctaInteraction = remember { MutableInteractionSource() }
                SlakCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your ledger is empty", color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Zero stock entries pre-loaded. Log a real expense, split, or income inflow.", color = SlakColors.TextMuted, fontSize = 12.sp)
                        Button(
                            onClick = { holder.selectTab(SlakTab.SPLIT) },
                            interactionSource = ctaInteraction,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlakColors.AccentLime,
                                contentColor = SlakColors.OnAccent,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).slakPressScale(ctaInteraction),
                        ) {
                            Text("Log first entry", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            items(state.entries, key = { it.entry.id }) { rec ->
                val e = rec.entry
                val reversed = e.id in state.reversedEntryIds
                val netPersonal = e.lines.filter { it.accountId.startsWith("exp:") }.sumOf { it.debit.value - it.credit.value }
                val amtStr = when (e.entryKind) {
                    EntryKind.INCOME, EntryKind.COMPENSATING_REFUND -> formatPaiseInr(e.totalPaise, showPlus = true)
                    EntryKind.INTERNAL_TRANSFER -> formatPaiseInr(e.totalPaise)
                    EntryKind.SPLIT_EXPENSE -> formatPaiseInr(-netPersonal)
                    else -> formatPaiseInr(-e.totalPaise)
                }
                val amtColor = when (e.entryKind) {
                    EntryKind.INCOME, EntryKind.COMPENSATING_REFUND -> SlakColors.PositiveEmerald
                    EntryKind.INTERNAL_TRANSFER -> SlakColors.TextMuted
                    else -> SlakColors.NegativeCoral
                }

                SlakCard(modifier = Modifier.animateItem()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(e.merchantDisplay, color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${e.entryKind.name.replace('_', ' ')} · ${rec.category}", color = SlakColors.TextDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(amtStr, color = amtColor, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { expandedId = if (expandedId == e.id) null else e.id }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(if (expandedId == e.id) "Hide journal" else "Journal", color = SlakColors.TextMuted, fontSize = 12.sp)
                            }
                            if (!reversed && e.entryKind != EntryKind.COMPENSATING_REFUND && e.entryKind != EntryKind.SETTLEMENT) {
                                TextButton(onClick = { holder.refundEntry(e, rec.category) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Refund", color = SlakColors.AccentLime, fontSize = 12.sp)
                                }
                            } else if (reversed) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SlakCheckmarkDraw(color = SlakColors.PositiveEmerald, size = 14.dp, strokeWidth = 1.8.dp)
                                    Text("Refunded", color = SlakColors.TextDim, fontSize = 12.sp)
                                }
                            }
                        }
                        // Collapsible Journal Disclosure (#10)
                        SlakCollapsibleSection(visible = expandedId == e.id) {
                            Column(
                                modifier = Modifier.fillMaxWidth().background(SlakColors.BgCanvas, RoundedCornerShape(12.dp)).padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                e.lines.forEach { l ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${if (l.debit.value > 0) "DR" else "CR"} ${l.accountId}", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        Text(formatPaiseInr(if (l.debit.value > 0) l.debit.value else l.credit.value), color = SlakColors.TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sinking Funds with Spring GPU Progress Bars
        item {
            SlakCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SINKING FUNDS", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        TextButton(onClick = { showGoalForm = !showGoalForm; goalError = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(if (showGoalForm) "Cancel" else "New goal", color = SlakColors.AccentLime, fontSize = 12.sp)
                        }
                    }
                    SlakCollapsibleSection(visible = showGoalForm) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = goalName, onValueChange = { goalName = it; goalError = null }, label = { Text("Goal name") }, singleLine = true, colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = goalTarget, onValueChange = { goalTarget = it; goalError = null }, label = { Text("Target (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                            SlakErrorText(goalError)
                            Button(
                                onClick = {
                                    val tgt = MoneyCodec.parseRupeesToPaise(goalTarget, allowZero = false)
                                    if (goalName.isBlank() || tgt == null) {
                                        goalError = "Enter a goal name and a valid positive target amount."
                                        return@Button
                                    }
                                    holder.addGoal(goalName, tgt)
                                    goalName = ""; goalTarget = ""; goalError = null; showGoalForm = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SlakColors.AccentLime,
                                    contentColor = SlakColors.OnAccent,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Create goal", fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    if (state.goals.isEmpty()) {
                        Text("No sinking funds yet.", color = SlakColors.TextDim, fontSize = 12.sp)
                    } else {
                        state.goals.forEach { g ->
                            val frac = (g.savedPaise.toFloat() / g.targetPaise.toFloat()).coerceIn(0f, 1f)
                            val pct = (frac * 100f).toInt()
                            val topUpInteraction = remember { MutableInteractionSource() }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(g.name, color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${formatPaiseInr(g.savedPaise)} / ${formatPaiseInr(g.targetPaise)}", color = SlakColors.TextDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }
                                    OutlinedButton(
                                        onClick = { holder.topUpGoal(g, 50_000L) },
                                        interactionSource = topUpInteraction,
                                        modifier = Modifier.heightIn(min = 48.dp).slakPressScale(topUpInteraction),
                                    ) {
                                        Text("+₹500", color = SlakColors.AccentLime, fontSize = 12.sp)
                                    }
                                }
                                SlakProgressBar(
                                    progress = frac,
                                    color = SlakColors.AccentLime,
                                    contentDesc = "${g.name} progress $pct percent",
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
