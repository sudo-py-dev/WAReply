// Stores only the user-authored settings in private app storage.
package com.wareply.app

import android.annotation.SuppressLint
import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class RuleSettings(
    val rules: List<SavedRule> = emptyList(),
    val enabled: Boolean = false,
)

internal class RuleStore(context: Context) {
    private val preferences = context.getSharedPreferences("reply_rule", Context.MODE_PRIVATE)

    fun read(): RuleSettings {
        val snapshot = preferences.all
        val encoded = snapshot["rules"] as? String
        val rules = if (encoded != null) {
            decode(encoded)
        } else {
            val pattern = snapshot["pattern"] as? String
            val reply = snapshot["reply"] as? String
            if (pattern.isNullOrBlank() || reply.isNullOrBlank()) emptyList()
            else listOf(SavedRule(pattern, reply))
        }
        return RuleSettings(rules, snapshot["enabled"] == true && rules.isNotEmpty())
    }

    private fun decode(encoded: String): List<SavedRule> = try {
        val array = JSONArray(encoded)
        buildList {
            for (index in 0 until minOf(array.length(), ReplyRule.MAX_RULES)) {
                val row = array.optJSONObject(index) ?: continue
                val audience = when (row.optString("audience")) {
                    "DIRECT" -> Audience.DIRECT
                    "NUMBER" -> Audience.NUMBER
                    "GROUP" -> Audience.GROUP
                    else -> continue
                }
                add(SavedRule(row.getString("pattern"), row.getString("reply"), audience, row.getString("target")))
            }
        }
    } catch (_: JSONException) {
        emptyList()
    }

    // The KTX helper discards the commit result needed to show a save failure.
    @SuppressLint("UseKtx")
    fun save(settings: RuleSettings): Boolean {
        val array = JSONArray()
        for (rule in settings.rules) {
            array.put(JSONObject().apply {
                put("pattern", rule.pattern)
                put("reply", rule.reply)
                put("audience", rule.audience.name)
                put("target", rule.target)
            })
        }
        return preferences.edit()
            .putString("rules", array.toString())
            .remove("pattern")
            .remove("reply")
            .putBoolean("enabled", settings.enabled)
            .commit()
    }
}
