package `in`.slak.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import `in`.slak.app.MainActivity
import `in`.slak.app.data.SlakDatabase
import `in`.slak.core.budget.BudgetStatus
import `in`.slak.core.budget.SafeToSpendCalculator
import `in`.slak.core.ledger.MoneyCodec
import `in`.slak.core.ledger.Paise

private data class WidgetSnapshot(
    val dailyLabel: String,
    val statusLabel: String,
    val isOver: Boolean,
    val owedLabel: String,
    val daysLabel: String,
)

/**
 * Passive Jetpack Glance home-screen Safe-to-Spend widget (PRD Section 6).
 * Reads strictly local SQLite state — zero network, zero personal merchant names exposed on lock screen.
 */
class SlakGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = readSnapshot(context)
        provideContent {
            WidgetContent(context, snap)
        }
    }

    private fun readSnapshot(context: Context): WidgetSnapshot {
        val db = SlakDatabase(context.applicationContext)
        return try {
            val profile = db.loadProfile()
                ?: return WidgetSnapshot("₹0", "Set up Slak", false, "₹0 owed", "—")
            val entries = db.loadEntries()
            var spent = 0L
            var owed = 0L
            entries.forEach { rec ->
                val inCycle = rec.entry.occurredAtMs >= profile.cycleStartMs
                rec.entry.lines.forEach { line ->
                    if (line.accountId.startsWith("exp:") && inCycle) {
                        spent += line.debit.value - line.credit.value
                    }
                    if (line.accountId.startsWith("recv:")) {
                        owed += line.debit.value - line.credit.value
                    }
                }
            }
            val res = SafeToSpendCalculator.calculate(
                income = Paise(profile.incomePaise),
                fixedBills = Paise(profile.fixedBillsPaise),
                savingsGoal = Paise(profile.savingsGoalPaise),
                spentToDate = Paise(maxOf(0L, spent)),
                remainingDays = profile.remainingDays,
            )
            val status = when (res.status) {
                BudgetStatus.OVER_BUDGET -> "Over budget"
                BudgetStatus.EXACT_ZERO -> "At zero"
                BudgetStatus.STEADY -> "Steady pace"
            }
            val owedLabel = when {
                owed > 0L -> "+${MoneyCodec.formatInr(owed)} owed"
                owed < 0L -> "Owe ${MoneyCodec.formatInr(-owed)}"
                else -> "Settled"
            }
            WidgetSnapshot(
                dailyLabel = MoneyCodec.formatInr(res.dailySafe.value),
                statusLabel = status,
                isOver = res.status == BudgetStatus.OVER_BUDGET,
                owedLabel = owedLabel,
                daysLabel = "${res.effectiveDays}d left",
            )
        } finally {
            db.close()
        }
    }

    @Composable
    private fun WidgetContent(context: Context, snap: WidgetSnapshot) {
        val openHome = Intent(context, MainActivity::class.java)
        val openSplit = Intent(context, MainActivity::class.java).putExtra(EXTRA_START_TAB, "SPLIT")

        val bg = ColorProvider(Color(0xFF0F2F1F))
        val textMuted = ColorProvider(Color(0xFFB8CBB8))
        val lime = ColorProvider(Color(0xFFE8D949))
        val coral = ColorProvider(Color(0xFFFCA5A5))
        val emerald = ColorProvider(Color(0xFF4ADE80))
        val ink = ColorProvider(Color(0xFF0D1F17))

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(bg)
                .cornerRadius(20.dp)
                .padding(14.dp)
                .clickable(actionStartActivity(openHome)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SAFE-TO-SPEND TODAY",
                    style = TextStyle(color = textMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = snap.daysLabel,
                    style = TextStyle(color = textMuted, fontSize = 10.sp),
                )
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = snap.dailyLabel,
                style = TextStyle(
                    color = if (snap.isOver) coral else lime,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(GlanceModifier.height(6.dp))
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${snap.statusLabel} · ${snap.owedLabel}",
                    style = TextStyle(color = if (snap.isOver) coral else emerald, fontSize = 11.sp),
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = " + Log ",
                    style = TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier
                        .background(lime)
                        .cornerRadius(10.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clickable(actionStartActivity(openSplit)),
                )
            }
        }
    }

    companion object {
        const val EXTRA_START_TAB = "slak_start_tab"
    }
}

class SlakGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SlakGlanceWidget()
}
