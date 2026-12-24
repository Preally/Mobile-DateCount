package com.preally.yeargrid

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var statsView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Match the dark #121212 aesthetic across status and navigation bars.
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.parseColor("#121212")
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.parseColor("#121212")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            val padH = dp(28)
            val padV = dp(32)
            setPadding(padH, padV, padH, padV)
        }

        val icon = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            val size = dp(96)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                bottomMargin = dp(24)
            }
        }

        val title = TextView(this).apply {
            text = "YEAR GRID"
            setTextColor(Color.parseColor("#E4E4E7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
        }

        statsView = TextView(this).apply {
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(32)
            }
        }

        val applyBtnBg = GradientDrawable().apply {
            setColor(Color.parseColor("#4ADE80"))
            cornerRadius = dp(14).toFloat()
        }

        val applyButton = Button(this).apply {
            text = "ตั้งเป็น Live Wallpaper"
            isAllCaps = false
            setTextColor(Color.parseColor("#121212"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = applyBtnBg
            setPadding(dp(28), dp(14), dp(28), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(18)
            }
            setOnClickListener { openLiveWallpaperPicker() }
        }

        val hint = TextView(this).apply {
            text = "แตะแล้วเลือก \"ตั้งค่าวอลเปเปอร์\" (หน้าหลัก หรือ ทั้งคู่)\nทำงานออฟไลน์ 100% · หยุดนับอัตโนมัติเมื่อปิดจอ"
            setTextColor(Color.parseColor("#71717A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setLineSpacing(dp(4).toFloat(), 1f)
            gravity = Gravity.CENTER
        }

        root.addView(icon)
        root.addView(title)
        root.addView(statsView)
        root.addView(applyButton)
        root.addView(hint)
        setContentView(root)
        updateStats()
    }

    override fun onResume() {
        super.onResume()
        updateStats()
    }

    private fun updateStats() {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val totalDays = cal.getActualMaximum(Calendar.DAY_OF_YEAR)
        val day = cal.get(Calendar.DAY_OF_YEAR)
        val remaining = totalDays - day
        val pct = (day.toDouble() / totalDays.toDouble()) * 100.0
        statsView.text = String.format(
            Locale.US,
            "ปี %d · วันที่ %d / %d (%.1f%%) · เหลืออีก %d วัน",
            year + 543, day, totalDays, pct, remaining
        )
    }

    private fun openLiveWallpaperPicker() {
        val component = ComponentName(this, YearGridWallpaperService::class.java)
        try {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "อุปกรณ์นี้ไม่เปิดหน้าตั้งค่า Live Wallpaper อัตโนมัติ กรุณาตั้งผ่านการตั้งค่าวอลเปเปอร์ของเครื่อง",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
