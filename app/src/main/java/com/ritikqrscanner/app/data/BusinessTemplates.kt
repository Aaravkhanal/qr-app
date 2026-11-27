package com.ritikqrscanner.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class BusinessTemplate(val name: String, val type: String, val values: List<String>)

internal class BusinessTemplates(context: Context) {
    private val preferences = context.getSharedPreferences("business_templates", Context.MODE_PRIVATE)

    fun read(): List<BusinessTemplate> = runCatching {
        val entries = JSONArray(preferences.getString("items", "[]"))
        List(entries.length()) { index ->
            val entry = entries.getJSONObject(index)
            val values = entry.getJSONArray("values")
            BusinessTemplate(entry.getString("name"), entry.getString("type"),
                List(values.length()) { values.getString(it) })
        }
    }.getOrDefault(emptyList())

    fun write(templates: List<BusinessTemplate>) {
        val entries = JSONArray()
        templates.forEach { template ->
            entries.put(JSONObject().put("name", template.name).put("type", template.type)
                .put("values", JSONArray(template.values)))
        }
        preferences.edit().putString("items", entries.toString()).apply()
    }
}
