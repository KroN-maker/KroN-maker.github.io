package com.kron.snow

import android.service.wallpaper.WallpaperService
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import kotlin.random.Random

class SnowWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = SnowEngine()

    inner class SnowEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val flakes = mutableListOf<Flake>()
        private var visible = false
        private var widthPx = 1
        private var heightPx = 1
        private val drawTask = object : Runnable {
            override fun run() {
                drawFrame()
            }
        }

        private data class Flake(var x: Float, var y: Float, var radius: Float, var speed: Float, var drift: Float)

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            widthPx = width
            heightPx = height
            flakes.clear()
            val intensity = getSharedPreferences("snow", MODE_PRIVATE).getInt("intensity", 2)
            val count = when (intensity) { 1 -> 45; 3 -> 180; else -> 95 }
            repeat(count) {
                flakes.add(Flake(Random.nextFloat() * widthPx, Random.nextFloat() * heightPx,
                    1.5f + Random.nextFloat() * 4f, 1.2f + Random.nextFloat() * (if (intensity == 3) 5f else 2.5f),
                    Random.nextFloat() * 1.8f - 0.9f))
            }
            drawFrame()
        }

        override fun onVisibilityChanged(visibleNow: Boolean) {
            visible = visibleNow
            if (visible) drawFrame() else handler.removeCallbacks(drawTask)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(drawTask)
            super.onSurfaceDestroyed(holder)
        }

        private fun drawFrame() {
            handler.removeCallbacks(drawTask)
            if (!visible) return
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    canvas.drawColor(Color.rgb(12, 22, 38))
                    for (f in flakes) {
                        paint.alpha = (150 + f.radius.toInt() * 25).coerceIn(150, 255)
                        canvas.drawCircle(f.x, f.y, f.radius, paint)
                        f.y += f.speed
                        f.x += f.drift
                        if (f.y > heightPx + 8) { f.y = -8f; f.x = Random.nextFloat() * widthPx }
                        if (f.x < -8) f.x = widthPx + 8f
                        if (f.x > widthPx + 8) f.x = -8f
                    }
                }
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }
            handler.postDelayed(drawTask, 33L)
        }
    }
}
