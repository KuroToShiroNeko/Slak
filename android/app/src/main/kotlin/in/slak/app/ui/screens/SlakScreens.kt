package `in`.slak.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.SlakStateHolder
import `in`.slak.app.SlakTab
import `in`.slak.app.SlakUiState
import `in`.slak.app.formatPaiseInr
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.core.budget.BudgetStatus
import `in`.slak.core.ledger.EntryKind
import `in`.slak.core.ledger.MoneyCodec
import `in`.slak.core.split.SplitEngine
import `in`.slak.feature.capture.ExpenseNlpParser

@Composable
private fun slakTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SlakColors.AccentLime,
    unfocusedBorderColor = Color(0x38B8CBB8),
    focusedTextColor = SlakColors.TextPrimary,
    unfocusedTextColor = SlakColors.TextPrimary,
    focusedLabelColor = SlakColors.AccentLime,
    unfocusedLabelColor = SlakColors.TextMuted,
    cursorColor = SlakColors.AccentLime,
)

@Composable
private fun SlakCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0x24B8CBB8), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = SlakColors.Surface1,
    ) {
        Box(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun OnboardingScreen(holder: SlakStateHolder, state: SlakUiState, onSaved: () -> Unit = {}) {
    val existing = state.profile
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var upi by remember(existing) { mutableStateOf(existing?.upiHandle.orEmpty()) }
    var income by remember(existing) { mutableStateOf(existing?.let { MoneyCodec.paiseToPlainInput(it.incomePaise) }.orEmpty()) }
    var bills by remember(existing) { mutableStateOf(existing?.let { MoneyCodec.paiseToPlainInput(it.fixedBillsPaise) }.orEmpty()) }
    var savings by remember(existing) { mutableStateOf(existing?.let { MoneyCodec.paiseToPlainInput(it.savingsGoalPaise) }.orEmpty()) }
    var days by remember(existing) { mutableStateOf(existing?.remainingDays?.toString() ?: "30") }
    var ageOk by remember(existing) { mutableStateOf(existing?.age18Verified ?: false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("FIRST-TIME SETUP", color = SlakColors.AccentLime, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Text(
            "Set up your local Slak ledger",
            color = SlakColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Stored strictly on this device in native SQLite. Zero accounts, zero internet permission, and zero pre-filled sample data.",
            color = SlakColors.TextMuted,
            fontSize = 13.sp,
        )

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Display name") },
                    singleLine = true,
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = upi,
                    onValueChange = { upi = it; error = null },
                    label = { Text("UPI handle (optional)") },
                    singleLine = true,
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = income,
                    onValueChange = { income = it; error = null },
                    label = { Text("Monthly income (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bills,
                    onValueChange = { bills = it; error = null },
                    label = { Text("Fixed bills (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = savings,
                    onValueChange = { savings = it; error = null },
                    label = { Text("Savings goal (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = days,
                    onValueChange = { days = it; error = null },
                    label = { Text("Remaining days in cycle") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { ageOk = !ageOk },
                ) {
                    Checkbox(
                        checked = ageOk,
                        onCheckedChange = { ageOk = it },
                        colors = CheckboxDefaults.colors(checkedColor = SlakColors.AccentLime, checkmarkColor = SlakColors.BgCanvas),
                    )
                    Text(
                        "I confirm I am 18+ (DPDP Act) and understand my ledger stays on this device only.",
                        color = SlakColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                error?.let {
                    Text(
                        it,
                        color = SlakColors.NegativeCoral,
                        fontSize = 12.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Button(
                    onClick = {
                        val incomePaise = if (income.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(income, allowZero = true)
                        val billsPaise = if (bills.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(bills, allowZero = true)
                        val savingsPaise = if (savings.isBlank()) 0L else MoneyCodec.parseRupeesToPaise(savings, allowZero = true)
                        if (incomePaise == null || billsPaise == null || savingsPaise == null) {
                            error = "Enter valid non-negative rupee amounts (max 2 decimal places)."
                            return@Button
                        }
                        error = holder.saveOnboarding(
                            name = name,
                            upiHandle = upi,
                            incomePaise = incomePaise,
                            fixedBillsPaise = billsPaise,
                            savingsGoalPaise = savingsPaise,
                            remainingDays = days.toIntOrNull() ?: 0,
                            age18 = ageOk,
                        )
                        if (error == null) onSaved()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SlakColors.AccentLime, contentColor = SlakColors.BgCanvas),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text("Start my local ledger", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PulseScreen(holder: SlakStateHolder, state: SlakUiState) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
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
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Pulse",
                    color = SlakColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
                Text("${state.safeToSpend.effectiveDays}d left", color = SlakColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }

        // Safe-to-Spend Hero Card
        item {
            SlakCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SAFE-TO-SPEND TODAY", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        val (label, col) = when (state.safeToSpend.status) {
                            BudgetStatus.OVER_BUDGET -> "Over budget" to SlakColors.NegativeCoral
                            BudgetStatus.EXACT_ZERO -> "At zero" to SlakColors.TextMuted
                            BudgetStatus.STEADY -> "Steady pace" to SlakColors.PositiveEmerald
                        }
                        Text(label, color = col, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        formatPaiseInr(state.safeToSpend.dailySafe.value),
                        color = if (state.safeToSpend.status == BudgetStatus.OVER_BUDGET) SlakColors.NegativeCoral else SlakColors.AccentLime,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        "${formatPaiseInr(state.safeToSpend.poolPaise)} remaining over ${state.safeToSpend.effectiveDays} days",
                        color = SlakColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        // Opt-in Pending UPI Alerts Queue (zero raw text stored)
        if (state.pendingAlerts.isNotEmpty()) {
            item {
                SlakCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("PENDING UPI ALERTS (${state.pendingAlerts.size})", color = SlakColors.AccentLime, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        state.pendingAlerts.forEach { alert ->
                            Column(
                                modifier = Modifier.fillMaxWidth().background(SlakColors.BgCanvas, RoundedCornerShape(14.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(alert.merchant, color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(formatPaiseInr(alert.amountPaise), color = SlakColors.AccentLime, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { holder.approvePendingAlert(alert) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SlakColors.AccentLime, contentColor = SlakColors.BgCanvas),
                                        modifier = Modifier.heightIn(min = 48.dp),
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

        // Owed / Owe Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    modifier = Modifier.weight(1f).border(1.dp, Color(0x24B8CBB8), RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = SlakColors.Surface1,
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Owed to you", color = SlakColors.TextMuted, fontSize = 12.sp)
                        Text(formatPaiseInr(state.owedToYouPaise, showPlus = true), color = SlakColors.PositiveEmerald, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f).border(1.dp, Color(0x24B8CBB8), RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = SlakColors.Surface1,
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("You owe", color = SlakColors.TextMuted, fontSize = 12.sp)
                        Text(if (state.youOwePaise > 0L) formatPaiseInr(-state.youOwePaise) else "₹0", color = SlakColors.NegativeCoral, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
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
                            Column(
                                modifier = Modifier.fillMaxWidth().background(SlakColors.BgCanvas, RoundedCornerShape(14.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${t.from} → ${t.to}", color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(formatPaiseInr(t.amount.value), color = SlakColors.PositiveEmerald, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { holder.markSettled(t) }, modifier = Modifier.heightIn(min = 48.dp)) {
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
                SlakCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your ledger is empty", color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Zero stock entries pre-loaded. Log a real expense, split, or income inflow.", color = SlakColors.TextMuted, fontSize = 12.sp)
                        Button(
                            onClick = { holder.selectTab(SlakTab.SPLIT) },
                            colors = ButtonDefaults.buttonColors(containerColor = SlakColors.AccentLime, contentColor = SlakColors.BgCanvas),
                            modifier = Modifier.heightIn(min = 48.dp),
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

                SlakCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(e.merchantDisplay, color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("${e.entryKind.name.replace('_', ' ')} · ${rec.category}", color = SlakColors.TextDim, fontSize = 11.sp)
                            }
                            Text(amtStr, color = amtColor, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { expandedId = if (expandedId == e.id) null else e.id }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(if (expandedId == e.id) "Hide journal" else "Journal", color = SlakColors.TextMuted, fontSize = 12.sp)
                            }
                            if (!reversed && e.entryKind != EntryKind.COMPENSATING_REFUND && e.entryKind != EntryKind.SETTLEMENT) {
                                TextButton(onClick = { holder.refundEntry(e, rec.category) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Refund", color = SlakColors.AccentLime, fontSize = 12.sp)
                                }
                            } else if (reversed) {
                                Text("Refunded", color = SlakColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 14.dp))
                            }
                        }
                        if (expandedId == e.id) {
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

        // Sinking Funds
        item {
            SlakCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SINKING FUNDS", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        TextButton(onClick = { showGoalForm = !showGoalForm; goalError = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(if (showGoalForm) "Cancel" else "New goal", color = SlakColors.AccentLime, fontSize = 12.sp)
                        }
                    }
                    if (showGoalForm) {
                        OutlinedTextField(value = goalName, onValueChange = { goalName = it; goalError = null }, label = { Text("Goal name") }, singleLine = true, colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = goalTarget, onValueChange = { goalTarget = it; goalError = null }, label = { Text("Target (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        goalError?.let { Text(it, color = SlakColors.NegativeCoral, fontSize = 12.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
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
                            colors = ButtonDefaults.buttonColors(containerColor = SlakColors.AccentLime, contentColor = SlakColors.BgCanvas),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Create goal", fontWeight = FontWeight.SemiBold) }
                    }
                    if (state.goals.isEmpty()) {
                        Text("No sinking funds yet.", color = SlakColors.TextDim, fontSize = 12.sp)
                    } else {
                        state.goals.forEach { g ->
                            val frac = (g.savedPaise.toFloat() / g.targetPaise.toFloat()).coerceIn(0f, 1f)
                            val pct = (frac * 100f).toInt()
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(g.name, color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${formatPaiseInr(g.savedPaise)} / ${formatPaiseInr(g.targetPaise)}", color = SlakColors.TextDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }
                                    OutlinedButton(onClick = { holder.topUpGoal(g, 50_000L) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("+₹500", color = SlakColors.AccentLime, fontSize = 12.sp)
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .semantics { contentDescription = "${g.name} progress $pct percent" },
                                    color = SlakColors.AccentLime,
                                    trackColor = SlakColors.BgCanvas,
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

@Composable
fun SplitScreen(holder: SlakStateHolder, state: SlakUiState) {
    var input by rememberSaveable { mutableStateOf("") }
    var selectedKind by rememberSaveable { mutableStateOf(EntryKind.EXPENSE) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingDupConfirm by remember { mutableStateOf(false) }

    val parsed = remember(input, state.rules) { ExpenseNlpParser.parse(input, state.rules).getOrNull() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Log & split",
            color = SlakColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text("Immutable double-entry posting with exact integer paise math.", color = SlakColors.TextMuted, fontSize = 12.sp)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(EntryKind.EXPENSE to "Expense", EntryKind.INCOME to "Income", EntryKind.INTERNAL_TRANSFER to "Transfer").forEach { (k, lbl) ->
                val active = selectedKind == k
                Surface(
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { selectedKind = k },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) SlakColors.AccentLime else SlakColors.Surface1,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(lbl, color = if (active) SlakColors.BgCanvas else SlakColors.TextMuted, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; error = null; pendingDupConfirm = false },
                    label = { Text("e.g. 1200 dinner split friend1 friend2") },
                    singleLine = true,
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (parsed != null) {
                    Text(
                        "${formatPaiseInr(parsed.amount.value)} · ${parsed.description} · ${parsed.category}",
                        color = SlakColors.PositiveEmerald,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    if (selectedKind == EntryKind.EXPENSE && parsed.participants.isNotEmpty()) {
                        val selfName = state.profile?.name ?: "You"
                        val others = parsed.participants.filterNot { it.equals(selfName, ignoreCase = true) }
                        if (others.isNotEmpty()) {
                            val shares = SplitEngine.splitEqual(parsed.amount, listOf(selfName) + others)
                            val mine = shares.first().share.value
                            val recv = parsed.amount.value - mine
                            Row(modifier = Modifier.fillMaxWidth().background(SlakColors.BgCanvas, RoundedCornerShape(14.dp)).padding(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("Your net spend", color = SlakColors.TextMuted, fontSize = 11.sp)
                                    Text(formatPaiseInr(mine), color = SlakColors.AccentLime, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Receivable (IOU)", color = SlakColors.TextMuted, fontSize = 11.sp)
                                    Text(formatPaiseInr(recv, showPlus = true), color = SlakColors.PositiveEmerald, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
                if (pendingDupConfirm) {
                    Text(
                        "Duplicate amount logged within 60s. Tap again to confirm intentional posting.",
                        color = SlakColors.NegativeCoral,
                        fontSize = 12.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                error?.let {
                    Text(
                        it,
                        color = SlakColors.NegativeCoral,
                        fontSize = 12.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Button(
                    onClick = {
                        val res = holder.postFromNlp(input, selectedKind, forceDuplicate = pendingDupConfirm)
                        if (res == "DUPLICATE_60S") {
                            pendingDupConfirm = true
                        } else if (res != null) {
                            error = res
                        } else {
                            input = ""; pendingDupConfirm = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SlakColors.AccentLime, contentColor = SlakColors.BgCanvas),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(if (pendingDupConfirm) "Confirm & post duplicate" else "Post double-entry record", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ForecastScreen(holder: SlakStateHolder, state: SlakUiState) {
    var envCat by rememberSaveable { mutableStateOf("") }
    var envCap by rememberSaveable { mutableStateOf("") }
    var envError by remember { mutableStateOf<String?>(null) }
    var ruleKey by rememberSaveable { mutableStateOf("") }
    var ruleCat by rememberSaveable { mutableStateOf("") }
    var ruleError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Flow forecast",
            color = SlakColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp), color = SlakColors.Surface1) {
                Column(Modifier.padding(14.dp)) {
                    Text("Net spend", color = SlakColors.TextMuted, fontSize = 12.sp)
                    Text(formatPaiseInr(state.cycleSpentPaise), color = SlakColors.NegativeCoral, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
                }
            }
            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp), color = SlakColors.Surface1) {
                Column(Modifier.padding(14.dp)) {
                    Text("Income", color = SlakColors.TextMuted, fontSize = 12.sp)
                    Text(formatPaiseInr(state.cycleIncomePaise), color = SlakColors.PositiveEmerald, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
                }
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CATEGORY ENVELOPES", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                state.envelopes.forEach { env ->
                    val spent = state.categoryTotalsLower[env.category.trim().lowercase()] ?: 0L
                    val frac = (spent.toFloat() / env.capPaise.toFloat()).coerceIn(0f, 1f)
                    val over = spent > env.capPaise
                    val pct = ((spent.toFloat() / env.capPaise.toFloat()) * 100f).toInt()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${env.category}: ${formatPaiseInr(spent)} / ${formatPaiseInr(env.capPaise)}", color = if (over) SlakColors.NegativeCoral else SlakColors.TextPrimary, fontSize = 12.sp)
                            TextButton(onClick = { holder.removeEnvelope(env.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove", color = SlakColors.TextDim, fontSize = 11.sp) }
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = "${env.category} spent $pct percent of envelope" },
                            color = if (over) SlakColors.NegativeCoral else SlakColors.PositiveEmerald,
                            trackColor = SlakColors.BgCanvas,
                        )
                    }
                }
                OutlinedTextField(value = envCat, onValueChange = { envCat = it; envError = null }, label = { Text("Category") }, singleLine = true, colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = envCap, onValueChange = { envCap = it; envError = null }, label = { Text("Monthly cap (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                envError?.let { Text(it, color = SlakColors.NegativeCoral, fontSize = 12.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                OutlinedButton(
                    onClick = {
                        val cap = MoneyCodec.parseRupeesToPaise(envCap, allowZero = false)
                        if (envCat.isBlank() || cap == null) {
                            envError = "Enter a category name and a positive cap amount."
                            return@OutlinedButton
                        }
                        holder.addEnvelope(envCat, cap)
                        envCat = ""; envCap = ""; envError = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Save envelope", color = SlakColors.AccentLime) }
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("IF-THEN AUTO-RULES", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                state.rules.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("If \"${r.keyword}\" → ${r.category}", color = SlakColors.TextPrimary, fontSize = 12.sp)
                        TextButton(onClick = { holder.removeRule(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove", color = SlakColors.TextDim, fontSize = 11.sp) }
                    }
                }
                OutlinedTextField(value = ruleKey, onValueChange = { ruleKey = it; ruleError = null }, label = { Text("Keyword") }, singleLine = true, colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ruleCat, onValueChange = { ruleCat = it; ruleError = null }, label = { Text("Target category") }, singleLine = true, colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                ruleError?.let { Text(it, color = SlakColors.NegativeCoral, fontSize = 12.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                OutlinedButton(
                    onClick = {
                        if (ruleKey.isBlank() || ruleCat.isBlank()) {
                            ruleError = "Enter both a keyword and a target category."
                            return@OutlinedButton
                        }
                        holder.addRule(ruleKey, ruleCat)
                        ruleKey = ""; ruleCat = ""; ruleError = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Save rule", color = SlakColors.AccentLime)
                }
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SUNDAY PULSE · START FRESH", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Text("Reset your Safe-to-Spend cycle counters while preserving every immutable journal entry.", color = SlakColors.TextMuted, fontSize = 12.sp)
                OutlinedButton(onClick = { holder.startFreshCycle() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Start fresh cycle", color = SlakColors.TextPrimary)
                }
            }
        }
    }
}

@Composable
fun PrivacyScreen(holder: SlakStateHolder, state: SlakUiState, onEditBudget: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var armedDelete by remember { mutableStateOf(false) }
    var showBackupExportDialog by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf("") }
    var backupError by remember { mutableStateOf<String?>(null) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pass = backupPassphrase
        backupPassphrase = ""
        holder.exportEncryptedBackupBytes(pass) { res ->
            res.onSuccess { bytes ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("Could not open backup destination.")
                }.onSuccess {
                    holder.notify("Encrypted AES-256-GCM backup saved.")
                }.onFailure { err ->
                    holder.notify("Backup save failed: ${err.message}")
                }
            }.onFailure { err ->
                holder.notify(err.message ?: "Backup encryption failed.")
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not read backup file.")
        }.onSuccess { bytes ->
            pendingRestoreBytes = bytes
            backupPassphrase = ""
            backupError = null
            showBackupRestoreDialog = true
        }.onFailure { err ->
            holder.notify("Could not open backup: ${err.message}")
        }
    }

    if (showBackupExportDialog) {
        AlertDialog(
            onDismissRequest = { showBackupExportDialog = false; backupPassphrase = ""; backupError = null },
            containerColor = SlakColors.Surface1,
            title = { Text("Encrypt backup (AES-256-GCM)", color = SlakColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Choose a passphrase (min 8 chars). Save directly to Google Drive or device storage — zero server keys.",
                        color = SlakColors.TextMuted,
                        fontSize = 12.sp,
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it; backupError = null },
                        label = { Text("Backup passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = slakTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupError?.let { Text(it, color = SlakColors.NegativeCoral, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (backupPassphrase.length < 8) {
                            backupError = "Passphrase must be at least 8 characters."
                            return@TextButton
                        }
                        showBackupExportDialog = false
                        backupError = null
                        exportBackupLauncher.launch("slak-backup.slakbak")
                    },
                ) { Text("Save .slakbak", color = SlakColors.AccentLime) }
            },
            dismissButton = {
                TextButton(onClick = { showBackupExportDialog = false; backupPassphrase = ""; backupError = null }) {
                    Text("Cancel", color = SlakColors.TextMuted)
                }
            },
        )
    }

    if (showBackupRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showBackupRestoreDialog = false; pendingRestoreBytes = null; backupPassphrase = ""; backupError = null },
            containerColor = SlakColors.Surface1,
            title = { Text("Restore encrypted backup", color = SlakColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the passphrase used when creating this .slakbak file. Current local data will be replaced atomically.",
                        color = SlakColors.TextMuted,
                        fontSize = 12.sp,
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it; backupError = null },
                        label = { Text("Backup passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = slakTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupError?.let { Text(it, color = SlakColors.NegativeCoral, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bytes = pendingRestoreBytes ?: return@TextButton
                        if (backupPassphrase.length < 8) {
                            backupError = "Passphrase must be at least 8 characters."
                            return@TextButton
                        }
                        val pass = backupPassphrase
                        backupPassphrase = ""
                        showBackupRestoreDialog = false
                        pendingRestoreBytes = null
                        holder.restoreEncryptedBackupBytes(bytes, pass) { res ->
                            res.onFailure {
                                holder.notify("Restore failed: wrong passphrase or corrupted backup.")
                            }
                        }
                    },
                ) { Text("Decrypt & restore", color = SlakColors.AccentLime) }
            },
            dismissButton = {
                TextButton(onClick = { showBackupRestoreDialog = false; pendingRestoreBytes = null; backupPassphrase = ""; backupError = null }) {
                    Text("Cancel", color = SlakColors.TextMuted)
                }
            },
        )
    }
    val name = state.profile?.name ?: "Local User"
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "SL" }
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0" }.getOrDefault("1.0.0")
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Profile & privacy",
            color = SlakColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        SlakCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(48.dp).background(SlakColors.Surface3, CircleShape), contentAlignment = Alignment.Center) {
                        Text(initials, color = SlakColors.AccentLime, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text(name, color = SlakColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(state.profile?.upiHandle?.ifBlank { "No UPI handle" } ?: "No UPI handle", color = SlakColors.TextMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                TextButton(onClick = onEditBudget, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Edit", color = SlakColors.AccentLime)
                }
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DPDP CONSENT & PERMISSIONS", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("60s duplicate alert guard", color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Blocks accidental double logging", color = SlakColors.TextDim, fontSize = 11.sp)
                    }
                    Switch(checked = state.profile?.dedupEnabled ?: true, onCheckedChange = { holder.toggleDedup(it) })
                }
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                            .onFailure { holder.notify("Open Android Settings → Notification access.") }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Manage opt-in UPI listener", color = SlakColors.TextPrimary)
                }
                Text("Zero READ_SMS · Zero READ_CONTACTS · Zero INTERNET", color = SlakColors.PositiveEmerald, fontSize = 12.sp)
                Text("Slak Android v$versionName", color = SlakColors.TextDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ZERO-KNOWLEDGE BACKUP (DRIVE / FILES)", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                OutlinedButton(
                    onClick = { backupPassphrase = ""; backupError = null; showBackupExportDialog = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Export encrypted backup (.slakbak)", color = SlakColors.AccentLime)
                }
                OutlinedButton(
                    onClick = { restoreBackupLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Restore encrypted backup", color = SlakColors.TextPrimary)
                }
                OutlinedButton(
                    onClick = {
                        val csv = holder.exportCsv()
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Export Slak CSV")) }
                            .onFailure {
                                clipboard.setText(AnnotatedString(csv))
                                holder.notify("CSV copied to clipboard.")
                            }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Export CSV", color = SlakColors.TextPrimary)
                }
                Button(
                    onClick = {
                        if (!armedDelete) {
                            armedDelete = true
                        } else {
                            holder.wipeAllData()
                            armedDelete = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0x28FF7A7A), contentColor = SlakColors.NegativeCoral),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(if (armedDelete) "Tap again to confirm permanent wipe" else "Delete local ledger", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
