package uk.newbroman.phrasemaster

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Pictures of the main screens in whatever language and text size the phone is set to (tools/pictures.sh passes "tag"). */
class TourTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun tour() {
        val tag = InstrumentationRegistry.getArguments().getString("tag")
        assumeTrue(tag != null)
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.waitUntil(20_000) { model.search != null }
        fun picture(name: String, go: () -> Unit) {
            compose.runOnUiThread(go); compose.waitForIdle(); Thread.sleep(500)
            val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p /data/local/tmp/pictures/$tag-$name.png")
            ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
        }
        picture("1-home") { model.tab("home") }
        picture("2-phrase") { model.openPhrase("2-71", listOf("2-70", "2-71")) }
        picture("3-practise") { model.tab("practise") }
        picture("4-recall") { model.startQuiz(false); model.openAnswer() }
        picture("5-settings") { model.open("settings") }
        picture("7-letters") { model.open("s/sounds") }
        picture("6-dialogue") { model.openScene(model.book!!.dialogues.first()); model.showLine() }
    }
}
