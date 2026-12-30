package `in`.slak.app.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.SlakStateHolder
import `in`.slak.app.SlakUiState
import `in`.slak.app.ui.components.SlakCard
import `in`.slak.app.ui.components.SlakErrorText
import `in`.slak.app.ui.components.slakTextFieldColors
import `in`.slak.app.ui.motion.SlakEntrance
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.core.ledger.MoneyCodec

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
    val submitInteraction = remember { MutableInteractionSource() }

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

        SlakEntrance {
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
                            colors = CheckboxDefaults.colors(
                                checkedColor = SlakColors.AccentLime,
                                checkmarkColor = SlakColors.OnAccent,
                            ),
                        )
                        Text(
                            "I confirm I am 18+ (DPDP Act) and understand my ledger stays on this device only.",
                            color = SlakColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    SlakErrorText(error)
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
                        interactionSource = submitInteraction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlakColors.AccentLime,
                            contentColor = SlakColors.OnAccent,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .slakPressScale(submitInteraction),
                    ) {
                        Text("Start my local ledger", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
