package com.kron.snow

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var subtitle: TextView
    private lateinit var modeViews: List<Button>
    private var selectedMode = 2
    private val snowPrefs by lazy { getSharedPreferences("snow", MODE_PRIVATE) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

    private fun actionButton(title: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(this).apply {
            text = title
            textSize = 15f
            isAllCaps = false
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (primary) Color.rgb(8, 35, 59) else Color.rgb(218, 237, 255))
            background = rounded(
                if (primary) Color.rgb(151, 218, 250) else Color.rgb(25, 53, 78),
                18,
                if (primary) Color.TRANSPARENT else Color.rgb(57, 91, 119)
            )
            stateListAnimator = null
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { onClick() }
        }

    private fun updateModes() {
        modeViews.forEachIndexed { index, button ->
            val active = index + 1 == selectedMode
            button.background = rounded(
                if (active) Color.rgb(151, 218, 250) else Color.rgb(25, 53, 78),
                16,
                if (active) Color.TRANSPARENT else Color.rgb(57, 91, 119)
            )
            button.setTextColor(if (active) Color.rgb(8, 35, 59) else Color.rgb(218, 237, 255))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 20, 36)
        window.navigationBarColor = Color.rgb(7, 20, 36)
        window.decorView.systemUiVisibility = 0

        selectedMode = snowPrefs.getInt("intensity", 2).coerceIn(1, 3)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(7, 20, 36), Color.rgb(13, 39, 62), Color.rgb(8, 25, 43))
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(26), dp(20), dp(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(29, 83, 119), Color.rgb(15, 43, 69))
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.rgb(76, 133, 169))
            }
        }
        header.addView(label("❄", 42f, Color.rgb(190, 232, 255)))
        header.addView(label("KroN Snow", 29f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(2))
        })
        header.addView(label("Зимнее настроение на твоём экране", 14f, Color.rgb(196, 221, 240)).apply {
            gravity = Gravity.CENTER
        })
        page.addView(header, LinearLayout.LayoutParams(-1, -2))

        subtitle = label("Снег готов к запуску", 14f, Color.rgb(185, 218, 241)).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(12))
        }
        page.addView(subtitle)

        val modeCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(Color.rgb(15, 39, 60), 22, Color.rgb(42, 75, 101))
        }
        modeCard.addView(label("СИЛА СНЕГОПАДА", 12f, Color.rgb(151, 202, 232), true))
        modeCard.addView(label("Выбери атмосферу", 19f, Color.WHITE, true).apply {
            setPadding(0, dp(5), 0, dp(13))
        })
        val modes = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val modeLabels = listOf("Лёгкий", "Обычный", "Метель")
        modeViews = modeLabels.mapIndexed { index, title ->
            Button(this).apply {
                text = title
                textSize = 12f
                isAllCaps = false
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                stateListAnimator = null
                setPadding(dp(2), dp(5), dp(2), dp(5))
                setOnClickListener {
                    selectedMode = index + 1
                    snowPrefs.edit().putInt("intensity", selectedMode).apply()
                    updateModes()
                    subtitle.text = "$title снег выбран"
                }
                modes.addView(this, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    if (index > 0) marginStart = dp(6)
                })
            }
        }
        modeCard.addView(modes)
        page.addView(modeCard, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(4)
            bottomMargin = dp(18)
        })
        updateModes()

        page.addView(label("УПРАВЛЕНИЕ", 12f, Color.rgb(151, 202, 232), true).apply {
            setPadding(dp(2), 0, 0, dp(10))
        })

        page.addView(actionButton("❄   Включить снег поверх приложений", true) {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                subtitle.text = "Разреши показ поверх других приложений"
            } else {
                val intent = Intent(this, SnowOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                subtitle.text = "❄ Снегопад запущен"
            }
        }, LinearLayout.LayoutParams(-1, dp(58)).apply { bottomMargin = dp(10) })

        page.addView(actionButton("Остановить снегопад") {
            stopService(Intent(this, SnowOverlayService::class.java))
            subtitle.text = "Снегопад остановлен"
        }, LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(10) })

        page.addView(actionButton("Установить снег на обои") {
            startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this@MainActivity, SnowWallpaperService::class.java))
            })
        }, LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(18) })

        val footer = label("Пусть зима будет красивой  ✦", 13f, Color.rgb(131, 171, 199)).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(4))
        }
        page.addView(footer)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, dp(8))
            addView(page)
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        if (::subtitle.isInitialized && Settings.canDrawOverlays(this)) {
            subtitle.text = "Разрешение наложения доступно — можно запускать"
        }
    }
}
