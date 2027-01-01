package uk.newbroman.phrasemaster

import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import uk.newbroman.phrasemaster.engine.Support
import uk.newbroman.phrasemaster.ui.App
import uk.newbroman.phrasemaster.ui.AppTheme

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()
    private var supportVersion by mutableIntStateOf(0)
    private lateinit var support: Support

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bars done properly (BASELINE item 4): transparent in the theme up to Android 14, edge to edge by itself from 15.
        // ui/App.kt pads every screen with WindowInsets.safeDrawing.
        if (Build.VERSION.SDK_INT < 35) WindowCompat.setDecorFitsSystemWindows(window, false)
        model.explainIn(getString(R.string.book_lang))
        volumeControlStream = AudioManager.STREAM_MUSIC
        support = Support(this) { supportVersion++ }
        support.start()
        setContent {
            AppTheme(model.st.theme) {
                BackHandler(enabled = model.nav.size > 1) { model.back() }
                App(model, support, supportVersion)
            }
        }
    }

    override fun onStop() { if (!isChangingConfigurations) model.away(); super.onStop() }
    override fun onDestroy() { support.end(); super.onDestroy() }
}
