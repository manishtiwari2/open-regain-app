package org.openstudy.focus.ui.blocked

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.openstudy.focus.MainActivity
import org.openstudy.focus.OpenStudyApp
import org.openstudy.focus.ui.icons.AppIcons
import org.openstudy.focus.domain.SessionStatus
import org.openstudy.focus.domain.TimerMath
import org.openstudy.focus.ui.theme.OpenStudyFocusTheme
import java.util.Locale

/**
 * In-app "App blocked during focus" screen.
 *
 * Launched by the Accessibility Service on top of the Home screen when the
 * user opens a blocked app. Non-exported, excluded from recents and history.
 * It also finishes itself as soon as the session is no longer blocking.
 */
class BlockedActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val blockedPackage = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE)
        setContent {
            OpenStudyFocusTheme {
                BlockedScreen(
                    blockedPackage = blockedPackage,
                    onGoHome = { goHome() },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                        finish()
                    },
                )
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "blocked_package"
    }
}

@Composable
private fun BlockedScreen(
    blockedPackage: String?,
    onGoHome: () -> Unit,
    onOpenApp: () -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as OpenStudyApp).container }
    var remainingText by remember { mutableStateOf("") }
    var blockingActive by remember { mutableStateOf(true) }

    // Tick while visible: keeps the remaining time fresh, finishes the session
    // if it expires here, and dismisses this screen once blocking stops.
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            container.sessionRepository.finishIfDue(now)
            val snapshot = container.sessionRepository.snapshot()
            blockingActive = snapshot.isBlockingActive
            remainingText = when (snapshot.status) {
                SessionStatus.IDLE -> ""
                SessionStatus.FINISHED -> ""
                else -> TimerMath.format(TimerMath.remainingMillis(snapshot, now))
            }
            if (!blockingActive) break
            delay(500)
        }
        // Session over: close the blocked screen.
    }

    if (!blockingActive) {
        LaunchedEffect(Unit) { onGoHome() }
        return
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = AppIcons.Block,
                contentDescription = null,
                modifier = Modifier
                    .size(72.dp)
                    .semantics { contentDescription = "Blocked app icon" },
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "App blocked during focus",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 24.dp),
            )
            if (!blockedPackage.isNullOrBlank()) {
                Text(
                    text = blockedPackage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (remainingText.isNotEmpty()) {
                Text(
                    text = String.format(Locale.US, "Focus time remaining: %s", remainingText),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            Text(
                text = "This app stays blocked until your focus session ends. " +
                    "You can still use Android Settings — the blocker is a " +
                    "commitment aid, not a system lock.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )
            Button(
                onClick = onGoHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp)
                    .semantics { contentDescription = "Go to the home screen" },
            ) {
                Text("Go to home screen")
            }
            OutlinedButton(
                onClick = onOpenApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .semantics { contentDescription = "Open OpenStudy Focus" },
            ) {
                Text("Open OpenStudy Focus")
            }
        }
    }
}
