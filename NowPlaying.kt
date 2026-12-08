package com.glassplayer.app

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.glassplayer.app.data.Song
import com.glassplayer.app.lyrics.LyricsOverlay
import com.glassplayer.app.ui.ArtImage
import com.glassplayer.app.ui.GlassBackground
import com.glassplayer.app.ui.SubText
import com.glassplayer.app.ui.Text
import com.glassplayer.app.ui.fmtTime

@OptIn(UnstableApi::class)
@Composable
fun NowPlayingScreen(
    vm: MusicViewModel,
    onClose: () -> Unit,
    onSleep: () -> Unit = {},
    onStyle: () -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onAlbum: (String) -> Unit = {},
    onArtist: (String) -> Unit = {},
    onWidgets: () -> Unit = {},
    onEqualizer: () -> Unit = {},
    onDetails: (Song) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val song = vm.currentSong ?: return
    val isPlaying = vm.isPlaying
    val positionMs = vm.positionMs
    val durationMs = vm.durationMs
    val showLyrics by vm.showLyrics.collectAsState()
    val lyrics by vm.currentLyrics.collectAsState()
    val isLoadingLyrics by vm.isLoadingLyrics.collectAsState()
    val videoMode by vm.videoMode.collectAsState()
    val player by vm.player.collectAsState()
    val currentItem by vm.currentItem.collectAsState()
    val fav = song.uri in vm.favorites

    var isFullScreenLandscape by remember { mutableStateOf(false) }

    DisposableEffect(isFullScreenLandscape) {
        if (isFullScreenLandscape) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (videoMode) {
            GlassBackground()
        } else {
            NowPlayingArtwork(song, currentItem?.artworkUri, Modifier.fillMaxSize())
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.30f),
                            0.18f to Color.Black.copy(alpha = 0.04f),
                            0.55f to Color.Black.copy(alpha = 0.04f),
                            0.78f to Color.Black.copy(alpha = 0.58f),
                            1f to Color.Black.copy(alpha = 0.88f),
                        )
                    ),
            )
        }

        if (isFullScreenLandscape && videoMode) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                ExoVideoSurface(
                    player = player,
                    modifier = Modifier.fillMaxSize(),
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                )
                IconButton(
                    onClick = { isFullScreenLandscape = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Keluar Layar Penuh", tint = Color.White)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = if (videoMode) 12.dp else 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup", tint = Color.White)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onEqualizer) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = "Equalizer", tint = Color.White)
                        }
                        IconButton(onClick = onStyle) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Gaya pemutar", tint = Color.White)
                        }
                        IconButton(onClick = onSleep) {
                            Icon(Icons.Rounded.Bedtime, contentDescription = "Timer tidur", tint = Color.White)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        videoMode -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.Black),
                            ) {
                                ExoVideoSurface(
                                    player = player,
                                    modifier = Modifier.fillMaxSize(),
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                                )
                                player?.playerError?.let { error ->
                                    Text(
                                        text = "Video gagal diputar: ${error.message ?: "stream tidak didukung"}",
                                        color = Color.White,
                                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { isFullScreenLandscape = true },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                                ) {
                                    Icon(Icons.Rounded.ScreenRotation, contentDescription = "Putar ke landscape", tint = Color.White)
                                }
                            }
                        }
                        showLyrics -> {
                            LyricsOverlay(
                                lyrics = lyrics,
                                isLoading = isLoadingLyrics,
                                positionMs = positionMs,
                                onSeek = { vm.seekTo(it) },
                            )
                        }
                        else -> Spacer(Modifier.fillMaxSize())
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = song.artist,
                            color = SubText,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(onClick = { vm.toggleFavorite(song) }) {
                        Icon(
                            imageVector = if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (fav) Color(0xFFE3A93A) else Color.White,
                        )
                    }

                    IconButton(onClick = { vm.toggleLyrics() }) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = "Lirik",
                            tint = if (showLyrics) Color(0xFFE3A93A) else Color.White.copy(alpha = 0.78f),
                        )
                    }
                    if (currentItem?.isYouTube == true) {
                        IconButton(onClick = { vm.toggleVideoMode() }) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = if (videoMode) "Putar audio" else "Putar video",
                                tint = if (videoMode) Color(0xFFE3A93A) else Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                val safeDuration = durationMs.coerceAtLeast(1L)
                Slider(
                    value = (positionMs.toFloat() / safeDuration).coerceIn(0f, 1f),
                    onValueChange = { frac -> vm.seekTo((frac * safeDuration).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(fmtTime(positionMs), color = SubText, fontSize = 12.sp)
                    Text(fmtTime(durationMs), color = SubText, fontSize = 12.sp)
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { vm.toggleRepeat() }) {
                        Icon(
                            imageVector = if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Ulangi",
                            tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) Color.White.copy(alpha = 0.7f) else Color(0xFFE3A93A),
                        )
                    }

                    IconButton(onClick = { vm.previous() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    val streamLoading = rememberStreamLoadingNp(vm)
                    Box(Modifier.size(80.dp), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { vm.togglePlay() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Putar / Jeda",
                                tint = Color(0xFF0F0F0C),
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        // Cincin cahaya berputar: lagu sedang memuat (sinyal lemah / menunggu data).
                        if (streamLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(78.dp),
                                color = Color(0xFFE3A93A),
                                trackColor = Color.White.copy(alpha = 0.18f),
                                strokeWidth = 3.dp,
                            )
                        }
                    }

                    IconButton(onClick = { vm.next() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    IconButton(onClick = { onAddToPlaylist(song) }) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Tambah ke daftar putar", tint = Color.White)
                    }
                }

                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun NowPlayingArtwork(
    song: Song,
    artwork: android.net.Uri?,
    modifier: Modifier,
) {
    val ctx = LocalContext.current
    val key = song.uri.toString()
    val artKey = artwork?.toString().orEmpty()
    // Cover resolusi tinggi supaya tetap tajam (thumbnail kecil jadi pecah saat dibesarkan)
    val hi by produceState<Bitmap?>(initialValue = null, key, artKey) {
        value = loadHiResCover(ctx, key, artKey)
    }
    val sharp = hi

    if (sharp == null && artwork == null) {
        ArtImage(
            song = song,
            modifier = modifier,
            shape = RectangleShape,
            seed = song.title,
            iconSize = 120.dp,
        )
        return
    }

    Box(modifier) {
        // Latar: salinan cover diperbesar, diburamkan, digelapkan (mengisi sisa layar)
        Box(Modifier.fillMaxSize().blur(40.dp)) {
            CoverLayer(sharp, artwork, song, ContentScale.Crop, Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.40f)))

        // Depan: cover utuh selebar layar, tidak dipotong dan tidak diperbesar berlebihan
        CoverLayer(
            sharp, artwork, song, ContentScale.FillWidth,
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.62f to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
    }
}

@Composable
private fun CoverLayer(
    sharp: Bitmap?,
    artwork: android.net.Uri?,
    song: Song,
    scale: ContentScale,
    modifier: Modifier,
) {
    if (sharp != null) {
        Image(
            bitmap = sharp.asImageBitmap(),
            contentDescription = "Sampul ${song.title}",
            contentScale = scale,
            filterQuality = FilterQuality.High,
            modifier = modifier,
        )
    } else {
        AsyncImage(
            model = artwork,
            contentDescription = "Sampul ${song.title}",
            contentScale = scale,
            modifier = modifier,
        )
    }
}

private fun decodeSampled(bytes: ByteArray, maxSide: Int = 2400): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

/** Daftar alamat gambar dari yang paling besar ke yang aslinya (untuk cover online). */
private fun hiResCandidates(url: String): List<String> {
    val list = ArrayList<String>()
    // Google (YouTube Music / ggpht): ukuran ada di akhir alamat, mis. =w120-h120-l90-rj
    val g = Regex("=(w\\d+-h\\d+|s\\d+)[^/]*$")
    if ((url.contains("googleusercontent.com") || url.contains("ggpht.com")) && g.containsMatchIn(url)) {
        list += g.replace(url, "=w1200-h1200-l90-rj")
    }
    // YouTube (ytimg): coba maxresdefault dulu, lalu sddefault
    val y = Regex("/(default|mqdefault|hqdefault|sddefault)(_live)?\\.(jpg|webp)")
    if (url.contains("ytimg.com") && y.containsMatchIn(url)) {
        list += y.replace(url) { "/maxresdefault${it.groupValues[2]}.${it.groupValues[3]}" }
        list += y.replace(url) { "/sddefault${it.groupValues[2]}.${it.groupValues[3]}" }
    }
    list += url
    return list.distinct()
}

private fun downloadBitmap(url: String): Bitmap? = try {
    val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
    c.connectTimeout = 8000
    c.readTimeout = 10000
    c.setRequestProperty("User-Agent", "Musix")
    if (c.responseCode != 200) null else {
        val bytes = c.inputStream.use { it.readBytes() }
        decodeSampled(bytes)
    }
} catch (_: Throwable) { null }

private suspend fun loadHiResCover(ctx: android.content.Context, uriStr: String, artUrl: String): Bitmap? =
    withContext(Dispatchers.IO) {
        val online = artUrl.startsWith("http", ignoreCase = true) || uriStr.startsWith("http", ignoreCase = true)
        if (online) {
            if (!artUrl.startsWith("http", ignoreCase = true)) return@withContext null
            for (u in hiResCandidates(artUrl)) {
                val b = downloadBitmap(u)
                // gambar pengganti kecil (mis. 120x90) dianggap tidak ada
                if (b != null && maxOf(b.width, b.height) >= 200) return@withContext b
            }
            return@withContext null
        }
        val uri = Uri.parse(uriStr)
        var bmp: Bitmap? = null
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            val bytes = r.embeddedPicture
            if (bytes != null) bmp = decodeSampled(bytes)
        } catch (_: Throwable) {
        } finally {
            try { r.release() } catch (_: Throwable) {}
        }
        if (bmp == null && Build.VERSION.SDK_INT >= 29) {
            try { bmp = ctx.contentResolver.loadThumbnail(uri, Size(1600, 1600), null) } catch (_: Throwable) {}
        }
        bmp
    }

@OptIn(UnstableApi::class)
@Composable
private fun ExoVideoSurface(
    player: Player?,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                useArtwork = false
                this.resizeMode = resizeMode
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                this.player = player
            }
        },
        update = { view ->
            view.resizeMode = resizeMode
            if (view.player !== player) {
                view.player = player
            }
        },
        modifier = modifier,
    )
}

/** true saat lagu diminta diputar tetapi masih memuat / menunggu data (mis. sinyal lemah). */
@Composable
private fun rememberStreamLoadingNp(vm: MusicViewModel): Boolean {
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(vm) {
        while (true) {
            val p = vm.getPlayer()
            loading = p != null && p.playWhenReady && p.playerError == null &&
                (p.playbackState == androidx.media3.common.Player.STATE_BUFFERING ||
                    (p.playbackState == androidx.media3.common.Player.STATE_IDLE && p.mediaItemCount > 0))
            kotlinx.coroutines.delay(200)
        }
    }
    return loading
}
