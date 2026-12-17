package com.glassplayer.app.data

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Equalizer + Bass Boost yang dipasang ke sesi audio pemutar.
 * Service dan UI berada di satu proses, jadi UI bisa mengubahnya langsung.
 */
object AudioFx {
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var store: Store? = null
    private var loaded = false
    private var appCtx: Context? = null

    var attached by mutableStateOf(false)
    var enabled by mutableStateOf(false)
    var bassStrength by mutableIntStateOf(0)           // 0..1000
    var bandCount by mutableIntStateOf(5)
    var minLevel by mutableIntStateOf(-1500)           // milli-dB
    var maxLevel by mutableIntStateOf(1500)
    var freqs by mutableStateOf(listOf(60000, 230000, 910000, 3600000, 14000000)) // milli-Hz
    var presets by mutableStateOf<List<String>>(emptyList())
    val levels = mutableStateListOf(0, 0, 0, 0, 0)

    /** Nama preset yang sedang dipakai (null = diatur manual). */
    var activePreset by mutableStateOf<String?>(null)
    /** Preset buatan sendiri: nama -> level tiap pita (milli-dB). */
    var customPresets by mutableStateOf<List<Pair<String, List<Int>>>>(emptyList())

    /** Preset bawaan aplikasi: kurva dB pada 5 titik acuan (60 Hz, 230 Hz, 910 Hz, 3,6 kHz, 14 kHz). */
    val builtinPresets: List<Pair<String, List<Float>>> = listOf(
        "Flat" to listOf(0f, 0f, 0f, 0f, 0f),
        "Bass Booster" to listOf(6f, 4.5f, 0f, 0f, 0f),
        "Bass Kuat" to listOf(8f, 6f, 2f, 0f, -1f),
        "Kurangi Bass" to listOf(-6f, -4f, 0f, 0f, 0f),
        "Treble Booster" to listOf(0f, 0f, 0f, 4f, 6f),
        "Vokal" to listOf(-3f, -1f, 4f, 3f, -1f),
        "Pop" to listOf(-1f, 2f, 4f, 2f, -1f),
        "Rock" to listOf(5f, 3f, -2f, 3f, 5f),
        "Jazz" to listOf(3f, 2f, -2f, 2f, 4f),
        "Klasik" to listOf(4f, 3f, -2f, 3f, 4f),
        "Dance" to listOf(6f, 4f, 0f, 3f, 2f),
        "Hip-Hop" to listOf(6f, 4f, 1f, 2f, 3f),
        "Elektronik" to listOf(5f, 3f, 0f, 3f, 5f),
        "Akustik" to listOf(3f, 2f, 2f, 3f, 2f),
        "Lounge" to listOf(-3f, -1f, 2f, 1f, 3f),
        "Malam Tenang" to listOf(-2f, 1f, 3f, 1f, -3f),
        "Loudness" to listOf(5f, 2f, -1f, 2f, 4f),
    )

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val st = Store(ctx.applicationContext)
        store = st
        enabled = st.eqEnabled
        bassStrength = st.bassStrength
        appCtx = ctx.applicationContext
        customPresets = loadCustom(ctx.applicationContext)
        val saved = st.eqLevels.split(",").mapNotNull { it.trim().toIntOrNull() }
        if (saved.isNotEmpty()) {
            levels.clear()
            levels.addAll(saved)
            bandCount = saved.size
        }
    }

    fun attach(sessionId: Int) {
        release()
        if (sessionId <= 0) return
        try {
            val e = Equalizer(0, sessionId)
            val r = e.bandLevelRange
            minLevel = r[0].toInt()
            maxLevel = r[1].toInt()
            val n = e.numberOfBands.toInt()
            bandCount = n
            freqs = List(n) { e.getCenterFreq(it.toShort()) }
            presets = List(e.numberOfPresets.toInt()) { e.getPresetName(it.toShort()) }
            while (levels.size < n) levels.add(0)
            while (levels.size > n) levels.removeAt(levels.lastIndex)
            eq = e
        } catch (_: Throwable) {
            eq = null
        }
        try {
            val b = BassBoost(0, sessionId)
            if (b.strengthSupported) bass = b else b.release()
        } catch (_: Throwable) {
            bass = null
        }
        attached = eq != null
        apply()
    }

    fun release() {
        try { eq?.release() } catch (_: Throwable) {}
        try { bass?.release() } catch (_: Throwable) {}
        eq = null
        bass = null
        attached = false
    }

    private fun apply() {
        eq?.let { e ->
            try {
                e.enabled = enabled
                for (i in 0 until minOf(bandCount, levels.size)) {
                    e.setBandLevel(i.toShort(), levels[i].coerceIn(minLevel, maxLevel).toShort())
                }
            } catch (_: Throwable) {}
        }
        bass?.let { b ->
            try {
                b.setStrength(bassStrength.coerceIn(0, 1000).toShort())
                b.enabled = enabled && bassStrength > 0
            } catch (_: Throwable) {}
        }
    }

    private fun save() {
        store?.let {
            it.eqEnabled = enabled
            it.bassStrength = bassStrength
            it.eqLevels = levels.joinToString(",")
        }
    }

    fun switchEnabled(on: Boolean) { enabled = on; apply(); save() }

    fun setLevel(band: Int, value: Int) {
        if (band !in levels.indices) return
        levels[band] = value.coerceIn(minLevel, maxLevel)
        activePreset = null
        apply(); save()
    }

    fun setBass(v: Int) { bassStrength = v.coerceIn(0, 1000); apply(); save() }

    fun usePreset(index: Int) {
        val e = eq ?: return
        try {
            e.usePreset(index.toShort())
            for (i in 0 until minOf(bandCount, levels.size)) levels[i] = e.getBandLevel(i.toShort()).toInt()
            enabled = true
            activePreset = presets.getOrNull(index)
            apply(); save()
        } catch (_: Throwable) {}
    }

    fun reset() {
        for (i in levels.indices) levels[i] = 0
        bassStrength = 0
        activePreset = "Flat"
        apply(); save()
    }

    // ---- Preset bawaan & buatan sendiri -------------------------------------------------

    private val refFreqsHz = floatArrayOf(60f, 230f, 910f, 3600f, 14000f)

    /** Menyesuaikan kurva 5 titik ke jumlah pita perangkat (interpolasi pada skala frekuensi log). */
    private fun curveFor(db: List<Float>): List<Int> = List(bandCount) { i ->
        val milliHz: Int = freqs.getOrElse(i) { (refFreqsHz[minOf(i, 4)] * 1000f).toInt() }
        val hz: Float = (milliHz.toFloat() / 1000f).coerceAtLeast(1f)
        val pos = when {
            hz <= refFreqsHz.first() -> 0f
            hz >= refFreqsHz.last() -> (refFreqsHz.size - 1).toFloat()
            else -> {
                var k = 0
                while (k < refFreqsHz.size - 2 && hz > refFreqsHz[k + 1]) k++
                val t = (Math.log((hz / refFreqsHz[k]).toDouble()) / Math.log((refFreqsHz[k + 1] / refFreqsHz[k]).toDouble())).toFloat()
                k + t
            }
        }
        val lo = pos.toInt().coerceIn(0, 4)
        val hi = minOf(lo + 1, 4)
        val v = db[lo] + (db[hi] - db[lo]) * (pos - lo)
        (v * 100f).toInt().coerceIn(minLevel, maxLevel)
    }

    fun useBuiltin(name: String) {
        val curve = builtinPresets.firstOrNull { it.first == name }?.second ?: return
        val target = curveFor(curve)
        while (levels.size < bandCount) levels.add(0)
        for (i in 0 until minOf(bandCount, levels.size)) levels[i] = target[i]
        enabled = true
        activePreset = name
        apply(); save()
    }

    fun useCustom(name: String) {
        val saved = customPresets.firstOrNull { it.first == name }?.second ?: return
        while (levels.size < bandCount) levels.add(0)
        for (i in 0 until minOf(bandCount, levels.size)) levels[i] = saved.getOrElse(i) { 0 }.coerceIn(minLevel, maxLevel)
        enabled = true
        activePreset = name
        apply(); save()
    }

    fun saveCustom(name: String) {
        val clean = name.trim().take(24).replace(";", " ").replace("|", " ")
        if (clean.isEmpty()) return
        customPresets = customPresets.filter { it.first != clean } + (clean to levels.toList())
        activePreset = clean
        persistCustom()
    }

    fun deleteCustom(name: String) {
        customPresets = customPresets.filter { it.first != name }
        if (activePreset == name) activePreset = null
        persistCustom()
    }

    private fun persistCustom() {
        val ctx = appCtx ?: return
        val raw = customPresets.joinToString(";") { (n, l) -> n + "|" + l.joinToString(",") }
        ctx.getSharedPreferences("audiofx_custom", Context.MODE_PRIVATE).edit().putString("presets", raw).apply()
    }

    private fun loadCustom(ctx: Context): List<Pair<String, List<Int>>> {
        val raw = ctx.getSharedPreferences("audiofx_custom", Context.MODE_PRIVATE).getString("presets", "").orEmpty()
        return raw.split(";").mapNotNull { item ->
            val p = item.split("|")
            if (p.size != 2 || p[0].isBlank()) null
            else p[0] to p[1].split(",").mapNotNull { it.trim().toIntOrNull() }
        }
    }
}
