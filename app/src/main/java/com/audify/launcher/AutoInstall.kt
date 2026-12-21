package com.audify.launcher

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

data class InstallResult(val ok: Boolean, val msg: String)

/**
 * Pasang pack langsung ke folder com.mojang lewat izin folder (SAF).
 * Hanya jalan kalau Android mengizinkan memilih folder Android/data Minecraft (umumnya Android 11-12).
 */
object AutoInstall {
    private const val KEY = "mojang_tree"
    private val NESTED = setOf("mcpack", "mcaddon", "mcworld", "zip")

    fun rootUri(c: Context): Uri? = Prefs.getStr(c, KEY)?.let { Uri.parse(it) }
    fun clear(c: Context) = Prefs.putStr(c, KEY, null)

    /** Simpan folder yang dipilih; kembalikan pesan hasil. */
    fun setRoot(c: Context, uri: Uri): String {
        val d = DocumentFile.fromTreeUri(c, uri)
        if (d == null || !d.canWrite()) return "Folder tidak bisa ditulis. Kemungkinan Android kamu memblokir folder ini."
        if (d.name != "com.mojang") return "Pilih folder bernama com.mojang (Android/data/com.mojang.minecraftpe/files/games/com.mojang)."
        Prefs.putStr(c, KEY, uri.toString())
        return "Pemasangan otomatis aktif"
    }

    fun install(c: Context, f: File): InstallResult = try {
        val root = DocumentFile.fromTreeUri(c, rootUri(c)!!)
        if (root == null || !root.canWrite()) InstallResult(false, "folder tidak bisa ditulis")
        else {
            val names = mutableListOf<String>()
            installZip(c, root, f, 0, names)
            if (names.isEmpty()) InstallResult(false, "tidak ada pack valid di file") else InstallResult(true, "Terpasang: " + names.joinToString())
        }
    } catch (e: Exception) { InstallResult(false, e.message ?: e.javaClass.simpleName) }

    private fun sub(parent: DocumentFile, name: String) =
        parent.findFile(name) ?: parent.createDirectory(name) ?: throw IOException("gagal membuat folder $name")

    private fun safe(s: String) = s.replace(Regex("§."), "").replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().ifBlank { "pack" }.take(40)

    private fun installZip(c: Context, root: DocumentFile, f: File, depth: Int, names: MutableList<String>) {
        if (f.extension.lowercase() == "mcworld") {
            val wn = safe(f.nameWithoutExtension)
            extract(c, f, "", sub(root, "minecraftWorlds"), wn, emptySet())
            names += "World $wn"; return
        }
        val manifests = linkedMapOf<String, JSONObject>()
        val nested = mutableSetOf<String>()
        ZipFile(f).use { z ->
            for (e in z.entries()) {
                if (e.isDirectory) continue
                val n = e.name
                if (n.endsWith("manifest.json")) runCatching { manifests[n.removeSuffix("manifest.json")] = JSONObject(z.getInputStream(e).bufferedReader().readText()) }
                else if (n.substringAfterLast('.', "").lowercase() in NESTED) nested += n
            }
        }
        for ((prefix, m) in manifests) {
            val head = m.optJSONObject("header")
            val type = m.optJSONArray("modules")?.optJSONObject(0)?.optString("type") ?: "resources"
            val dirName = when (type) {
                "data", "script", "client_data" -> "behavior_packs"
                "skin_pack" -> "skin_packs"
                "world_template" -> "world_templates"
                else -> "resource_packs"
            }
            val folder = safe(head?.optString("name") ?: "pack") + "_" + (head?.optString("uuid") ?: "x").take(8)
            extract(c, f, prefix, sub(root, dirName), folder, nested)
            names += (head?.optString("name") ?: folder).replace(Regex("§."), "") + " (" + dirName.removeSuffix("s").replace('_', ' ') + ")"
        }
        if (depth < 2) for (n in nested) {
            val tmp = File(c.cacheDir, "nested_" + System.nanoTime() + "." + n.substringAfterLast('.'))
            try {
                ZipFile(f).use { z -> z.getInputStream(z.getEntry(n)).use { i -> tmp.outputStream().use { o -> i.copyTo(o) } } }
                installZip(c, root, tmp, depth + 1, names)
            } finally { tmp.delete() }
        }
    }

    private fun extract(c: Context, f: File, prefix: String, parent: DocumentFile, folder: String, skip: Set<String>) {
        parent.findFile(folder)?.delete()
        val top = parent.createDirectory(folder) ?: throw IOException("gagal membuat folder $folder")
        val dirs = HashMap<String, DocumentFile>().apply { put("", top) }
        ZipFile(f).use { z ->
            for (e in z.entries()) {
                if (e.isDirectory || !e.name.startsWith(prefix) || e.name in skip) continue
                val parts = e.name.removePrefix(prefix).split("/")
                var cur = top; var path = ""
                for (i in 0 until parts.size - 1) {
                    path += parts[i] + "/"
                    val parentDir = cur
                    cur = dirs.getOrPut(path) { parentDir.findFile(parts[i]) ?: parentDir.createDirectory(parts[i]) ?: throw IOException("gagal membuat ${parts[i]}") }
                }
                val out = cur.createFile("application/octet-stream", parts.last()) ?: throw IOException("gagal menulis ${parts.last()}")
                c.contentResolver.openOutputStream(out.uri)!!.use { o -> z.getInputStream(e).use { it.copyTo(o) } }
            }
        }
    }
}
