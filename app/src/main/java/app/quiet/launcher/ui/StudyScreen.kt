package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.Cards
import kotlinx.coroutines.launch

private sealed interface StudyMode {
    data object Decks : StudyMode
    data class Review(val deck: String?) : StudyMode
    data class Add(val deck: String) : StudyMode
    data class Generate(val deck: String) : StudyMode
}

/** Flashcard decks: review what's due, add cards by hand, or have the assistant write them. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StudyScreen(
    cards: List<Cards.Card>,
    aiReady: Boolean,
    onAnswer: (Cards.Card, Boolean) -> Unit,
    onAdd: (deck: String, q: String, a: String) -> Unit,
    onGenerate: suspend (deck: String, material: String) -> Result<Int>,
    onDeleteDeck: (String) -> Unit,
    onFocus: () -> Unit,
    onClose: () -> Unit,
) {
    var mode by remember { mutableStateOf<StudyMode>(StudyMode.Decks) }
    BackHandler { if (mode == StudyMode.Decks) onClose() else mode = StudyMode.Decks }
    val now = System.currentTimeMillis()

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        when (val m = mode) {
            StudyMode.Decks -> {
                var newDeck by remember { mutableStateOf("") }
                val decks = cards.groupBy { it.deck }
                val dueAll = cards.count { it.due <= now }
                Text("study", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
                Text(if (dueAll > 0) "$dueAll cards due" else "nothing due. nice.", color = Dim, fontSize = 14.sp)
                Spacer(Modifier.height(24.dp))
                if (dueAll > 0) {
                    Text("review everything due", color = Ink, fontSize = 20.sp, modifier = Modifier.clickable { mode = StudyMode.Review(null) }.padding(vertical = 8.dp))
                }
                Text("start a focus round", color = Dim, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onFocus).padding(vertical = 8.dp))
                Spacer(Modifier.height(24.dp))
                decks.toSortedMap().forEach { (deck, list) ->
                    val due = list.count { it.due <= now }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            deck,
                            color = Ink,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Light,
                            modifier = Modifier
                                .weight(1f)
                                .combinedClickable(
                                    onClick = { mode = if (due > 0) StudyMode.Review(deck) else StudyMode.Add(deck) },
                                    onLongClick = { onDeleteDeck(deck) },
                                ),
                        )
                        Text("$due due · ${list.size}", color = Dim, fontSize = 14.sp)
                    }
                    Row {
                        Text("+ card", color = Faint, fontSize = 14.sp, modifier = Modifier.clickable { mode = StudyMode.Add(deck) }.padding(end = 20.dp, bottom = 4.dp))
                        if (aiReady) Text("+ with ai", color = Faint, fontSize = 14.sp, modifier = Modifier.clickable { mode = StudyMode.Generate(deck) }.padding(bottom = 4.dp))
                    }
                }
                Spacer(Modifier.height(24.dp))
                Input("new deck", newDeck, { newDeck = it.take(30) }, "biology, spanish…")
                if (newDeck.isNotBlank()) {
                    Row {
                        Text("add cards", color = Ink, fontSize = 17.sp, modifier = Modifier.clickable { mode = StudyMode.Add(newDeck.trim().lowercase()) }.padding(end = 24.dp, top = 8.dp))
                        if (aiReady) Text("make with ai", color = Ink, fontSize = 17.sp, modifier = Modifier.clickable { mode = StudyMode.Generate(newDeck.trim().lowercase()) }.padding(top = 8.dp))
                    }
                }
                if (decks.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("long-press a deck to delete it", color = Faint, fontSize = 12.sp)
                }
            }

            is StudyMode.Review -> {
                val queue = cards.filter { (m.deck == null || it.deck == m.deck) && it.due <= now }.sortedBy { it.due }
                val card = queue.firstOrNull()
                var revealed by remember(card?.id) { mutableStateOf(false) }
                Text(m.deck ?: "review", color = Dim, fontSize = 14.sp)
                Text("${queue.size} left", color = Faint, fontSize = 13.sp)
                Spacer(Modifier.height(40.dp))
                if (card == null) {
                    Text("done. that's everything due.", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Light)
                    Text("back", color = Dim, fontSize = 18.sp, modifier = Modifier.clickable { mode = StudyMode.Decks }.padding(vertical = 16.dp))
                } else {
                    Text(card.q, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.height(32.dp))
                    if (!revealed) {
                        Text("show answer", color = Dim, fontSize = 18.sp, modifier = Modifier.clickable { revealed = true }.padding(vertical = 12.dp))
                    } else {
                        Text(card.a, color = Dim, fontSize = 20.sp)
                        Spacer(Modifier.height(32.dp))
                        Row {
                            Text("again", color = Warn, fontSize = 20.sp, modifier = Modifier.clickable { onAnswer(card, false) }.padding(end = 48.dp, top = 12.dp, bottom = 12.dp))
                            Text("got it", color = Ink, fontSize = 20.sp, modifier = Modifier.clickable { onAnswer(card, true) }.padding(vertical = 12.dp))
                        }
                    }
                }
            }

            is StudyMode.Add -> {
                var q by remember { mutableStateOf("") }
                var a by remember { mutableStateOf("") }
                var added by remember { mutableStateOf(0) }
                Text(m.deck, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
                Text(if (added > 0) "$added added" else "add a card", color = Dim, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                Input("question", q, { q = it }, "what does mitochondria do?")
                Input("answer", a, { a = it }, "makes energy (atp) for the cell")
                Spacer(Modifier.height(16.dp))
                Row {
                    Text(
                        "add",
                        color = if (q.isNotBlank() && a.isNotBlank()) Ink else Faint,
                        fontSize = 20.sp,
                        modifier = Modifier.clickable(enabled = q.isNotBlank() && a.isNotBlank()) {
                            onAdd(m.deck, q.trim(), a.trim())
                            q = ""; a = ""; added++
                        }.padding(end = 32.dp, top = 8.dp, bottom = 8.dp),
                    )
                    Text("done", color = Dim, fontSize = 20.sp, modifier = Modifier.clickable { mode = StudyMode.Decks }.padding(vertical = 8.dp))
                }
            }

            is StudyMode.Generate -> {
                var material by remember { mutableStateOf("") }
                var status by remember { mutableStateOf<String?>(null) }
                var busy by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                Text(m.deck, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
                Text("paste notes, or just name a topic. the assistant writes cards you can review.", color = Dim, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                Input("material", material, { material = it }, "the krebs cycle", singleLine = false)
                Spacer(Modifier.height(16.dp))
                Text(
                    if (busy) "writing cards…" else "make cards",
                    color = if (material.isNotBlank() && !busy) Ink else Faint,
                    fontSize = 20.sp,
                    modifier = Modifier.clickable(enabled = material.isNotBlank() && !busy) {
                        busy = true
                        status = null
                        scope.launch {
                            status = onGenerate(m.deck, material).fold(
                                { n -> "added $n cards to ${m.deck}." },
                                { e -> "didn't work: ${e.message}" },
                            )
                            busy = false
                            if (status?.startsWith("added") == true) material = ""
                        }
                    }.padding(vertical = 8.dp),
                )
                status?.let { Text(it, color = Dim, fontSize = 14.sp) }
                Text("back", color = Dim, fontSize = 18.sp, modifier = Modifier.clickable { mode = StudyMode.Decks }.padding(vertical = 16.dp))
            }
        }
    }
}

@Composable
private fun Input(label: String, value: String, onChange: (String) -> Unit, hint: String, singleLine: Boolean = true) {
    Text(label, color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = singleLine,
        textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 18.sp)),
        cursorBrush = SolidColor(Ink),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(hint, color = Faint, fontSize = 18.sp)
                field()
            }
        },
    )
    HorizontalDivider(color = Faint)
}
