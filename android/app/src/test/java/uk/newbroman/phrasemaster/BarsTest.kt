package uk.newbroman.phrasemaster

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BASELINE item 4, the parts a unit test can see: no enableEdgeToEdge() or bar-colour calls in the code, bar colours
 * in the theme only up to Android 14, and every screen drawn inside WindowInsets.safeDrawing (ui/App.kt).
 */
class BarsTest {
    private val src = File("src/main/java/uk/newbroman/phrasemaster")
    private val res = File("src/main/res")
    private fun code(f: File) = f.readText().replace(Regex("/\\*[\\s\\S]*?\\*/"), "").lines().joinToString("\n") { it.substringBefore("//") }

    @Test fun noDeprecatedBarCalls() {
        for (f in src.walk().filter { it.extension == "kt" })
            for (bad in listOf("enableEdgeToEdge", "setStatusBarColor", "setNavigationBarColor", "statusBarColor =", "navigationBarColor =", "Color.Black"))
                assertFalse("${f.name} uses $bad", code(f).contains(bad))
    }
    @Test fun barColoursOnlyBelowAndroid15() {
        val v35 = File(res, "values-v35/themes.xml").readText()
        assertFalse(v35.contains("statusBarColor") || v35.contains("navigationBarColor"))
        assertTrue(File(res, "values/themes.xml").readText().contains("@android:color/transparent"))
        val main = code(File(src, "MainActivity.kt"))
        assertTrue(main.contains("SDK_INT < 35") && main.contains("setDecorFitsSystemWindows(window, false)"))
    }
    @Test fun everyScreenIsInsideTheSafeArea() {
        val app = code(File(src, "ui/App.kt"))
        assertTrue(app.indexOf("windowInsetsPadding(WindowInsets.safeDrawing)") in 0 until app.indexOf("when (name)"))
        // screens are only ever drawn by App.kt
        for (f in src.walk().filter { it.extension == "kt" && it.name != "App.kt" }) assertFalse(f.name, Regex("(?<!fun )\\b(Home|Situation|Phrase|Show|Settings|Help)Screen\\(").containsMatchIn(code(f)))
    }
}
