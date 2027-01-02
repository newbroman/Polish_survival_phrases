package uk.newbroman.phrasemaster

import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import uk.newbroman.phrasemaster.core.Me

/** The app's screens in the order of the Google Play video, and where the finger taps (log tag FILM). Only when asked: -e film yes. */
class FilmTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun film() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("film") != null)
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.waitUntil(20_000) { model.search != null }
        var n = 0
        fun ui(what: () -> Unit) { compose.runOnUiThread(what); compose.waitForIdle() }
        fun shot(name: String) {
            compose.waitForIdle(); Thread.sleep(400); n++
            val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p /data/local/tmp/pictures/film-%02d-$name.png".format(n))
            ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
        }
        /** writes down where this is on the last picture */
        fun finger(what: SemanticsNodeInteraction) {
            val node: SemanticsNode = what.fetchSemanticsNode()
            val c = node.boundsInWindow.center
            Log.i("FILM", "%02d ${c.x.toInt()} ${c.y.toInt()}".format(n))
        }
        ui { model.wipe(); model.tab("home") }; Thread.sleep(5000)
        shot("home"); finger(compose.onNode(hasSetTextAction()))
        for (part in listOf("toi", "let")) { compose.onNode(hasSetTextAction()).performTextInput(part); Thread.sleep(600); Espresso.closeSoftKeyboard(); shot("search") }
        finger(compose.onAllNodesWithText("Where is the toilet?").onFirst())
        ui { model.openPhrase("2-74", model.book!!.situation.getValue("basics").ids) }
        shot("phrase"); finger(compose.onNodeWithText("Listen"))
        ui { model.say(Note(R.string.speed_75)) }
        shot("slower"); finger(compose.onNodeWithText("Show"))
        ui { model.open("show/2-74") }; shot("show")
        ui { model.back(); model.openPhrase("2-13", model.book!!.situation.getValue("emergency").ids) }
        Thread.sleep(4500)
        shot("forms")
        ui { model.me(Me.WOMAN) }; shot("woman")
        ui { model.tab("talks"); model.openScene(model.book!!.dialogue.getValue("5-restaurant")) }
        shot("talk"); finger(compose.onNodeWithText("Show the Polish"))
        ui { model.showLine() }; shot("talk-open"); finger(compose.onNodeWithText("Next line"))
        ui { model.nextLine(model.book!!.dialogue.getValue("5-restaurant")) }; Thread.sleep(800); shot("talk-next")
        ui { model.tab("practise") }; shot("practise"); finger(compose.onNodeWithText("Hear it, pick the meaning"))
        ui { model.startQuiz(true) }; Thread.sleep(900); shot("quiz")
        val right = model.quiz!!.ids[0]
        finger(compose.onNodeWithText(model.phrase(right)!!.en))
        ui { model.pick(right) }; Thread.sleep(4700); shot("right")
        ui { model.open("s/emergency") }; shot("emergency")
        ui { model.tab("home"); model.theme("dark") }; shot("dark")
        ui { model.theme("") }
    }
}
