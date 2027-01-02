package uk.newbroman.phrasemaster.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import uk.newbroman.phrasemaster.AppModel
import uk.newbroman.phrasemaster.R
import uk.newbroman.phrasemaster.engine.Support

/** The whole window: the screen, the hands-free player, the tabs. Padded inside the bars, cutout and keyboard. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun App(model: AppModel, support: Support, supportVersion: Int) {
    val s = LocalSigns.current
    val route = model.nav.last()
    val show = route.startsWith("show/")
    val activity = LocalActivity.current
    val view = LocalView.current
    LaunchedEffect(s.dark, show) {
        activity?.window?.let { w -> WindowCompat.getInsetsController(w, view).let { it.isAppearanceLightStatusBars = show || !s.dark; it.isAppearanceLightNavigationBars = show || !s.dark } }
    }
    Surface(Modifier.fillMaxSize(), color = if (show) s.yellow else s.bg, contentColor = if (show) s.onYellow else s.ink) {
        val book = model.book ?: return@Surface
        CompositionLocalProvider(LocalVoice provides model.tongue.voice) { Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val kept = rememberSaveableStateHolder()
            val place = "${model.nav.size}|$route"
            val side = LocalConfiguration.current.screenWidthDp >= WIDE
            Row(Modifier.fillMaxSize()) {
            if (side && !show) Tabs(model, route, true)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Box(Modifier.weight(1f).fillMaxWidth(), Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 736.dp).fillMaxSize()) {
                        kept.SaveableStateProvider(place) {
                            val (name, arg) = route.substringBefore('/') to route.substringAfter('/', "")
                            when (name) {
                                "s" -> SituationScreen(model, book, arg)
                                "p" -> PhraseScreen(model, book, arg)
                                "show" -> ShowScreen(model, arg)
                                "talks" -> TalksScreen(model, book)
                                "t" -> TalkScreen(model, book, arg)
                                "practise" -> PractiseScreen(model, book)
                                "from" -> SourceScreen(model, book)
                                "quiz" -> QuizScreen(model, book)
                                "saved" -> SavedScreen(model)
                                "settings" -> SettingsScreen(model)
                                "help" -> HelpScreen(model, support, supportVersion)
                                else -> HomeScreen(model, book)
                            }
                        }
                    }
                    model.note?.let {
                        Text(text(it), Modifier.align(Alignment.BottomCenter).padding(16.dp).clip(RoundedCornerShape(8.dp)).background(s.ink).padding(18.dp, 12.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }, color = s.bg, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (!show) {
                    PlayerBar(model)
                    if (!side && !WindowInsets.isImeVisible) Tabs(model, route, false)
                }
            }
            }
            // a screen left behind forgets its place; the ones underneath keep theirs
            val places = model.nav.mapIndexed { i, r -> "${i + 1}|$r" }
            var before by remember { mutableStateOf(places) }
            SideEffect { (before - places.toSet()).forEach { kept.removeState(it) }; before = places }
        } }
    }
}

@Composable
private fun PlayerBar(model: AppModel) {
    val p = model.player ?: return
    val s = LocalSigns.current
    val view = LocalView.current
    DisposableEffect(p.on) { view.keepScreenOn = p.on; onDispose { view.keepScreenOn = false } }
    val now = model.phrase(p.ids[p.at]) ?: return
    CompositionLocalProvider(LocalContentColor provides s.bg) {
        Row(Modifier.fillMaxWidth().background(s.ink).padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(pl(now.shown(model.st.me)), style = Type.row)
                Text(en(now.en), style = Type.small)
                Text(stringResource(R.string.score, p.at + 1, p.ids.size), style = Type.small)
            }
            IconButton(model::pausePlayer) { Icon(painterResource(if (p.on) R.drawable.ic_pause else R.drawable.ic_play), stringResource(if (p.on) R.string.pause else R.string.play)) }
            IconButton(model::nextInPlayer) { Icon(painterResource(R.drawable.ic_skip_forward), stringResource(R.string.next_phrase)) }
            IconButton(model::stopPlayer) { Icon(painterResource(R.drawable.ic_x), stringResource(R.string.stop)) }
        }
    }
}

/** from this width on, the tabs stand at the side */
private const val WIDE = 600
private const val RAIL = 104
@Composable fun pageWidth(): Int { val w = LocalConfiguration.current.screenWidthDp; return if (w >= WIDE) w - RAIL else w }

@Composable
private fun Tabs(model: AppModel, route: String, side: Boolean) {
    val s = LocalSigns.current
    val here = model.nav.drop(1).firstOrNull()?.takeIf { it in setOf("talks", "practise", "saved") } ?: when (route.substringBefore('/')) { "t" -> "talks"; "settings", "help" -> ""; else -> "home" }
    val tab = @Composable { m: Modifier, to: String, icon: Int, name: Int ->
        val on = to == here
        val ink = if (on) s.link else s.soft
        CompositionLocalProvider(LocalContentColor provides ink) {
            Column(m.selectable(on, role = Role.Tab) { model.tab(to) }
                .drawBehind { if (on) drawRect(s.link, size = if (side) size.copy(width = 4.dp.toPx()) else size.copy(height = 4.dp.toPx())) }
                .heightIn(min = 64.dp).padding(horizontal = if (side) 6.dp else 2.dp).padding(top = 10.dp, bottom = 8.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                Ico(icon)
                BasicText(stringResource(name), style = Type.label.copy(color = ink, textAlign = TextAlign.Center), maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 15.sp, 0.5.sp))
            }
        }
    }
    val all = listOf(Triple("home", R.drawable.ic_search, R.string.tab_phrases), Triple("talks", R.drawable.ic_messages_square, R.string.tab_dialogues),
        Triple("practise", R.drawable.ic_dumbbell, R.string.tab_practise), Triple("saved", R.drawable.ic_bookmark, R.string.tab_saved))
    if (side) Column(Modifier.width(RAIL.dp).fillMaxHeight().drawBehind { drawRect(s.line, Offset(size.width - 1.dp.toPx(), 0f), size.copy(width = 1.dp.toPx())) }
        .verticalScroll(rememberScrollState()).selectableGroup().padding(top = 8.dp), Arrangement.spacedBy(8.dp)) { for ((to, icon, name) in all) tab(Modifier.fillMaxWidth(), to, icon, name) }
    else Column {
        Divider()
        Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.Center) { for ((to, icon, name) in all) tab(Modifier.weight(1f), to, icon, name) }
    }
}
