package com.kron.snow

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var subtitle: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("snow", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(0xFF101827.toInt())
        }
        root.addView(TextView(this).apply {
            text = "❄ KroN Snow 2.0"; textSize = 30f
            setTextColor(0xFFFFFFFF.toInt()); gravity = Gravity.CENTER
        })
        subtitle = TextView(this).apply {
            text = "Выбери силу снегопада"; textSize = 18f
            setTextColor(0xFFDCEBFF.toInt()); gravity = Gravity.CENTER
            setPadding(0, 20, 0, 20)
        }
        root.addView(subtitle)
        fun addMode(label: String, value: Int) {
            root.addView(Button(this).apply {
                text = label
                setOnClickListener { prefs.edit().putInt("intensity", value).apply(); subtitle.text = "$label выбрано" }
            }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 5, 0, 5) })
        }
        addMode("Лёгкий снег", 1); addMode("Обычный снег", 2); addMode("Метель", 3)
        root.addView(Button(this).apply {
            text = "❄ Включить снег поверх приложений"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    subtitle.text = "Разреши «Поверх других приложений», затем вернись сюда"
                } else {
                    val i = Intent(this@MainActivity, SnowOverlayService::class.java)
                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                    subtitle.text = "❄ Снег включён поверх приложений"
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 20, 0, 5) })
        root.addView(Button(this).apply {
            text = "Остановить снег поверх приложений"
            setOnClickListener { stopService(Intent(this@MainActivity, SnowOverlayService::class.java)); subtitle.text = "Наложение остановлено" }
        })
        root.addView(Button(this).apply {
            text = "Установить снег на обои"
            setOnClickListener {
                startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this@MainActivity, SnowWallpaperService::class.java))
                })
            }
        })
        setContentView(root)
    }
    override fun onResume() {
        super.onResume()
        if (::subtitle.isInitialized && Settings.canDrawOverlays(this)) subtitle.text = "Разрешение наложения доступно — включай снег"
    }
}