package com.pantrypulse.app.ui.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pantrypulse.app.data.community.ImpactReport
import com.pantrypulse.app.ui.components.EyebrowText
import com.pantrypulse.app.ui.components.PulseCard
import com.pantrypulse.app.ui.theme.PulseTheme
import java.util.Locale

/**
 * A compact bar with the community's food rescued, the estimated money saved and meals, and a progress bar
 * towards the next round-number goal. Tap it for the full dashboard. Shows nothing until the person has joined the community.
 */
@Composable
fun ImpactBar(cvm: CommunityViewModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = PulseTheme.colors
    val state by cvm.state.collectAsState()
    LaunchedEffect(state.connected) {
        val known = cvm.impact
        if (state.connected && (known == null || System.currentTimeMillis() - known.generatedAt > 5 * 60_000)) cvm.loadImpact()
    }
    val i = cvm.impact
    if (!state.connected || i == null) return

    val kg = i.rescued.kg
    val goal = ImpactReport.nextGoalKg(kg)
    val fraction = (kg / goal).toFloat().coerceIn(0f, 1f)
    val kgLabel = if (kg >= 10) "%.0f".format(Locale.US, kg) else "%.1f".format(Locale.US, kg)

    PulseCard(modifier.clickable(onClick = onClick).testTag("impact_bar"), padding = 16.dp) {
        EyebrowText("Community impact", color = c.accent)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Stat("$kgLabel kg", "food rescued", Modifier.weight(1f))
            Stat(i.currency + "%,d".format(Locale.US, i.rescued.value), "estimated saved", Modifier.weight(1f))
            Stat(i.rescued.meals.toString(), "meals", Modifier.weight(0.8f))
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.hairline)) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction.coerceAtLeast(0.03f)).fillMaxHeight().background(c.accent, RoundedCornerShape(4.dp)))
        }
        Text("${(fraction * 100).toInt()}% of the $goal kg goal · tap for details", style = MaterialTheme.typography.labelSmall, color = c.muted)
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    val c = PulseTheme.colors
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = c.ink)
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.muted)
    }
}
