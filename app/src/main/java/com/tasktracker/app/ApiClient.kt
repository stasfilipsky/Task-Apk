package com.tasktracker.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object ApiClient {
    suspend fun post(apiUrl: String, token: String, action: String, payload: JSONObject = JSONObject()): JSONObject {
        return withContext(Dispatchers.IO) {
            val body = JSONObject(payload.toString()).apply {
                put("action", action)
                put("token", token)
            }
            val url = URL(apiUrl)
            val conn = (url.openConnection() as? HttpURLConnection ?: throw java.io.IOException("Invalid HTTP URL")).apply {
                requestMethod = "POST"
                instanceFollowRedirects = true
                doOutput = true
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            }
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val errText = try {
                        conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }?.take(160).orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    throw Exception(if (errText.isNotBlank()) "HTTP $code: $errText" else "HTTP $code")
                }
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(text)
                if (!json.optBoolean("ok", false)) {
                    throw Exception(json.optString("error", "API error"))
                }
                json
            } finally {
                conn.disconnect()
            }
        }
    }
}
