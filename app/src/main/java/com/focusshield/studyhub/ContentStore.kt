package com.focusshield.studyhub

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonArray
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
                ?.let { normalize(it, bundled(context)) } ?: bundled(context)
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
        require(url.startsWith("https://")) { "Enter a valid HTTPS GitHub Raw URL: $url" }
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body?.string() ?: error("The server returned an empty response.")
                val parsed = gson.fromJson(body, JsonObject::class.java)
                    ?: error("The downloaded content is not valid JSON.")
                val normalized = normalize(parsed, bundled(context))
                save(context, normalized)
                saveRawUrl(context, url)
                return normalized
            }
        } catch (failure: Exception) {
            throw IllegalStateException(
                "Content refresh failed at $url: ${failure.message ?: failure.javaClass.simpleName}",
                failure
            )
        }
    }

    fun bundled(context: Context): JsonObject =
        context.assets.open("study_content.json").bufferedReader().use {
            normalize(gson.fromJson(it, JsonObject::class.java), null)
        }

    private fun normalize(content: JsonObject, fallback: JsonObject?): JsonObject {
        if (fallback == null) return content
        val fallbacks = fallback.getAsJsonArray("classes") ?: return content
        val classes = content.getAsJsonArray("classes") ?: JsonArray().also { content.add("classes", it) }
        fallbacks.forEach classLoop@ { defaultClassElement ->
            val defaultClass = defaultClassElement.asJsonObject
            val classId = defaultClass.get("id")?.asString ?: return@classLoop
            val currentClass = classes.firstOrNull {
                it.asJsonObject.get("id")?.asString == classId
            }?.asJsonObject ?: run {
                val copy = defaultClass.deepCopy()
                classes.add(copy)
                copy
            }
            if (classId !in setOf("class_6", "class_7", "class_8", "class_9", "class_10")) return@classLoop
            val subjects = currentClass.getAsJsonArray("subjects")
                ?: JsonArray().also { currentClass.add("subjects", it) }
            val existingNames = subjects.mapNotNull { runCatching { it.asJsonObject.get("name")?.asString }.getOrNull() }
            defaultClass.getAsJsonArray("subjects")?.forEach subjectLoop@ { defaultSubject ->
                val defaultName = defaultSubject.asJsonObject.get("name")?.asString ?: return@subjectLoop
                if (defaultName !in existingNames) subjects.add(defaultSubject.deepCopy())
            }
        }
        return content
    }

    const val DEFAULT_RAW_URL =
        "https://raw.githubusercontent.com/aditya4235developer/Study-hub/main/study_content.json"
}
