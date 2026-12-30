package `in`.slak.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.SlakStateHolder
import `in`.slak.app.SlakUiState
import `in`.slak.app.formatPaiseInr
import `in`.slak.app.ui.components.SlakCard
import `in`.slak.app.ui.components.SlakErrorText
import `in`.slak.app.ui.components.SlakMorphSubmitButton
import `in`.slak.app.ui.components.SlakProportionalSplitBar
import `in`.slak.app.ui.components.SlakScreenTitle
import `in`.slak.app.ui.components.SlakSegmentedTabs
import `in`.slak.app.ui.components.slakTextFieldColors
import `in`.slak.app.ui.motion.SlakCollapsibleSection
import `in`.slak.app.ui.motion.SlakOdometerText
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.core.ledger.EntryKind
import `in`.slak.core.split.SplitEngine
import `in`.slak.feature.capture.ExpenseNlpParser
import kotlinx.coroutines.delay

@Composable
fun SplitScreen(holder: SlakStateHolder, state: SlakUiState) {
    var input by rememberSaveable { mutableStateOf("") }
    var selectedKind by rememberSaveable { mutableStateOf(EntryKind.EXPENSE) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingDupConfirm by remember { mutableStateOf(false) }
    var justPosted by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    val parsed = remember(input, state.rules) { ExpenseNlpParser.parse(input, state.rules).getOrNull() }

    LaunchedEffect(justPosted) {
        if (justPosted) {
            delay(1_100)
            justPosted = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SlakScreenTitle("Log & split")
        Text("Immutable double-entry posting with exact integer paise math.", color = SlakColors.TextMuted, fontSize = 12.sp)

        // Shared-element sliding pill indicator
        SlakSegmentedTabs(
            items = listOf(
                EntryKind.EXPENSE to "Expense",
                EntryKind.INCOME to "Income",
                EntryKind.INTERNAL_TRANSFER to "Transfer",
            ),
            selectedItem = selectedKind,
            onSelect = { selectedKind = it },
        )

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; error = null; pendingDupConfirm = false; justPosted = false },
                    label = { Text("e.g. 1200 dinner split friend1 friend2") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = slakTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                // Quick syntax example chips (populates input only — zero stock DB data)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val chips = when (selectedKind) {
                        EntryKind.INCOME -> listOf("50000 salary", "2500 freelance")
                        EntryKind.INTERNAL_TRANSFER -> listOf("5000 credit card bill", "2000 savings transfer")
                        else -> listOf("450 lunch", "1200 dinner split alex sam", "180 chai")
                    }
                    chips.forEach { sample ->
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SlakColors.Surface2)
                                .border(1.dp, SlakColors.Border, RoundedCornerShape(999.dp))
                                .clickable { input = sample; error = null; pendingDupConfirm = false }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(sample, color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                SlakCollapsibleSection(visible = parsed != null) {
                    if (parsed != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(SlakColors.BgCanvas, RoundedCornerShape(14.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        SlakProportionalSplitBar(
                                            personalFraction = mine.toFloat() / parsed.amount.value.toFloat(),
                                        )
                                        Row(Modifier.fillMaxWidth()) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Your net spend", color = SlakColors.TextMuted, fontSize = 11.sp)
                                                SlakOdometerText(formatPaiseInr(mine), SlakColors.AccentLime, 18.sp)
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text("Receivable (IOU)", color = SlakColors.TextMuted, fontSize = 11.sp)
                                                SlakOdometerText(formatPaiseInr(recv, showPlus = true), SlakColors.PositiveEmerald, 18.sp)
                                            }
                                        }
                                    }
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
                SlakErrorText(error)
                // Morphing Submit Button with ring-then-tick checkmark draw (#8)
                SlakMorphSubmitButton(
                    label = if (pendingDupConfirm) "Confirm & post duplicate" else "Post double-entry record",
                    confirmedLabel = "Posted immutably",
                    isConfirmed = justPosted,
                    onClick = {
                        val res = holder.postFromNlp(input, selectedKind, forceDuplicate = pendingDupConfirm)
                        if (res == "DUPLICATE_60S") {
                            pendingDupConfirm = true
                        } else if (res != null) {
                            error = res
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            input = ""
                            pendingDupConfirm = false
                            justPosted = true
                        }
                    },
                )
            }
        }
    }
}
