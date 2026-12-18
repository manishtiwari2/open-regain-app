package org.openstudy.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.openstudy.focus.OpenStudyApp
import org.openstudy.focus.domain.BlockerPolicy
import org.openstudy.focus.domain.SessionStatus
import org.openstudy.focus.ui.blocked.BlockedActivity

/**
 * Minimal, privacy-preserving app blocker.
 *
 * What it does:
 * - Listens only to [AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED] (app switches).
 * - Reads only the event's **package name** — never window content, text,
 *   keystrokes, clicks or screenshots (`canRetrieveWindowContent="false"`).
 * - Compares that package against the user's selected list while a focus
 *  session is active, then sends the user to the Home screen and (when the
 *   platform allows it) shows OpenStudy Focus's own "App blocked" screen.
 * - Records session expiry on a background dispatcher (never DB on main thread).
 *
 * What it does NOT do: this service is not tamper-proof. The user can disable
 * it in Android Settings, force-stop or uninstall the app. That is a platform
 * limitation, stated honestly in the UI and README.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastRedirectAt = 0L

    @Volatile
    private var lastRedirectPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Warm the in-memory state store now so event handling stays I/O free.
        sessionStore = (application as OpenStudyApp).container.sessionStore
        sessionRepository = (application as OpenStudyApp).container.sessionRepository
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val store = sessionStore ?: return
        val repository = sessionRepository ?: return
        val foregroundPackage = event.packageName?.toString() ?: return
        val now = System.currentTimeMillis()
        val snapshot = store.snapshot() // synchronous, memory-only read

        // If the session (or a Strict Mode exit countdown) just ended, record it
        // on a background thread. The Room insert is idempotent, so this is safe
        // to call repeatedly and alongside the UI ticker.
        val exitDue = snapshot.exitCountdownEndAt > 0L && now >= snapshot.exitCountdownEndAt
        if (snapshot.status == SessionStatus.RUNNING &&
            (now >= snapshot.endEpochMillis || exitDue)
        ) {
            serviceScope.launch { repository.finishIfDue(now) }
        }

        val redirect = BlockerPolicy.shouldRedirect(
            eventPackage = foregroundPackage,
            ownPackage = packageName,
            session = snapshot,
            now = now,
            lastRedirectAt = lastRedirectAt,
            lastRedirectPackage = lastRedirectPackage,
        )
        if (redirect) {
            lastRedirectAt = now
            lastRedirectPackage = foregroundPackage
            redirectAway(foregroundPackage)
        }
    }

    override fun onInterrupt() {
        // Nothing to interrupt: the service never reads content or input.
    }

    override fun onDestroy() {
        sessionStore = null
        sessionRepository = null
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * Removes the user from a blocked app. Home is requested first so that
     * backing out of the in-app blocked screen returns to the launcher, not to
     * the blocked app. Failures are swallowed: on some Android versions/OEMs
     * background activity starts are restricted, and the Home action alone
     * still accomplishes the redirect.
     */
    private fun redirectAway(blockedPackage: String) {
        try {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Exception) {
            // Global actions can fail on restricted profiles; nothing to do.
        }
        try {
            val intent = Intent(this, BlockedActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(BlockedActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage)
            }
            startActivity(intent)
        } catch (_: Exception) {
            // Blocked screen unavailable — the user is already on Home.
        }
    }

    companion object {
        @Volatile
        private var sessionStore: org.openstudy.focus.data.prefs.SessionStateStore? = null

        @Volatile
        private var sessionRepository: org.openstudy.focus.data.repo.SessionRepository? = null
    }
}
