package com.kron.snow

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("snow", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(0xFF101827.toInt())
        }
        val title = TextView(this).apply {
            text = "❄ KroN Snow"
            textSize = 30f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(title)
        val subtitle = TextView(this).apply {
            text = "Выбери силу снегопада"
            textSize = 18f
            setTextColor(0xFFDCEBFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 20)
        }
        root.addView(subtitle)
        fun addMode(label: String, value: Int) {
            root.addView(Button(this).apply {
                text = label
                textSize = 18f
                setOnClickListener {
                    prefs.edit().putInt("intensity", value).apply()
                    subtitle.text = "$label выбрано"
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) })
        }
        addMode("Лёгкий снег", 1)
        addMode("Обычный снег", 2)
        addMode("Метель", 3)
        root.addView(Button(this).apply {
            text = "Установить живые обои"
            textSize = 18f
            setOnClickListener {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@MainActivity, SnowWallpaperService::class.java))
                }
                startActivity(intent)
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 24, 0, 8) })
        setContentView(root)
    }
}
