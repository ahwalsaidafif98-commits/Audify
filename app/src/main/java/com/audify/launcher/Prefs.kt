package com.audify.launcher

import android.content.Context
import android.view.KeyEvent

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("audify", Context.MODE_PRIVATE)

    fun master(c: Context) = sp(c).getFloat("master", 1f)
    fun setMaster(c: Context, v: Float) = sp(c).edit().putFloat("master", v).apply()

    fun volume(c: Context, id: String) = sp(c).getFloat("vol_$id", 1f)
    fun setVolume(c: Context, id: String, v: Float) = sp(c).edit().putFloat("vol_$id", v).apply()

    fun customRaw(c: Context): Set<String> = sp(c).getStringSet("custom", emptySet()) ?: emptySet()
    fun setCustomRaw(c: Context, s: Set<String>) = sp(c).edit().putStringSet("custom", s).apply()

    // Keybind: aksi ("panel" atau "sound:<id>") -> keyCode, -1 = belum diatur
    fun key(c: Context, action: String) = sp(c).getInt("kb_$action", -1)
    fun setKey(c: Context, action: String, code: Int) {
        val e = sp(c).edit()
        // satu tombol hanya untuk satu aksi
        sp(c).all.keys.filter { it.startsWith("kb_") && sp(c).getInt(it, -1) == code }.forEach { e.remove(it) }
        if (code >= 0) e.putInt("kb_$action", code) else e.remove("kb_$action")
        e.apply()
    }
    fun actionFor(c: Context, code: Int): String? =
        sp(c).all.entries.firstOrNull { it.key.startsWith("kb_") && it.value == code }?.key?.removePrefix("kb_")

    fun keyLabel(code: Int) = if (code < 0) "Belum diatur" else KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")

    fun quick(c: Context): Set<String> = sp(c).getStringSet("quick", emptySet()) ?: emptySet()
    fun setQuick(c: Context, s: Set<String>) = sp(c).edit().putStringSet("quick", s).apply()
    fun getInt(c: Context, k: String, d: Int) = sp(c).getInt(k, d)
    fun putInt(c: Context, k: String, v: Int) = sp(c).edit().putInt(k, v).apply()
    fun getStr(c: Context, k: String): String? = sp(c).getString(k, null)
    fun putStr(c: Context, k: String, v: String?) = sp(c).edit().apply { if (v == null) remove(k) else putString(k, v) }.apply()
}
