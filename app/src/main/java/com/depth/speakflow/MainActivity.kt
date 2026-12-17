package com.depth.speakflow

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var micState: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF141311.toInt())
            setPadding(dp(22), dp(48), dp(22), dp(24))
        }

        fun text(s: String, size: Float, color: Int, bottom: Int = 8) = TextView(this).apply {
            this.text = s; textSize = size; setTextColor(color)
            setPadding(0, 0, 0, dp(bottom))
        }

        root.addView(text("SpeakFlow", 30f, Color.WHITE, 4))
        root.addView(text("Voice typing in every app. Three quick steps:", 15f, 0xFF9A948C.toInt(), 18))

        micState = text("", 13f, 0xFFFF6B3D.toInt(), 6)
        root.addView(text("1. Allow the microphone", 16f, Color.WHITE, 4))
        root.addView(micState)
        root.addView(Button(this).apply {
            text = "Allow microphone"
            setOnClickListener { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }
        })

        root.addView(text("2. Turn the keyboard on", 16f, Color.WHITE, 4).apply { setPadding(0, dp(16), 0, dp(4)) })
        root.addView(Button(this).apply {
            text = "Open keyboard settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })

        root.addView(text("3. Switch to SpeakFlow", 16f, Color.WHITE, 4).apply { setPadding(0, dp(16), 0, dp(4)) })
        root.addView(Button(this).apply {
            text = "Choose keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        })

        root.addView(text("Try it here", 16f, Color.WHITE, 4).apply { setPadding(0, dp(24), 0, dp(4)) })
        root.addView(EditText(this).apply {
            hint = "Tap, then press the mic on the keyboard"
            setHintTextColor(0xFF6F6A64.toInt())
            setTextColor(Color.WHITE)
            minLines = 4
            gravity = android.view.Gravity.TOP
        })

        setContentView(ScrollView(this).apply { addView(root) })
        refresh()
    }

    override fun onResume() { super.onResume(); refresh() }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        refresh()
    }

    private fun refresh() {
        val ok = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        micState.text = if (ok) "Microphone allowed" else "Microphone not allowed yet"
    }
}
