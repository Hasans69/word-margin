package com.wordmargin.app

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Word(val w: String, val bn: String, val en: String, val ctx: String)
data class PageWords(val page: Int?, val words: List<Word>)

class ApiException(message: String) : Exception(message)

fun buildPrompt(level: Level, book: String, known: List<String>): String {
    val bookPart = if (book.isNotBlank()) " from \"$book\"" else ""
    val skip = if (known.isNotEmpty()) "Do NOT include these words, already found: ${known.joinToString(", ")}\n" else ""
    return """
You help a Bengali-speaking reader learn English vocabulary from novels.
The image is a photo of one or two printed book pages$bookPart.
1. Read the page text. Find the printed page number of each page if visible.
2. Pick the words and short phrases (phrasal verbs, idioms, unusual uses like "worried it") that ${level.reader} may not know. Follow reading order. Usually 8-25 items per page.
3. For each give:
 - "w": the word or phrase as it appears in the text (lowercase unless a proper noun)
 - "bn": a short Bengali meaning that fits THIS context (1-5 words, natural Bengali; two meanings may be separated by a comma)
 - "en": a very short simple English meaning
 - "ctx": the few words around it from the page, at most 12 words
${skip}Reply with JSON only, no prose, in this shape:
{"pages":[{"page":489,"words":[{"w":"baying","bn":"কুকুরের গলা ছেড়ে ডাকা","en":"loud howling of dogs","ctx":"the baying of the hounds"}]}]}
Use "page": null when no number is visible.
""".trim()
}

object AiApi {
    suspend fun extract(provider: Provider, apiKey: String, model: String, jpeg: ByteArray, prompt: String): List<PageWords> =
        parse(ask(provider, apiKey, model, jpeg, prompt))

    suspend fun lookup(provider: Provider, apiKey: String, model: String, query: String): DictEntry =
        parseEntry(ask(provider, apiKey, model, null, dictionaryPrompt(query)))

    /** Sends a prompt (with an optional photo) and returns the model's text reply. */
    private suspend fun ask(provider: Provider, apiKey: String, model: String, jpeg: ByteArray?, prompt: String): String =
        when (provider) {
            Provider.CLAUDE -> claude(apiKey, model, jpeg, prompt)
            Provider.OPENAI -> openAiCompatible(
                "https://api.openai.com/v1/chat/completions", "ChatGPT", apiKey, model, jpeg, prompt,
                tokenField = "max_completion_tokens", maxTokens = 16000
            )
            Provider.DEEPSEEK -> openAiCompatible(
                "https://api.deepseek.com/chat/completions", "DeepSeek", apiKey, model, jpeg, prompt,
                tokenField = "max_tokens", maxTokens = 8000
            )
        }

    private fun httpError(code: Int, raw: String, name: String): ApiException {
        val msg = runCatching { JSONObject(raw).getJSONObject("error").getString("message") }
            .getOrDefault(raw.take(200))
        return ApiException(
            when (code) {
                401 -> "Your $name API key is wrong or was deleted. Check it in Settings."
                402 -> "Your $name account is out of credit. Add some on their website."
                403 -> "$name refused the request: $msg"
                404 -> "$name doesn't know that model name. Check it in Settings. ($msg)"
                429 -> "$name: too many requests or no credit left. $msg"
                500, 502, 503, 529 -> "$name is busy. Try again in a moment."
                else -> "$name error $code: $msg"
            }
        )
    }

    private suspend fun openAiCompatible(
        url: String, name: String, apiKey: String, model: String, jpeg: ByteArray?, prompt: String,
        tokenField: String, maxTokens: Int,
    ): String = withContext(Dispatchers.IO) {
        val content = JSONArray()
        if (jpeg != null) {
            val dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(jpeg, Base64.NO_WRAP)
            content.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", dataUrl)))
        }
        content.put(JSONObject().put("type", "text").put("text", prompt))
        val body = JSONObject()
            .put("model", model)
            .put(tokenField, maxTokens)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 30_000
            readTimeout = 180_000
            setRequestProperty("content-type", "application/json")
            setRequestProperty("authorization", "Bearer $apiKey")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw httpError(code, raw, name)
            val choice = JSONObject(raw).getJSONArray("choices").getJSONObject(0)
            val text = choice.getJSONObject("message").optString("content")
            if (text.isBlank()) throw ApiException("$name sent an empty reply. Try again.")
            text
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun claude(apiKey: String, model: String, jpeg: ByteArray?, prompt: String): String =
        withContext(Dispatchers.IO) {
            val parts = JSONArray()
            if (jpeg != null) {
                parts.put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source", JSONObject()
                                .put("type", "base64")
                                .put("media_type", "image/jpeg")
                                .put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP))
                        )
                )
            }
            parts.put(JSONObject().put("type", "text").put("text", prompt))
            val body = JSONObject()
                .put("model", model)
                .put("max_tokens", 4096)
                .put(
                    "messages", JSONArray().put(
                        JSONObject().put("role", "user").put("content", parts)
                    )
                )

            val conn = (URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 30_000
                readTimeout = 120_000
                setRequestProperty("content-type", "application/json")
                setRequestProperty("x-api-key", apiKey)
                setRequestProperty("anthropic-version", "2023-06-01")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (code !in 200..299) throw httpError(code, raw, "Claude")
                val content = JSONObject(raw).getJSONArray("content")
                val sb = StringBuilder()
                for (i in 0 until content.length()) {
                    val c = content.getJSONObject(i)
                    if (c.optString("type") == "text") sb.append(c.optString("text"))
                }
                sb.toString()
            } finally {
                conn.disconnect()
            }
        }

    fun parse(reply: String): List<PageWords> {
        val s = reply.replace("```json", "").replace("```", "")
        val a = s.indexOf('{')
        val b = s.lastIndexOf('}')
        if (a < 0 || b <= a) throw ApiException("Couldn't understand the reply. Try the photo again.")
        val root = try {
            JSONObject(s.substring(a, b + 1))
        } catch (e: Exception) {
            throw ApiException("Couldn't understand the reply. Try the photo again.")
        }
        val pages = root.optJSONArray("pages") ?: JSONArray().put(root)
        val out = mutableListOf<PageWords>()
        for (i in 0 until pages.length()) {
            val p = pages.optJSONObject(i) ?: continue
            val page = if (p.isNull("page")) null else p.optInt("page", -1).takeIf { it > 0 }
            val arr = p.optJSONArray("words") ?: JSONArray()
            val words = mutableListOf<Word>()
            for (j in 0 until arr.length()) {
                val w = arr.optJSONObject(j) ?: continue
                val word = w.optString("w").trim()
                val bn = w.optString("bn").trim()
                if (word.isEmpty() || bn.isEmpty()) continue
                words += Word(word, bn, w.optString("en").trim(), w.optString("ctx").trim())
            }
            out += PageWords(page, words)
        }
        return out
    }
}
