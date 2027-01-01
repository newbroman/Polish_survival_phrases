package uk.newbroman.phrasemaster

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import uk.newbroman.phrasemaster.core.Me

/** The screens on an emulator the size of Martin's phone, with pictures (tools/pictures.sh). */
class ScreensTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var model: AppModel

    @Before fun start() {
        model = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.waitUntil(20_000) { model.search != null }
        ui { model.wipe(); model.tab("home") }
    }
    private fun ui(what: () -> Unit) { compose.runOnUiThread(what); compose.waitForIdle() }
    private fun shell(cmd: String) {
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }
    private fun picture(name: String) { compose.waitForIdle(); Thread.sleep(500); shell("screencap -p /data/local/tmp/pictures/$name.png") }

    @Test fun searchFindsAndOpensAPhrase() {
        picture("01-home")
        compose.onNode(hasSetTextAction()).performTextInput("dziekuje")
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Thank you").fetchSemanticsNodes().isNotEmpty() }
        Espresso.closeSoftKeyboard(); picture("02-search")
        compose.onAllNodesWithText("Thank you").onFirst().performClick()
        compose.onNodeWithText("Say it like: jen-KOO-yeh").assertIsDisplayed()
        picture("03-phrase")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Next phrase").assertExists()
        assertEquals(1, model.savedIds.size)
        Espresso.pressBack(); compose.waitForIdle()
        assertEquals("home", model.nav.last()); assertEquals("dziekuje", model.query)
    }

    @Test fun formsShowAndBack() {
        val id = model.book!!.phrases.values.first { it.of == uk.newbroman.phrasemaster.core.FormOf.SPEAKER && it.man.length > 22 }.id
        ui { model.openPhrase(id, listOf("2-01", id, "2-02")) }
        picture("04-forms")
        compose.onAllNodesWithText("Show").onFirst().performClick(); picture("05-show")
        Espresso.pressBack(); compose.waitForIdle(); assertEquals("p/$id", model.nav.last())
        ui { model.me(Me.WOMAN) }
        assertEquals(1, model.phrase(id)!!.forms(model.st.me).size)
    }

    @Test fun everySituationOpens() {
        for (s in model.book!!.situations) {
            ui { model.open("s/${s.id}") }
            if (s.id in setOf("emergency", "sounds", "food")) picture("06-${s.id}")
            ui { model.back() }
        }
    }

    @Test fun dialogueRuns() {
        ui { model.tab("talks") }; picture("07-dialogues")
        val d = model.book!!.dialogues.first { x -> x.lines.any { it.varies } }
        ui { model.openScene(d) }
        compose.onNodeWithText("Show the Polish").performClick(); picture("08-dialogue")
        var turns = 0
        while (model.scene!!.at < d.lines.size) { ui { model.nextLine(d) }; turns++ }
        assertEquals(d.lines.count { it.mine }, turns)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("That's the whole scene.")); picture("08b-dialogue-end")
    }

    @Test fun quizKeepsScore() {
        ui { model.tab("practise") }; picture("09-practise")
        ui { model.source = "food"; model.startQuiz(true) }
        val q = model.quiz!!
        assertEquals(10, q.ids.size); assertEquals(4, q.options.size)
        ui { model.pick(q.options.first { it != q.ids[0] }) }; picture("10-quiz")
        ui { model.nextQuestion() }
        for (i in 1..9) ui { model.pick(model.quiz!!.ids[i]); model.nextQuestion() }
        assertEquals(9, model.quiz!!.right); picture("11-score")
        assertEquals(1, model.dueIds.size)
        ui { model.startQuiz(false); model.openAnswer() }; picture("12-recall")
    }

    @Test fun settingsHelpAndDark() {
        ui { model.open("settings") }; picture("13-settings")
        ui { model.saveKey("hello") }; assertEquals("", model.key)
        ui { model.saveKey("sk-thisisnotarealkey1234") }; assertEquals("sk-thisisnotarealkey1234", model.key)
        ui { model.removeKey(); model.theme("dark") }
        ui { model.open("help") }; picture("14-help-dark")
        ui { model.tab("home") }; picture("15-home-dark")
        ui { model.openPhrase("2-13", model.book!!.situation.getValue("basics").ids) }; picture("16-phrase-dark")
        assertTrue(model.st.theme == "dark")
    }
}
