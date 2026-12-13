package com.mut2.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

private const val VERSION_MANIFEST_URL =
    "https://github.com/maximmoolidHjHP53/Mut2/releases/download/latest/version.json"

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
)

private fun currentVersionCode(context: Context): Long {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
}

private suspend fun fetchLatestVersion(): AppUpdateInfo? = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL(VERSION_MANIFEST_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            instanceFollowRedirects = true
        }
        if (conn.responseCode != 200) return@runCatching null
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(text)
        AppUpdateInfo(
            versionCode = json.optInt("versionCode", 0),
            versionName = json.optString("versionName", ""),
            apkUrl = json.optString("apkUrl", ""),
            notes = json.optString("notes", ""),
        )
    }.getOrNull()
}

private suspend fun downloadApkFile(
    context: Context,
    apkUrl: String,
    onProgress: (Float) -> Unit,
): File? = withContext(Dispatchers.IO) {
    runCatching {
        val outFile = File(context.cacheDir, "mut2-update.apk")
        if (outFile.exists()) outFile.delete()
        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 15000
            instanceFollowRedirects = true
        }
        if (conn.responseCode != 200) return@runCatching null
        val totalBytes = conn.contentLength.toLong()
        var downloaded = 0L
        conn.inputStream.use { input ->
            FileOutputStream(outFile).use { output ->
                val buf = ByteArray(8192)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    downloaded += read
                    if (totalBytes > 0L) {
                        onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        }
        outFile
    }.getOrNull()
}

private fun launchApkInstaller(context: Context, apkFile: File) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        val permIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(permIntent)
        return
    }
    val apkUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile,
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(installIntent)
}

@Composable
fun Mut2InAppUpdateChecker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val remote = fetchLatestVersion() ?: return@LaunchedEffect
        if (remote.versionCode > currentVersionCode(context) && remote.apkUrl.isNotBlank()) {
            availableUpdate = remote
        }
    }

    val update = availableUpdate ?: return

    AlertDialog(
        onDismissRequest = { if (!downloading) availableUpdate = null },
        containerColor = Color(0xFF1C1C1E),
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = "New Update Available (v${update.versionName})",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = update.notes.ifBlank { "A new version of Mut2 is ready to install." },
                    color = Color(0xFFD1D1D6),
                    fontSize = 14.sp,
                )
                if (downloading) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = Color(0xFF0095F6),
                        trackColor = Color(0xFF2C2C2E),
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Downloading update… ${(progress * 100).toInt()}%",
                        color = Color(0xFFA8A8A8),
                        fontSize = 12.sp,
                    )
                }
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = errorMsg.orEmpty(), color = Color(0xFFFF453A), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !downloading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0095F6),
                    contentColor = Color.White,
                ),
                onClick = {
                    downloading = true
                    errorMsg = null
                    progress = 0f
                    scope.launch {
                        val file = downloadApkFile(context, update.apkUrl) { pct ->
                            progress = pct
                        }
                        downloading = false
                        if (file != null && file.exists()) {
                            launchApkInstaller(context, file)
                        } else {
                            errorMsg = "Download failed. Please check your connection and try again."
                        }
                    }
                },
            ) {
                Text(text = if (downloading) "Downloading..." else "Update Now", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = { availableUpdate = null }) {
                    Text(text = "Later", color = Color(0xFFA8A8A8))
                }
            }
        },
    )
}
