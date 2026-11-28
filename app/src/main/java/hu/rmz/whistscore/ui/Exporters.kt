package hu.rmz.whistscore.ui

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import hu.rmz.whistscore.data.Sharing
import hu.rmz.whistscore.model.Format
import hu.rmz.whistscore.model.Game
import hu.rmz.whistscore.model.HtmlReport

fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

fun gameFileBase(g: Game) = "whist_${Format.fileStamp(g.createdAt)}_${Format.safeFileName(g.players.joinToString("_") { it.name })}"

/** Fájl mentése letöltésként (rendszer fájlválasztó). */
@Composable
fun rememberFileSaver(mime: String): (fileName: String, content: String) -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        val content = pending
        pending = null
        if (uri != null && content != null) {
            toast(ctx, if (Sharing.writeToUri(ctx, uri, content)) "Fájl elmentve" else "Nem sikerült menteni")
        }
    }
    return { name, content ->
        pending = content
        launcher.launch(name)
    }
}

@Composable
fun rememberJsonSaver() = rememberFileSaver(Sharing.MIME_JSON)

fun shareJson(ctx: Context, fileName: String, content: String, whatsapp: Boolean) =
    Sharing.shareFile(ctx, fileName, Sharing.MIME_JSON, content, whatsapp, "Whist játék")

fun htmlReport(g: Game): String = HtmlReport.render(g, System.currentTimeMillis())

fun shareHtml(ctx: Context, g: Game, whatsapp: Boolean = false) =
    Sharing.shareFile(ctx, "${gameFileBase(g)}.html", Sharing.MIME_HTML, htmlReport(g), whatsapp, "Whist eredmény")
