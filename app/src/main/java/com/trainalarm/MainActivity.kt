package com.trainalarm
import android.Manifest
import android.app.Activity
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*
import java.util.Calendar

class PixelText(c: Context, t: String, private val px: Int, private val sc: Int, col: Int = Color.WHITE) : View(c) {
    private val p = Paint().apply { isAntiAlias = false; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textSize = px.toFloat(); color = col }
    private val up = Paint().apply { isFilterBitmap = false }
    private var bmp: Bitmap? = null
    var text = t; set(v) { field = v; bmp = null; requestLayout(); invalidate() }
    private fun bw() = p.measureText(text).toInt() + 2
    private fun bh() = (px * 1.4f).toInt()
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(bw() * sc, bh() * sc)
    override fun onDraw(cv: Canvas) {
        val b = bmp ?: Bitmap.createBitmap(bw(), bh(), Bitmap.Config.ARGB_8888).also { Canvas(it).drawText(text, 1f, px * 1.05f, p); bmp = it }
        cv.drawBitmap(b, null, Rect(0, 0, bw() * sc, bh() * sc), up)
    }
}

class MainActivity : Activity() {
    private var hh = 7; private var mm = 0
    private lateinit var time: PixelText; private lateinit var info: PixelText; private lateinit var btn: PixelText

    private fun box(v: View, pad: Int = 16): View = FrameLayout(this).apply {
        setPadding(pad, pad, pad, pad); addView(v)
        background = GradientDrawable().apply { setColor(0x99000000.toInt()); setStroke(6, Color.WHITE) }
    }
    private fun key(t: String, f: () -> Unit) = box(PixelText(this, t, 8, 5)).apply { setOnClickListener { f(); refresh() } }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        val pr = getSharedPreferences("a", 0); hh = pr.getInt("h", 7); mm = pr.getInt("m", 0)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val vv = VideoView(this); root.addView(vv)
        vv.setVideoURI(Uri.parse("android.resource://$packageName/${R.raw.bg}"))
        vv.setOnPreparedListener { m ->
            m.isLooping = true; m.setVolume(0f, 0f)
            val k = maxOf(root.width / m.videoWidth.toFloat(), root.height / m.videoHeight.toFloat())
            vv.layoutParams = FrameLayout.LayoutParams((m.videoWidth * k).toInt(), (m.videoHeight * k).toInt(), Gravity.CENTER)
            vv.start()
        }
        time = PixelText(this, "", 18, 7); info = PixelText(this, "", 6, 4, 0xFFBBBBBB.toInt()); btn = PixelText(this, "", 9, 5)
        fun row(vararg v: View) = LinearLayout(this).apply { gravity = Gravity.CENTER; v.forEach { addView(it, LinearLayout.LayoutParams(-2, -2).apply { setMargins(14, 0, 14, 0) }) } }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            addView(PixelText(this@MainActivity, "TRAIN ALARM", 8, 5)); addView(Space(this@MainActivity), 1, 60)
            addView(row(key("+H") { hh = (hh + 1) % 24 }, key("+M") { mm = (mm + 5) % 60 }))
            addView(time)
            addView(row(key("-H") { hh = (hh + 23) % 24 }, key("-M") { mm = (mm + 55) % 60 }))
            addView(Space(this@MainActivity), 1, 50); addView(info); addView(Space(this@MainActivity), 1, 50)
            addView(box(btn, 24).apply { setOnClickListener { toggle() } })
        }
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        setContentView(root); refresh()
    }
    private fun toggle() {
        val pr = getSharedPreferences("a", 0)
        if (pr.getBoolean("on", false)) Sched.cancel(this) else Sched.set(this, hh, mm)
        refresh()
    }
    private fun refresh() {
        val on = getSharedPreferences("a", 0).getBoolean("on", false)
        time.text = "%02d:%02d".format(hh, mm)
        val st = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hh); set(Calendar.MINUTE, mm); add(Calendar.MINUTE, -60) }
        info.text = "поезд выедет в %02d:%02d".format(st.get(Calendar.HOUR_OF_DAY), st.get(Calendar.MINUTE))
        btn.text = if (on) "[ ВЫКЛЮЧИТЬ ]" else "[ ВКЛЮЧИТЬ ]"
        if (on) Sched.set(this, hh, mm)
    }
}
