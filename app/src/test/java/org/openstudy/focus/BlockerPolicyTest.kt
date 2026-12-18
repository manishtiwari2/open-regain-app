package org.openstudy.focus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstudy.focus.domain.BlockerPolicy
import org.openstudy.focus.domain.SessionSnapshot
import org.openstudy.focus.domain.SessionStatus

/** Blocker policy decisions used by the Accessibility Service. */
class BlockerPolicyTest {

    private val ownPackage = "org.openstudy.focus"
    private val blockedApp = "com.example.social"
    private val otherApp = "com.example.games"

    private val now = 1_000_000L

    private fun activeSnapshot(
        status: SessionStatus = SessionStatus.RUNNING,
        blocked: Set<String> = setOf(blockedApp),
        endEpoch: Long = now + 600_000L,
        exitCountdownEndAt: Long = 0L,
    ) = SessionSnapshot(
        sessionId = now,
        status = status,
        startedAt = now - 10_000L,
        totalDurationMillis = 600_000L,
        endEpochMillis = endEpoch,
        blockedPackages = blocked,
        strict = false,
        exitCountdownEndAt = exitCountdownEndAt,
    )

    // ---- happy path -----------------------------------------------------

    @Test
    fun blocksSelectedAppDuringActiveSession() {
        assertTrue(
            BlockerPolicy.shouldRedirect(blockedApp, ownPackage, activeSnapshot(), now),
        )
    }

    @Test
    fun blocksDuringPauseSoPauseCannotBeUsedToBrowse() {
        val paused = activeSnapshot(status = SessionStatus.PAUSED, endEpoch = 0L)
        assertTrue(BlockerPolicy.shouldRedirect(blockedApp, ownPackage, paused, now))
    }

    @Test
    fun blocksDuringStrictExitCountdown() {
        val snapshot = activeSnapshot(exitCountdownEndAt = now + 30_000L)
        assertTrue(BlockerPolicy.shouldRedirect(blockedApp, ownPackage, snapshot, now))
    }

    // ---- never blocks ---------------------------------------------------

    @Test
    fun neverBlocksOwnPackage() {
        assertFalse(BlockerPolicy.shouldRedirect(ownPackage, ownPackage, activeSnapshot(), now))
    }

    @Test
    fun neverBlocksUnselectedPackages() {
        assertFalse(BlockerPolicy.shouldRedirect(otherApp, ownPackage, activeSnapshot(), now))
    }

    @Test
    fun doesNothingWithoutActiveSession() {
        assertFalse(
            BlockerPolicy.shouldRedirect(
                blockedApp, ownPackage, SessionSnapshot(status = SessionStatus.IDLE), now,
            ),
        )
        assertFalse(
            BlockerPolicy.shouldRedirect(
                blockedApp,
                ownPackage,
                SessionSnapshot(status = SessionStatus.FINISHED, blockedPackages = setOf(blockedApp)),
                now,
            ),
        )
    }

    @Test
    fun expiredRunningSessionIsNotBlockedAnymore() {
        val expired = activeSnapshot(endEpoch = now) // end time already passed
        assertFalse(BlockerPolicy.shouldRedirect(blockedApp, ownPackage, expired, now))
    }

    @Test
    fun ignoresNullAndEmptyPackageNames() {
        assertFalse(BlockerPolicy.shouldRedirect(null, ownPackage, activeSnapshot(), now))
        assertFalse(BlockerPolicy.shouldRedirect("", ownPackage, activeSnapshot(), now))
    }

    // ---- loop prevention ------------------------------------------------

    @Test
    fun cooldownPreventsRedirectLoopForSamePackage() {
        val lastRedirectAt = now - 1_000L // redirected 1s ago (cooldown 2.5s)
        assertFalse(
            BlockerPolicy.shouldRedirect(
                eventPackage = blockedApp,
                ownPackage = ownPackage,
                session = activeSnapshot(),
                now = now,
                lastRedirectAt = lastRedirectAt,
                lastRedirectPackage = blockedApp,
            ),
        )
    }

    @Test
    fun allowsRedirectAgainAfterCooldown() {
        val lastRedirectAt = now - 3_000L // 3s ago > 2.5s cooldown
        assertTrue(
            BlockerPolicy.shouldRedirect(
                eventPackage = blockedApp,
                ownPackage = ownPackage,
                session = activeSnapshot(),
                now = now,
                lastRedirectAt = lastRedirectAt,
                lastRedirectPackage = blockedApp,
            ),
        )
    }

    @Test
    fun cooldownDoesNotBlockADifferentPackage() {
        assertTrue(
            BlockerPolicy.shouldRedirect(
                eventPackage = blockedApp,
                ownPackage = ownPackage,
                session = activeSnapshot(blocked = setOf(blockedApp, otherApp)),
                now = now,
                lastRedirectAt = now - 500L,
                lastRedirectPackage = otherApp,
            ),
        )
    }
}
