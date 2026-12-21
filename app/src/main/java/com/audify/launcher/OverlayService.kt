package com.audify.launcher

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.*
import android.widget.*

class OverlayService : Service() {
    companion object { @Volatile var instance: OverlayService? = null }

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var panel: View? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun bg(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("audify", "Audify", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "audify").setContentTitle("Audify aktif")
            .setContentText("Tombol sound melayang sedang berjalan").setSmallIcon(R.drawable.ic_launcher).build()
        startForeground(1, n)
        if (Actions.canOverlay(this)) addBubble() else stopSelf()
    }

    private fun params(w: Int, h: Int, focus: Boolean = false) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        if (focus) WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun addBubble() {
        val b = TextView(this).apply {
            text = "♪"; textSize = 24f; setTextColor(Color.parseColor("#0F1115")); gravity = Gravity.CENTER
            background = bg(Color.parseColor("#14B8A6"), 28); alpha = 0.9f
        }
        val lp = params(dp(52), dp(52)).apply { x = dp(8); y = dp(160) }
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        b.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                    if (Math.abs(dx) + Math.abs(dy) > dp(6)) moved = true
                    lp.x = ox + dx; lp.y = oy + dy; wm.updateViewLayout(b, lp)
                }
                MotionEvent.ACTION_UP -> if (!moved) togglePanel()
            }
            true
        }
        wm.addView(b, lp); bubble = b
    }

    fun togglePanel() {
        val h = android.os.Handler(mainLooper)
        h.post { if (panel != null) closePanel() else openPanel() }
    }

    private fun closePanel() { panel?.let { runCatching { wm.removeView(it) } }; panel = null }

    private fun openPanel() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
            background = bg(Color.parseColor("#F2161A21"), 16)
        }
        fun label(t: String, size: Float = 13f) = TextView(this).apply { text = t; textSize = size; setTextColor(Color.WHITE) }

        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(label("Audify · Sound", 16f), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(label("✕", 18f).apply { setPadding(dp(10), 0, dp(4), 0); setOnClickListener { closePanel() } })
        box.addView(head)

        fun slider(title: String, init: Float, onChange: (Float) -> Unit, onTest: (() -> Unit)?): View {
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
            if (onTest != null) line.addView(label("Tes").apply {
                setTextColor(Color.parseColor("#0F1115")); background = bg(Color.parseColor("#14B8A6"), 10)
                setPadding(dp(12), dp(6), dp(12), dp(6)); setOnClickListener { onTest() }
            })
            row.addView(line); return row
        }

        box.addView(slider("Volume utama", Prefs.master(this), { Prefs.setMaster(this, it) }, null))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        SoundStore.all(this).forEach { s ->
            list.addView(slider(s.name, Prefs.volume(this, s.id), { Prefs.setVolume(this, s.id, it) }, { SoundStore.play(this, s) }))
        }
        box.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, dp(260)))

        val lp = params(dp(300), -2, true).apply { x = dp(70); y = dp(90) }
        wm.addView(box, lp); panel = box
    }

    override fun onDestroy() {
        closePanel(); bubble?.let { runCatching { wm.removeView(it) } }; bubble = null
        instance = null; super.onDestroy()
    }
}
