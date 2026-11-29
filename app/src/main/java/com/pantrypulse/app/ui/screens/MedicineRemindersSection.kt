package com.pantrypulse.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.pantrypulse.app.domain.ReminderTime
import com.pantrypulse.app.notifications.MedicineReminders
import com.pantrypulse.app.ui.MainViewModel
import com.pantrypulse.app.ui.components.EyebrowText
import com.pantrypulse.app.ui.components.PulseCard
import com.pantrypulse.app.ui.components.SecondaryButton
import com.pantrypulse.app.ui.theme.PulseTheme

/** Profile list of every medicine reminder, with a way to remove times. Add them from a medicine's editor screen. */
@Composable
fun MedicineRemindersSection(vm: MainViewModel) {
    val c = PulseTheme.colors
    val context = LocalContext.current
    val reminders = vm.container.reminders.all.collectAsState(initial = emptyList()).value
    PulseCard {
        EyebrowText("Medicine reminders")
        if (reminders.isEmpty()) {
            Text(
                "No reminders yet. Open a medicine in your pantry, or add one, and choose “Remind me to take it”.",
                style = MaterialTheme.typography.bodySmall, color = c.muted,
            )
        }
        reminders.forEach { r ->
            Text(r.name, style = MaterialTheme.typography.titleSmall)
            r.minutes.forEach { m ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Every day at ${ReminderTime.label(m)}", style = MaterialTheme.typography.bodyMedium)
                    TextButton({ vm.removeReminderTime(r.id, m) }) { Text("Remove") }
                }
            }
        }
        if (reminders.isNotEmpty() && !MedicineReminders.canScheduleExact(context)) {
            Text(
                "Android may delay reminders by a few minutes unless you allow exact alarms.",
                style = MaterialTheme.typography.bodySmall, color = c.accent,
            )
            SecondaryButton("Allow exact alarms", { MedicineReminders.openExactAlarmSettings(context) })
        }
    }
}
