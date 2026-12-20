package app.quiet.launcher

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** AI providers the assistant can use. Switch any time in settings → assistant. */
enum class Provider(val label: String, val defaultModel: String, val keyHint: String) {
    GEMINI("gemini", "gemini-2.5-flash", "from aistudio.google.com"),
    CLAUDE("claude", "claude-haiku-5-5", "from console.anthropic.com"),
    OPENAI("openai-compatible", "gpt-4.1-mini", "openai, openrouter, groq, or a local server"),
}

data class AiConfig(val provider: Provider, val model: String, val key: String, val baseUrl: String) {
    val ready: Boolean get() = key.isNotBlank() || (provider == Provider.OPENAI && "api.openai.com" !in baseUrl)
}

/**
 * A tiny client for three chat APIs. Keys stay on the phone (app-private
 * storage, excluded from backups) and are only sent to the chosen provider.
 */
object Ai {

    data class Turn(val fromUser: Boolean, val text: String)

    const val DEFAULT_OPENAI_URL = "https://api.openai.com/v1"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("ai", Context.MODE_PRIVATE)

    fun config(context: Context): AiConfig {
        val p = prefs(context)
        val provider = runCatching { Provider.valueOf(p.getString("provider", null)!!) }.getOrDefault(Provider.GEMINI)
        return AiConfig(
            provider = provider,
            model = p.getString("model:${provider.name}", null)?.takeIf { it.isNotBlank() } ?: provider.defaultModel,
            key = p.getString("key:${provider.name}", "").orEmpty(),
            baseUrl = p.getString("baseUrl", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_OPENAI_URL,
        )
    }

    fun setProvider(context: Context, provider: Provider) =
        prefs(context).edit().putString("provider", provider.name).apply()

    fun setModel(context: Context, provider: Provider, model: String) =
        prefs(context).edit().putString("model:${provider.name}", model.trim()).apply()

    fun setKey(context: Context, provider: Provider, key: String) =
        prefs(context).edit().putString("key:${provider.name}", key.trim()).apply()

    fun setBaseUrl(context: Context, url: String) =
        prefs(context).edit().putString("baseUrl", url.trim()).apply()

    /** Short AI notes on the pause screen. */
    fun nudgesOn(context: Context): Boolean = prefs(context).getBoolean("nudges", true)

    fun setNudges(context: Context, on: Boolean) = prefs(context).edit().putBoolean("nudges", on).apply()

    /** Sends a conversation (starting with the user) and returns the reply text. */
    suspend fun chat(context: Context, system: String, turns: List<Turn>, maxTokens: Int = 800): Result<String> {
        val cfg = config(context)
        if (!cfg.ready) return Result.failure(IOException("no api key yet. add one in settings → assistant."))
        return withContext(Dispatchers.IO) {
            runCatching {
                when (cfg.provider) {
                    Provider.GEMINI -> gemini(cfg, system, turns, maxTokens)
                    Provider.CLAUDE -> claude(cfg, system, turns, maxTokens)
                    Provider.OPENAI -> openAi(cfg, system, turns)
                }.trim().ifEmpty { throw IOException("empty reply") }
            }
        }
    }

    private fun gemini(cfg: AiConfig, system: String, turns: List<Turn>, maxTokens: Int): String {
        val contents = JSONArray()
        turns.forEach {
            contents.put(
                JSONObject()
                    .put("role", if (it.fromUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", it.text))),
            )
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            // Room for "thinking" models: brevity comes from the prompt.
            .put("generationConfig", JSONObject().put("maxOutputTokens", maxOf(maxTokens, 2048)))
        val res = post(
            "https://generativelanguage.googleapis.com/v1beta/models/${cfg.model}:generateContent",
            mapOf("x-goog-api-key" to cfg.key),
            body,
        )
        val parts = res.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        return (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
    }

    private fun claude(cfg: AiConfig, system: String, turns: List<Turn>, maxTokens: Int): String {
        val messages = JSONArray()
        turns.forEach {
            messages.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text))
        }
        val body = JSONObject()
            .put("model", cfg.model)
            .put("max_tokens", maxTokens)
            .put("system", system)
            .put("messages", messages)
        val res = post(
            "https://api.anthropic.com/v1/messages",
            mapOf("x-api-key" to cfg.key, "anthropic-version" to "2023-06-01"),
            body,
        )
        val content = res.getJSONArray("content")
        return (0 until content.length())
            .map { content.getJSONObject(it) }
            .filter { it.optString("type") == "text" }
            .joinToString("") { it.optString("text") }
    }

    private fun openAi(cfg: AiConfig, system: String, turns: List<Turn>): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", system))
        turns.forEach {
            messages.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text))
        }
        val body = JSONObject().put("model", cfg.model).put("messages", messages)
        val headers = if (cfg.key.isNotBlank()) mapOf("Authorization" to "Bearer ${cfg.key}") else emptyMap()
        val res = post(cfg.baseUrl.trimEnd('/') + "/chat/completions", headers, body)
        return res.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
    }

    private fun post(url: String, headers: Map<String, String>, body: JSONObject): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        conn.setRequestProperty("content-type", "application/json")
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val message = runCatching {
                val err = JSONObject(text).opt("error")
                if (err is JSONObject) err.optString("message") else err?.toString()
            }.getOrNull()
            throw IOException("$code: ${(message ?: text).take(200)}")
        }
        return JSONObject(text)
    }
}
