package app.voelgids.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.res.Resources
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.voelgids.R
import app.voelgids.core.Afrikaans
import app.voelgids.core.NotAnExport
import app.voelgids.data.Imported
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun SettingsScreen() {
    val book = LocalLibrary.current.book
    val actions = LocalActions.current
    val context = LocalContext.current
    val resources = LocalResources.current
    var busy by remember { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf<String?>(null) }
    var failed by rememberSaveable { mutableStateOf(false) }
    fun fail(text: Int) { failed = true; result = resources.getString(text) }
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        if (files.isNotEmpty()) actions.launch {
            busy = true; result = null; failed = false
            try {
                result = words(resources, actions.store.import(read(context, files)))
            } catch (_: NotAnExport) {
                fail(R.string.import_wrong_file)
            } catch (e: IOException) {
                Log.w("Import", "could not read the files", e)
                fail(R.string.import_failed)
            } finally { busy = false }
        }
    }
    Page {
        TopBar(stringResource(R.string.settings), onBack = actions.nav::back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(16.dp)) {
            Block(stringResource(R.string.import_title), stringResource(R.string.import_text)) {
                // some file apps don't call these CSV files, so any file may be chosen; the contents decide
                MainButton(stringResource(if (busy) R.string.import_busy else R.string.import_choose), Modifier.fillMaxWidth().padding(top = 6.dp), Icons.import, enabled = !busy) {
                    try { choose.launch(arrayOf("*/*")) } catch (_: ActivityNotFoundException) { fail(R.string.import_no_picker) }
                }
                result?.let { Text(it, Modifier.padding(top = 6.dp), fontWeight = FontWeight.SemiBold, color = if (failed) Ink.callout else Ink.green) }
            }
            Block(stringResource(R.string.about_data), stringResource(R.string.about_data_text, book.birds.size)) { Text(stringResource(R.string.about_map), style = Type.tiny, color = Ink.muted) }
        }
    }
}

@Composable
private fun Block(title: String, text: String, content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ink.card).padding(18.dp), Arrangement.spacedBy(8.dp)) {
    Text(title, style = Type.title.copy(fontSize = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp))); Text(text, color = Ink.soft); content()
}

private suspend fun read(context: Context, files: List<Uri>): List<String> = withContext(Dispatchers.IO) {
    files.map { uri -> (context.contentResolver.openInputStream(uri) ?: throw IOException("no such file")).bufferedReader().use { it.readText() } }
}

internal fun words(r: Resources, i: Imported) = listOfNotNull(
    r.getString(R.string.import_done, r.getQuantityString(R.plurals.sightings, i.sightings, i.sightings), r.getQuantityString(R.plurals.trips, i.trips, i.trips)),
    if (i.already > 0) r.getQuantityString(R.plurals.import_already, i.already, i.already) else null,
    if (i.unreadable > 0) r.getQuantityString(R.plurals.import_unreadable, i.unreadable, i.unreadable) else null,
).joinToString(" ")
