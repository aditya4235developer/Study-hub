package com.focusshield.studyhub

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

object ContentStore {
    private const val PREFS = "study_content"
    private const val CACHE_KEY = "json"
    private const val URL_KEY = "raw_url"
    private val gson = Gson()
    private val client = OkHttpClient()

    fun load(context: Context): JsonObject {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cached = prefs.getString(CACHE_KEY, null)
        if (!cached.isNullOrBlank()) {
            return runCatching { gson.fromJson(cached, JsonObject::class.java) }.getOrNull()
                ?: bundled(context)
        }
        return bundled(context)
    }

    fun rawUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(URL_KEY, DEFAULT_RAW_URL) ?: DEFAULT_RAW_URL

    fun saveRawUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(URL_KEY, url.trim()).apply()
    }

    fun save(context: Context, content: JsonObject) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(CACHE_KEY, gson.toJson(content)).apply()
    }

    fun refresh(context: Context, url: String): JsonObject {
        require(url.startsWith("https://")) { "Enter a valid HTTPS GitHub Raw URL." }
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Content refresh failed (HTTP ${response.code}).")
            val body = response.body?.string() ?: error("The server returned an empty response.")
            val parsed = gson.fromJson(body, JsonObject::class.java)
                ?: error("The downloaded content is not valid JSON.")
            save(context, parsed)
            saveRawUrl(context, url)
            return parsed
        }
    }

    fun bundled(context: Context): JsonObject =
        context.assets.open("study_content.json").bufferedReader().use {
            gson.fromJson(it, JsonObject::class.java)
        }

    const val DEFAULT_RAW_URL =
        "https://raw.githubusercontent.com/OWNER/REPOSITORY/main/study_content.json"
}
