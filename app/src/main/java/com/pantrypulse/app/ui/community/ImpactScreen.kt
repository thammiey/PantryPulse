package com.pantrypulse.app.ui.community

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pantrypulse.app.data.community.Impact
import com.pantrypulse.app.data.community.ImpactBucket
import com.pantrypulse.app.data.community.ImpactReport
import com.pantrypulse.app.ui.components.EyebrowText
import com.pantrypulse.app.ui.components.PrimaryButton
import com.pantrypulse.app.ui.components.PulseCard
import com.pantrypulse.app.ui.components.RoundButton
import com.pantrypulse.app.ui.components.SecondaryButton
import com.pantrypulse.app.ui.theme.PulseTheme
import java.util.Locale

private fun money(i: Impact, v: Int) = i.currency + "%,d".format(Locale.US, v)
private fun kgText(v: Double) = if (v >= 10) "%.0f".format(Locale.US, v) else "%.1f".format(Locale.US, v)

/** How much food the community has rescued through giveaways, with a before/after comparison people can share as evidence. */
@Composable
fun ImpactScreen(cvm: CommunityViewModel, contentPadding: PaddingValues, onBack: () -> Unit) {
    val c = PulseTheme.colors
    val context = LocalContext.current
    LaunchedEffect(Unit) { cvm.loadImpact() }
    val impact = cvm.impact

    Column(
        Modifier.fillMaxSize().background(c.paper).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = contentPadding.calculateTopPadding() + 20.dp, bottom = contentPadding.calculateBottomPadding() + 120.dp)
            .testTag("impact_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                EyebrowText("Community")
                Text("Impact", style = MaterialTheme.typography.displaySmall)
            }
            RoundButton(Icons.Outlined.Refresh, "Refresh impact", { cvm.loadImpact() })
        }
        Text(
            "Food kept out of the bin by neighbours sharing what they won't use. Numbers update as giveaways are picked up.",
            style = MaterialTheme.typography.bodyMedium, color = c.muted,
        )

        if (impact == null) {
            if (cvm.impactLoading) Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent) }
            else PulseCard { Text(cvm.impactError ?: "No impact numbers yet.", color = c.muted) }
        } else {
            ImpactContent(impact, onShare = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, ImpactReport.summary(impact))
                runCatching { context.startActivity(Intent.createChooser(send, "Share impact summary")) }
            })
        }
    }
}

@Composable
private fun ImpactContent(i: Impact, onShare: () -> Unit) {
    val c = PulseTheme.colors

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigStat("Items rescued", i.rescued.items.toString(), Modifier.weight(1f))
        BigStat("Est. kg", kgText(i.rescued.kg), Modifier.weight(1f))
        BigStat("Est. meals", i.rescued.meals.toString(), Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigStat("Est. value", money(i, i.rescued.value), Modifier.weight(1f), note = "shop price of the food")
        BigStat("Fed for a day", i.peopleFedDay.toString(), Modifier.weight(1f), note = "people · ${i.mealsPerPersonDay} meals each")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigStat("Active donors", i.activeDonors.toString(), Modifier.weight(1f), note = "last 30 days · ${i.totalDonors} ever")
        BigStat("Collected", i.rescueRate?.let { "$it%" } ?: "–", Modifier.weight(1f), note = "of finished giveaways")
    }

    PulseCard {
        EyebrowText("Before and after")
        Text("Last 30 days vs the 30 before", style = MaterialTheme.typography.titleMedium)
        CompareRow("Items rescued", i.previous30.items.toString(), i.last30.items.toString())
        CompareRow("Estimated kg", kgText(i.previous30.kg), kgText(i.last30.kg))
        CompareRow("Estimated value", money(i, i.previous30.value), money(i, i.last30.value))
        Text(ImpactReport.trend(i.last30.items, i.previous30.items).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = c.accent)
    }

    PulseCard {
        EyebrowText("Last 12 weeks")
        val max = (i.weekly.maxOfOrNull { it.items } ?: 0).coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            i.weekly.forEach { w ->
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    if (w.items > 0) Text("${w.items}", style = MaterialTheme.typography.labelSmall, color = c.muted)
                    Box(Modifier.fillMaxWidth().fillMaxHeight((w.items.toFloat() / max).coerceAtLeast(0.03f) * 0.8f)
                        .background(if (w.items > 0) c.accent else c.hairline, RoundedCornerShape(4.dp)))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("12 weeks ago", style = MaterialTheme.typography.labelSmall, color = c.muted)
            Text("This week", style = MaterialTheme.typography.labelSmall, color = c.muted)
        }
    }

    PulseCard {
        EyebrowText("Your part")
        MineRow("You gave away", i, i.given)
        MineRow("You picked up", i, i.received)
    }

    Text(
        "These are estimates. Weights come from the quantities donors type (\"2 kg\", \"3 loaves\"); when there is no weight an average of 0.4 kg per item is used. One meal is taken as ${"%.1f".format(Locale.US, i.mealKg)} kg, a person eats ${i.mealsPerPersonDay} meals a day, and food is valued at ${i.currency}${"%.0f".format(Locale.US, i.valuePerKg)} per kg (a rough average).",
        style = MaterialTheme.typography.bodySmall, color = c.muted,
    )
    PrimaryButton("Share summary", onShare, Modifier.fillMaxWidth(), accent = true, icon = Icons.Outlined.Share)
}

@Composable
private fun BigStat(label: String, value: String, modifier: Modifier, note: String? = null) {
    val c = PulseTheme.colors
    PulseCard(modifier, padding = 14.dp) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = c.ink, modifier = Modifier.testTag("impact_$label"))
        Text(label, style = MaterialTheme.typography.labelMedium)
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.muted) }
    }
}

@Composable
private fun CompareRow(label: String, before: String, now: String) {
    val c = PulseTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(before, style = MaterialTheme.typography.bodyMedium, color = c.muted)
        Text("  →  ", color = c.muted)
        Text(now, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun MineRow(label: String, i: Impact, b: ImpactBucket) {
    val c = PulseTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text("${b.items} items · ${kgText(b.kg)} kg · ${money(i, b.value)}", style = MaterialTheme.typography.bodyMedium, color = c.muted)
    }
}
