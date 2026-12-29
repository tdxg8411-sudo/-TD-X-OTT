package com.tdx.ai

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object AiClient {
    fun send(message: String, onResult: (Result<String>) -> Unit) {
        val endpoint = BuildConfig.AI_API_URL.trim()
        if (endpoint.isBlank()) {
            onResult(Result.failure(IllegalStateException("AI backend URL abhi configure nahi hua. Backend deploy karne ke baad AI_API_URL set karna hoga.")))
            return
        }
        Thread {
            val result = runCatching {
                val connection = (URL(endpoint.trimEnd('/') + "/chat").openConnection() as HttpURLConnection)
                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 60000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use {
                    it.write(JSONObject().put("message", message).toString().toByteArray(Charsets.UTF_8))
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(response)
                if (code !in 200..299) throw IllegalStateException(json.optString("error", "AI service error ($code)"))
                json.optString("reply").takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("AI ka jawab khali mila.")
            }
            Handler(Looper.getMainLooper()).post { onResult(result) }
        }.start()
    }
}
