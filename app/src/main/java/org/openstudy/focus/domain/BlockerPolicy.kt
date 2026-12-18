package org.openstudy.focus.domain

/**
 * Pure decision logic for the Accessibility Service blocker.
 *
 * The service only ever sees the foreground package name; this object decides
 * whether a redirect is appropriate. It never looks at screen content.
 */
object BlockerPolicy {

    /**
     * Minimum time between two redirects for the same package. Prevents
     * rapid redirect loops when the user (or the system) immediately returns
     * to the blocked app.
     */
    const val REDIRECT_COOLDOWN_MILLIS = 2_500L

    /**
     * Returns true when the foreground package [eventPackage] should be
     * redirected away from while the given [session] is enforced.
     *
     * Rules:
     * - Never block missing package names or this app itself.
     * - Only block while a session is RUNNING or PAUSED (blocking intentionally
     *   stays on during a normal-mode pause so pausing cannot be used to browse).
     * - Never block once a RUNNING session has expired (it will be finished).
     * - Only block packages the user selected for this session.
     * - Apply a per-package cooldown to avoid redirect loops.
     */
    fun shouldRedirect(
        eventPackage: String?,
        ownPackage: String,
        session: SessionSnapshot,
        now: Long,
        lastRedirectAt: Long = 0L,
        lastRedirectPackage: String? = null,
        cooldownMillis: Long = REDIRECT_COOLDOWN_MILLIS,
    ): Boolean {
        if (eventPackage.isNullOrEmpty()) return false
        if (eventPackage == ownPackage) return false
        if (!session.isBlockingActive) return false
        if (session.status == SessionStatus.RUNNING && now >= session.endEpochMillis) return false
        if (eventPackage !in session.blockedPackages) return false
        if (eventPackage == lastRedirectPackage && now - lastRedirectAt < cooldownMillis) return false
        return true
    }
}
