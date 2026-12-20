package app.quiet.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

/**
 * Flashcards with simple spaced repetition (Leitner boxes): a card you know
 * moves up a box and comes back later; one you miss starts over.
 */
object Cards {

    data class Card(val id: Long, val deck: String, val q: String, val a: String, val box: Int, val due: Long)

    /** Days until a card in each box comes back. */
    private val intervals = intArrayOf(0, 1, 3, 7, 16, 35)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("cards", Context.MODE_PRIVATE)

    fun all(context: Context): List<Card> {
        val arr = runCatching { JSONArray(prefs(context).getString("cards", "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Card(o.getLong("id"), o.getString("deck"), o.getString("q"), o.getString("a"), o.optInt("box"), o.optLong("due"))
        }
    }

    private fun save(context: Context, cards: List<Card>) {
        val arr = JSONArray()
        cards.forEach {
            arr.put(JSONObject().put("id", it.id).put("deck", it.deck).put("q", it.q).put("a", it.a).put("box", it.box).put("due", it.due))
        }
        prefs(context).edit().putString("cards", arr.toString()).apply()
    }

    fun add(context: Context, deck: String, pairs: List<Pair<String, String>>) {
        var id = System.currentTimeMillis()
        val now = System.currentTimeMillis()
        save(context, all(context) + pairs.map { (q, a) -> Card(id++, deck.trim().lowercase(), q, a, 0, now) })
    }

    fun decks(context: Context): List<String> = all(context).map { it.deck }.distinct().sorted()

    fun due(context: Context, deck: String? = null): List<Card> {
        val now = System.currentTimeMillis()
        return all(context).filter { (deck == null || it.deck == deck) && it.due <= now }.sortedBy { it.due }
    }

    fun dueCount(context: Context): Int = due(context).size

    fun answer(context: Context, card: Card, knew: Boolean) {
        val box = if (knew) (card.box + 1).coerceAtMost(intervals.size - 1) else 1
        val due = if (knew) {
            LocalDate.now().plusDays(intervals[box].toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } else {
            System.currentTimeMillis() + 10 * 60_000L // again in 10 minutes
        }
        save(context, all(context).map { if (it.id == card.id) it.copy(box = box, due = due) else it })
    }

    fun deleteDeck(context: Context, deck: String) = save(context, all(context).filter { it.deck != deck })
}
