package com.ritikqrscanner.app.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import org.json.JSONObject

internal data class BrandKit(
    val foreground: Int,
    val background: Int,
    val rounded: Boolean,
    val corners: Boolean,
    val correction: String,
    val logo: Bitmap?
) {
    fun save(context: Context) {
        val data = JSONObject().put("foreground", foreground).put("background", background)
            .put("rounded", rounded).put("corners", corners).put("correction", correction)
        logo?.let {
            val output = ByteArrayOutputStream()
            check(it.compress(Bitmap.CompressFormat.PNG, 100, output))
            data.put("logo", Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
        }
        preferences(context).edit().putString("kit", data.toString()).apply()
    }

    companion object {
        private fun preferences(context: Context) = context.getSharedPreferences("qr_brand", Context.MODE_PRIVATE)

        fun load(context: Context): BrandKit? = runCatching {
            val json = JSONObject(preferences(context).getString("kit", null) ?: return null)
            val bytes = json.optString("logo").takeIf(String::isNotEmpty)?.let { Base64.decode(it, Base64.NO_WRAP) }
            BrandKit(json.getInt("foreground"), json.getInt("background"), json.getBoolean("rounded"),
                json.getBoolean("corners"), json.getString("correction"),
                bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) })
        }.getOrNull()

        fun clear(context: Context) = preferences(context).edit().remove("kit").apply()
    }
}
