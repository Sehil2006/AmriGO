package dev.aums.blink.ui

import android.content.Context
import androidx.core.content.edit
import java.util.Locale

/**
 * Persists which tab-dot signal the student has already checked, per account.
 * Attendance stores the last-checked (or initial baseline) values snapshot and
 * lights only when current values differ; Marks stores the seen cache diff;
 * Sites is driven by the live incomplete-assignment keys instead.
 */
class BlinkTabDotAckStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun acknowledged(accountKey: String): Map<BlinkTab, String> {
        val prefix = prefixFor(accountKey)
        return prefs.all.mapNotNull { (key, value) ->
            if (!key.startsWith(prefix)) return@mapNotNull null
            val tabName = key.substring(prefix.length)
            val tab = BlinkTab.entries.firstOrNull { it.name == tabName }
                ?: return@mapNotNull null
            val signal = value as? String ?: return@mapNotNull null
            tab to signal
        }.toMap()
    }

    fun acknowledge(accountKey: String, tab: BlinkTab, signal: String) {
        prefs.edit {
            putString(prefixFor(accountKey) + tab.name, signal)
        }
    }

    /**
     * Replaces the stored acknowledgements for one account with the reconciled
     * set: stale Marks entries and Sites entries are dropped, while Attendance
     * keeps its baseline/last-checked snapshot until the tab is opened or the
     * cache is cleared.
     */
    fun sync(accountKey: String, acknowledged: Map<BlinkTab, String>) {
        val prefix = prefixFor(accountKey)
        prefs.edit {
            prefs.all.keys
                .filter { key -> key.startsWith(prefix) }
                .forEach { key -> remove(key) }
            acknowledged.forEach { (tab, signal) ->
                putString(prefix + tab.name, signal)
            }
        }
    }

    fun clearAll() {
        prefs.edit { clear() }
    }

    private fun prefixFor(accountKey: String): String =
        accountKey.trim().lowercase(Locale.US) + "|"

    private companion object {
        const val PREFS_NAME = "tab_dot_ack"
    }
}
