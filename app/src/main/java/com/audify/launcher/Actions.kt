package com.audify.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.io.File
import kotlin.concurrent.thread

const val MC = "com.mojang.minecraftpe"

object Actions {
    fun run(c: Context, action: String) {
        if (action == "panel") OverlayService.instance?.togglePanel()
        else if (action.startsWith("sound:")) {
            val id = action.removePrefix("sound:")
            SoundStore.all(c).firstOrNull { it.id == id }?.let { SoundStore.play(c, it) }
        }
    }

    fun list(c: Context): List<Pair<String, String>> =
        listOf("panel" to "Buka/tutup panel sound") + SoundStore.all(c).map { "sound:${it.id}" to "Putar: ${it.name}" }

    fun launchMinecraft(c: Context): Boolean {
        val i = c.packageManager.getLaunchIntentForPackage(MC)
        return if (i != null) { c.startActivity(i); true } else {
            c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$MC")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            false
        }
    }

    fun canOverlay(c: Context) = Settings.canDrawOverlays(c)

    fun bundledPacks(c: Context): List<String> =
        (c.assets.list("packs") ?: emptyArray()).filter { it.endsWith(".mcpack") || it.endsWith(".mcaddon") || it.endsWith(".mcworld") }.sorted()

    private fun toast(c: Context, msg: String) =
        Handler(Looper.getMainLooper()).post { Toast.makeText(c.applicationContext, msg, Toast.LENGTH_LONG).show() }

    /** Pasang otomatis kalau folder Minecraft sudah diizinkan; kalau gagal, buka lewat Minecraft. */
    private fun deliver(c: Context, f: File): String {
        var note = ""
        if (AutoInstall.rootUri(c) != null) {
            val r = AutoInstall.install(c, f)
            if (r.ok) return r.msg + ". Buka ulang Minecraft kalau sedang jalan."
            note = "Otomatis gagal (${r.msg}). "
        }
        return note + openInMinecraft(c, f)
    }

    private fun openInMinecraft(c: Context, f: File): String {
        val uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)
        fun view() = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            c.startActivity(view().setPackage(MC)); "Membuka ${f.name} di Minecraft…"
        } catch (e: Exception) {
            try {
                c.startActivity(Intent.createChooser(view(), "Buka dengan Minecraft").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Pilih Minecraft dari daftar untuk mengimpor ${f.name}"
            } catch (e2: Exception) { "Gagal membuka Minecraft: ${e2.message ?: e.message}" }
        }
    }

    fun installBundled(c: Context, name: String) = thread {
        val msg = try {
            val dir = File(c.cacheDir, "packs").apply { mkdirs() }
            val f = File(dir, name)
            c.assets.open("packs/$name").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            deliver(c, f)
        } catch (e: Exception) { "Gagal: ${e.message}" }
        toast(c, msg)
    }

    /** Pilih file dari HP, beri ekstensi sesuai jenis pack, lalu pasang. */
    fun importAndInstall(c: Context, uri: Uri, kind: PackKind) = thread {
        val msg = try {
            val shown = c.contentResolver.query(uri, null, null, null, null)?.use {
                if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) else null
            } ?: "pack"
            val origExt = shown.substringAfterLast('.', "").lowercase()
            val ext = if (origExt in setOf("mcpack", "mcaddon", "mcworld", "mctemplate")) origExt else kind.ext
            val base = shown.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "pack" }
            val dir = File(c.cacheDir, "packs").apply { mkdirs() }
            val f = File(dir, "$base.$ext")
            c.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            deliver(c, f)
        } catch (e: Exception) { "Gagal: ${e.message}" }
        toast(c, msg)
    }
}

enum class PackKind(val label: String, val ext: String, val hint: String) {
    RP("Resource Pack", "mcpack", "tekstur & sound"),
    BP("Behavior Pack", "mcpack", "perilaku & script"),
    SKIN("Skin Pack", "mcpack", "kumpulan skin"),
    WORLD("World", "mcworld", "dunia / map"),
}
