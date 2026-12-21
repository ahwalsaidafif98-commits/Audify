package com.audify.launcher

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private val Teal = Color(0xFF14B8A6)
private val Ink = Color(0xFF0F1115)
private val Card = Color(0xFF1A1F27)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Teal, onPrimary = Ink, background = Ink, surface = Card, onSurface = Color.White, onBackground = Color.White)) {
                Surface(Modifier.fillMaxSize(), color = Ink) { AudifyApp() }
            }
        }
    }
}

@Composable
fun AudifyApp() {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Main", "Sound", "Keybind")
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Text("Audify", fontSize = 28.sp, color = Teal, modifier = Modifier.padding(20.dp, 16.dp, 20.dp, 4.dp))
        TabRow(selectedTabIndex = tab, containerColor = Ink) {
            tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
        }
        when (tab) { 0 -> HomeTab(); 1 -> SoundTab(); else -> KeybindTab() }
    }
}

@Composable
fun HomeTab() {
    val c = LocalContext.current
    var overlayOn by remember { mutableStateOf(OverlayService.instance != null) }
    val packs = remember { Actions.bundledPacks(c) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Button(onClick = {
                if (overlayOn.not() && Actions.canOverlay(c)) { c.startForegroundService(Intent(c, OverlayService::class.java)); overlayOn = true }
                Actions.launchMinecraft(c)
            }, Modifier.fillMaxWidth().height(64.dp)) { Text("MAIN MINECRAFT BEDROCK", fontSize = 18.sp) }
        }
        item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tombol sound melayang", fontSize = 16.sp)
                Text("Tombol ♪ muncul di atas Minecraft. Ketuk untuk membuka pengaturan sound.", fontSize = 13.sp, color = Color.LightGray)
                if (!Actions.canOverlay(c)) {
                    OutlinedButton(onClick = { c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))) }) { Text("Izinkan tampil di atas aplikasi") }
                } else {
                    Button(onClick = {
                        if (overlayOn) { c.stopService(Intent(c, OverlayService::class.java)); overlayOn = false }
                        else { c.startForegroundService(Intent(c, OverlayService::class.java)); overlayOn = true }
                    }) { Text(if (overlayOn) "Matikan tombol" else "Nyalakan tombol") }
                }
            } }
        }
        item { Text("Pack bawaan", fontSize = 18.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (packs.isEmpty()) item { Text("Belum ada pack. Taruh file .mcpack / .mcaddon / .mcworld di app/src/main/assets/packs/ lalu build ulang.", color = Color.LightGray, fontSize = 13.sp) }
        items(packs) { p ->
            Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.substringBeforeLast('.'), Modifier.weight(1f))
                Button(onClick = { if (!Actions.installPack(c, p)) Toast.makeText(c, "Gagal. Pastikan Minecraft terpasang.", Toast.LENGTH_LONG).show() }) { Text("Pasang") }
            } }
        }
    }
}

@Composable
fun SoundTab() {
    val c = LocalContext.current
    var rev by remember { mutableStateOf(0) }
    var master by remember { mutableStateOf(Prefs.master(c)) }
    val sounds = remember(rev) { SoundStore.all(c) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = c.contentResolver.query(uri, null, null, null, null)?.use {
                if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
            } ?: "Sound saya"
            val ok = SoundStore.import(c, uri, name)
            Toast.makeText(c, if (ok) "Sound diimpor" else "Gagal impor", Toast.LENGTH_SHORT).show()
            rev++
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Text("Volume utama  ${(master * 100).toInt()}%")
                Slider(master, { master = it; Prefs.setMaster(c, it) })
            } }
        }
        item { Button(onClick = { pick.launch(arrayOf("audio/*")) }, Modifier.fillMaxWidth()) { Text("Impor sound sendiri") } }
        items(sounds, key = { it.id }) { s ->
            var v by remember(s.id) { mutableStateOf(Prefs.volume(c, s.id)) }
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name + if (s.custom) "  (milikmu)" else "", Modifier.weight(1f))
                    Text("${(v * 100).toInt()}%", color = Color.LightGray)
                }
                Slider(v, { v = it; Prefs.setVolume(c, s.id, it) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { SoundStore.play(c, s) }) { Text("Tes suara") }
                    if (s.custom) OutlinedButton(onClick = { SoundStore.remove(c, s); rev++ }) { Text("Hapus") }
                }
            } }
        }
    }
}

@Composable
fun KeybindTab() {
    val c = LocalContext.current
    var rev by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    val actions = remember(rev) { Actions.list(c) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Keybind butuh keyboard/gamepad. Aktifkan layanan \"Audify Keybind\" di Aksesibilitas agar tombol terbaca saat bermain. Pemain HP tanpa keyboard cukup pakai tombol ♪ melayang.", fontSize = 13.sp, color = Color.LightGray)
                OutlinedButton(onClick = { c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Buka pengaturan Aksesibilitas") }
            } }
        }
        items(actions, key = { it.first }) { (id, label) ->
            Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(label); Text(Prefs.keyLabel(Prefs.key(c, id)), fontSize = 13.sp, color = Teal) }
                OutlinedButton(onClick = { editing = id to label }) { Text("Atur") }
                if (Prefs.key(c, id) >= 0) TextButton(onClick = { Prefs.setKey(c, id, -1); rev++ }) { Text("Reset") }
            } }
        }
    }
    editing?.let { (id, label) ->
        val fr = remember { FocusRequester() }
        Dialog(onDismissRequest = { editing = null }) {
            Card(Modifier.fillMaxWidth().focusRequester(fr).focusable().onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown) {
                    val code = e.nativeKeyEvent.keyCode
                    if (code != android.view.KeyEvent.KEYCODE_BACK) { Prefs.setKey(c, id, code); rev++; editing = null; true } else false
                } else false
            }) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, fontSize = 16.sp)
                    Text("Tekan tombol keyboard/gamepad yang ingin dipakai…", color = Color.LightGray)
                    TextButton(onClick = { editing = null }) { Text("Batal") }
                }
            }
            LaunchedEffect(Unit) { fr.requestFocus() }
        }
    }
}
