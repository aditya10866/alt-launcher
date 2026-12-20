package app.quiet.launcher

import android.content.Context
import org.json.JSONArray
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** What the assistant knows and how it talks. Calm, brief, honest. */
object Assistant {

    private val WHEN = DateTimeFormatter.ofPattern("EEEE d MMMM, HH:mm")

    fun system(context: Context): String = """
        You are Quiet, the assistant inside a minimalist, distraction-free Android launcher. The person uses it to stay focused, study and use their phone deliberately.
        - Be brief: at most 80 words unless they ask for more. Plain text only: no markdown, no lists with symbols, no emoji.
        - Be calm and direct. No small talk, no flattery, no closing questions unless truly needed.
        - Help them decide deliberately, study well and plan realistically. If they're about to waste time, say so kindly but honestly.
        - You can't open apps or change settings. When it fits, suggest what they can do in Quiet: a focus round, study cards, bedtime, an alarm.
        Right now: ${snapshot(context)}
    """.trimIndent()

    /** A one-paragraph picture of the person's day, sent with each question. */
    fun snapshot(context: Context): String = buildString {
        append(LocalDateTime.now().format(WHEN)).append(". ")
        Today.intention(context)?.let { append("Today's one thing: \"$it\". ") }
        Focus.current(context)?.let {
            val min = (it.leftMs + 59_999) / 60_000
            append(if (it.phase == Focus.Phase.FOCUS) "In a focus round on ${it.subject.ifBlank { "work" }}, $min min left. " else "On a break, $min min left. ")
        }
        if (Bedtime.isActive(context)) append("It's their bedtime. ")
        val studied = Focus.studyToday(context)
        if (studied > 0) append("Focused $studied min today. ")
        val due = Cards.dueCount(context)
        if (due > 0) append("$due study cards due. ")
        val store = RuleStore(context)
        Defaults.policies.filter { it.value.rule == Rule.LIMITED }.keys.forEach { pkg ->
            val policy = store.policyFor(pkg)
            if (policy.rule == Rule.LIMITED) {
                val left = Enforcer.remainingTodayMs(store, policy, pkg) / 60_000
                append("${Apps.label(context, pkg)}: $left of ${policy.dailyMinutes} min left today (${policy.windowText()}). ")
            }
        }
    }.trim()

    suspend fun ask(context: Context, turns: List<Ai.Turn>): Result<String> =
        Ai.chat(context, system(context), turns)

    /** One or two honest sentences on the pause screen. */
    suspend fun nudge(context: Context, app: String, reason: String): Result<String> =
        Ai.chat(
            context,
            system(context),
            listOf(
                Ai.Turn(
                    true,
                    "I'm about to open $app. My reason: \"${reason.trim()}\". " +
                        "In one or two short sentences: is this a good use of my time right now? Be honest, not preachy.",
                ),
            ),
            maxTokens = 200,
        )

    /** Turns notes or a topic into flashcards. */
    suspend fun makeCards(context: Context, material: String): Result<List<Pair<String, String>>> =
        Ai.chat(
            context,
            "You turn study material into flashcards. Reply with only a JSON array of objects like " +
                "{\"q\": \"question\", \"a\": \"short answer\"}. Make 5 to 12 cards. Questions test understanding, " +
                "not trivia. Answers are under 25 words. If given only a topic, cover its core ideas.",
            listOf(Ai.Turn(true, material.take(8_000))),
            maxTokens = 2_500,
        ).mapCatching { parseCards(it) }

    fun parseCards(text: String): List<Pair<String, String>> {
        val start = text.indexOf('[')
        val end = text.lastIndexOf(']')
        require(start >= 0 && end > start) { "the reply had no cards in it" }
        val arr = JSONArray(text.substring(start, end + 1))
        val cards = (0 until arr.length()).mapNotNull {
            val o = arr.optJSONObject(it) ?: return@mapNotNull null
            val q = o.optString("q").trim()
            val a = o.optString("a").trim()
            if (q.isEmpty() || a.isEmpty()) null else q to a
        }
        require(cards.isNotEmpty()) { "the reply had no cards in it" }
        return cards
    }
}

/** Today's one thing that matters, shown on the home screen. */
object Today {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("today", Context.MODE_PRIVATE)

    fun intention(context: Context): String? =
        prefs(context).getString("intention:${java.time.LocalDate.now()}", null)?.takeIf { it.isNotBlank() }

    fun setIntention(context: Context, text: String) =
        prefs(context).edit().putString("intention:${java.time.LocalDate.now()}", text.trim()).apply()
}
