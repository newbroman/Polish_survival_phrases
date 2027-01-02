package uk.newbroman.phrasemaster.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import uk.newbroman.phrasemaster.AppModel
import uk.newbroman.phrasemaster.R
import uk.newbroman.phrasemaster.core.Book
import uk.newbroman.phrasemaster.core.Dialogue
import uk.newbroman.phrasemaster.core.Me

@Composable fun TalkRow(d: Dialogue, model: AppModel) = NavRow(en(d.title), { model.openScene(d) }, remark = en(d.setting))

@Composable
fun TalksScreen(model: AppModel, book: Book) = Screen(stringResource(R.string.tab_dialogues)) {
    item { Text(stringResource(R.string.dialogues_note), color = LocalSigns.current.soft) }
    for (s in book.situations) {
        val ds = book.dialogues.filter { it.situation == s.id }
        if (ds.isEmpty()) continue
        item(s.id) { Heading(title(s)) }
        items(ds, { it.id }) { TalkRow(it, model) }
    }
}

@Composable
fun TalkScreen(model: AppModel, book: Book, id: String) {
    val d = book.dialogue[id] ?: return
    val scene = model.scene?.takeIf { it.id == id }
    LaunchedEffect(id, scene == null) { if (scene == null) model.startScene(d) }
    if (scene == null) return
    val s = LocalSigns.current
    val me = model.st.me
    val say = rememberSay(model)
    // the next turn comes into view, with the answer just given above it
    val place = rememberLazyListState()
    var shownAt by rememberSaveable(id) { mutableIntStateOf(scene.at) }
    LaunchedEffect(scene.at) {
        if (shownAt == scene.at) return@LaunchedEffect
        val before = if (scene.at < shownAt) 0 else (if (scene.at < d.lines.size && d.lines.any { it.varies }) 2 else 1) + scene.at - 1
        shownAt = scene.at
        place.animateScrollToItem(before.coerceAtLeast(0))
    }
    Screen(d.title, model::back, state = place) {
        item { Lead(d.setting) }
        if (scene.at < d.lines.size && d.lines.any { it.varies }) item {
            Column(Modifier.padding(bottom = 20.dp)) {
                Choices(stringResource(R.string.you_are), meChoices().take(2), me) { model.me(it) }
                Hint(stringResource(if (me == Me.ANY) R.string.you_are_choose else R.string.you_are_note), Modifier.padding(top = 8.dp))
            }
        }
        items(scene.at) { i ->
            val l = d.lines[i]
            Box(Modifier.fillMaxWidth().padding(bottom = 12.dp), if (l.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                val ink = if (l.mine) s.on else s.ink
                Column(Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(10.dp)).background(if (l.mine) s.green else s.panel).padding(16.dp, 12.dp)) {
                    Text(pl(l.pl(me)), color = ink, style = Type.row)
                    Text(en(l.en), color = ink)
                }
            }
        }
        item {
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().border(2.dp, s.ink, RoundedCornerShape(10.dp)).padding(18.dp)) {
                val now = d.lines.getOrNull(scene.at)
                if (now == null) {
                    Text(stringResource(R.string.scene_done), Modifier.semantics { heading() }, style = Type.h2)
                    Buttons {
                        Button(stringResource(R.string.start_again), { model.startScene(d) }, icon = R.drawable.ic_rotate_ccw, main = true)
                        Button(stringResource(R.string.all_dialogues), { model.tab("talks") })
                    }
                } else {
                    Text(stringResource(R.string.your_turn), Modifier.semantics { heading() }, style = Type.body.copy(fontWeight = FontWeight.Bold))
                    Text(stringResource(R.string.say_this, now.en), Modifier.padding(top = 4.dp), style = Type.title.copy(fontWeight = FontWeight.Bold))
                    if (scene.open) {
                        Text(pl(now.pl(me)), Modifier.padding(top = 14.dp), style = Type.say.copy(fontWeight = FontWeight.ExtraBold))
                        SayLike(listOf(now.pl(me)), intro = false)
                    }
                    val busy = model.check?.busy == true
                    Buttons {
                        if (scene.open) Button(stringResource(R.string.listen), { model.listen(now.pl(me)) }, icon = R.drawable.ic_volume_2)
                        else Button(stringResource(R.string.show_polish), { model.showLine() }, icon = R.drawable.ic_eye)
                        Button(stringResource(if (busy) R.string.stop else R.string.say_it), { say(listOf(now.pl(me))) }, icon = R.drawable.ic_mic)
                        Button(stringResource(if (d.lines.drop(scene.at + 1).any { it.mine }) R.string.next_line else R.string.finish), { model.nextLine(d) }, main = true)
                    }
                    CheckResult(model)
                }
            }
        }
    }
}

@Composable
fun sourceName(model: AppModel, book: Book, id: String) = when (id) {
    "due" -> stringResource(R.string.ready_to_review, model.dueIds.size)
    "saved" -> stringResource(R.string.saved_count, model.savedIds.size)
    else -> title(book.situation.getValue(id))
}

@Composable
fun PractiseScreen(model: AppModel, book: Book) {
    val s = LocalSigns.current
    val from = model.source
    val name = sourceName(model, book, from)
    Screen(stringResource(R.string.tab_practise)) {
        item {
            Text(stringResource(R.string.phrases_from), Modifier.padding(top = 8.dp, bottom = 6.dp), fontWeight = FontWeight.Bold)
            val shape = RoundedCornerShape(8.dp)
            Row(Modifier.fillMaxWidth().clip(shape).border(2.dp, s.edge, shape).clickable(role = Role.DropdownList) { model.open("from") }.heightIn(min = 52.dp).padding(16.dp, 10.dp),
                verticalAlignment = Alignment.CenterVertically) { Text(name, Modifier.weight(1f), style = Type.button); Ico(R.drawable.ic_chevron_right) }
        }
        val ids = model.sourceIds()
        if (ids.size < 4) item { Text(stringResource(if (from == "due") R.string.none_due else R.string.few_saved), Modifier.padding(top = 16.dp)) }
        else item {
            Spacer(Modifier.height(24.dp)); Divider()
            NavRow(AnnotatedString(stringResource(R.string.hear_it)), { model.startQuiz(true) }, R.drawable.ic_ear, AnnotatedString(stringResource(R.string.hear_it_note)))
            NavRow(AnnotatedString(stringResource(R.string.recall)), { model.startQuiz(false) }, R.drawable.ic_book_open, AnnotatedString(stringResource(R.string.recall_note)))
            NavRow(AnnotatedString(stringResource(R.string.hands_free)), { model.play(ids) }, R.drawable.ic_play, AnnotatedString(stringResource(R.string.hands_free_note)))
        }
    }
}

@Composable
fun SourceScreen(model: AppModel, book: Book) = Screen(stringResource(R.string.phrases_from), model::back) {
    items(listOf("due", "saved") + book.situations.map { it.id }) { id ->
        NavRow(AnnotatedString(sourceName(model, book, id)), { model.source = id; model.back() }, book.situation[id]?.let { icon(it.icon) } ?: if (id == "due") R.drawable.ic_rotate_ccw else R.drawable.ic_bookmark, arrow = false)
    }
}

@Composable
fun QuizScreen(model: AppModel, book: Book) {
    val q = model.quiz ?: return PractiseScreen(model, book)
    val s = LocalSigns.current
    val me = model.st.me
    val n = q.ids.size
    val say = rememberSay(model)
    LaunchedEffect(q.ids, q.at) { if (q.hear) { delay(700); model.hearQuiz() } } // lets a screen reader say the heading first
    val place = rememberLazyListState()
    LaunchedEffect(q.at) { place.scrollToItem(0) }
    Screen(stringResource(R.string.tab_practise), model::back, state = place) {
        val p = q.ids.getOrNull(q.at)?.let { model.phrase(it) }
        if (p == null) {
            item {
                Text(stringResource(R.string.score, q.right, n), Modifier.semantics { heading() }, style = Type.h1)
                Text(stringResource(if (q.right == n) R.string.score_all else R.string.score_some), Modifier.padding(top = 12.dp))
                Buttons { Button(stringResource(R.string.another_ten), { model.startQuiz(q.hear) }, main = true); Button(stringResource(R.string.done), model::back) }
            }
            return@Screen
        }
        item {
            val where = stringResource(R.string.phrase_of, q.at + 1, n)
            Box(Modifier.fillMaxWidth().padding(bottom = 20.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(s.panel).semantics { contentDescription = where }) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(q.at / n.toFloat()).background(s.green))
            }
        }
        val shown = pl(p.shown(me))
        if (q.hear) item {
            val done = q.pick != null
            Text(stringResource(R.string.what_mean), Modifier.semantics { heading() }, style = Type.h2)
            Buttons {
                Button(stringResource(R.string.listen), { model.listen(p) }, icon = R.drawable.ic_volume_2, main = true)
                if (!done && !q.open) Button(stringResource(R.string.show_polish), { model.openAnswer() }, icon = R.drawable.ic_eye)
            }
            if (done || q.open) Text(shown, Modifier.padding(top = 16.dp), style = Type.say.copy(fontWeight = FontWeight.ExtraBold))
            Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
                for (o in q.options) {
                    val right = done && o == q.ids[q.at]; val wrong = done && !right && o == q.pick
                    val shape = RoundedCornerShape(8.dp)
                    val ink = if (right) s.on else if (wrong) s.bad else s.ink
                    Column(Modifier.fillMaxWidth().clip(shape).background(if (right) s.green else s.bg).border(2.dp, if (right) s.green else if (wrong) s.bad else s.edge, shape)
                        .clickable(enabled = !done, role = Role.Button) { model.pick(o) }.heightIn(min = 60.dp).padding(16.dp, 12.dp), Arrangement.Center) {
                        Text(en(model.phrase(o)?.en.orEmpty()), color = ink, style = Type.row.copy(fontWeight = FontWeight.SemiBold), textDecoration = if (wrong) TextDecoration.LineThrough else null)
                        if (right || wrong) Text(stringResource(if (right) R.string.correct else R.string.your_answer), color = ink, style = Type.small)
                    }
                }
            }
            if (done) Buttons { Button(stringResource(if (q.at + 1 == n) R.string.see_score else R.string.next), { model.nextQuestion() }, main = true) }
        } else item {
            val busy = model.check?.busy == true
            Text(stringResource(R.string.say_in_polish), Modifier.semantics { heading() }, style = Type.h2)
            Text(en(p.en), Modifier.padding(top = 6.dp), style = Type.say.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold))
            if (q.open) {
                Text(shown, Modifier.padding(top = 16.dp), style = Type.say.copy(fontWeight = FontWeight.ExtraBold))
                SayLike(p.forms(me).map { it.text }, intro = false)
                Buttons { Button(stringResource(R.string.listen), { model.listen(p) }, icon = R.drawable.ic_volume_2) }
                Buttons {
                    Button(stringResource(R.string.knew_it), { model.knew(true) }, main = true)
                    Button(stringResource(R.string.not_yet), { model.knew(false) })
                }
            } else {
                Buttons {
                    Button(stringResource(if (busy) R.string.stop else R.string.say_it), { say(p.targets(me)) }, icon = R.drawable.ic_mic)
                    Button(stringResource(R.string.show_polish), { model.openAnswer() }, main = true)
                }
                CheckResult(model)
            }
        }
    }
}
