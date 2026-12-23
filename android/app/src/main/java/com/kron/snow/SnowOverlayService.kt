package com.kron.snow

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class SnowOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var snowView: SnowView? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = SnowView()
        snowView = view
        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try { wm.addView(view, params) } catch (_: Exception) { stopSelf() }
    }

    private fun startAsForeground() {
        val id = "kron_snow_overlay"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(id, "KroN Snow", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, id)
                      else Notification.Builder(this)
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentTitle("KroN Snow работает")
            .setContentText("Снег падает поверх приложений")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(7, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        snowView?.stopAnimation()
        try { snowView?.let { if (it.isAttachedToWindow) wm.removeView(it) } } catch (_: Exception) {}
        snowView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private inner class SnowView : View(this@SnowOverlayService), Choreographer.FrameCallback {
        private data class Flake(var x: Float, var y: Float, var radius: Float, var speed: Float, var drift: Float, var phase: Float)
        private val prefs = getSharedPreferences("snow", MODE_PRIVATE)
        private val bins = 100
        private val bank = FloatArray(bins)
        private val flakes = mutableListOf<Flake>()
        private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(135, 210, 255) }
        private val bankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 226, 244, 255) }
        private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 2f
        }
        private val bankPath = Path()
        private var lastFrame = 0L
        private var lastSave = 0L
        private var running = false
        private val intensity = prefs.getInt("intensity", 2)

        init {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            val stored = prefs.getString("snowbank", null)
            stored?.split(",")?.takeIf { it.size == bins }?.forEachIndexed { i, s ->
                bank[i] = s.toFloatOrNull() ?: 0f
            }
            val count = when (intensity) { 1 -> 70; 3 -> 180; else -> 125 }
            repeat(count) {
                flakes.add(Flake(Random.nextFloat(), Random.nextFloat(), 1.8f + Random.nextFloat() * 3.8f,
                    45f + Random.nextFloat() * if (intensity == 3) 120f else 78f,
                    Random.nextFloat() * 30f - 15f, Random.nextFloat() * 6.28f))
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            running = true
            Choreographer.getInstance().postFrameCallback(this)
        }

        fun stopAnimation() {
            running = false
            Choreographer.getInstance().removeFrameCallback(this)
            saveBank()
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val dt = if (lastFrame == 0L) 1f / 60f else
                ((frameTimeNanos - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.04f)
            lastFrame = frameTimeNanos
            advance(dt)
            invalidate()
            if (lastSave == 0L || frameTimeNanos - lastSave > 8_000_000_000L) {
                saveBank()
                lastSave = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }

        private fun advance(dt: Float) {
            if (width <= 0 || height <= 0) return
            val binWidth = width / bins.toFloat()
            for (f in flakes) {
                f.phase += dt * 1.7f
                f.x += (f.drift + sin(f.phase) * 9f) * dt / width.coerceAtLeast(1)
                if (f.x < 0f) f.x += 1f
                if (f.x >= 1f) f.x -= 1f
                f.y += f.speed * dt / height.coerceAtLeast(1)
                val px = f.x * width
                val index = (px / binWidth).toInt().coerceIn(0, bins - 1)
                val ground = 1f - bank[index] / height
                if (f.y >= ground - 0.004f) {
                    val add = (f.radius * 0.16f).coerceIn(0.35f, 1.0f)
                    for (offset in -3..3) {
                        val j = (index + offset).coerceIn(0, bins - 1)
                        bank[j] = min(height * 0.24f, bank[j] + add * (1f - kotlin.math.abs(offset) / 4f))
                    }
                    f.y = -Random.nextFloat() * 0.25f
                    f.x = Random.nextFloat()
                } else if (f.y > 1.02f) {
                    f.y = -0.02f
                    f.x = Random.nextFloat()
                }
            }
            for (i in 1 until bins - 1) {
                bank[i] = bank[i] * 0.94f + (bank[i - 1] + bank[i + 1]) * 0.03f
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            for (f in flakes) {
                val x = f.x * width
                val y = f.y * height
                glowPaint.alpha = 35
                canvas.drawCircle(x, y, f.radius * 2.2f, glowPaint)
                snowPaint.alpha = 190 + (65f * (0.5f + 0.5f * sin(f.phase))).toInt()
                canvas.drawCircle(x, y, f.radius, snowPaint)
            }
            if (width <= 0 || height <= 0) return
            val bw = width / bins.toFloat()
            bankPath.reset()
            bankPath.moveTo(0f, height.toFloat())
            for (i in 0 until bins) bankPath.lineTo(i * bw, height - bank[i])
            bankPath.lineTo(width.toFloat(), height.toFloat())
            bankPath.close()
            canvas.drawPath(bankPath, bankPaint)
            val crest = Path()
            for (i in 0 until bins) {
                val x = i * bw
                val y = height - bank[i]
                if (i == 0) crest.moveTo(x, y) else crest.lineTo(x, y)
            }
            canvas.drawPath(crest, edgePaint)
        }

        private fun saveBank() {
            prefs.edit().putString("snowbank", bank.joinToString(",")).apply()
        }
    }
}