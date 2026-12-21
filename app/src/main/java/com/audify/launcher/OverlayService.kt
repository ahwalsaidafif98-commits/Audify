package com.audify.launcher

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.view.*
import android.widget.*

class KeyBox(c: Context) : LinearLayout(c) {
    var keyHandler: ((KeyEvent) -> Boolean)? = null
    override fun dispatchKeyEvent(e: KeyEvent): Boolean = keyHandler?.invoke(e) ?: super.dispatchKeyEvent(e)
}

class OverlayService : Service() {
    companion object { @Volatile var instance: OverlayService? = null }

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var panel: KeyBox? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private val quickViews = mutableMapOf<String, TextView>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun bg(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private val BLUE = Color.parseColor("#4A82FF")
    private val NAVY = Color.parseColor("#0B1F6B")

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("audify", "Audify", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "audify").setContentTitle("Audify aktif")
            .setContentText("Tombol sound melayang sedang berjalan").setSmallIcon(R.drawable.ic_stat).build()
        startForeground(1, n)
        if (Actions.canOverlay(this)) { addBubble(); syncQuick() } else stopSelf()
    }

    private fun params(w: Int, h: Int, focus: Boolean = false) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        if (focus) WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    /** Pasang gestur geser + ketuk pada sebuah tampilan melayang. */
    private fun draggable(v: View, lp: WindowManager.LayoutParams, onTap: () -> Unit, onMoved: () -> Unit = {}) {
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                    if (Math.abs(dx) + Math.abs(dy) > dp(6)) moved = true
                    lp.x = ox + dx; lp.y = oy + dy; wm.updateViewLayout(v, lp)
                }
                MotionEvent.ACTION_UP -> if (moved) onMoved() else onTap()
            }
            true
        }
    }

    private fun addBubble() {
        val b = TextView(this).apply {
            text = "♪"; textSize = 24f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = bg(BLUE, 28); alpha = 0.92f
        }
        val lp = params(dp(52), dp(52)).apply { x = Prefs.getInt(this@OverlayService, "bx", dp(8)); y = Prefs.getInt(this@OverlayService, "by", dp(120)) }
        draggable(b, lp, { togglePanel() }, { Prefs.putInt(this, "bx", lp.x); Prefs.putInt(this, "by", lp.y) })
        wm.addView(b, lp); bubble = b
    }

    /** Tombol cepat di layar: sekali ketuk langsung bunyi. */
    fun syncQuick() = Handler(mainLooper).post {
        val want = Prefs.quick(this)
        val sounds = SoundStore.all(this).associateBy { it.id }
        quickViews.keys.filter { it !in want || it !in sounds }.forEach { id ->
            quickViews.remove(id)?.let { runCatching { wm.removeView(it) } }
        }
        want.forEach { id ->
            val s = sounds[id] ?: return@forEach
            if (quickViews.containsKey(id)) return@forEach
            val v = TextView(this).apply {
                text = s.name.take(3); textSize = 12f; setTextColor(NAVY); gravity = Gravity.CENTER
                background = bg(Color.parseColor("#DDFFFFFF"), 24); setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val idx = quickViews.size
            val lp = params(dp(46), dp(46)).apply {
                x = Prefs.getInt(this@OverlayService, "qx_$id", dp(8) + idx * dp(52))
                y = Prefs.getInt(this@OverlayService, "qy_$id", dp(190))
            }
            draggable(v, lp, { SoundStore.play(this, s) }, { Prefs.putInt(this, "qx_$id", lp.x); Prefs.putInt(this, "qy_$id", lp.y) })
            wm.addView(v, lp); quickViews[id] = v
        }
    }

    fun togglePanel() { Handler(mainLooper).post { if (panel != null) closePanel() else openPanel() } }

    private fun closePanel() { panel?.let { runCatching { wm.removeView(it) } }; panel = null; panelLp = null }

    private fun label(t: String, size: Float = 13f) = TextView(this).apply { text = t; textSize = size; setTextColor(Color.WHITE) }

    private fun smallBtn(t: String, onClick: () -> Unit) = TextView(this).apply {
        text = t; textSize = 12f; setTextColor(NAVY); background = bg(Color.parseColor("#DDFFFFFF"), 10)
        setPadding(dp(12), dp(6), dp(12), dp(6)); setOnClickListener { onClick() }
    }

    private fun slider(title: String, init: Float, onChange: (Float) -> Unit, onTest: (() -> Unit)?): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        row.addView(label(title))
        val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val sb = SeekBar(this).apply {
            max = 100; progress = (init * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { if (u) onChange(p / 100f) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        line.addView(sb, LinearLayout.LayoutParams(0, -2, 1f))
        if (onTest != null) line.addView(smallBtn("Tes", onTest))
        row.addView(line); return row
    }

    private fun openPanel() {
        val box = KeyBox(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
            background = bg(Color.parseColor("#F2161A5E"), 16)
        }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(label("Audify", 16f), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(label("✕", 18f).apply { setPadding(dp(10), 0, dp(4), 0); setOnClickListener { closePanel() } })
        box.addView(head)

        val holder = FrameLayout(this)
        val tabs = LinearLayout(this).apply { setPadding(0, dp(8), 0, dp(4)) }
        var tabIdx = 0

        fun soundTab(): View {
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            list.addView(slider("Volume utama", Prefs.master(this), { Prefs.setMaster(this, it) }, null))
            SoundStore.all(this).forEach { s ->
                list.addView(slider(s.name, Prefs.volume(this, s.id), { Prefs.setVolume(this, s.id, it) }, { SoundStore.play(this, s) }))
            }
            return ScrollView(this).apply { addView(list) }
        }

        lateinit var show: (Int) -> Unit
        fun keyTab(): View {
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            list.addView(label("Tombol layar = tombol kecil sekali ketuk. Key = tombol keyboard/gamepad (opsional).", 11f).apply { setTextColor(Color.parseColor("#CCDDFF")) })
            fun keyBtn(action: String, hint: Boolean = false): TextView {
                lateinit var b: TextView
                b = smallBtn("Key: " + Prefs.keyLabel(Prefs.key(this, action))) {
                    b.text = "Tekan tombol…"; capture(action) { show(1) }
                }
                return b
            }
            val r0 = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, 0) }
            r0.addView(label("Buka panel ini"), LinearLayout.LayoutParams(0, -2, 1f)); r0.addView(keyBtn("panel"))
            list.addView(r0)
            SoundStore.all(this).forEach { s ->
                val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, 0) }
                val sw = Switch(this).apply {
                    text = s.name; setTextColor(Color.WHITE); isChecked = s.id in Prefs.quick(this@OverlayService)
                    setOnCheckedChangeListener { _, on ->
                        Prefs.setQuick(this@OverlayService, if (on) Prefs.quick(this@OverlayService) + s.id else Prefs.quick(this@OverlayService) - s.id)
                        syncQuick()
                    }
                }
                r.addView(sw, LinearLayout.LayoutParams(0, -2, 1f)); r.addView(keyBtn("sound:${s.id}"))
                list.addView(r)
            }
            return ScrollView(this).apply { addView(list) }
        }

        show = { i ->
            tabIdx = i
            holder.removeAllViews(); holder.addView(if (i == 0) soundTab() else keyTab())
            for (k in 0 until tabs.childCount) {
                val t = tabs.getChildAt(k) as TextView
                t.background = bg(if (k == i) Color.parseColor("#DDFFFFFF") else Color.parseColor("#33FFFFFF"), 20)
                t.setTextColor(if (k == i) NAVY else Color.WHITE)
            }
        }
        listOf("Sound", "Tombol & Key").forEachIndexed { i, n ->
            tabs.addView(TextView(this).apply {
                text = n; textSize = 13f; gravity = Gravity.CENTER; setPadding(dp(12), dp(7), dp(12), dp(7)); setOnClickListener { show(i) }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        }
        box.addView(tabs); box.addView(holder, LinearLayout.LayoutParams(-1, dp(250)))
        show(0)

        val lp = params(dp(320), -2, true).apply { x = dp(70); y = dp(60) }
        wm.addView(box, lp); panel = box; panelLp = lp
    }

    /** Tangkap satu tombol: jendela panel dibuat fokus sebentar. */
    private fun capture(action: String, done: () -> Unit) {
        val p = panel ?: return; val lp = panelLp ?: return
        lp.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL; wm.updateViewLayout(p, lp)
        p.isFocusableInTouchMode = true; p.requestFocus()
        p.keyHandler = { e ->
            if (e.action == KeyEvent.ACTION_DOWN) {
                if (e.keyCode != KeyEvent.KEYCODE_BACK) Prefs.setKey(this, action, e.keyCode)
                p.keyHandler = null
                lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE; runCatching { wm.updateViewLayout(p, lp) }
                done()
            }
            true
        }
    }

    override fun onDestroy() {
        closePanel(); bubble?.let { runCatching { wm.removeView(it) } }; bubble = null
        quickViews.values.forEach { runCatching { wm.removeView(it) } }; quickViews.clear()
        instance = null; super.onDestroy()
    }
}
