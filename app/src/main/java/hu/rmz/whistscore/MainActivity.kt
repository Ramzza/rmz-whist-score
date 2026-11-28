package hu.rmz.whistscore

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import hu.rmz.whistscore.data.Sharing
import hu.rmz.whistscore.ui.AppState
import hu.rmz.whistscore.ui.GameScreen
import hu.rmz.whistscore.ui.HistoryScreen
import hu.rmz.whistscore.ui.HomeScreen
import hu.rmz.whistscore.ui.NewGameScreen
import hu.rmz.whistscore.ui.WhistTheme
import hu.rmz.whistscore.ui.RulesScreen
import hu.rmz.whistscore.ui.Screen
import hu.rmz.whistscore.ui.StatsScreen
import hu.rmz.whistscore.ui.toast

class MainActivity : ComponentActivity() {
    private val app: AppState get() = (application as WhistApp).state

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            WhistTheme {
                Surface { AppRoot(app) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Más alkalmazásból (pl. WhatsApp) megnyitott / megosztott JSON fájl importálása. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(intent.streamUri())
            Intent.ACTION_SEND_MULTIPLE -> intent.streamUris()
            else -> emptyList()
        }
        if (uris.isEmpty()) return
        val report = app.importTexts(uris.map { Sharing.readUri(this, it) })
        toast(this, report.message)
        app.goHome()
        app.navigate(Screen.History)
    }

    @Suppress("DEPRECATION")
    private fun Intent.streamUri(): Uri? =
        if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else getParcelableExtra(Intent.EXTRA_STREAM)

    @Suppress("DEPRECATION")
    private fun Intent.streamUris(): List<Uri> =
        (if (Build.VERSION.SDK_INT >= 33) getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)).orEmpty()
}

@Composable
private fun AppRoot(app: AppState) {
    val ctx = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val report = app.importTexts(uris.map { Sharing.readUri(ctx, it) })
            toast(ctx, report.message)
            if (app.screen != Screen.History) app.navigate(Screen.History)
        }
    }
    val onImport = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/*")) }

    BackHandler(enabled = app.stack.size > 1) { app.back() }

    when (app.screen) {
        Screen.Home -> HomeScreen(app, onImport)
        Screen.NewGame -> NewGameScreen(app)
        Screen.Game -> {
            val s = app.session
            if (s != null) GameScreen(app, s) else HomeScreen(app, onImport)
        }
        Screen.History -> HistoryScreen(app, onImport)
        Screen.Stats -> StatsScreen(app)
        Screen.Rules -> RulesScreen(app)
    }
}
