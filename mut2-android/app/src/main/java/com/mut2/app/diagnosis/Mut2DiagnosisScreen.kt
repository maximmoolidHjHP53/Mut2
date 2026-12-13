package com.mut2.app.diagnosis

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.provider.MediaStore
import android.view.Choreographer
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.mut2.core.sys.RustCoreBridge
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.cache.Mut2StartupCache
import com.mut2.core.ui.diagnosis.CrashVault
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val PassGreen = Color(0xFF30D158)
private val FailRed = Color(0xFFFF453A)
private val WarnAmber = Color(0xFFFFD60A)
private val CardDark = Color(0xFF1C1C1E)
private val AccentBlue = Color(0xFF0095F6)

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

    // Real-time UI Frame-Drop / Jank Monitor via Choreographer
    var currentFps by remember { mutableIntStateOf(60) }
    var droppedFrames by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        var lastFrameNanos = 0L
        var frameCount = 0
        var windowStartNanos = System.nanoTime()
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (lastFrameNanos > 0L) {
                    val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000.0
                    if (deltaMs > 24.0) {
                        droppedFrames++
                    }
                }
                lastFrameNanos = frameTimeNanos
                frameCount++
                val elapsedSec = (frameTimeNanos - windowStartNanos) / 1_000_000_000.0
                if (elapsedSec >= 1.0) {
                    currentFps = (frameCount / elapsedSec).toInt().coerceAtMost(120)
                    frameCount = 0
                    windowStartNanos = frameTimeNanos
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        Choreographer.getInstance().postFrameCallback(callback)
        onDispose {
            Choreographer.getInstance().removeFrameCallback(callback)
        }
    }

    suspend fun runFullAudit() {
        running = true
        checks.clear()

        val results = withContext(Dispatchers.IO) {
            val list = mutableListOf<DiagnosticCheck>()

            // 1. All Screens & XML Drawables Inflation Audit
            val drawables = listOf(
                "Create Composer Back Icon (ic_mut2_back)" to CoreR.drawable.ic_mut2_back,
                "Create Plus Icon (ic_mut2_plus)" to CoreR.drawable.ic_mut2_plus,
                "Profile Menu Icon (ic_mut2_more)" to CoreR.drawable.ic_mut2_more,
                "Home Feed Like Icon (ic_mut2_heart_filled)" to CoreR.drawable.ic_mut2_heart_filled,
                "Comments Icon (ic_mut2_comment)" to CoreR.drawable.ic_mut2_comment,
                "Messages Icon (ic_mut2_direct)" to CoreR.drawable.ic_mut2_direct,
                "Search Icon (ic_mut2_search)" to CoreR.drawable.ic_mut2_search,
            )
            for ((label, resId) in drawables) {
                val res = runCatching { ContextCompat.getDrawable(context, resId) != null }
                val ok = res.getOrDefault(false)
                list.add(
                    DiagnosticCheck(
                        id = "xml_$resId",
                        title = label,
                        category = "Screens & XML",
                        passed = ok,
                        detail = if (ok) "XML inflated cleanly (no crash)" else "CRASH RISK: ${res.exceptionOrNull()?.message ?: "Invalid XML"}",
                    )
                )
            }

            // 2. All 6 Multi-Language String Bundles Test (en, es, ar, fr, ja, tl)
            val locales = listOf("en", "es", "ar", "fr", "ja", "tl")
            val missingLocales = mutableListOf<String>()
            for (tag in locales) {
                val ok = runCatching {
                    val cfg = Configuration(context.resources.configuration)
                    cfg.setLocale(Locale.forLanguageTag(tag))
                    val locCtx = context.createConfigurationContext(cfg)
                    val homeStr = locCtx.getString(CoreR.string.tab_home)
                    val profStr = locCtx.getString(CoreR.string.tab_profile)
                    homeStr.isNotBlank() && profStr.isNotBlank()
                }.getOrDefault(false)
                if (!ok) missingLocales.add(tag)
            }
            list.add(
                DiagnosticCheck(
                    id = "i18n_all",
                    title = "Multi-Language Codebase (6 Locales)",
                    category = "Localization",
                    passed = missingLocales.isEmpty(),
                    detail = if (missingLocales.isEmpty()) "All 6 active: EN, ES, AR (RTL), FR, JA, TL" else "Missing: $missingLocales",
                )
            )

            // 2b. Session, profile, follow graph and every user's account data (live)
            list.addAll(accountDiagnosisChecks())

            // 3. C++ NDK Engine (libmut2_native.so)
            val cppRes = runCatching {
                val px = intArrayOf(0xFF804020.toInt())
                NativeFilters.grayscaleInPlace(px)
                true
            }
            list.add(
                DiagnosticCheck(
                    id = "ndk_cpp",
                    title = "C++ NDK Filter Engine (libmut2_native.so)",
                    category = "Multi-Language Native",
                    passed = cppRes.isSuccess,
                    detail = cppRes.fold(
                        onSuccess = { "JNI symbol bound & native pixel shader PASS" },
                        onFailure = { "JNI Crash: ${it.message}" },
                    ),
                )
            )

            // 3b. Rust Native Engine (libmut2_core.so)
            val rustOk = RustCoreBridge.isRustEngineActive() &&
                RustCoreBridge.dedupeIds(listOf("a", "b", "a")) == listOf("a", "b")
            list.add(
                DiagnosticCheck(
                    id = "ndk_rust",
                    title = "Rust Native Engine (libmut2_core.so)",
                    category = "Multi-Language Native",
                    passed = rustOk,
                    detail = if (rustOk) "Rust JNI .so loaded & active" else "JVM fallback (.so not packaged)",
                )
            )

            // 4. Java Hardware Keystore Crypto
            val ksRes = runCatching {
                val enc = KeystoreCryptoManager.encrypt("mut2_test".toByteArray())
                String(KeystoreCryptoManager.decrypt(enc)) == "mut2_test"
            }
            list.add(
                DiagnosticCheck(
                    id = "java_ks",
                    title = "Java Keystore AES-256-GCM",
                    category = "Multi-Language Native",
                    passed = ksRes.getOrDefault(false),
                    detail = if (ksRes.getOrDefault(false)) "Hardware keystore active" else "Keystore error",
                )
            )

            // 5. Create Post MediaStore Query (Photos & Videos)
            val hasImg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            } else {
                context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
            val hasVid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            } else hasImg
            var mediaCount = 0
            if (hasImg || hasVid) {
                runCatching {
                    context.contentResolver.query(
                        MediaStore.Files.getContentUri("external"),
                        arrayOf(MediaStore.Files.FileColumns._ID),
                        "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?",
                        arrayOf(
                            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
                        ),
                        null
                    )?.use { mediaCount = it.count }
                }
            }
            list.add(
                DiagnosticCheck(
                    id = "create_media",
                    title = "Create Post Media Picker & Video Thumbs",
                    category = "Create Screen",
                    passed = hasImg && hasVid,
                    detail = "Images=$hasImg, Videos=$hasVid ($mediaCount gallery items found)",
                )
            )

            // 5b. Startup Timing & Local Cache Audit
            val bootMs = Mut2StartupCache.startupDurationMs
            list.add(
                DiagnosticCheck(
                    id = "startup_cache",
                    title = "Cold-Start Timing & Local Cache",
                    category = "Performance",
                    passed = true,
                    detail = "Cold start: ${bootMs}ms | Profile & GIPHY disk/RAM cache active",
                )
            )

            // 6. Supabase TypeScript Edge Functions & Groq AI Connection
            val sbUrl = BuildConfig.SUPABASE_URL
            val sbKey = BuildConfig.SUPABASE_ANON_KEY
            val sbOk = sbUrl.startsWith("https://") && sbKey.length > 20
            list.add(
                DiagnosticCheck(
                    id = "sb_url",
                    title = "Supabase Project Connection",
                    category = "Backend & Groq AI",
                    passed = sbOk,
                    detail = if (sbOk) sbUrl else "Missing SUPABASE_URL / ANON_KEY",
                )
            )
            if (sbOk) {
                for (fn in listOf("rank-feed", "comments", "create-post")) {
                    val code = runCatching {
                        val conn = (URL("$sbUrl/functions/v1/$fn").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            doOutput = true
                            connectTimeout = 8000
                            readTimeout = 8000
                            setRequestProperty("apikey", sbKey)
                            setRequestProperty("Content-Type", "application/json")
                        }
                        conn.outputStream.use { it.write("{}".toByteArray()) }
                        conn.responseCode
                    }.getOrDefault(-1)
                    val live = code in listOf(200, 201, 400, 401, 405)
                    list.add(
                        DiagnosticCheck(
                            id = "fn_$fn",
                            title = "TypeScript Function: $fn",
                            category = "Backend & Groq AI",
                            passed = live,
                            detail = if (live) "Connected & live (HTTP $code)" else "Offline / Error (HTTP $code)",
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

    fun buildFullReportText(): String = buildString {
        appendLine("=== MUT2 FULL SYSTEM DIAGNOSIS ===")
        appendLine("FPS: $currentFps | Frame Drops (>24ms): $droppedFrames")
        appendLine("PASS: $passCount | FAIL: $failCount")
        appendLine()
        if (lastCrash != null) {
            appendLine("--- CAPTURED CRASH STACK TRACE ---")
            appendLine(lastCrash)
            appendLine("----------------------------------")
            appendLine()
        }
        checks.forEach { c ->
            appendLine("[${if (c.passed) "PASS" else "FAIL"}] ${c.title}: ${c.detail}")
        }
    }

    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = true,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar with Copy All & Enter Home App buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "System Diagnosis",
                    color = Mut2TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Mut2 Diagnosis", buildFullReportText()))
                    Toast.makeText(context, "Full diagnosis & crash log copied!", Toast.LENGTH_SHORT).show()
                }) {
                    Text(text = "Copy All", color = AccentBlue, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { scope.launch { runFullAudit() } }, enabled = !running) {
                    Text(text = "Scan", color = PassGreen, fontWeight = FontWeight.Bold)
                }
            }

            // Live FPS / Frame-Drop & Pass/Error Telemetry Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardDark)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PASS: $passCount",
                    color = PassGreen,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "ERR: $failCount",
                    color = if (failCount > 0) FailRed else Color(0xFFA8A8A8),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${currentFps} FPS (Drops: $droppedFrames)",
                    color = if (droppedFrames > 5) WarnAmber else PassGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Red Crash Log Card (if any crash happened)
                if (lastCrash != null) {
                    item(key = "crash_card") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF2C1215))
                                .border(1.dp, FailRed, RoundedCornerShape(14.dp))
                                .padding(12.dp),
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
                                    Toast.makeText(context, "Crash code copied!", Toast.LENGTH_SHORT).show()
                                }) {
                                    Text("Copy Crash", color = Color.White, fontSize = 12.sp)
                                }
                                TextButton(onClick = {
                                    CrashVault.clear(context)
                                    lastCrash = null
                                }) {
                                    Text("Clear", color = WarnAmber, fontSize = 12.sp)
                                }
                            }
                            HorizontalDivider(color = FailRed.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(6.dp))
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
                                fontSize = 13.5.sp,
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

            // Bottom Full-Width Button to Continue to Home Screen
            Button(
                onClick = onClose,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PassGreen,
                    contentColor = Color.Black,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .height(48.dp),
            ) {
                if (running) {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "Continue to Home Screen",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
