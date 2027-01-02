package uk.newbroman.phrasemaster.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import uk.newbroman.phrasemaster.AppModel
import uk.newbroman.phrasemaster.BuildConfig
import uk.newbroman.phrasemaster.R
import uk.newbroman.phrasemaster.engine.Support

const val PRIVACY_PAGE = "https://newbroman.github.io/Polish_survival_phrases/privacy.html"

@Composable
fun SettingsScreen(model: AppModel) {
    val context = LocalContext.current
    fun go(i: Intent) { runCatching { context.startActivity(i) } }
    var voice by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { voice = model.hasPolishVoice() }
    Screen(stringResource(R.string.settings), model::back, big = true) {
        item { Choices(stringResource(R.string.i_speak_as), meChoices(), model.st.me) { model.me(it) } }
        item {
            Choices(stringResource(R.string.colours), listOf("" to stringResource(R.string.same_as_phone), "light" to stringResource(R.string.light), "dark" to stringResource(R.string.dark)),
                model.st.theme, Modifier.padding(top = 24.dp)) { model.theme(it) }
        }
        item {
            Heading(stringResource(R.string.menu_language))
            Text(stringResource(R.string.menu_language_note))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Buttons {
                Button(stringResource(R.string.change_language), { go(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))) })
            }
        }
        item {
            Heading(stringResource(R.string.polish_voice))
            voice?.let { Text(stringResource(if (it) R.string.voice_found else R.string.no_voice)) }
            Buttons {
                Button(stringResource(R.string.try_voice), { model.listen("Dzień dobry") }, icon = R.drawable.ic_volume_2)
                Button(stringResource(R.string.voice_settings), { go(Intent("com.android.settings.TTS_SETTINGS")) })
            }
        }
        item {
            Heading(stringResource(R.string.openai_title))
            Text(stringResource(R.string.openai_what))
            Text(stringResource(R.string.openai_cost), Modifier.padding(top = 10.dp))
            if (model.key.isNotEmpty()) {
                Text(stringResource(R.string.key_saved, model.key.takeLast(4)), Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold)
                Buttons { Button(stringResource(R.string.test_key), model::testKey); Button(stringResource(R.string.remove_key), model::removeKey) }
            } else {
                var typed by remember { mutableStateOf("") }
                OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth().padding(top = 12.dp), textStyle = Type.body, label = { Text(stringResource(R.string.your_key)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), shape = RoundedCornerShape(8.dp))
                Buttons {
                    Button(stringResource(R.string.save_key), { if (model.saveKey(typed)) typed = "" }, main = true)
                    Button(stringResource(R.string.get_key), { go(Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.openai.com/api-keys"))) })
                }
            }
            model.keyNote?.let { Text(text(it), Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
        }
        item { Column(Modifier.padding(top = 28.dp)) { Divider(); NavRow(AnnotatedString(stringResource(R.string.help)), { model.open("help") }) } }
        item {
            Heading(stringResource(R.string.start_afresh))
            Text(stringResource(R.string.wipe_note))
            Buttons {
                if (model.wiping) {
                    Button(stringResource(R.string.wipe_yes), model::wipe, main = true, colour = LocalSigns.current.red)
                    Button(stringResource(R.string.wipe_no), { model.wiping = false })
                } else Button(stringResource(R.string.wipe), { model.wiping = true })
            }
        }
    }
}

@Composable
fun HelpScreen(model: AppModel, support: Support, @Suppress("UNUSED_PARAMETER") supportVersion: Int) {
    val context = LocalContext.current
    val activity: Activity? = LocalActivity.current
    val products = support.products
    Screen(stringResource(R.string.help), model::back, big = true) {
        fun part(title: Int, vararg texts: Int, first: Boolean = false) = item {
            Heading(stringResource(title), first)
            texts.forEachIndexed { i, t -> Text(stringResource(t), if (i > 0) Modifier.padding(top = 10.dp) else Modifier) }
        }
        part(R.string.h_finding, R.string.h_finding_text, first = true)
        part(R.string.h_phrase, R.string.h_listen, R.string.h_say, R.string.h_show, R.string.h_like)
        part(R.string.h_pan, R.string.h_pan_text)
        part(R.string.h_offline, R.string.h_offline_text)
        part(R.string.h_privacy, R.string.h_privacy_1, R.string.h_privacy_2, R.string.h_privacy_3)
        item { Buttons { Button(stringResource(R.string.privacy_policy), { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_PAGE))) } }) } }
        part(R.string.h_about, R.string.h_about_text)
        // both only in a copy from Google Play; the payments only once Play has returned them
        if (support.fromPlay) {
            part(R.string.feedback, R.string.feedback_text)
            item { Buttons { Button(stringResource(R.string.feedback_button), { Support.openStorePage(context) }) } }
        }
        if (products.isNotEmpty() && activity != null) {
            part(R.string.support, R.string.support_text)
            item {
                Buttons {
                    for (p in products) {
                        val name = stringResource(when (p.productId) { "supporter_small" -> R.string.support_small; "supporter_medium" -> R.string.support_medium; else -> R.string.support_large })
                        Button("$name ${support.price(p)}", { support.buy(activity, p) })
                    }
                }
                if (support.thanked) Text(stringResource(R.string.support_thanks), Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, fontWeight = FontWeight.Bold)
            }
        }
        item { Hint(stringResource(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), Modifier.padding(top = 28.dp)) }
    }
}
