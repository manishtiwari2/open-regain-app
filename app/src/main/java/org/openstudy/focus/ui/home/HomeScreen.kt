package org.openstudy.focus.ui.home

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import org.openstudy.focus.domain.ExamCountdown
import org.openstudy.focus.ui.icons.AppIcons
import org.openstudy.focus.domain.SessionOutcome
import org.openstudy.focus.domain.SessionStatus
import org.openstudy.focus.domain.TimerMath
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val MILLIS_PER_DAY = 86_400_000L

/**
 * Home screen: exam countdown, focus timer, blocking status and the
 * selected-app count. The timer display refreshes from an absolute end time,
 * so it is correct after process death and when returning to the foreground.
 */
@Composable
fun HomeScreen(
    onNavigateToApps: () -> Unit,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showExamDialog by rememberSaveable { mutableStateOf(false) }

    // Visible ticker: keeps the countdown and Strict exit countdown fresh.
    LaunchedEffect(Unit) {
        while (true) {
            viewModel.tick()
            delay(500)
        }
    }
    // Exact refresh when the app returns to the foreground.
    LifecycleResumeEffect(Unit) {
        viewModel.refreshStatus()
        onPauseOrDispose { }
    }

    if (showExamDialog) {
        ExamEditDialog(
            initialName = state.exam?.name ?: "",
            initialEpochDay = state.exam?.dateEpochDay,
            onSave = { name, epochDay -> viewModel.saveExam(name, epochDay) },
            onDelete = state.exam?.let { { viewModel.clearExam() } },
            onDismiss = { showExamDialog = false },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ExamCard(
            state = state,
            onEdit = { showExamDialog = true },
        )

        when (state.status) {
            SessionStatus.IDLE -> SetupCard(
                state = state,
                onStart = viewModel::startSession,
                onMinutesChange = viewModel::selectMinutes,
                onStrictChange = viewModel::setStrictModePending,
            )

            SessionStatus.RUNNING, SessionStatus.PAUSED -> RunningCard(
                state = state,
                onPause = viewModel::pause,
                onResume = viewModel::resume,
                onStop = viewModel::stopEarly,
                onBeginStrictExit = viewModel::beginStrictExit,
                onCancelStrictExit = viewModel::cancelStrictExit,
            )

            SessionStatus.FINISHED -> FinishedCard(
                state = state,
                onDismiss = viewModel::dismissFinished,
            )
        }

        StatusCards(
            state = state,
            onNavigateToApps = onNavigateToApps,
            onOpenAccessibilitySettings = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            },
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun ExamCard(state: HomeUiState, onEdit: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Exam countdown",
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (state.exam == null) "Set exam" else "Edit")
                }
            }
            val exam = state.exam
            if (exam == null) {
                Text(
                    text = "Add your exam name and date to see a countdown here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val line = when (val countdown = exam.countdown) {
                    is ExamCountdown.Today -> "Your exam is today — good luck!"
                    is ExamCountdown.Upcoming -> {
                        val days = countdown.daysRemaining
                        String.format(
                            Locale.getDefault(),
                            "%d day%s left until %s",
                            days,
                            if (days == 1L) "" else "s",
                            exam.name,
                        )
                    }

                    is ExamCountdown.Passed -> String.format(
                        Locale.getDefault(),
                        "%s was %d day%s ago",
                        exam.name,
                        countdown.daysAgo,
                        if (countdown.daysAgo == 1L) "" else "s",
                    )
                }
                Text(
                    text = line,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                val dateText = remember(exam.dateEpochDay) {
                    LocalDate.ofEpochDay(exam.dateEpochDay)
                        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                }
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun SetupCard(
    state: HomeUiState,
    onStart: () -> Unit,
    onMinutesChange: (Int) -> Unit,
    onStrictChange: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "New focus session",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Duration",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics {
                    contentDescription = "Session duration in minutes"
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimerMath.PRESET_MINUTES.forEach { minutes ->
                    FilterChip(
                        selected = state.selectedMinutes == minutes,
                        onClick = { onMinutesChange(minutes) },
                        label = { Text("$minutes min") },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Custom duration: ${state.selectedMinutes} min",
                style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
                value = state.selectedMinutes.toFloat(),
                onValueChange = { onMinutesChange(it.roundToInt()) },
                valueRange = TimerMath.MIN_CUSTOM_MINUTES.toFloat()..TimerMath.MAX_CUSTOM_MINUTES.toFloat(),
                steps = TimerMath.MAX_CUSTOM_MINUTES - TimerMath.MIN_CUSTOM_MINUTES - 1,
                modifier = Modifier.semantics {
                    contentDescription =
                        "Custom duration slider, currently ${state.selectedMinutes} minutes"
                },
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Strict Mode", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "No pause. Early exit waits a visible 30 seconds. " +
                            "Android system controls can still bypass the blocker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = state.strictModePending,
                    onCheckedChange = onStrictChange,
                    modifier = Modifier.semantics {
                        contentDescription = "Strict Mode toggle"
                    },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Start focus session" },
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start focus session")
            }

            if (!state.accessibilityEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "App blocking is unavailable (Accessibility Service off). " +
                        "The timer still works.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (state.blockedCount == 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No apps selected yet — blocking is on but nothing is blocked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun RunningCard(
    state: HomeUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onBeginStrictExit: () -> Unit,
    onCancelStrictExit: () -> Unit,
) {
    val formatted = TimerMath.format(state.remainingMillis)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.strict) {
                    Text(
                        text = "STRICT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .semantics { contentDescription = "Strict Mode session" }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = if (state.status == SessionStatus.PAUSED) "Paused" else "Focusing",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = formatted,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "Time remaining, $formatted"
                    },
            )

            val progress = if (state.totalMillis > 0) {
                (1f - state.remainingMillis.toFloat() / state.totalMillis.toFloat())
                    .coerceIn(0f, 1f)
            } else {
                0f
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Session progress" },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (state.blockedCount > 0) {
                    "Blocking ${state.blockedCount} app(s)"
                } else {
                    "No apps selected for blocking"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!state.accessibilityEnabled) {
                Text(
                    text = "Blocking unavailable — Accessibility Service is off",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.exitActive) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription =
                                "Exiting session in ${TimerMath.format(state.exitRemainingMillis)}"
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Exiting in ${TimerMath.format(state.exitRemainingMillis)}…",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "Apps stay blocked until the countdown ends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = onCancelStrictExit) {
                            Text("Cancel exit — keep focusing")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!state.strict) {
                    if (state.status == SessionStatus.RUNNING) {
                        OutlinedButton(
                            onClick = onPause,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(AppIcons.Pause, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pause")
                        }
                    } else {
                        Button(
                            onClick = onResume,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Resume")
                        }
                    }
                    OutlinedButton(
                        onClick = onStop,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(AppIcons.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop")
                    }
                } else if (!state.exitActive) {
                    OutlinedButton(
                        onClick = onBeginStrictExit,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(AppIcons.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Exit early — 30 second countdown")
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun FinishedCard(state: HomeUiState, onDismiss: () -> Unit) {
    val completed = state.sessionOutcome == SessionOutcome.COMPLETED
    val recorded = TimerMath.format(state.totalMillis)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (completed) "Session complete 🎉" else "Session ended early",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (completed) {
                    "You focused for $recorded. Nice work!"
                } else {
                    "Your focused time has been recorded in your stats."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Done")
            }
        }
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun StatusCards(
    state: HomeUiState,
    onNavigateToApps: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (state.accessibilityEnabled) AppIcons.Shield
                else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (state.accessibilityEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.accessibilityEnabled) "App blocking active"
                    else "App blocking unavailable",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (state.accessibilityEnabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.error,
                )
                Text(
                    text = if (state.accessibilityEnabled) {
                        "OpenStudy Focus only reads foreground package names."
                    } else {
                        "Enable the Accessibility Service in Android Settings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!state.accessibilityEnabled) {
                TextButton(onClick = onOpenAccessibilitySettings) {
                    Text("Enable")
                }
            }
        }
    }

    Card(
        onClick = onNavigateToApps,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = AppIcons.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${state.blockedCount} app(s) selected to block",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Choose which apps are unavailable during focus sessions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamEditDialog(
    initialName: String,
    initialEpochDay: Long?,
    onSave: (name: String, dateEpochDay: Long) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    val todayEpochDay = remember {
        LocalDate.now(ZoneId.systemDefault()).toEpochDay()
    }
    val initialMillis = (initialEpochDay ?: todayEpochDay) * MILLIS_PER_DAY
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    val selectedDate = datePickerState.selectedDateMillis
    val invalidName = name.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialEpochDay == null) "Set exam countdown" else "Edit exam countdown") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exam name") },
                    singleLine = true,
                    isError = invalidName,
                    supportingText = if (invalidName) {
                        { Text("Enter a name") }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                DatePicker(
                    state = datePickerState,
                    showModeToggle = false,
                )
                if (selectedDate == null) {
                    Text(
                        text = "Pick a date",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !invalidName && selectedDate != null,
                onClick = {
                    val epochDay = (selectedDate ?: return@TextButton) / MILLIS_PER_DAY
                    onSave(name, epochDay)
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = {
                        onDelete()
                        onDismiss()
                    }) { Text("Remove") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** Exposed for potential reuse: "today" in the device timezone. */
internal fun todayIn(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.now().atZone(zone).toLocalDate()
