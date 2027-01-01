package uk.newbroman.phrasemaster.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.newbroman.phrasemaster.AppModel
import uk.newbroman.phrasemaster.R
import uk.newbroman.phrasemaster.Translation
import uk.newbroman.phrasemaster.core.Book
import uk.newbroman.phrasemaster.core.Search
import java.net.URLEncoder

@Composable
fun dial112(): () -> Unit {
    val c = LocalContext.current
    return { runCatching { c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) } }
}
/** how many boards fit side by side: fewer on a narrow phone with large letters */
@Composable private fun boardsAcross(): Int {
    val w = pageWidth(); val scale = LocalDensity.current.fontScale
    return if (w / scale < 230) 1 else if (w / scale < 560) 2 else 3
}

@Composable
fun HomeScreen(model: AppModel, book: Book) {
    val focus = LocalFocusManager.current
    val search = model.search
    val titles = book.situations.flatMap { listOf(it.id to stringResource(titleOf(it.id)), it.id to it.title) }
    var found by remember { mutableStateOf<Pair<Search.Found, List<String>>?>(null) }
    var all by rememberSaveable(model.query) { mutableStateOf(false) }
    val typed = model.query.isNotBlank()
    LaunchedEffect(model.query, search) {
        val q = model.query
        found = if (q.isBlank() || search == null) null else withContext(Dispatchers.Default) { search.find(q) to search.situations(q, titles) }
    }
    val across = boardsAcross()
    // one size for all the boards, so that the longest word in any language fits without being broken
    val density = LocalDensity.current
    val measure = rememberMeasurer()
    val wide = with(density) { ((minOf(pageWidth(), 736) - 32 - 10 * (across - 1)) / across - 38).dp.roundToPx() }
    val names = book.situations.filter { it.group == "travel" }.map { title(it) }
    val sign = remember(names, wide, density.fontScale) {
        names.map { fitted(measure, AnnotatedString(it), Type.sign, wide, Int.MAX_VALUE, 11, (18 * density.fontScale).toInt(), density.fontScale) }.minBy { it.fontSize.value }
    }
    val dial = dial112()
    val living = stringResource(R.string.group_living); val more = stringResource(R.string.group_more); val recent = stringResource(R.string.recent)
    Screen(stringResource(R.string.home_title), settings = { model.open("settings") }) {
        item("search") {
            val s = LocalSigns.current
            val hint = stringResource(R.string.search_hint)
            OutlinedTextField(model.query, { model.query(it) }, Modifier.fillMaxWidth().padding(bottom = 16.dp).semantics { contentDescription = hint },
                textStyle = Type.body.copy(fontSize = 18.sp), placeholder = { Text(hint, style = Type.body.copy(fontSize = 18.sp)) }, singleLine = true,
                leadingIcon = { Ico(R.drawable.ic_search) },
                trailingIcon = if (model.query.isEmpty()) null else ({ IconButton({ model.query("") }) { Icon(painterResource(R.drawable.ic_x), stringResource(R.string.clear_search)) } }),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }), shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = s.ink, focusedBorderColor = s.link, unfocusedPlaceholderColor = s.soft, focusedPlaceholderColor = s.soft))
        }
        if (typed) { found?.let { (f, sits) -> results(model, book, f, sits, all) { all = true } }; return@Screen }
        item("sos") {
            val s = LocalSigns.current
            val call = stringResource(R.string.call_112)
            val open = { model.open("s/emergency") }
            if (across == 1) Column(Modifier.padding(bottom = 10.dp), Arrangement.spacedBy(10.dp)) { // large letters: one under the other
                Board(s.red, Modifier.fillMaxWidth().heightIn(min = 72.dp), click = open) { SignLine(R.drawable.ic_siren, stringResource(R.string.sit_emergency)) }
                Board(s.red, Modifier.fillMaxWidth().heightIn(min = 72.dp), describe = call, click = dial) { SignLine(R.drawable.ic_phone, "112") }
            } else Row(Modifier.height(IntrinsicSize.Min).padding(bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
                Board(s.red, Modifier.weight(1f).fillMaxHeight().heightIn(min = 72.dp), click = open) { SignLine(R.drawable.ic_siren, stringResource(R.string.sit_emergency)) }
                Board(s.red, Modifier.fillMaxHeight().heightIn(min = 72.dp), describe = call, click = dial) { SignLine(R.drawable.ic_phone, "112") }
            }
        }
        items(book.situations.filter { it.group == "travel" }.chunked(across), { it[0].id }) { row ->
            Row(Modifier.height(IntrinsicSize.Min).padding(bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
                for (x in row) Board(LocalSigns.current.board(x.colour), Modifier.weight(1f).fillMaxHeight().heightIn(min = 108.dp), click = { model.open("s/${x.id}") }) {
                    Ico(icon(x.icon), 32.dp)
                    Text(title(x), Modifier.align(Alignment.BottomStart).padding(top = 44.dp), style = sign)
                }
                repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        val last = model.st.recent.filter { model.phrase(it) != null }.take(4)
        if (last.isNotEmpty()) { item("recent") { Heading(recent) }; items(last, { "r$it" }) { PhraseRow(it, last, model) } }
        item("living") { Heading(living) }
        items(book.situations.filter { it.group == "living" }, { it.id }) { SituationRow(it, model) }
        item("more") { Heading(more) }
        items(book.situations.filter { it.group == "more" }, { it.id }) { SituationRow(it, model) }
    }
}
@Composable private fun BoxScope.SignLine(icon: Int, text: String) =
    Row(Modifier.align(Alignment.CenterStart), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Ico(icon, 32.dp); Text(text, style = Type.sign.copy(fontSize = 20.sp)) }

private fun LazyListScope.results(model: AppModel, book: Book, f: Search.Found, sits: List<String>, all: Boolean, showAll: () -> Unit) {
    val first = if (f.close) 8 else 30
    if (f.close) item("tr") { TranslatePart(model, first = true) }
    item("count") {
        Hint(stringResource(if (f.ids.isEmpty()) R.string.found_none else if (f.close) R.string.found_close else R.string.found, f.ids.size),
            Modifier.padding(top = if (f.close) 28.dp else 0.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
    }
    items(sits, { "s$it" }) { SituationRow(book.situation.getValue(it), model) }
    items(if (all) f.ids else f.ids.take(first), { it }) { PhraseRow(it, f.ids, model) }
    if (!all && f.ids.size > first) item("all") { Buttons { Button(stringResource(R.string.show_all, f.ids.size), showAll) } }
    if (!f.close) item("tr") { TranslatePart(model, first = false) }
}

@Composable
private fun TranslatePart(model: AppModel, first: Boolean) {
    val context = LocalContext.current
    Column {
        Heading(stringResource(R.string.translate_this, model.query.trim()), first)
        Buttons(Modifier.offset(y = (-8).dp)) {
            Button(stringResource(R.string.into_polish), { model.translate(true) })
            Button(stringResource(R.string.into_english), { model.translate(false) })
        }
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            when (val t = model.translation) {
                null -> {}
                Translation.Working -> Text(stringResource(R.string.translating))
                is Translation.Done -> { Hint(t.phrase.note); PhraseRow(t.phrase.id, emptyList(), model) }
                is Translation.Google -> {
                    Text(listOfNotNull(t.why?.let { text(it) }, stringResource(R.string.google_note)).joinToString(" "))
                    Buttons { Button(stringResource(R.string.open_google), {
                        val (from, to) = if (t.toPolish) "auto" to "pl" else "pl" to model.tongue.google
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://translate.google.com/?sl=$from&tl=$to&op=translate&text=" + URLEncoder.encode(t.text, "UTF-8").replace("+", "%20")))) }
                    }, main = true) }
                }
            }
        }
    }
}

@Composable
fun SituationScreen(model: AppModel, book: Book, id: String) {
    val x = book.situation[id] ?: return
    val single = { p: String -> book.phrases.getValue(p).single }
    val words = x.ids.count(single)
    val split = id !in setOf("signs", "time", "sounds", "emergency") && words > 7 && x.ids.size - words > 7
    var onlyWords by rememberSaveable { mutableStateOf(false) }
    val sections = x.sections.map { s -> s.copy(ids = s.ids.filter { !split || single(it) == onlyWords }) }.filter { it.ids.isNotEmpty() }
    val list = sections.flatMap { it.ids }.distinct()
    val talks = book.dialogues.filter { it.situation == id }
    val dial = dial112()
    Screen(title(x), model::back, big = true) {
        if (id == "emergency") item {
            Board(LocalSigns.current.red, Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 72.dp), click = dial) { SignLine(R.drawable.ic_phone, stringResource(R.string.call_112)) }
            Lead(stringResource(R.string.call_112_note))
        }
        if (id == "sounds") {
            item { Heading(stringResource(R.string.letters), true); Lead(stringResource(R.string.letters_note)) }
            items(book.letters.chunked(2)) { two ->
                Row(Modifier.height(IntrinsicSize.Min).padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                    for (l in two) {
                        val shape = RoundedCornerShape(8.dp)
                        Row(Modifier.weight(1f).fillMaxHeight().clip(shape).border(2.dp, LocalSigns.current.edge, shape).clickable(role = Role.Button) { model.listen(l.word) }
                            .heightIn(min = 56.dp).padding(12.dp, 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            Text(pl(l.letter), style = Type.polish.copy(fontSize = 24.sp))
                            Column { Text(pl(l.word)); Hint(stringResource(R.string.sounds_like, l.sound)) }
                        }
                    }
                    if (two.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (id == "debate") item { Lead(stringResource(R.string.debate_note)) }
        if (split) item { Choices(null, listOf(false to stringResource(R.string.phrases), true to stringResource(R.string.single_words)), onlyWords) { onlyWords = it } }
        item { Buttons(Modifier.offset(y = (-6).dp)) { Button(stringResource(R.string.play_all), { model.play(list) }, icon = R.drawable.ic_play) } }
        for ((n, s) in sections.withIndex()) {
            item("h$n") { Heading(en(s.title)) }
            items(s.ids, { "$n/$it" }) { PhraseRow(it, list, model, polishFirst = id == "signs" || id == "sounds") }
        }
        if (talks.isNotEmpty()) {
            item { Heading(stringResource(R.string.try_dialogue)) }
            items(talks) { TalkRow(it, model) }
        }
    }
}

@Composable
fun SavedScreen(model: AppModel) {
    val list = model.savedIds
    Screen(stringResource(R.string.tab_saved)) {
        if (list.isEmpty()) item {
            Lead(stringResource(R.string.saved_empty))
            Button(stringResource(R.string.find_phrase), { model.tab("home") }, main = true)
        } else {
            item { Buttons(Modifier.offset(y = (-12).dp)) { Button(stringResource(R.string.play_all), { model.play(list) }, icon = R.drawable.ic_play) } }
            items(list, { it }) { PhraseRow(it, list, model) }
        }
    }
}
