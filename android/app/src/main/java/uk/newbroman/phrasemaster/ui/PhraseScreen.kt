package uk.newbroman.phrasemaster.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import uk.newbroman.phrasemaster.AppModel
import uk.newbroman.phrasemaster.Check
import uk.newbroman.phrasemaster.R
import uk.newbroman.phrasemaster.core.Book
import uk.newbroman.phrasemaster.core.FormOf
import uk.newbroman.phrasemaster.core.Me
import uk.newbroman.phrasemaster.core.Respell
import uk.newbroman.phrasemaster.core.Words

/** starts the speech check, asking for the microphone the first time */
@Composable
fun rememberSay(model: AppModel): (List<String>) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<List<String>>(emptyList()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) model.sayIt(waiting) else model.micRefused() }
    return { targets ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) model.sayIt(targets)
        else { waiting = targets; ask.launch(Manifest.permission.RECORD_AUDIO) }
    }
}

@Composable
fun meChoices() = listOf(Me.MAN to stringResource(R.string.a_man), Me.WOMAN to stringResource(R.string.a_woman), Me.ANY to stringResource(R.string.show_both))

/** "Say it like: jen DOH-brih", the stressed part bold */
fun sounds(text: String, lang: String) = buildAnnotatedString {
    val r = Respell.phrase(text, lang)
    val bold = SpanStyle(fontWeight = FontWeight.ExtraBold)
    if (lang != "ja") { append(r.text); r.loud.forEach { addStyle(bold, it.first, it.last + 1) } }
    else r.text.forEachIndexed { i, c -> // a word joiner between kana, so that lines break only between words
        if (r.loud.any { i in it }) withStyle(bold) { append(c) } else append(c)
        if (c != ' ' && r.text.getOrElse(i + 1) { ' ' } != ' ') append('\u2060')
    }
}
@Composable
fun SayLike(texts: List<String>, modifier: Modifier = Modifier, intro: Boolean = true) {
    val lang = stringResource(R.string.book_lang)
    val all = texts.map { sounds(it, lang) }.filter { it.isNotEmpty() }
    if (all.isEmpty()) return
    val or = stringResource(R.string.or); val start = stringResource(R.string.say_like)
    Text(buildAnnotatedString {
        if (intro) { append(start); append(" ") }
        all.forEachIndexed { i, a -> if (i > 0) append("\n$or "); append(a) }
    }, modifier, style = Type.say)
}

@Composable
fun PhraseScreen(model: AppModel, book: Book, id: String) {
    val p = model.phrase(id) ?: return
    val s = LocalSigns.current
    val me = model.st.me
    val forms = p.forms(me)
    val home = book.homeOf[id]?.let { book.situation[it] }
    val at = model.list.indexOf(id)
    val say = rememberSay(model)
    Screen(home?.let { title(it) } ?: stringResource(R.string.your_phrase), model::back) {
        item {
            Board(s.board(home?.colour ?: "green"), Modifier.fillMaxWidth(), PaddingValues(18.dp, 22.dp)) {
                BoxWithConstraints(Modifier.heightIn(min = 170.dp), Alignment.CenterStart) {
                    val scale = LocalDensity.current.fontScale
                    val measure = rememberMeasurer()
                    val wide = constraints.maxWidth
                    val most = (maxWidth.value * 0.095f * scale).toInt().coerceIn((26 * scale).toInt(), (44 * scale).toInt())
                    val style = remember(forms, wide, scale) { forms.map { fitted(measure, pl(it.text), Type.polish, wide, Int.MAX_VALUE, 14, most, scale) }.minBy { it.fontSize.value } }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (f in forms) Column {
                            label(f.label)?.let { Text(it, style = Type.small) }
                            Text(pl(f.text), style = style)
                        }
                        Text(en(p.en), style = Type.body.copy(fontSize = 20.sp))
                    }
                }
            }
        }
        item {
            val saved = id in model.st.saved
            val busy = model.check?.busy == true
            Column(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
                val tools: List<@Composable (Modifier) -> Unit> = listOf(
                    { m -> Tool(R.drawable.ic_volume_2, stringResource(R.string.listen), m) { model.listen(p) } },
                    { m -> Tool(R.drawable.ic_mic, stringResource(if (busy) R.string.stop else R.string.say_it), m, on = busy) { say(p.targets(me)) } },
                    { m -> Tool(R.drawable.ic_maximize, stringResource(R.string.show), m) { model.open("show/$id") } },
                    { m -> Tool(R.drawable.ic_bookmark, stringResource(if (saved) R.string.saved else R.string.save), m.semantics { toggleableState = ToggleableState(saved) }, on = saved) { model.toggleSaved(p) } })
                BoxWithConstraints {
                    val across = if (maxWidth.value / LocalDensity.current.fontScale >= 340) 4 else 2
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in tools.chunked(across)) Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) { row.forEach { it(Modifier.weight(1f).fillMaxHeight()) } }
                    }
                }
            }
        }
        item { CheckResult(model) }
        item { Hint(stringResource(R.string.listen_hint), Modifier.padding(top = 10.dp)) }
        item { SayLike(forms.map { it.text }, Modifier.padding(top = 16.dp)) }
        if (p.note.isNotEmpty()) item { Text(p.note, Modifier.padding(top = 16.dp)) }
        if (p.of == FormOf.SPEAKER) item { Choices(stringResource(R.string.which_form), meChoices(), me, Modifier.padding(top = 20.dp)) { model.me(it) } }
        if (at >= 0 && model.list.size > 1) item {
            FlowRow(Modifier.fillMaxWidth().padding(top = 28.dp), Arrangement.SpaceBetween, Arrangement.spacedBy(10.dp)) {
                if (at > 0) Button(stringResource(R.string.previous), { model.stepTo(model.list[at - 1]) }) else Spacer(Modifier)
                if (at < model.list.lastIndex) Button(stringResource(R.string.next_phrase), { model.stepTo(model.list[at + 1]) })
            }
        }
    }
}

@Composable
private fun Tool(icon: Int, name: String, modifier: Modifier, on: Boolean = false, click: () -> Unit) {
    val s = LocalSigns.current
    val shape = RoundedCornerShape(8.dp)
    val ink = if (on) s.bg else s.ink
    CompositionLocalProvider(LocalContentColor provides ink) {
        Column(modifier.clip(shape).background(if (on) s.ink else s.bg).border(2.dp, if (on) s.ink else s.edge, shape).clickable(role = Role.Button, onClick = click)
            .heightIn(min = 76.dp).padding(6.dp, 10.dp), Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Ico(icon)
            BasicText(name, style = Type.label.copy(color = ink, textAlign = TextAlign.Center), maxLines = 1, autoSize = TextAutoSize.StepBased(10.sp, 16.sp, 0.5.sp))
        }
    }
}

/** what the phone heard, word by word */
@Composable
fun CheckResult(model: AppModel, modifier: Modifier = Modifier) {
    val c = model.check ?: return
    val s = LocalSigns.current
    val context = LocalContext.current
    Column(modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(s.panel).padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(6.dp)) {
        when (c) {
            Check.Starting, Check.Listening -> Text(stringResource(R.string.listening))
            Check.Checking -> Text(stringResource(R.string.checking))
            is Check.Say -> {
                Text(c.notes.map { text(it) }.joinToString(" "))
                if (c.micSettings) Button(stringResource(R.string.allow_mic), {
                    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
                })
            }
            is Check.Marked -> {
                val m = c.mark
                Text(stringResource(if (m.all) R.string.understood else if (m.most) R.string.nearly else R.string.some), Modifier.semantics { heading() }, style = Type.h2)
                Text(stringResource(R.string.words_right, m.n, m.ok.size))
                val shown = m.shown
                if (!m.all && shown != null) FlowRow(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(4.dp)) {
                    shown.forEachIndexed { i, w ->
                        val missed = stringResource(R.string.word_missed, w)
                        if (m.ok[i]) Text(pl(w), color = s.good, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        else Text(pl(w), Modifier.semantics { contentDescription = missed }, color = s.bad, fontWeight = FontWeight.Bold, fontSize = 20.sp, textDecoration = TextDecoration.Underline)
                    }
                }
                val heard = stringResource(R.string.heard)
                Text(buildAnnotatedString { append("$heard "); append(pl(m.heard)) })
                if (!m.all) Hint(stringResource(if (m.most) R.string.would_follow else R.string.try_slowly))
            }
        }
    }
}

/** the Polish on a yellow board, as large as it goes, to hold up to someone */
@Composable
fun ShowScreen(model: AppModel, id: String) {
    val p = model.phrase(id) ?: return
    val s = LocalSigns.current
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val forms = p.forms(model.st.me)
    var which by remember { mutableIntStateOf(0) }
    val text = pl(forms[which.coerceAtMost(forms.lastIndex)].text)
    CompositionLocalProvider(LocalContentColor provides s.onYellow) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            if (forms.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                forms.forEachIndexed { i, f ->
                    val on = i == which
                    val shape = RoundedCornerShape(8.dp)
                    Box(Modifier.clip(shape).background(if (on) s.onYellow else s.yellow).border(2.dp, s.onYellow, shape).clickable(role = Role.RadioButton) { which = i }
                        .semantics { selected = on }.heightIn(min = 48.dp).padding(16.dp, 8.dp), Alignment.Center) {
                        Text(label(f.label).orEmpty(), color = if (on) s.yellow else s.onYellow, style = Type.label)
                    }
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), Alignment.Center) {
                val scale = LocalDensity.current.fontScale
                val measure = rememberMeasurer()
                val style = remember(text, constraints, scale) { fitted(measure, text, Type.polish.copy(textAlign = TextAlign.Center, lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified), constraints.maxWidth, constraints.maxHeight, 14, 240, scale) }
                Text(text, style = style)
            }
            FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp)) {
                Button(stringResource(R.string.listen), { model.listen(Words.speakable(text.text)) }, icon = R.drawable.ic_volume_2, edge = s.onYellow)
                Button(stringResource(R.string.close), model::back, icon = R.drawable.ic_x, edge = s.onYellow)
            }
        }
    }
}
