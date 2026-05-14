package com.anonymous.blocksite

import android.content.Context
import org.json.JSONArray

class RuleStore(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun saveRules(hosts: List<String>) {
    val normalized = hosts.mapNotNull(::normalizeHost).distinct().sorted()
    prefs.edit().putString(KEY_RULES, JSONArray(normalized).toString()).apply()
  }

  fun getRules(): Set<String> {
    val raw = prefs.getString(KEY_RULES, "[]") ?: "[]"
    val rules = linkedSetOf<String>()
    val json = JSONArray(raw)

    for (index in 0 until json.length()) {
      normalizeHost(json.optString(index))?.let(rules::add)
    }

    return rules
  }

  fun isBlocked(host: String): Boolean {
    val normalizedHost = normalizeHost(host) ?: return false
    return getRules().any { rule ->
      normalizedHost == rule || normalizedHost.endsWith(".$rule")
    }
  }

  fun saveDebugState(state: DebugState) {
    prefs.edit()
      .putString(KEY_LAST_PACKAGE, state.packageName)
      .putString(KEY_LAST_URL, state.url)
      .putString(KEY_LAST_HOST, state.host)
      .putString(KEY_LAST_DECISION, state.decision)
      .apply()
  }

  fun getDebugState(): DebugState {
    return DebugState(
      packageName = prefs.getString(KEY_LAST_PACKAGE, null),
      url = prefs.getString(KEY_LAST_URL, null),
      host = prefs.getString(KEY_LAST_HOST, null),
      decision = prefs.getString(KEY_LAST_DECISION, null),
    )
  }

  data class DebugState(
    val packageName: String?,
    val url: String?,
    val host: String?,
    val decision: String?,
  )

  companion object {
    private const val PREFS_NAME = "blocksite_prefs"
    private const val KEY_RULES = "block_rules"
    private const val KEY_LAST_PACKAGE = "last_package"
    private const val KEY_LAST_URL = "last_url"
    private const val KEY_LAST_HOST = "last_host"
    private const val KEY_LAST_DECISION = "last_decision"

    fun normalizeHost(value: String?): String? {
      if (value.isNullOrBlank()) {
        return null
      }

      var candidate = value.trim().lowercase()
      if (!candidate.contains("://")) {
        candidate = "https://$candidate"
      }

      return try {
        val uri = android.net.Uri.parse(candidate)
        val host = (uri.host ?: candidate).removePrefix("www.")
        if (host.isBlank()) null else host
      } catch (_: Exception) {
        null
      }
    }
  }
}
