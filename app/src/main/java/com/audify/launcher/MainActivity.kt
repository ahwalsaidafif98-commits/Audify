package com.audify.launcher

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
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private val Teal = Color(0xFFBFDBFF)   // aksen biru muda
private val Navy = Color(0xFF0B1F6B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF9CCBFF), onPrimary = Navy,
                background = Color(0xFF1B1580), surface = Color(0xFF1B1580), onSurface = Color.White, onBackground = Color.White,
                surfaceVariant = Color(0xFF2A2FA8), secondaryContainer = Color(0x44FFFFFF))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF1B1580)) { AudifyApp() }
            }
        }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0x30FFFFFF), contentColor = Color.White),
        border = BorderStroke(1.dp, Color(0x66FFFFFF)), content = content)
}

@Composable
fun SpaceBackground() {
    val t = rememberInfiniteTransition(label = "bg")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(150000, easing = LinearEasing)), label = "rot")
    val tw by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "tw")
    val stars = remember { val r = java.util.Random(7); List(90) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0xFF2E22C4))
        val c = center; val rad = size.maxDimension
        rotate(rot, c) {
            val n = 14
            for (i in 0 until n) drawArc(
                color = if (i % 2 == 0) Color(0xFF4A82FF) else Color(0xFF2E22C4),
                startAngle = i * 360f / n, sweepAngle = 360f / n, useCenter = true,
                topLeft = Offset(c.x - rad, c.y - rad), size = Size(rad * 2, rad * 2))
        }
        drawRect(Brush.radialGradient(listOf(Color(0x778FB0FF), Color.Transparent), c, size.maxDimension * 0.6f))
        stars.forEach { (x, y, k) ->
            val a = 0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin(((tw + k) % 1f) * Math.PI.toFloat()))
            drawCircle(Color.White.copy(alpha = a), radius = 1.5f + k * 3f, center = Offset(x * size.width, y * size.height))
        }
    }
}

@Composable
fun NavPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
        .background(if (selected) Color(0xCCFFFFFF) else Color(0x33FFFFFF)).clickable(onClick = onClick)
        .padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) Navy else Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun AudifyApp() {
    val c = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        SpaceBackground()
        Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.width(250.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Audify", style = TextStyle(fontSize = 46.sp, fontWeight = FontWeight.Black, color = Color.White,
                    shadow = Shadow(Color(0xFF1B1580), Offset(0f, 6f), 14f)))
                Text("Launcher Minecraft Bedrock", color = Color(0xFFDCE8FF), fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Button(onClick = {
                    if (OverlayService.instance == null && Actions.canOverlay(c)) c.startForegroundService(Intent(c, OverlayService::class.java))
                    Actions.launchMinecraft(c)
                }, Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy)) {
                    Text("▶  MAIN", fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(4.dp))
                listOf("Beranda", "Sound", "Keybind").forEachIndexed { i, l -> NavPill(l, tab == i) { tab = i } }
            }
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(28.dp))
                .background(Color(0x26FFFFFF))) {
                when (tab) { 0 -> HomeTab(); 1 -> SoundTab(); else -> KeybindTab() }
            }
        }
    }
}

@Composable
fun HomeTab() {
    val c = LocalContext.current
    var overlayOn by remember { mutableStateOf(OverlayService.instance != null) }
    val packs = remember { Actions.bundledPacks(c) }
    var pending by remember { mutableStateOf<PackKind?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val k = pending
        if (uri != null && k != null) { Toast.makeText(c, "Memproses…", Toast.LENGTH_SHORT).show(); Actions.importAndInstall(c, uri, k) }
    }
    var treeSet by remember { mutableStateOf(AutoInstall.rootUri(c) != null) }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            c.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            val ok = AutoInstall.setRoot(c, uri)
            treeSet = AutoInstall.rootUri(c) != null
            Toast.makeText(c, ok, Toast.LENGTH_LONG).show()
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        item {
            GlassCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pasang ke Minecraft", fontSize = 16.sp)
                Text("Pilih file dari HP (.mcpack, .mcaddon, .mcworld, atau .zip). Minecraft akan membuka dan mengimpornya.", fontSize = 13.sp, color = Color.LightGray)
                Text(if (treeSet) "Pemasangan otomatis: AKTIF (tanpa konfirmasi)" else "Pemasangan otomatis: belum aktif. Pilih folder com.mojang milik Minecraft sekali saja.", fontSize = 12.sp, color = Teal)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        pickTree.launch(Uri.parse("content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fdata%2Fcom.mojang.minecraftpe%2Ffiles%2Fgames%2Fcom.mojang"))
                    }) { Text(if (treeSet) "Ganti folder" else "Atur otomatis", fontSize = 12.sp) }
                    if (treeSet) TextButton(onClick = { AutoInstall.clear(c); treeSet = false }) { Text("Matikan", fontSize = 12.sp) }
                }
                PackKind.values().toList().chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            Button(onClick = { pending = k; pick.launch(arrayOf("*/*")) }, Modifier.weight(1f)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(k.label, fontWeight = FontWeight.Bold); Text(k.hint, fontSize = 11.sp) }
                            }
                        }
                    }
                }
            } }
        }
        item { Text("Pack bawaan (pasang RP dan BP-nya)", fontSize = 18.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (packs.isEmpty()) item { Text("Belum ada pack. Taruh file .mcpack / .mcaddon / .mcworld di app/src/main/assets/packs/ lalu build ulang.", color = Color.LightGray, fontSize = 13.sp) }
        items(packs) { p ->
            GlassCard(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.substringBeforeLast('.'), Modifier.weight(1f))
                Button(onClick = { Toast.makeText(c, "Memproses…", Toast.LENGTH_SHORT).show(); Actions.installBundled(c, p) }) { Text("Pasang") }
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
            GlassCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Text("Volume utama  ${(master * 100).toInt()}%")
                Slider(master, { master = it; Prefs.setMaster(c, it) })
            } }
        }
        item { Button(onClick = { pick.launch(arrayOf("audio/*")) }, Modifier.fillMaxWidth()) { Text("Impor sound sendiri") } }
        items(sounds, key = { it.id }) { s ->
            var v by remember(s.id) { mutableStateOf(Prefs.volume(c, s.id)) }
            GlassCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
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
            GlassCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Keybind butuh keyboard/gamepad. Aktifkan layanan \"Audify Keybind\" di Aksesibilitas agar tombol terbaca saat bermain. Pemain HP tanpa keyboard cukup pakai tombol ♪ melayang.", fontSize = 13.sp, color = Color.LightGray)
                OutlinedButton(onClick = { c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Buka pengaturan Aksesibilitas") }
            } }
        }
        items(actions, key = { it.first }) { (id, label) ->
            GlassCard(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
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
