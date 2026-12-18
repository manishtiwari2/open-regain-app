package org.openstudy.focus.ui.onboarding

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.openstudy.focus.util.AccessibilityStatus

/**
 * First-run disclosure. Explains exactly what the Accessibility Service does
 * and does not do BEFORE the user is sent to Android Settings, then lets the
 * user continue either way (the timer works without blocking).
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var blockingEnabled by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        blockingEnabled = AccessibilityStatus.isEnabled(context)
        onPauseOrDispose { }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Welcome to OpenStudy Focus",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "A free, offline-first focus timer for exam prep. No accounts, " +
                "no ads, no analytics — everything stays on your phone.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "How app blocking works",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                DisclosurePoint(
                    "The optional blocking feature uses an Accessibility Service that " +
                        "checks the package name of the app currently in the foreground, " +
                        "so selected apps can be blocked during focus sessions.",
                )
                DisclosurePoint(
                    "It does NOT read screen text, capture screenshots, record " +
                        "keystrokes, inspect clicks, or send any information anywhere. " +
                        "Only package names are ever looked at, and only on your device.",
                )
                DisclosurePoint(
                    "You must enable the service manually in Android Settings. " +
                        "OpenStudy Focus cannot switch it on for you.",
                )
                DisclosurePoint(
                    "Blocking stops working if you or Android disables the service. " +
                        "You can always disable it, open Settings, force-stop or " +
                        "uninstall the app — blocking is a focus aid, not a " +
                        "tamper-proof lock.",
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "A note about Settings labels",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Android settings screens differ between manufacturers. " +
                        "Look for “Accessibility”, then find “OpenStudy Focus” " +
                        "(sometimes listed under “Downloaded apps” or “Installed " +
                        "services”) and turn it on.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (blockingEnabled) Icons.Filled.CheckCircle
                else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (blockingEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (blockingEnabled) {
                    "Accessibility Service: enabled — app blocking is ready."
                } else {
                    "Accessibility Service: not enabled yet — the timer still works, " +
                        "but apps will not be blocked."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (blockingEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics {
                    contentDescription =
                        if (blockingEnabled) "Accessibility service enabled"
                        else "Accessibility service not enabled"
                },
            )
        }

        Button(
            onClick = {
                runCatching {
                    context.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Open Android accessibility settings" },
        ) { Text("Open Accessibility Settings") }

        OutlinedButton(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Continue to the focus timer" },
        ) { Text("Continue to the timer") }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun DisclosurePoint(text: String) {
    Row(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
