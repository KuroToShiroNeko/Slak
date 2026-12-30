package `in`.slak.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.SlakStateHolder
import `in`.slak.app.SlakUiState
import `in`.slak.app.formatPaiseInr
import `in`.slak.app.ui.components.SlakCard
import `in`.slak.app.ui.components.SlakErrorText
import `in`.slak.app.ui.components.SlakScreenTitle
import `in`.slak.app.ui.components.slakTextFieldColors
import `in`.slak.app.ui.motion.SlakMotionTokens
import `in`.slak.app.ui.motion.SlakOdometerText
import `in`.slak.app.ui.motion.SlakProgressBar
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.core.ledger.MoneyCodec

@Composable
fun ForecastScreen(holder: SlakStateHolder, state: SlakUiState) {
    var envCat by rememberSaveable { mutableStateOf("") }
    var envCap by rememberSaveable { mutableStateOf("") }
    var envError by remember { mutableStateOf<String?>(null) }
    var ruleKey by rememberSaveable { mutableStateOf("") }
    var ruleCat by rememberSaveable { mutableStateOf("") }
    var ruleError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SlakScreenTitle("Flow forecast")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp), color = SlakColors.Surface1) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Net spend", color = SlakColors.TextMuted, fontSize = 12.sp)
                    SlakOdometerText(formatPaiseInr(state.cycleSpentPaise), SlakColors.NegativeCoral, 18.sp)
                }
            }
            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp), color = SlakColors.Surface1) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Income", color = SlakColors.TextMuted, fontSize = 12.sp)
                    SlakOdometerText(formatPaiseInr(state.cycleIncomePaise), SlakColors.PositiveEmerald, 18.sp)
                }
            }
        }

        SlakCard(modifier = Modifier.animateContentSize(tween(SlakMotionTokens.UI_MS, easing = SlakMotionTokens.EaseOutQuint))) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CATEGORY ENVELOPES", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                state.envelopes.forEach { env ->
                    val spent = state.categoryTotalsLower[env.category.trim().lowercase()] ?: 0L
                    val frac = (spent.toFloat() / env.capPaise.toFloat()).coerceIn(0f, 1f)
                    val over = spent > env.capPaise
                    val pct = ((spent.toFloat() / env.capPaise.toFloat()) * 100f).toInt()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${env.category}: ${formatPaiseInr(spent)} / ${formatPaiseInr(env.capPaise)}",
                                color = if (over) SlakColors.NegativeCoral else SlakColors.TextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            TextButton(onClick = { holder.removeEnvelope(env.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove", color = SlakColors.TextDim, fontSize = 11.sp) }
                        }
                        SlakProgressBar(
                            progress = frac,
                            color = if (over) SlakColors.NegativeCoral else SlakColors.PositiveEmerald,
                            contentDesc = "${env.category} spent $pct percent of envelope",
                        )
                    }
                }
                OutlinedTextField(value = envCat, onValueChange = { envCat = it; envError = null }, label = { Text("Category") }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = envCap, onValueChange = { envCap = it; envError = null }, label = { Text("Monthly cap (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done), colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                SlakErrorText(envError)
                val saveEnvInteraction = remember { MutableInteractionSource() }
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
                    interactionSource = saveEnvInteraction,
                    modifier = Modifier.heightIn(min = 48.dp).slakPressScale(saveEnvInteraction),
                ) { Text("Save envelope", color = SlakColors.AccentLime) }
            }
        }

        SlakCard(modifier = Modifier.animateContentSize(tween(SlakMotionTokens.UI_MS, easing = SlakMotionTokens.EaseOutQuint))) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("IF-THEN AUTO-RULES", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                state.rules.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "If \"${r.keyword}\" → ${r.category}",
                            color = SlakColors.TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        TextButton(onClick = { holder.removeRule(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove", color = SlakColors.TextDim, fontSize = 11.sp) }
                    }
                }
                OutlinedTextField(value = ruleKey, onValueChange = { ruleKey = it; ruleError = null }, label = { Text("Keyword") }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ruleCat, onValueChange = { ruleCat = it; ruleError = null }, label = { Text("Target category") }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), colors = slakTextFieldColors(), modifier = Modifier.fillMaxWidth())
                SlakErrorText(ruleError)
                val saveRuleInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = {
                        if (ruleKey.isBlank() || ruleCat.isBlank()) {
                            ruleError = "Enter both a keyword and a target category."
                            return@OutlinedButton
                        }
                        holder.addRule(ruleKey, ruleCat)
                        ruleKey = ""; ruleCat = ""; ruleError = null
                    },
                    interactionSource = saveRuleInteraction,
                    modifier = Modifier.heightIn(min = 48.dp).slakPressScale(saveRuleInteraction),
                ) {
                    Text("Save rule", color = SlakColors.AccentLime)
                }
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SUNDAY PULSE · START FRESH", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Text("Reset your Safe-to-Spend cycle counters while preserving every immutable journal entry.", color = SlakColors.TextMuted, fontSize = 12.sp)
                val resetInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = { holder.startFreshCycle() },
                    interactionSource = resetInteraction,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).slakPressScale(resetInteraction),
                ) {
                    Text("Start fresh cycle", color = SlakColors.TextPrimary)
                }
            }
        }
    }
}
