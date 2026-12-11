package com.mut2.feature.feed.ui.components

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import java.io.File
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.feature.feed.R
import com.mut2.feature.feed.model.CommentUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.concurrent.ConcurrentHashMap

private val SheetBackground = Color(0xFF1C1C1E)
private val ReplyBannerBg = Color(0xFF262629)
private val DividerColor = Color(0xFF2C2C2E)
private val SecondaryText = Color(0xFFA8A8A8)
private val InputBorder = Color(0xFF3A3A3C)
private val DragHandleColor = Color(0xFF636366)
private val LikedColor = Color(0xFFFF3040)
private val AccentBlue = Color(0xFF0095F6)
private val MentionBlue = Color(0xFF4799FF)
private val EmojiReactions = listOf("❤️", "🙌", "🔥", "👏", "😢", "😍", "😮", "😂")

private const val GIPHY_API_KEY = "RTUwFs8WOiFqRq0K9UBkWS0OlUy3tVza"

private fun giphyEndpoint(trending: Boolean, encodedQuery: String = ""): String {
    val s = "/"
    val host = "api." + "giphy.com"
    val base = "https:$s$s$host${s}v1${s}gifs"
    return if (trending) {
        "$base${s}trending?api_key=$GIPHY_API_KEY&limit=24&offset=0&rating=pg-13"
    } else {
        "$base${s}search?api_key=$GIPHY_API_KEY&q=$encodedQuery&limit=24&offset=0&rating=pg-13"
    }
}

data class GiphyGifItem(
    val id: String,
    val previewUrl: String,
    val fullUrl: String,
)

private sealed interface GiphyLoadResult {
    data class Success(val items: List<GiphyGifItem>) : GiphyLoadResult
    data class Error(val message: String) : GiphyLoadResult
}

private object GiphyLocalCache {
    private const val PREFS = "mut2_giphy_cache_v3"
    private val memCache = ConcurrentHashMap<String, List<GiphyGifItem>>()

    fun get(context: Context, key: String): List<GiphyGifItem>? {
        memCache[key]?.let { return it }
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("q_$key", null) ?: return null
        return parseItems(raw).takeIf { it.isNotEmpty() }?.also { memCache[key] = it }
    }

    fun put(context: Context, key: String, items: List<GiphyGifItem>) {
        if (items.isEmpty()) return
        memCache[key] = items
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("previewUrl", item.previewUrl)
                put("fullUrl", item.fullUrl)
            })
        }
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("q_$key", arr.toString())
            .apply()
    }

    private fun parseItems(raw: String): List<GiphyGifItem> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val id = obj.optString("id")
            val preview = obj.optString("previewUrl")
            val full = obj.optString("fullUrl")
            if (id.isNotBlank() && preview.isNotBlank() && full.isNotBlank()) GiphyGifItem(id, preview, full) else null
        }
    }.getOrDefault(emptyList())
}

private suspend fun fetchGiphyGifs(context: Context, query: String): GiphyLoadResult {
    val normKey = query.trim().lowercase().ifEmpty { "__trending__" }
    GiphyLocalCache.get(context, normKey)?.let { return GiphyLoadResult.Success(it) }

    return withContext(Dispatchers.IO) {
        try {
            val endpoint = if (normKey == "__trending__") {
                giphyEndpoint(trending = true)
            } else {
                giphyEndpoint(trending = false, encodedQuery = URLEncoder.encode(query.trim(), "UTF-8"))
            }
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                Log.e("Mut2Giphy", "HTTP $code: $body")
                return@withContext GiphyLoadResult.Error("GIPHY error (HTTP $code)")
            }
            val dataArr = JSONObject(body).optJSONArray("data")
                ?: return@withContext GiphyLoadResult.Error("Invalid GIPHY response")
            val list = ArrayList<GiphyGifItem>(dataArr.length())
            for (i in 0 until dataArr.length()) {
                val obj = dataArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val images = obj.optJSONObject("images") ?: continue
                val fixedSmall = images.optJSONObject("fixed_width_small")?.optString("url").orEmpty()
                val fixedWidth = images.optJSONObject("fixed_width")?.optString("url").orEmpty()
                val downsized = images.optJSONObject("downsized")?.optString("url").orEmpty()
                val preview = fixedSmall.ifBlank { fixedWidth }.ifBlank { downsized }
                val full = fixedWidth.ifBlank { downsized }.ifBlank { preview }
                if (id.isNotBlank() && preview.isNotBlank()) {
                    list.add(GiphyGifItem(id = id, previewUrl = preview, fullUrl = full))
                }
            }
            if (list.isNotEmpty()) GiphyLocalCache.put(context, normKey, list)
            GiphyLoadResult.Success(list)
        } catch (e: Exception) {
            Log.e("Mut2Giphy", "Request failed", e)
            GiphyLoadResult.Error(e.message ?: "Network error loading GIFs")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Mut2CommentsBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    comments: List<CommentUiModel> = emptyList(),
    loading: Boolean = false,
    selfUsername: String = "",
    selfAvatarUrl: String? = null,
    onSendComment: (text: String, parentCommentId: String?, replyToUsername: String?) -> Unit = { _, _, _ -> },
    onSendGif: (gifUrl: String, parentCommentId: String?, replyToUsername: String?) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val gridColumns = if (screenWidthDp >= 600) 4 else 3
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var draft by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<CommentUiModel?>(null) }
    var gifPickerOpen by remember { mutableStateOf(false) }
    var gifSearch by remember { mutableStateOf("") }
    var gifRetryTick by remember { mutableIntStateOf(0) }
    var gifResults by remember { mutableStateOf<List<GiphyGifItem>>(emptyList()) }
    var gifLoading by remember { mutableStateOf(false) }
    var gifError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(gifPickerOpen, gifSearch, gifRetryTick) {
        if (!gifPickerOpen) return@LaunchedEffect
        val key = gifSearch.trim().lowercase().ifEmpty { "__trending__" }
        val cached = GiphyLocalCache.get(context, key)
        if (cached != null && gifRetryTick == 0) {
            gifResults = cached
            gifError = null
            gifLoading = false
        } else {
            gifLoading = true
            gifError = null
            if (gifSearch.isNotBlank()) delay(400)
            when (val res = fetchGiphyGifs(context, gifSearch)) {
                is GiphyLoadResult.Success -> {
                    gifResults = res.items
                    gifError = null
                }
                is GiphyLoadResult.Error -> {
                    gifResults = emptyList()
                    gifError = res.message
                }
            }
            gifLoading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBackground,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { DragHandle() },
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.cm_title),
                    color = Mut2TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = DividerColor)

            if (loading && comments.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Mut2TextPrimary, strokeWidth = 2.dp)
                }
            } else if (comments.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(text = stringResource(R.string.cm_placeholder), color = SecondaryText, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    items(items = comments, key = { it.id }) { comment ->
                        CommentRow(
                            comment = comment,
                            selfUsername = selfUsername,
                            selfAvatarUrl = selfAvatarUrl,
                            onReplyClick = { replyingTo = comment },
                        )
                    }
                }
            }

            if (gifPickerOpen) {
                HorizontalDivider(thickness = 0.5.dp, color = DividerColor)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .background(Color(0xFF141416))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF262629))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_mut2_search),
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (gifSearch.isEmpty()) {
                                Text(text = "Search GIPHY", color = SecondaryText, fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = gifSearch,
                                onValueChange = { gifSearch = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 13.sp, color = Mut2TextPrimary),
                                cursorBrush = SolidColor(Mut2TextPrimary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            text = "✕",
                            color = SecondaryText,
                            fontSize = 14.sp,
                            modifier = Modifier.clickable { gifPickerOpen = false }.padding(start = 8.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    when {
                        gifLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Mut2TextPrimary, strokeWidth = 2.dp)
                            }
                        }
                        gifError != null -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(text = gifError.orEmpty(), color = Color(0xFFFF453A), fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(onClick = { gifRetryTick++ }) {
                                    Text(text = "Retry", color = AccentBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        gifResults.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(text = "No GIFs found", color = SecondaryText, fontSize = 13.sp)
                            }
                        }
                        else -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(gridColumns),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(items = gifResults, key = { it.id }) { gif ->
                                    val req = remember(gif.previewUrl) {
                                        ImageRequest.Builder(context)
                                            .data(gif.previewUrl)
                                            .size(220, 220)
                                            .crossfade(false)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = req,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1.2f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF222226))
                                            .clickable {
                                                val parentId = replyingTo?.parentCommentId ?: replyingTo?.id
                                                val targetUser = replyingTo?.username
                                                onSendGif(gif.fullUrl, parentId, targetUser)
                                                replyingTo = null
                                                gifPickerOpen = false
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            replyingTo?.let { target ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ReplyBannerBg)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Replying to ${target.username}",
                        color = SecondaryText,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "✕",
                        color = SecondaryText,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { replyingTo = null }.padding(start = 8.dp),
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = DividerColor)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(top = 8.dp, bottom = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    EmojiReactions.forEach { emoji ->
                        Text(text = emoji, fontSize = 22.sp, modifier = Modifier.clickable { draft += emoji })
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarCircle(
                        username = selfUsername,
                        color = Color(0xFF2C2C2E),
                        avatarUrl = selfAvatarUrl,
                        size = 34.dp,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, InputBorder, RoundedCornerShape(22.dp))
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (draft.isEmpty()) {
                                val hintText = replyingTo?.let { "Reply to ${it.username}..." }
                                    ?: stringResource(R.string.cm_placeholder)
                                Text(text = hintText, fontSize = 13.5.sp, color = SecondaryText)
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                textStyle = TextStyle(fontSize = 13.5.sp, color = Mut2TextPrimary),
                                cursorBrush = SolidColor(Mut2TextPrimary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (draft.isBlank()) {
                            GifBadge(active = gifPickerOpen, onClick = { gifPickerOpen = !gifPickerOpen })
                        } else {
                            SendButton(onClick = {
                                val text = draft.trim()
                                if (text.isNotEmpty()) {
                                    val parentId = replyingTo?.parentCommentId ?: replyingTo?.id
                                    val targetUser = replyingTo?.username
                                    onSendComment(text, parentId, targetUser)
                                    draft = ""
                                    replyingTo = null
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DragHandle() {
    Box(
        modifier = Modifier
            .padding(top = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(DragHandleColor),
    )
}

@Composable
private fun CommentRow(
    comment: CommentUiModel,
    selfUsername: String,
    selfAvatarUrl: String?,
    onReplyClick: () -> Unit,
) {
    val context = LocalContext.current
    var liked by remember(comment.id) { mutableStateOf(comment.isLiked) }
    var count by remember(comment.id) { mutableLongStateOf(comment.likeCount) }
    val isReply = comment.parentCommentId != null

    // If this comment belongs to the signed-in user, always show their live Supabase avatar
    val effectiveRowAvatar = if (selfUsername.isNotBlank() && comment.username.equals(selfUsername, ignoreCase = true) && !selfAvatarUrl.isNullOrBlank()) {
        selfAvatarUrl
    } else {
        comment.avatarUrl
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 42.dp else 0.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AvatarCircle(
            username = comment.username,
            color = comment.avatarColor,
            avatarUrl = effectiveRowAvatar,
            size = if (isReply) 28.dp else 34.dp,
            fontSize = if (isReply) 11.sp else 13.sp,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = comment.username, color = Mut2TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = comment.age, color = SecondaryText, fontSize = 12.sp)
            }
            if (comment.text.isNotBlank() || !comment.replyToUsername.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                val styledBody = buildAnnotatedString {
                    val mention = comment.replyToUsername?.takeIf { it.isNotBlank() }
                    val cleanBody = if (mention != null && comment.text.startsWith("@$mention ")) {
                        comment.text.removePrefix("@$mention ")
                    } else if (mention != null && comment.text == "@$mention") {
                        ""
                    } else {
                        comment.text
                    }
                    if (mention != null) {
                        withStyle(SpanStyle(color = MentionBlue, fontWeight = FontWeight.Medium)) { append("@$mention") }
                        if (cleanBody.isNotBlank()) append(" ")
                    }
                    withStyle(SpanStyle(color = Mut2TextPrimary)) { append(cleanBody) }
                }
                Text(text = styledBody, fontSize = 13.5.sp)
            }

            comment.gifUrl?.let { url ->
                Spacer(modifier = Modifier.height(6.dp))
                val gifReq = remember(url) {
                    ImageRequest.Builder(context).data(url).size(360, 260).crossfade(false).build()
                }
                AsyncImage(
                    model = gifReq,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(180.dp)
                        .height(130.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF262629)),
                )
            }

            comment.imageStart?.let { start ->
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(start, comment.imageEnd ?: start))),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.cm_reply),
                color = SecondaryText,
                fontSize = 12.sp,
                modifier = Modifier.clickable(onClick = onReplyClick),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(if (liked) CoreR.drawable.ic_mut2_heart_filled else CoreR.drawable.ic_mut2_heart_outline),
                contentDescription = stringResource(CoreR.string.action_like),
                tint = if (liked) LikedColor else SecondaryText,
                modifier = Modifier.size(16.dp).clickable {
                    liked = !liked
                    count += if (liked) 1L else -1L
                },
            )
            if (count > 0L) {
                Text(text = NumberFormat.getIntegerInstance().format(count), color = SecondaryText, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun GifBadge(active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) AccentBlue else Color(0xFF2A2A2E))
            .border(1.dp, if (active) AccentBlue else InputBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = stringResource(R.string.cm_gif), color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SendButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .background(AccentBlue)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(CoreR.drawable.ic_send),
            contentDescription = stringResource(CoreR.string.action_send),
            tint = Color.White,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun AvatarCircle(
    username: String,
    color: Color,
    avatarUrl: String? = null,
    size: Dp,
    fontSize: TextUnit,
) {
    val context = LocalContext.current
    val req = remember(avatarUrl) {
        avatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
            val model: Any = if (url.startsWith("/")) File(url) else url
            ImageRequest.Builder(context)
                .data(model)
                .size(120, 120)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color(0xFF262626), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (req != null) {
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val initial = username.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty()
            if (initial.isNotEmpty()) {
                Text(text = initial, color = Color.White, fontSize = fontSize, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
