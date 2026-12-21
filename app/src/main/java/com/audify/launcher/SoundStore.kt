package com.audify.launcher

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import java.io.File
import java.util.UUID

data class Snd(val id: String, val name: String, val res: Int?, val path: String?) {
    val custom get() = path != null
}

object SoundStore {
    val builtin = listOf(
        Snd("click", "Klik", R.raw.click, null),
        Snd("chime", "Lonceng", R.raw.chime, null),
        Snd("coin", "Koin", R.raw.coin, null),
        Snd("alert", "Peringatan", R.raw.alert, null),
        Snd("drum", "Drum", R.raw.drum, null),
        Snd("whoosh", "Whoosh", R.raw.whoosh, null),
    )

    fun all(c: Context): List<Snd> = builtin + Prefs.customRaw(c).mapNotNull {
        val p = it.split("|", limit = 3)
        if (p.size == 3 && File(p[2]).exists()) Snd(p[0], p[1], null, p[2]) else null
    }

    fun import(c: Context, uri: Uri, displayName: String): Boolean = try {
        val dir = File(c.filesDir, "sounds").apply { mkdirs() }
        val id = "c" + UUID.randomUUID().toString().take(8)
        val f = File(dir, id)
        c.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        val name = displayName.substringBeforeLast('.').replace("|", " ").take(24)
        Prefs.setCustomRaw(c, Prefs.customRaw(c) + "$id|$name|${f.absolutePath}")
        true
    } catch (e: Exception) { false }

    fun remove(c: Context, s: Snd) {
        s.path?.let { File(it).delete() }
        Prefs.setCustomRaw(c, Prefs.customRaw(c).filterNot { it.startsWith(s.id + "|") }.toSet())
    }

    fun play(c: Context, s: Snd) {
        val v = (Prefs.master(c) * Prefs.volume(c, s.id)).coerceIn(0f, 1f)
        try {
            val mp = if (s.res != null) MediaPlayer.create(c, s.res)
            else MediaPlayer().apply { setDataSource(s.path); prepare() }
            mp.setVolume(v, v)
            mp.setOnCompletionListener { it.release() }
            mp.start()
        } catch (_: Exception) { }
    }
}
