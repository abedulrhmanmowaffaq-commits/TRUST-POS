package com.example.model

import android.content.Context
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

object AppTranslations {
    private val EN = AppStrings()
    private val cache = ConcurrentHashMap<String, AppStrings>().apply {
        put("en", EN)
    }

    @Volatile
    private var rootJson: JSONObject? = null

    private fun ensureJson(context: Context): JSONObject? {
        rootJson?.let { return it }
        return synchronized(this) {
            rootJson ?: runCatching {
                val text = context.assets.open("translations.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                JSONObject(text).also { rootJson = it }
            }.getOrNull()
        }
    }

    fun forCode(context: Context, code: String): AppStrings {
        val norm = WorldLanguages.normalizeCode(code)
        cache[norm]?.let { return it }
        val json = ensureJson(context)?.optJSONObject(norm) ?: return EN
        val resolved = parseAppStrings(json)
        cache[norm] = resolved
        return resolved
    }

    private fun parseAppStrings(j: JSONObject): AppStrings {
        val defaults = AppStrings.DEFAULTS
        val map = HashMap<String, String>(defaults.size)
        for ((key, fallback) in defaults) {
            val value = j.optString(key, fallback)
            map[key] = value.ifBlank { fallback }
        }
        return AppStrings.fromMap(map)
    }
}
