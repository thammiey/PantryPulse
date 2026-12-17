package com.pantrypulse.app.data.community

import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Plain-text wording of the impact numbers: the trend line on the dashboard and the summary people can share or paste into a report. */
object ImpactReport {
    private fun money(i: Impact, v: Int) = i.currency + "%,d".format(Locale.US, v)
    private fun kg(v: Double) = if (v >= 10) "%.0f".format(Locale.US, v) else "%.1f".format(Locale.US, v)

    private val goalsKg = listOf(10, 25, 50, 100, 250, 500, 1000, 2500, 5000)

    /** The next round-number target above [kg], for the progress bar (10, 25, 50, 100 kg ...). */
    fun nextGoalKg(kg: Double): Int = goalsKg.firstOrNull { it > kg } ?: ((kg / 5000).toInt() + 1) * 5000

    /** "up 50% (from 2)", "down 20% (from 5)", "same as before", or a note when there is nothing to compare with. */
    fun trend(current: Int, previous: Int): String = when {
        previous == 0 && current == 0 -> "no rescues yet"
        previous == 0 -> "first rescues in this period"
        current == previous -> "same as the 30 days before ($previous)"
        current > previous -> "up ${(current - previous) * 100 / previous}% (from $previous)"
        else -> "down ${(previous - current) * 100 / previous}% (from $previous)"
    }

    fun summary(i: Impact, appName: String = "PantryPulse", now: Long = System.currentTimeMillis()): String = buildString {
        appendLine("$appName community impact (${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(now))})")
        appendLine("Items rescued: ${i.rescued.items}")
        appendLine("Estimated food rescued: ${kg(i.rescued.kg)} kg (about ${i.rescued.meals} meals)")
        appendLine("Estimated value of that food: ${money(i, i.rescued.value)}")
        appendLine("Could have fed about ${i.peopleFedDay} people for a whole day")
        appendLine("Active donors (last 30 days): ${i.activeDonors} of ${i.totalDonors} ever")
        i.rescueRate?.let { appendLine("Giveaways collected before they expired: $it%") }
        appendLine("Last 30 days: ${i.last30.items} items, ${kg(i.last30.kg)} kg, ${trend(i.last30.items, i.previous30.items)}")
        appendLine("Giveaways posted: ${i.posted}")
        append(
            "Estimates: weights come from the quantities donors enter; one meal is taken as ${"%.1f".format(Locale.US, i.mealKg)} kg, " +
                "a person eats ${i.mealsPerPersonDay} meals a day, and food is valued at ${i.currency}${"%.0f".format(Locale.US, i.valuePerKg)} per kg."
        )
    }
}
