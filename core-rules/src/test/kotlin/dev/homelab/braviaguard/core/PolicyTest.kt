package dev.homelab.braviaguard.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The exemption side of a policy: which packages the rules refuse to block whatever else
 * they are told, and how the screensaver among them is found on a real television.
 *
 * Three of these fail against the code as it stood on 2026-12-20, when the Google TV
 * screensaver was blocked 93 seconds apart all night with the panel dark. The other five
 * cover [Policy.screensaverPackagesFrom], which was not there to fail.
 */
class PolicyTest {

    private val engine = engine()
    private val tuesdayEvening = at("2026-11-03T20:00")

    // ---------- the hint list ----------

    @Test
    fun `the screensaver is among the system exempt hints`() {
        assertTrue(SCREENSAVER in Policy.SYSTEM_EXEMPT_HINTS)
    }

    @Test
    fun `a screensaver in the hints is allowed by an empty allowlist`() {
        val policy = ENFORCING.copy(
            exemptPackages = Policy.SYSTEM_EXEMPT_HINTS,
            listMode = ListMode.ALLOWLIST,
            allowlist = emptySet(),
        )
        val decision = engine.evaluate(
            packageName = SCREENSAVER,
            policy = policy,
            usage = usage("2026-11-03"),
            now = tuesdayEvening,
        )
        assertEquals(Decision.Allow(AllowReason.EXEMPT), decision)
    }

    @Test
    fun `an exempt screensaver does not eat the daily budget`() {
        val policy = ENFORCING.copy(exemptPackages = Policy.SYSTEM_EXEMPT_HINTS)
        // Nine hours of overnight dreaming, and twenty minutes someone actually watched.
        val snapshot = usage("2026-11-03", mapOf(SCREENSAVER to 9 * 60, NETFLIX to 20))
        assertEquals(20 * 60L, snapshot.todayCountableSeconds(policy.exemptPackages))
    }

    // ---------- reading the setting ----------

    @Test
    fun `a flattened component yields its package`() {
        assertEquals(
            setOf("com.google.android.apps.tv.dreamx"),
            Policy.screensaverPackagesFrom("com.google.android.apps.tv.dreamx/.service.Backdrop"),
        )
    }

    @Test
    fun `every package in a comma separated list is read`() {
        assertEquals(
            setOf("com.one.dream", "com.two.dream"),
            Policy.screensaverPackagesFrom("com.one.dream/.A,com.two.dream/.B"),
        )
    }

    @Test
    fun `a bare package with no class is taken as it stands`() {
        assertEquals(setOf("com.bare.dream"), Policy.screensaverPackagesFrom("com.bare.dream"))
    }

    @Test
    fun `an unset or empty setting yields nothing`() {
        assertEquals(emptySet<String>(), Policy.screensaverPackagesFrom(null))
        assertEquals(emptySet<String>(), Policy.screensaverPackagesFrom(""))
        assertEquals(emptySet<String>(), Policy.screensaverPackagesFrom("   "))
    }

    @Test
    fun `blank entries and a trailing separator are dropped`() {
        assertEquals(
            setOf("com.one.dream"),
            Policy.screensaverPackagesFrom(" com.one.dream/.A , , "),
        )
    }
}
