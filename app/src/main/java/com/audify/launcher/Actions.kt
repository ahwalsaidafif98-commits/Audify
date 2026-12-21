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

    /** Buka pack lewat Minecraft; Minecraft yang mengimpornya otomatis. */
    fun installPack(c: Context, name: String): Boolean = try {
        val dir = File(c.cacheDir, "packs").apply { mkdirs() }
        val f = File(dir, name)
        c.assets.open("packs/$name").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        val uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream")
            .setPackage(MC).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i); true
    } catch (e: Exception) { false }
}
