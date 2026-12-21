package com.audify.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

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

    /** Buka file pack lewat Minecraft; Minecraft yang mengimpornya. */
    fun installFile(c: Context, f: File): Boolean = try {
        val uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream")
            .setPackage(MC).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i); true
    } catch (e: Exception) { false }

    fun installPack(c: Context, name: String): Boolean = try {
        val dir = File(c.cacheDir, "packs").apply { mkdirs() }
        val f = File(dir, name)
        c.assets.open("packs/$name").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        installFile(c, f)
    } catch (e: Exception) { false }

    /** Pilih file dari HP, beri ekstensi sesuai jenis pack, lalu pasang ke Minecraft. */
    fun importAndInstall(c: Context, uri: Uri, kind: PackKind): Boolean = try {
        val shown = c.contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) else null
        } ?: "pack"
        val origExt = shown.substringAfterLast('.', "").lowercase()
        val ext = if (origExt in setOf("mcpack", "mcaddon", "mcworld", "mctemplate")) origExt else kind.ext
        val base = shown.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 ._-]"), "_").ifBlank { "pack" }
        val dir = File(c.cacheDir, "packs").apply { mkdirs() }
        val f = File(dir, "$base.$ext")
        c.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        installFile(c, f)
    } catch (e: Exception) { false }
}

enum class PackKind(val label: String, val ext: String, val hint: String) {
    RP("Resource Pack", "mcpack", "tekstur & sound"),
    BP("Behavior Pack", "mcpack", "perilaku & script"),
    SKIN("Skin Pack", "mcpack", "kumpulan skin"),
    WORLD("World", "mcworld", "dunia / map"),
}
