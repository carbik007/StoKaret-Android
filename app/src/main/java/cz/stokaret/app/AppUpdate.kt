package cz.stokaret.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val REPO = "carbik007/StoKaret-Android"
private data class UpdateRelease(val version: String, val notes: String, val apk: String)
private fun versionParts(value: String): List<Int>? = Regex("v?([0-9]+)\\.([0-9]+)\\.([0-9]+)").matchEntire(value)?.groupValues?.drop(1)?.map { it.toIntOrNull() ?: return null }
private fun newer(candidate: String, current: String): Boolean {
    val a = versionParts(candidate) ?: return false
    val b = versionParts(current) ?: return false
    for (i in 0..2) if (a[i] != b[i]) return a[i] > b[i]
    return false
}
private suspend fun checkRelease(context: Context): UpdateRelease? = withContext(Dispatchers.IO) {
    val current = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    val connection = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "StoKaret/$current")
        if (connection.responseCode == 404) return@withContext null
        check(connection.responseCode == 200)
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val tag = json.getString("tag_name")
        if (json.optBoolean("draft") || json.optBoolean("prerelease") || !newer(tag, current)) return@withContext null
        val assets = json.getJSONArray("assets")
        val expected = "https://github.com/$REPO/releases/download/$tag/StoKaret-${tag.removePrefix("v")}.apk"
        for (i in 0 until assets.length()) {
            if (assets.getJSONObject(i).optString("browser_download_url") == expected) {
                return@withContext UpdateRelease(tag, json.optString("body").take(4000), expected)
            }
        }
        error("Missing release APK")
    } finally { connection.disconnect() }
}
@Composable
private fun UpdateDialog(release: UpdateRelease, close: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(onDismissRequest = close, title = { Text("StoKaret ${release.version}") },
        text = { Text(tr("Je dostupná nová verze aplikace.") + "\n\n" + release.notes.take(1200)) },
        confirmButton = { TextButton(onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.apk))) }
                .onFailure { android.widget.Toast.makeText(context, "GitHub: ${it.message}", android.widget.Toast.LENGTH_LONG).show() }
            close()
        }) { Text(tr("Stáhnout aktualizaci")) } },
        dismissButton = { TextButton(onClick = close) { Text(tr("Později")) } })
}
@Composable
internal fun AutomaticUpdatePrompt() {
    val context = LocalContext.current
    var release by remember { mutableStateOf<UpdateRelease?>(null) }
    LaunchedEffect(Unit) {
        try { release = checkRelease(context) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
    }
    release?.let { UpdateDialog(it) { release = null } }
}
@Composable
internal fun ManualUpdateButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<UpdateRelease?>(null) }
    var status by remember { mutableStateOf(0) }
    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
        busy = true; status = 0
        scope.launch {
            try { release = checkRelease(context); if (release == null) status = 1 }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { status = 2 }
            finally { busy = false }
        }
    }) { Text(tr(if (busy) "Kontroluji aktualizace…" else "Zkontrolovat aktualizace")) }
    if (status != 0) Text(tr(if (status == 1) "Novější vydání není dostupné." else "Kontrola aktualizací se nezdařila."))
    release?.let { UpdateDialog(it) { release = null } }
}
