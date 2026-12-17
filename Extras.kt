package com.glassplayer.app.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import com.glassplayer.app.ui.TrToast as Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassplayer.app.data.AudioFx
import com.glassplayer.app.data.Song
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

// ---------------------------------------------------------------------
//  Equalizer
// ---------------------------------------------------------------------

private fun fmtFreq(milliHz: Int): String {
    val hz = milliHz / 1000f
    return if (hz >= 1000f) "%.1f kHz".format(hz / 1000f) else "${hz.toInt()} Hz"
}

@Composable
private fun fxSliderColors() = SliderDefaults.colors(
    thumbColor = Accent,
    activeTrackColor = Accent,
    inactiveTrackColor = Color.White.copy(alpha = 0.22f),
)

@Composable
fun EqualizerPage(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PageHeader("Equalizer", onBack) {
            Switch(checked = AudioFx.enabled, onCheckedChange = { AudioFx.switchEnabled(it) })
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 200.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!AudioFx.attached) {
                Text(
                    "Putar sebuah lagu dulu agar equalizer aktif. Pengaturan Anda tetap tersimpan.",
                    color = SubText, fontSize = 13.sp,
                )
            }
            // ---- Preset bawaan aplikasi ----
            Text("Preset", color = SubText, fontSize = 12.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AudioFx.builtinPresets.map { it.first }) { name ->
                    EqChip(name, AudioFx.activePreset == name) { AudioFx.useBuiltin(name) }
                }
            }
            // ---- Preset bawaan perangkat (bila ada) ----
            if (AudioFx.presets.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AudioFx.presets.indices.toList()) { i ->
                        EqChip(AudioFx.presets[i], AudioFx.activePreset == AudioFx.presets[i]) { AudioFx.usePreset(i) }
                    }
                }
            }
            // ---- Preset buatan sendiri ----
            if (AudioFx.customPresets.isNotEmpty()) {
                Text("Preset saya (tekan lama untuk menghapus)", color = SubText, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AudioFx.customPresets.map { it.first }) { name ->
                        EqChip(name, AudioFx.activePreset == name, onLongClick = { AudioFx.deleteCustom(name) }) { AudioFx.useCustom(name) }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().glass().padding(horizontal = 18.dp, vertical = 14.dp)) {
                for (i in 0 until AudioFx.bandCount) {
                    val level = AudioFx.levels.getOrElse(i) { 0 }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            fmtFreq(AudioFx.freqs.getOrElse(i) { 0 }),
                            color = Color.White, fontSize = 12.sp, modifier = Modifier.width(64.dp),
                        )
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { AudioFx.setLevel(i, it.toInt()) },
                            valueRange = AudioFx.minLevel.toFloat()..AudioFx.maxLevel.toFloat(),
                            colors = fxSliderColors(),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "%+.1f dB".format(level / 100f),
                            color = SubText, fontSize = 11.sp, modifier = Modifier.width(58.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
            Column(Modifier.fillMaxWidth().glass().padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text("Bass boost", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Slider(
                    value = AudioFx.bassStrength.toFloat(),
                    onValueChange = { AudioFx.setBass(it.toInt()) },
                    valueRange = 0f..1000f,
                    colors = fxSliderColors(),
                )
                Text("${AudioFx.bassStrength / 10}%", color = SubText, fontSize = 12.sp)
            }
            var showSave by remember { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Simpan preset", onClick = { showSave = true })
                GlassButton("Setel ulang", onClick = { AudioFx.reset() })
            }
            if (showSave) {
                var name by remember { mutableStateOf("") }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showSave = false },
                    title = { Text("Simpan sebagai preset") },
                    text = {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(24) },
                            singleLine = true,
                            label = { Text("Nama preset") },
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            AudioFx.saveCustom(name)
                            showSave = false
                        }) { Text("Simpan") }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showSave = false }) { Text("Batal") }
                    },
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EqChip(text: String, selected: Boolean, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) Accent else Color.White.copy(alpha = 0.18f))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

// ---------------------------------------------------------------------
//  Tema warna
// ---------------------------------------------------------------------

private val CustomThemeColors = listOf(
    0xFF6FA8D6.toInt(), 0xFF376994.toInt(), 0xFF8FBF8A.toInt(), 0xFF4F8A5B.toInt(),
    0xFFE39A8A.toInt(), 0xFFB05A7A.toInt(), 0xFFB9AC74.toInt(), 0xFF3F3A29.toInt(),
    0xFFA688DA.toInt(), 0xFFD06A9E.toInt(), 0xFF16243B.toInt(), 0xFF121212.toInt(),
)

@Composable
fun ThemePage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                Toast.makeText(ctx, "Izin foto tidak dapat disimpan setelah aplikasi ditutup.", Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            AppTheme.setBackgroundImage(ctx, uri.toString())
        }
    }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Tema warna", onBack)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 200.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items((0..CUSTOM_THEME_INDEX).toList()) { i ->
                val p = AppTheme.paletteAt(i)
                val sel = AppTheme.index == i
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(p.stops)
                        )
                        .border(
                            if (sel) 2.5.dp else 1.dp,
                            if (sel) Color.White else Color.White.copy(alpha = 0.35f),
                            RoundedCornerShape(24.dp),
                        )
                        .clickable { AppTheme.set(ctx, i) }
                        .padding(14.dp),
                ) {
                    Text(
                        p.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                    if (sel) {
                        Icon(
                            Icons.Rounded.Check, null, tint = Color.Black,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .padding(3.dp),
                        )
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                // Panel latar: dasar gelap pekat supaya teks terbaca di atas foto apa pun.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xE6101014))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Text("Latar", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Spacer(Modifier.height(14.dp))
                    ThemeColorChoices("Warna atas", AppTheme.customGradientTop) { color ->
                        AppTheme.setCustomGradient(ctx, color, AppTheme.customGradientBottom)
                    }
                    Spacer(Modifier.height(12.dp))
                    ThemeColorChoices("Warna bawah", AppTheme.customGradientBottom) { color ->
                        AppTheme.setCustomGradient(ctx, AppTheme.customGradientTop, color)
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                    Spacer(Modifier.height(16.dp))
                    Text("Foto latar", color = SubText, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(Accent)
                                .clickable { imagePicker.launch(arrayOf("image/*")) }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Pilih foto", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        if (AppTheme.backgroundImageUri != null) {
                            Text(
                                "Hapus",
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                    .clickable { AppTheme.setBackgroundImage(ctx, null) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                    }
                    if (AppTheme.backgroundImageUri != null) {
                        Spacer(Modifier.height(16.dp))
                        Text("Blur foto", color = SubText, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(3.dp),
                        ) {
                            listOf(0f to "Mati", 4f to "Ringan", 8f to "Sedang", 16f to "Kuat").forEach { (blur, label) ->
                                val on = AppTheme.backgroundBlurDp == blur
                                Text(
                                    label,
                                    color = if (on) Color.Black else Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (on) Accent else Color.Transparent)
                                        .clickable { AppTheme.setBackgroundBlur(ctx, blur) }
                                        .padding(vertical = 8.dp),
                                )
                            }
                        }
                        if (Build.VERSION.SDK_INT < 31) {
                            Text("Blur foto memerlukan Android 12 atau lebih baru.", color = SubText, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeColorChoices(label: String, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Text(label, color = SubText, fontSize = 12.sp)
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(CustomThemeColors) { color ->
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(color))
                        .border(
                            if (color == selected) 2.dp else 1.dp,
                            if (color == selected) Color.White else Color.White.copy(alpha = 0.3f),
                            CircleShape,
                        )
                        .clickable { onSelect(color) },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------
//  Dialog kecepatan & crossfade
// ---------------------------------------------------------------------

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (selected) Accent else Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.Check, null, tint = Accent)
    }
}

fun speedLabel(v: Float): String = if (v == 1f) "Normal (1.0x)" else "${v}x"

@Composable
fun SpeedDialog(current: Float, onSelect: (Float) -> Unit, onDismiss: () -> Unit) {
    MusixDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kecepatan putar") },
        text = {
            Column {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { v ->
                    ChoiceRow(speedLabel(v), current == v) { onSelect(v); onDismiss() }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Accent) } },
    )
}

fun crossfadeLabel(sec: Int): String = if (sec <= 0) "Mati" else "$sec detik"

@Composable
fun CrossfadeDialog(current: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    MusixDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crossfade") },
        text = {
            Column {
                Text(
                    "Volume memudar di ujung lagu dan naik perlahan di awal lagu berikutnya.",
                    color = SubText, fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                listOf(0, 2, 4, 6, 8, 10).forEach { s ->
                    ChoiceRow(crossfadeLabel(s), current == s) { onSelect(s); onDismiss() }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Accent) } },
    )
}

// ---------------------------------------------------------------------
//  Detail lagu + nada dering
// ---------------------------------------------------------------------

private fun songInfo(ctx: Context, song: Song): List<Pair<String, String>> {
    var name = ""
    var size = 0L
    var mime = ""
    try {
        ctx.contentResolver.query(Uri.parse(song.uri), null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = c.getString(it) ?: "" }
                c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { size = c.getLong(it) }
                c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE).takeIf { it >= 0 }?.let { mime = c.getString(it) ?: "" }
            }
        }
    } catch (_: Exception) {
    }
    val ext = name.substringAfterLast('.', "").uppercase().ifBlank { mime.substringAfter('/').uppercase() }
    val kbps = if (size > 0 && song.durationMs > 0) (size * 8 / song.durationMs).toInt() else 0
    val list = mutableListOf<Pair<String, String>>()
    list += "Judul" to song.title
    list += "Artis" to song.artist
    if (song.album.isNotBlank()) list += "Album" to song.album
    if (song.durationMs > 0) list += "Durasi" to fmtTime(song.durationMs)
    if (ext.isNotBlank()) list += "Format" to ext
    if (size > 0) list += "Ukuran" to "%.2f MB".format(size / 1048576.0)
    if (kbps > 0) list += "Bitrate" to "≈ $kbps kbps"
    if (name.isNotBlank()) list += "Nama file" to name
    if (song.folder.isNotBlank()) list += "Lokasi" to song.folder
    if (song.dateAdded > 0) {
        list += "Ditambahkan" to DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(song.dateAdded * 1000L))
    }
    return list
}

fun setAsRingtone(ctx: Context, song: Song) {
    try {
        if (!Settings.System.canWrite(ctx)) {
            Toast.makeText(ctx, "Izinkan \"Ubah setelan sistem\" untuk Musix, lalu ulangi", Toast.LENGTH_LONG).show()
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        RingtoneManager.setActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_RINGTONE, Uri.parse(song.uri))
        Toast.makeText(ctx, "Nada dering diatur: ${song.title}", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(ctx, "Gagal mengatur nada dering untuk lagu ini", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun SongDetailsDialog(song: Song, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val info = remember(song.uri) { songInfo(ctx, song) }
    MusixDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detail lagu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                info.forEach { (k, v) ->
                    Column(Modifier.padding(vertical = 5.dp)) {
                        Text(k, color = SubText, fontSize = 12.sp)
                        Text(v, color = Color.White, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { setAsRingtone(ctx, song); onDismiss() }) {
                Text("Nada dering", color = Color.White)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Accent) } },
    )
}

// ---------------------------------------------------------------------
//  Edit info lagu
// ---------------------------------------------------------------------

class EditReq(val song: Song, val title: String, val artist: String, val album: String)

/** Mengubah info lagu di database media Android (file aslinya tidak diubah). */
fun applySongEdit(ctx: Context, r: EditReq): Boolean = try {
    val cv = ContentValues().apply {
        put(MediaStore.Audio.Media.TITLE, r.title)
        put(MediaStore.Audio.Media.ARTIST, r.artist)
        put(MediaStore.Audio.Media.ALBUM, r.album)
    }
    ctx.contentResolver.update(Uri.parse(r.song.uri), cv, null, null) > 0
} catch (_: Exception) {
    false
}

@Composable
fun EditSongDialog(song: Song, onDismiss: () -> Unit, onSave: (EditReq) -> Unit) {
    var title by remember { mutableStateOf(song.title) }
    var artist by remember { mutableStateOf(if (song.artist == "Artis tidak dikenal") "" else song.artist) }
    var album by remember { mutableStateOf(song.album) }
    MusixDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit info lagu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Judul") }, singleLine = true)
                OutlinedTextField(artist, { artist = it }, label = { Text("Artis") }, singleLine = true)
                OutlinedTextField(album, { album = it }, label = { Text("Album") }, singleLine = true)
                Text(
                    "Perubahan tersimpan di data media Android, file aslinya tidak diubah.",
                    color = SubText, fontSize = 11.sp,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Color.White) } },
        confirmButton = {
            TextButton(onClick = {
                if (title.isNotBlank()) onSave(EditReq(song, title.trim(), artist.trim(), album.trim()))
                onDismiss()
            }) { Text("Simpan", color = Accent) }
        },
    )
}

// ---------------------------------------------------------------------
//  Pembaruan aplikasi (manual, lewat GitHub Releases)
// ---------------------------------------------------------------------

private sealed interface UpState {
    data object Checking : UpState
    data object Latest : UpState
    data class Found(val info: com.glassplayer.app.data.UpdateInfo) : UpState
    data class Downloading(val info: com.glassplayer.app.data.UpdateInfo, val percent: Int) : UpState
    data class Ready(val info: com.glassplayer.app.data.UpdateInfo, val file: java.io.File) : UpState
    data class Error(val reason: String) : UpState
}

private fun fmtSize(b: Long): String =
    if (b <= 0) "" else "%.1f MB".format(b / 1048576.0)

@Composable
fun UpdateDialog(currentVersion: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var st by remember { mutableStateOf<UpState>(UpState.Checking) }
    var nonce by remember { mutableStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(nonce) {
        st = UpState.Checking
        st = when (val r = com.glassplayer.app.data.Updater.check(ctx)) {
            is com.glassplayer.app.data.UpdateCheck.Available -> UpState.Found(r.info)
            com.glassplayer.app.data.UpdateCheck.UpToDate -> UpState.Latest
            is com.glassplayer.app.data.UpdateCheck.Failed -> UpState.Error(r.reason)
        }
    }

    fun startDownload(info: com.glassplayer.app.data.UpdateInfo) {
        scope.launch {
            st = UpState.Downloading(info, -1)
            try {
                val f = com.glassplayer.app.data.Updater.download(ctx, info) { p ->
                    st = UpState.Downloading(info, p)
                }
                st = UpState.Ready(info, f)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                st = UpState.Error(e.message?.let { "Pembaruan gagal: $it" } ?: "Pembaruan gagal. Coba lagi.")
            }
        }
    }

    fun installUpdate(file: java.io.File) {
        try {
            val launched = com.glassplayer.app.data.Updater.install(ctx, file)
            if (!launched) {
                Toast.makeText(
                    ctx,
                    "Izinkan pemasangan dari Musix di pengaturan, lalu kembali dan tekan Pasang lagi.",
                    Toast.LENGTH_LONG,
                ).show()
            }
        } catch (e: Exception) {
            st = UpState.Error(e.message?.let { "Tidak dapat memasang pembaruan: $it" } ?: "Tidak dapat membuka pemasang Android.")
        }
    }

    val s = st
    MusixDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pembaruan aplikasi") },
        text = {
            Column {
                when (s) {
                    UpState.Checking -> {
                        Text("Memeriksa versi terbaru…", color = SubText, fontSize = 14.sp)
                        Spacer(Modifier.height(14.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Color.White.copy(alpha = 0.15f),
                        )
                    }
                    UpState.Latest -> {
                        Text("Sudah versi terbaru", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Versi $currentVersion adalah yang paling baru.", color = SubText, fontSize = 14.sp)
                    }
                    is UpState.Found -> {
                        Text("Versi ${s.info.versionName} tersedia", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Versi sekarang $currentVersion" + fmtSize(s.info.sizeBytes).let { if (it.isEmpty()) "" else " · unduhan $it" },
                            color = SubText, fontSize = 13.sp,
                        )
                        if (s.info.notes.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                s.info.notes, color = Color.White, fontSize = 13.sp,
                                maxLines = 8, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    is UpState.Downloading -> {
                        Text("Mengunduh versi ${s.info.versionName}…", color = Color.White, fontSize = 14.sp)
                        Spacer(Modifier.height(14.dp))
                        if (s.percent >= 0) {
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { s.percent / 100f },
                                modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Color.White.copy(alpha = 0.15f),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("${s.percent}%", color = SubText, fontSize = 12.sp)
                        } else {
                            androidx.compose.material3.LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Color.White.copy(alpha = 0.15f),
                            )
                        }
                    }
                    is UpState.Ready -> {
                        Text("Unduhan selesai", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ketuk Pasang. Jika Android meminta izin \"pasang aplikasi dari sumber ini\", aktifkan, lalu kembali ke sini dan ketuk Pasang lagi. Data dan pengaturan Anda tetap aman.",
                            color = SubText, fontSize = 13.sp,
                        )
                    }
                    is UpState.Error -> Text(s.reason, color = SubText, fontSize = 14.sp)
                }
            }
        },
        dismissButton = {
            if (s !is UpState.Downloading) TextButton(onClick = onDismiss) { Text("Tutup", color = SubText) }
        },
        confirmButton = {
            when (s) {
                is UpState.Found -> TextButton(onClick = { startDownload(s.info) }) { Text("Unduh", color = Accent) }
                is UpState.Ready -> TextButton(onClick = { installUpdate(s.file) }) { Text("Pasang", color = Accent) }
                is UpState.Error -> TextButton(onClick = { nonce++ }) { Text("Coba lagi", color = Accent) }
                UpState.Latest -> TextButton(onClick = { nonce++ }) { Text("Periksa lagi", color = Accent) }
                else -> {}
            }
        },
    )
}
