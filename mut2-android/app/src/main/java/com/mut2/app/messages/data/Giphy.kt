package com.mut2.app.messages.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GifItem(val id: String, val preview: String, val full: String)

object GiphyRepository {
    // Same key already used in the project. Move it to BuildConfig later.
    private const val KEY = "RTUwFs8WOiFqRq0K9UBkWS0OlUy3tVza"
    private const val BASE = "https://api.giphy.com/v1/gifs"

    suspend fun search(query: String, offset: Int = 0): List<GifItem> = withContext(Dispatchers.IO) {
        val endpoint = if (query.isBlank()) "$BASE/trending" else "$BASE/search"
        val url = buildString {
            append(endpoint).append("?api_key=").append(KEY)
            append("&limit=24&offset=").append(offset).append("&rating=pg-13")
            if (query.isNotBlank()) append("&q=").append(URLEncoder.encode(query, "UTF-8"))
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("GIPHY HTTP $code")
            val data = JSONObject(body).getJSONArray("data")
            List(data.length()) { i ->
                val o = data.getJSONObject(i)
                val images = o.getJSONObject("images")
                GifItem(
                    id = o.getString("id"),
                    preview = images.getJSONObject("fixed_width_small").getString("url"),
                    full = images.getJSONObject("fixed_width").getString("url"),
                )
            }
        } finally {
            conn.disconnect()
        }
    }
}
