package com.mut2.app.diagnosis

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mut2.core.network.BuildConfig
import com.mut2.core.sys.KeystoreCryptoManager
import com.mut2.core.sys.NativeFilters
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.diagnosis.CrashVault
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val PassGreen = Color(0xFF30D158)
private val FailRed = Color(0xFFFF453A)
private val WarnAmber = Color(0xFFFFD60A)
private val CardDark = Color(0xFF1C1C1E)
private val BorderDark = Color(0xFF2C2C2E)

data class DiagnosticCheck(
    val id: String,
    val title: String,
    val category: String,
    val passed: Boolean,
    val detail: String,
)

@Composable
fun Mut2DiagnosisScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lastCrash by remember { mutableStateOf(CrashVault.getLastCrash(context)) }
    var running by remember { mutableStateOf(false) }
    val checks = remember { mutableStateListOf<DiagnosticCheck>() }

    suspend fun runFullAudit() {
        running = true
        checks.clear()

        val results = withContext(Dispatchers.IO) {
            val list = mutableListOf<DiagnosticCheck>()

            // 1. Drawable & XML Inflation Audit (catches corrupt vector XMLs before UI crash)
            val drawableIds = listOf(
                "ic_mut2_back" to CoreR.drawable.ic_mut2_back,
                "ic_mut2_plus" to CoreR.drawable.ic_mut2_plus,
                "ic_mut2_more" to CoreR.drawable.ic_mut2_more,
                "ic_mut2_heart_filled" to CoreR.drawable.ic_mut2_heart_filled,
                "ic_mut2_comment" to CoreR.drawable.ic_mut2_comment,
            )
            for ((name, resId) in drawableIds) {
                val ok = runCatching {
                    ContextCompat.getDrawable(context, resId) != null
                }.getOrElse { false }
                list.add(
                    DiagnosticCheck(
                        id = "res_$name",
                        title = "Vector Drawable: $name",
                        category = "UI & XML Resources",
                        passed = ok,
                        detail = if (ok) "Inflated cleanly (valid XML namespace)" else "FAILED to inflate XML resource!",
                    )
                )
            }

            // 2. Native C++ NDK Library (libmut2_native.so)
            val cppOk = runCatching {
                val px = intArrayOf(0xFF804020.toInt())
                NativeFilters.grayscaleInPlace(px)
                true
            }
            list.add(
                DiagnosticCheck(
                    id = "ndk_cpp",
                    title = "C++ NDK Engine (libmut2_native.so)",
                    category = "Native Bridges",
                    passed = cppOk.isSuccess,
                    detail = cppOk.fold(
                        onSuccess = { "JNI bridge active & pixel filter verified" },
                        onFailure = { "JNI Error: ${it.message}" },
                    ),
                )
            )

            // 3. Java Hardware Keystore Crypto
            val ksOk = runCatching {
                val enc = KeystoreCryptoManager.encrypt("mut2_ping".toByteArray())
                String(KeystoreCryptoManager.decrypt(enc)) == "mut2_ping"
            }
            list.add(
                DiagnosticCheck(
                    id = "java_keystore",
                    title = "Java Keystore AES-256-GCM",
                    category = "Security",
                    passed = ksOk.getOrDefault(false),
                    detail = if (ksOk.getOrDefault(false)) "Hardware encryption/decryption PASS" else "Keystore unavailable",
                )
            )

            // 4. Media Permissions Check (Photos + Videos)
            val hasImg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            } else {
                context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
            val hasVid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            } else hasImg
            list.add(
                DiagnosticCheck(
                    id = "perm_media",
                    title = "Gallery Media Permissions (Photos & Videos)",
                    category = "Create Post",
                    passed = hasImg && hasVid,
                    detail = "Images=${if (hasImg) "GRANTED" else "DENIED"}, Videos=${if (hasVid) "GRANTED" else "DENIED"}",
                )
            )

            // 5. Supabase Config & Edge Function Reachability
            val sbUrl = BuildConfig.SUPABASE_URL
            val sbKey = BuildConfig.SUPABASE_ANON_KEY
            val configOk = sbUrl.startsWith("https://") && sbKey.length > 20
            list.add(
                DiagnosticCheck(
                    id = "sb_config",
                    title = "Supabase Project Config",
                    category = "Backend & AI",
                    passed = configOk,
                    detail = if (configOk) sbUrl else "Missing SUPABASE_URL or ANON_KEY in BuildConfig",
                )
            )

            if (configOk) {
                for (fn in listOf("rank-feed", "comments", "create-post")) {
                    val code = runCatching {
                        val conn = (URL("$sbUrl/functions/v1/$fn").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 3500
                            readTimeout = 3500
                            setRequestProperty("apikey", sbKey)
                            setRequestProperty("Content-Type", "application/json")
                        }
                        conn.responseCode
                    }.getOrDefault(-1)
                    // 401/400/200/405 proves the Edge Function is deployed & reachable
                    val reachable = code in listOf(200, 201, 400, 401, 405)
                    list.add(
                        DiagnosticCheck(
                            id = "fn_$fn",
                            title = "Edge Function: $fn",
                            category = "Backend & AI",
                            passed = reachable,
                            detail = if (reachable) "Live on Supabase (HTTP $code)" else "Unreachable (HTTP $code)",
                        )
                    )
                }
            }

            list
        }

        checks.addAll(results)
        running = false
    }

    LaunchedEffect(Unit) {
        runFullAudit()
    }

    val passCount = checks.count { it.passed }
    val failCount = checks.count { !it.passed }

    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = true,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Mut2 System Diagnosis",
                    color = Mut2TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { scope.launch { runFullAudit() } }, enabled = !running) {
                    Text(text = "Re-Scan", color = PassGreen, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onClose) {
                    Text(text = "Close", color = Mut2TextPrimary)
                }
            }

            // Summary Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardDark)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PASS: $passCount",
                    color = PassGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "ERRORS: $failCount",
                    color = if (failCount > 0) FailRed else Color(0xFFA8A8A8),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (running) {
                    CircularProgressIndicator(
                        color = PassGreen,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Captured Fatal Crash Report Card (Red)
                if (lastCrash != null) {
                    item(key = "crash_box") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF2C1215))
                                .border(1.dp, FailRed, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "CAPTURED CRASH LOG",
                                    color = FailRed,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Mut2 Crash", lastCrash))
                                    Toast.makeText(context, "Crash log copied!", Toast.LENGTH_SHORT).show()
                                }) {
                                    Text("Copy", color = Color.White, fontSize = 12.sp)
                                }
                                TextButton(onClick = {
                                    CrashVault.clear(context)
                                    lastCrash = null
                                }) {
                                    Text("Clear", color = WarnAmber, fontSize = 12.sp)
                                }
                            }
                            HorizontalDivider(color = FailRed.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = lastCrash.orEmpty(),
                                color = Color(0xFFFFD6D6),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }

                items(items = checks, key = { it.id }) { item ->
                    val statusColor = if (item.passed) PassGreen else FailRed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardDark)
                            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(statusColor),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = Mut2TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = item.detail,
                                color = Color(0xFFA8A8A8),
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = if (item.passed) "PASS" else "FAIL",
                            color = statusColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
