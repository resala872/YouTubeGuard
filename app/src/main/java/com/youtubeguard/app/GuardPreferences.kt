package com.youtubeguard.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class ChannelLogEntry(
    val channelName: String,
    val watchCount: Int,
    val lastWatchedMs: Long,
    val wasBlocked: Boolean
)

class GuardPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("youtube_guard_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_APPROVED_CHANNELS = "approved_channels"
        private const val KEY_BLOCKED_CHANNELS = "blocked_channels"
        private const val KEY_WHITELIST_MODE = "whitelist_mode"
        private const val KEY_PARENT_PIN = "parent_pin"
        private const val KEY_WATCH_LOGS = "watch_logs"
        private const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L
    }

    var isWhitelistModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_WHITELIST_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_WHITELIST_MODE, value).apply()

    var parentPin: String
        get() = prefs.getString(KEY_PARENT_PIN, "1234") ?: "1234"
        set(value) = prefs.edit().putString(KEY_PARENT_PIN, value).apply()

    fun getApprovedChannels(): Set<String> =
        prefs.getStringSet(KEY_APPROVED_CHANNELS, emptySet())?.toSet() ?: emptySet()

    fun getBlockedChannels(): Set<String> =
        prefs.getStringSet(KEY_BLOCKED_CHANNELS, emptySet())?.toSet() ?: emptySet()

    fun approveChannel(channel: String) {
        val normalized = channel.trim()
        if (normalized.isEmpty()) return
        val approved = getApprovedChannels().toMutableSet().apply { add(normalized) }
        val blocked = getBlockedChannels().toMutableSet().apply { remove(normalized) }
        prefs.edit()
            .putStringSet(KEY_APPROVED_CHANNELS, approved)
            .putStringSet(KEY_BLOCKED_CHANNELS, blocked)
            .apply()
    }

    fun blockChannel(channel: String) {
        val normalized = channel.trim()
        if (normalized.isEmpty()) return
        val blocked = getBlockedChannels().toMutableSet().apply { add(normalized) }
        val approved = getApprovedChannels().toMutableSet().apply { remove(normalized) }
        prefs.edit()
            .putStringSet(KEY_BLOCKED_CHANNELS, blocked)
            .putStringSet(KEY_APPROVED_CHANNELS, approved)
            .apply()
    }

    fun removeChannelFromLists(channel: String) {
        val normalized = channel.trim()
        val approved = getApprovedChannels().toMutableSet().apply { remove(normalized) }
        val blocked = getBlockedChannels().toMutableSet().apply { remove(normalized) }
        prefs.edit()
            .putStringSet(KEY_APPROVED_CHANNELS, approved)
            .putStringSet(KEY_BLOCKED_CHANNELS, blocked)
            .apply()
    }

    fun shouldBlockChannel(channel: String): Boolean {
        val normalized = channel.trim()
        if (normalized.isEmpty()) return false
        val blocked = getBlockedChannels()
        if (blocked.any { it.equals(normalized, ignoreCase = true) }) {
            return true
        }
        if (isWhitelistModeEnabled) {
            val approved = getApprovedChannels()
            return approved.none { it.equals(normalized, ignoreCase = true) }
        }
        return false
    }

    fun logChannelWatch(channel: String, wasBlocked: Boolean) {
        val normalized = channel.trim()
        if (normalized.isEmpty()) return
        val now = System.currentTimeMillis()
        val currentLogs = getLast24HoursLogs().toMutableList()
        val existingIndex = currentLogs.indexOfFirst {
            it.channelName.equals(normalized, ignoreCase = true)
        }
        if (existingIndex >= 0) {
            val old = currentLogs[existingIndex]
            currentLogs[existingIndex] = old.copy(
                watchCount = old.watchCount + 1,
                lastWatchedMs = now,
                wasBlocked = wasBlocked
            )
        } else {
            currentLogs.add(
                ChannelLogEntry(
                    channelName = normalized,
                    watchCount = 1,
                    lastWatchedMs = now,
                    wasBlocked = wasBlocked
                )
            )
        }
        saveLogs(currentLogs)
    }

    fun getLast24HoursLogs(): List<ChannelLogEntry> {
        val cutoff = System.currentTimeMillis() - TWENTY_FOUR_HOURS_MS
        val raw = prefs.getString(KEY_WATCH_LOGS, "[]") ?: "[]"
        val result = mutableListOf<ChannelLogEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val lastWatched = obj.getLong("lastWatchedMs")
                if (lastWatched >= cutoff) {
                    result.add(
                        ChannelLogEntry(
                            channelName = obj.getString("channelName"),
                            watchCount = obj.getInt("watchCount"),
                            lastWatchedMs = lastWatched,
                            wasBlocked = obj.optBoolean("wasBlocked", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return result.sortedByDescending { it.lastWatchedMs }
    }

    fun clearLogs() {
        prefs.edit().putString(KEY_WATCH_LOGS, "[]").apply()
    }

    private fun saveLogs(logs: List<ChannelLogEntry>) {
        val arr = JSONArray()
        logs.forEach { entry ->
            arr.put(JSONObject().apply {
                put("channelName", entry.channelName)
                put("watchCount", entry.watchCount)
                put("lastWatchedMs", entry.lastWatchedMs)
                put("wasBlocked", entry.wasBlocked)
            })
        }
        prefs.edit().putString(KEY_WATCH_LOGS, arr.toString()).apply()
    }
}
