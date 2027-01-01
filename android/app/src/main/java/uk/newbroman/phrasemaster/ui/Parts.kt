package uk.newbroman.phrasemaster.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uk.newbroman.phrasemaster.AppModel
import uk.newbroman.phrasemaster.Note
import uk.newbroman.phrasemaster.R
import uk.newbroman.phrasemaster.core.FormLabel
import uk.newbroman.phrasemaster.core.Situation

/** text marked as Polish or as the language of the explanations, so that a screen reader says it with the right voice */
fun pl(s: String) = AnnotatedString(s, SpanStyle(localeList = LocaleList("pl-PL")))
val LocalVoice = staticCompositionLocalOf { "en-GB" }
@Composable fun en(s: String) = AnnotatedString(s, SpanStyle(localeList = LocaleList(LocalVoice.current)))

@Composable fun Ico(@DrawableRes id: Int, size: Dp = 24.dp) = Icon(painterResource(id), null, Modifier.size(size))

@DrawableRes fun icon(name: String): Int = when (name) {
    "siren" -> R.drawable.ic_siren; "hand" -> R.drawable.ic_hand; "utensils" -> R.drawable.ic_utensils; "tram-front" -> R.drawable.ic_tram_front
    "bed-double" -> R.drawable.ic_bed_double; "shopping-bag" -> R.drawable.ic_shopping_bag; "stethoscope" -> R.drawable.ic_stethoscope; "car" -> R.drawable.ic_car
    "signpost" -> R.drawable.ic_signpost; "clock" -> R.drawable.ic_clock; "smartphone" -> R.drawable.ic_smartphone; "users" -> R.drawable.ic_users
    "mountain" -> R.drawable.ic_mountain; "triangle-alert" -> R.drawable.ic_triangle_alert; "house" -> R.drawable.ic_house; "briefcase" -> R.drawable.ic_briefcase
    "landmark" -> R.drawable.ic_landmark; "baby" -> R.drawable.ic_baby; "graduation-cap" -> R.drawable.ic_graduation_cap; "ticket" -> R.drawable.ic_ticket
    "music" -> R.drawable.ic_music; "user-round" -> R.drawable.ic_user_round; "message-circle" -> R.drawable.ic_message_circle; "quote" -> R.drawable.ic_quote
    "heart" -> R.drawable.ic_heart; "scale" -> R.drawable.ic_scale; "ear" -> R.drawable.ic_ear; else -> R.drawable.ic_signpost
}
fun titleOf(id: String): Int = when (id) {
    "emergency" -> R.string.sit_emergency; "basics" -> R.string.sit_basics; "food" -> R.string.sit_food; "transport" -> R.string.sit_transport; "hotel" -> R.string.sit_hotel
    "shopping" -> R.string.sit_shopping; "health" -> R.string.sit_health; "driving" -> R.string.sit_driving; "signs" -> R.string.sit_signs; "time" -> R.string.sit_time
    "phone" -> R.string.sit_phone; "people" -> R.string.sit_people; "outdoors" -> R.string.sit_outdoors; "problems" -> R.string.sit_problems; "home" -> R.string.sit_home
    "work" -> R.string.sit_work; "official" -> R.string.sit_official; "family" -> R.string.sit_family; "school" -> R.string.sit_school; "culture" -> R.string.sit_culture
    "music" -> R.string.sit_music; "describe" -> R.string.sit_describe; "opinions" -> R.string.sit_opinions; "idioms" -> R.string.sit_idioms; "dating" -> R.string.sit_dating
    "debate" -> R.string.sit_debate; else -> R.string.sit_sounds
}
@Composable fun title(s: Situation) = stringResource(titleOf(s.id))
@Composable fun label(l: FormLabel): String? = when (l) {
    FormLabel.NONE -> null; FormLabel.TO_MAN -> stringResource(R.string.to_a_man); FormLabel.TO_WOMAN -> stringResource(R.string.to_a_woman)
    FormLabel.MIXED -> stringResource(R.string.group_mixed); FormLabel.WOMEN -> stringResource(R.string.group_women)
    FormLabel.FOR_MAN -> stringResource(R.string.for_a_man); FormLabel.FOR_WOMAN -> stringResource(R.string.for_a_woman)
    FormLabel.AS_MAN -> stringResource(R.string.as_a_man); FormLabel.AS_WOMAN -> stringResource(R.string.as_a_woman)
}
@Composable fun text(n: Note) = if (n.arg == null) stringResource(n.id) else stringResource(n.id, n.arg)

/** A screen: the title bar, then a scrolling list in a column no wider than is easy to read. */
@Composable
fun Screen(title: String, back: (() -> Unit)? = null, big: Boolean = back == null, settings: (() -> Unit)? = null, state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            if (back != null) IconButton(back, Modifier.offset(x = (-12).dp)) { Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.back)) }
            Text(title, Modifier.weight(1f).offset(x = if (back != null) (-8).dp else 0.dp).padding(vertical = 6.dp).semantics { heading() }, style = if (big) Type.h1 else Type.title)
            if (settings != null) IconButton(settings, Modifier.offset(x = 12.dp)) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings)) }
        }
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp), content = content)
    }
}

@Composable fun Heading(text: AnnotatedString, first: Boolean = false) =
    Text(text, Modifier.padding(top = if (first) 0.dp else 28.dp, bottom = 8.dp).semantics { heading() }, style = Type.h2)
@Composable fun Heading(text: String, first: Boolean = false) = Heading(AnnotatedString(text), first)
@Composable fun Lead(text: String) = Text(text, Modifier.padding(bottom = 16.dp), color = LocalSigns.current.soft)
@Composable fun Hint(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = LocalSigns.current.soft, style = Type.small)
@Composable fun Divider() = HorizontalDivider(color = LocalSigns.current.line)

/** a road-sign board: a solid colour with a thin line just inside its edge */
@Composable
fun Board(colour: Color, modifier: Modifier = Modifier, inside: PaddingValues = PaddingValues(12.dp), describe: String? = null, click: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    val s = LocalSigns.current
    CompositionLocalProvider(LocalContentColor provides s.on) {
        Box(modifier.clip(RoundedCornerShape(10.dp)).background(colour)
            .then(if (click != null) Modifier.clickable(role = Role.Button, onClick = click) else Modifier)
            .then(if (describe != null) Modifier.semantics { contentDescription = describe } else Modifier)
            .padding(4.dp).border(2.dp, s.on.copy(alpha = 0.9f), RoundedCornerShape(7.dp)).padding(inside), content = content)
    }
}

@Composable
fun Button(text: String, click: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, main: Boolean = false, colour: Color = LocalSigns.current.green,
           edge: Color = LocalSigns.current.edge) {
    val s = LocalSigns.current
    val shape = RoundedCornerShape(8.dp)
    CompositionLocalProvider(LocalContentColor provides if (main) s.on else LocalContentColor.current) {
        Row(modifier.clip(shape).then(if (main) Modifier.background(colour) else Modifier.border(2.dp, edge, shape))
            .clickable(role = Role.Button, onClick = click).heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 10.dp),
            Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            if (icon != null) Ico(icon)
            Text(text, style = Type.button)
        }
    }
}
/** buttons side by side, wrapping when the words are long or the letters large */
@Composable fun Buttons(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) =
    FlowRow(modifier.padding(top = 16.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp), content = content)

/** a few choices, one of them chosen */
@Composable
fun <T> Choices(title: String?, all: List<Pair<T, String>>, chosen: T, modifier: Modifier = Modifier, pick: (T) -> Unit) {
    val s = LocalSigns.current
    Column(modifier) {
        if (title != null) Text(title, Modifier.padding(bottom = 8.dp), fontWeight = FontWeight.Bold)
        FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            for ((value, name) in all) {
                val on = value == chosen
                val shape = RoundedCornerShape(8.dp)
                Box(Modifier.clip(shape).background(if (on) s.ink else s.bg).border(BorderStroke(2.dp, if (on) s.ink else s.edge), shape)
                    .selectable(on, role = Role.RadioButton) { pick(value) }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp), Alignment.Center) {
                    Text(name, color = if (on) s.bg else s.ink, style = Type.label)
                }
            }
        }
    }
}

/** a line to tap: an icon, a name, a remark, an arrow */
@Composable
fun NavRow(name: AnnotatedString, click: () -> Unit, @DrawableRes icon: Int? = null, remark: AnnotatedString? = null, arrow: Boolean = true) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = click).heightIn(min = 56.dp).padding(vertical = 12.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            if (icon != null) Ico(icon)
            Column(Modifier.weight(1f)) {
                Text(name, style = Type.row)
                if (remark != null) Text(remark, color = LocalSigns.current.soft, style = Type.small)
            }
            if (arrow) Ico(R.drawable.ic_chevron_right)
        }
        Divider()
    }
}
@Composable fun SituationRow(s: Situation, model: AppModel) = NavRow(AnnotatedString(title(s)), { model.open("s/${s.id}") }, icon(s.icon))

/** a phrase in a list: tap to open it, or the loudspeaker to hear it */
@Composable
fun PhraseRow(id: String, list: List<String>, model: AppModel, polishFirst: Boolean = false) {
    val p = model.phrase(id) ?: return
    val s = LocalSigns.current
    val shown = pl(p.shown(model.st.me)); val meaning = en(p.en)
    val playing = model.player?.let { it.ids[it.at] == id } == true
    Column(if (playing) Modifier.background(s.panel) else Modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(role = Role.Button) { model.openPhrase(id, list) }.heightIn(min = 56.dp).padding(vertical = 12.dp), Arrangement.Center) {
                Text(if (polishFirst) shown else meaning, style = Type.row)
                Text(if (polishFirst) meaning else shown, color = s.soft, style = Type.small)
            }
            val about = stringResource(R.string.listen_to, p.en)
            IconButton({ model.listen(p) }) { Icon(painterResource(R.drawable.ic_volume_2), about) }
        }
        Divider()
    }
}

/** the largest size from [least] to [most] (in sp, already counting the phone's text size) at which the text fits and no word is broken */
fun fitted(measure: TextMeasurer, text: AnnotatedString, style: TextStyle, wide: Int, high: Int, least: Int, most: Int, fontScale: Float): TextStyle {
    var lo = least; var hi = most
    fun fits(size: Int): Boolean {
        val r = measure.measure(text, style.copy(fontSize = (size / fontScale).sp), constraints = Constraints(maxWidth = wide.coerceAtLeast(1)))
        return r.size.height <= high && r.multiParagraph.minIntrinsicWidth <= wide
    }
    while (lo < hi) { val m = (lo + hi + 1) / 2; if (fits(m)) lo = m else hi = m - 1 }
    return style.copy(fontSize = (lo / fontScale).sp)
}
@Composable fun rememberMeasurer() = rememberTextMeasurer(16)
