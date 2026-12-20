package dev.homelab.braviaguard.usage

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import dev.homelab.braviaguard.core.Policy
import java.util.concurrent.ConcurrentHashMap

data class AppEntry(val packageName: String, val label: String)

/**
 * Package name -> something a parent will recognise on screen.
 * Lookups happen on the accessibility event path, so results are cached.
 */
class AppCatalog(context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val contentResolver = context.contentResolver
    private val labels = ConcurrentHashMap<String, String>()

    fun label(packageName: String): String = labels.getOrPut(packageName) {
        runCatching {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(packageName, 0),
            ).toString()
        }.getOrDefault(packageName)
    }

    /** Everything a child can actually start from the TV home screen. */
    fun launchableApps(): List<AppEntry> {
        val seen = linkedMapOf<String, AppEntry>()
        listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER).forEach { category ->
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            packageManager.queryIntentActivities(intent, 0).forEach { resolved ->
                val pkg = resolved.activityInfo.packageName
                if (pkg !in seen) {
                    val label = resolved.loadLabel(packageManager).toString()
                    labels[pkg] = label
                    seen[pkg] = AppEntry(pkg, label)
                }
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    /** The home screen package, which must never be blocked or there is nowhere to land. */
    fun launcherPackage(): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
    }

    /**
     * The configured screensaver's package, which must never be blocked either —
     * [Policy.screensaverPackagesFrom] says why that is a loop rather than a nuisance.
     *
     * Asked of the setting rather than assumed, the same way [launcherPackage] resolves
     * the home screen instead of trusting the name in the hint list. Google TV's dream is
     * in that list, but a television set to any other one would be straight back in the
     * loop, and this reads whichever is actually configured.
     *
     * `SCREENSAVER_COMPONENTS` is `@hide` in the public SDK, so the key is spelled out.
     * Nothing breaks if a future release renames it: the read returns null, and the hint
     * list still covers the common case.
     *
     * Read once, when the exempt set is built, exactly as the launcher is. Picking a
     * different screensaver therefore takes effect on the next restart of this app rather
     * than at once — acceptable because the hint list already holds the one a Google TV
     * ships with, and because nobody changes their screensaver to escape a block.
     */
    fun screensaverPackages(): Set<String> = runCatching {
        Policy.screensaverPackagesFrom(
            Settings.Secure.getString(contentResolver, "screensaver_components"),
        )
    }.getOrDefault(emptySet())
}
