package com.kron.snow

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.Surface
import android.view.SurfaceHolder
import kotlin.math.max
import kotlin.random.Random

class SnowWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = SnowEngine()

    private data class Flake(
        var x: Float,
        var y: Float,
        var size: Float,
        var speed: Float,
        var drift: Float,
        var rotation: Float,
        var spin: Float,
        var opacity: Int
    )

    inner class SnowEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val flakes = mutableListOf<Flake>()
        private var visible = false
        private var widthPx = 1
        private var heightPx = 1
        private var backgroundShader: Shader? = null
        private var lastFrameNanos = 0L

        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(115, 205, 255) }
        private val icePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(222, 245, 255)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val drawTask = object : Runnable {
            override fun run() = drawFrame()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            widthPx = width
            heightPx = height
            // Ask Android to use a 120 Hz display mode when the device supports it.
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                holder.surface.setFrameRate(120f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
            }
            backgroundShader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.rgb(5, 13, 31), Color.rgb(13, 35, 65), Color.rgb(8, 19, 39)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            backgroundPaint.shader = backgroundShader
            createFlakes()
            lastFrameNanos = 0L
            drawFrame()
        }

        private fun createFlakes() {
            flakes.clear()
            val intensity = getSharedPreferences("snow", MODE_PRIVATE).getInt("intensity", 2)
            val count = when (intensity) { 1 -> 55; 3 -> 155; else -> 100 }
            repeat(count) {
                val size = 3f + Random.nextFloat() * 7f
                flakes.add(
                    Flake(
                        x = Random.nextFloat() * widthPx,
                        y = Random.nextFloat() * heightPx,
                        size = size,
                        speed = 0.8f + Random.nextFloat() * (if (intensity == 3) 5.2f else 2.8f),
                        drift = Random.nextFloat() * 1.5f - 0.75f,
                        rotation = Random.nextFloat() * 60f,
                        spin = Random.nextFloat() * 1.2f - 0.6f,
                        opacity = 145 + Random.nextInt(111)
                    )
                )
            }
        }

        override fun onVisibilityChanged(visibleNow: Boolean) {
            visible = visibleNow
            if (visible) {
                lastFrameNanos = 0L
                drawFrame()
            } else {
                handler.removeCallbacks(drawTask)
                lastFrameNanos = 0L
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(drawTask)
            lastFrameNanos = 0L
            super.onSurfaceDestroyed(holder)
        }

        private fun drawSnowflake(canvas: Canvas, f: Flake) {
            val r = f.size
            glowPaint.alpha = max(18, f.opacity / 5)
            canvas.drawCircle(f.x, f.y, r * 1.55f, glowPaint)

            icePaint.alpha = f.opacity
            icePaint.strokeWidth = max(1.1f, r * 0.19f)
            canvas.save()
            canvas.rotate(f.rotation, f.x, f.y)
            for (arm in 0 until 6) {
                canvas.drawLine(f.x, f.y, f.x, f.y - r, icePaint)
                val branchY = f.y - r * 0.58f
                val branchLength = r * 0.38f
                canvas.drawLine(f.x, branchY, f.x - branchLength * 0.55f, branchY - branchLength * 0.65f, icePaint)
                canvas.drawLine(f.x, branchY, f.x + branchLength * 0.55f, branchY - branchLength * 0.65f, icePaint)
                canvas.rotate(60f, f.x, f.y)
            }
            corePaint.alpha = f.opacity
            canvas.drawCircle(f.x, f.y, max(1.2f, r * 0.22f), corePaint)
            canvas.restore()
        }

        private fun drawFrame() {
            handler.removeCallbacks(drawTask)
            if (!visible) return
            val now = System.nanoTime()
            val deltaSeconds = if (lastFrameNanos == 0L) 1f / 60f
                else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.025f)
            lastFrameNanos = now
            val frameScale = deltaSeconds * 60f

            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    if (backgroundShader != null) canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), backgroundPaint)
                    else canvas.drawColor(Color.rgb(7, 18, 38))

                    for (f in flakes) {
                        drawSnowflake(canvas, f)
                        f.y += f.speed * frameScale
                        f.x += f.drift * frameScale
                        f.rotation = (f.rotation + f.spin * frameScale + 360f) % 360f
                        if (f.y > heightPx + 16) {
                            f.y = -16f
                            f.x = Random.nextFloat() * widthPx
                        }
                        if (f.x < -16) f.x = widthPx + 16f
                        if (f.x > widthPx + 16) f.x = -16f
                    }
                }
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }
            // 8 ms cadence targets approximately 120 frames per second.
            handler.postDelayed(drawTask, 8L)
        }
    }
}
