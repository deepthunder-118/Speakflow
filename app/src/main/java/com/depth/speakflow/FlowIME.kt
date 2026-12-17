package com.depth.speakflow

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView

class FlowIME : InputMethodService() {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private lateinit var status: TextView
    private lateinit var mic: TextView
    private lateinit var langBtn: TextView

    private val langs = listOf("en-IN" to "EN-IN", "hi-IN" to "हिन्दी", "en-US" to "EN-US")
    private var langIdx = 0
    private val prefs by lazy { getSharedPreferences("sf", Context.MODE_PRIVATE) }

    private val accent = 0xFFFF6B3D.toInt()
    private val keyBg = 0xFF2C2926.toInt()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        langIdx = prefs.getInt("lang", 0).coerceIn(0, langs.size - 1)
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF1E1C1A.toInt())
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }

        status = TextView(this).apply {
            text = "Tap the mic and speak"
            setTextColor(0xFF9A948C.toInt())
            textSize = 14f
            gravity = Gravity.CENTER
            maxLines = 2
        }
        root.addView(status, LinearLayout.LayoutParams(-1, -2))

        mic = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 30f
            setTextColor(Color.WHITE)
            setOnClickListener { if (listening) stopListening() else startListening() }
        }
        root.addView(mic, LinearLayout.LayoutParams(dp(76), dp(76)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(8); bottomMargin = dp(8)
        })
        updateMic()

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        row.addView(key("🌐", 1f) {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })
        langBtn = key(langs[langIdx].second, 1.3f) { cycleLang() }
        row.addView(langBtn)

        val del = key("⌫", 1f) {}
        val repeat = object : Runnable {
            override fun run() { deleteOne(); handler.postDelayed(this, 60) }
        }
        del.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { deleteOne(); handler.postDelayed(repeat, 400) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(repeat)
            }
            true
        }
        row.addView(del)

        row.addView(key("space", 2f) { currentInputConnection?.commitText(" ", 1) })
        row.addView(key("↵", 1f) {
            if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        })
        root.addView(row, LinearLayout.LayoutParams(-1, -2))
        return root
    }

    private fun key(label: String, weight: Float, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(keyBg); cornerRadius = dp(12).toFloat() }
            layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply { setMargins(dp(3), 0, dp(3), 0) }
            setOnClickListener { onClick() }
        }

    private fun updateMic() {
        mic.text = if (listening) "⏹" else "🎙"
        mic.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (listening) 0xFFE5484D.toInt() else accent)
        }
    }

    private fun setStatus(s: String) { if (::status.isInitialized) status.text = s }

    private fun cycleLang() {
        langIdx = (langIdx + 1) % langs.size
        prefs.edit().putInt("lang", langIdx).apply()
        langBtn.text = langs[langIdx].second
        if (listening) {
            recognizer?.cancel()
            handler.postDelayed({ if (listening) beginSession() }, 200)
        }
    }

    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) ic.deleteSurroundingTextInCodePoints(1, 0)
        else ic.commitText("", 1)
    }

    // ---- speech ----

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            setStatus("Speech service unavailable. Install or enable the Google app."); return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            setStatus("Open the SpeakFlow app once and allow the microphone"); return
        }
        listening = true
        updateMic()
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply { setRecognitionListener(listener) }
        }
        beginSession()
    }

    private fun beginSession() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langs[langIdx].first)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
        }
        recognizer?.startListening(i)
    }

    private fun stopListening() {
        listening = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.stopListening()
        updateMic()
        setStatus("Tap the mic and speak")
    }

    private fun stopWith(msg: String) {
        listening = false
        updateMic()
        setStatus(msg)
    }

    private fun restart() {
        handler.postDelayed({ if (listening) beginSession() }, 150)
    }

    private fun clearComposing() { currentInputConnection?.setComposingText("", 1) }

    private fun commit(raw: String) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        ic.setComposingText("", 1)

        if (Regex("^\\s*scratch that[.!]?\\s*$", RegexOption.IGNORE_CASE).matches(raw)) {
            val before = ic.getTextBeforeCursor(300, 0)?.toString() ?: ""
            val body = before.trimEnd()
            var idx = -1
            for (k in body.length - 2 downTo 0) {
                if (body[k] == '.' || body[k] == '?' || body[k] == '!' || body[k] == '\n') { idx = k; break }
            }
            if (idx < 0 && before.length >= 300) {
                setStatus("That sentence is too long to undo")
            } else {
                val keep = if (idx >= 0) idx + 1 else 0
                ic.deleteSurroundingText(before.length - keep, 0)
            }
            ic.endBatchEdit()
            return
        }

        val before = ic.getTextBeforeCursor(3, 0)?.toString() ?: ""
        val tb = before.trimEnd(' ')
        val capFirst = tb.isEmpty() || tb.last() in ".?!।\n"
        val p = Cleaner.process(raw, langs[langIdx].first.startsWith("hi"), capFirst)
        if (p.isNotEmpty()) {
            val needSpace = before.isNotEmpty() && !before.last().isWhitespace() && !p.startsWith("\n")
            ic.commitText((if (needSpace) " " else "") + p, 1)
        }
        ic.endBatchEdit()
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { setStatus("Listening…") }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
            if (listening) currentInputConnection?.setComposingText(t, 1)
        }

        override fun onResults(results: Bundle?) {
            val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (t.isNullOrBlank()) clearComposing() else commit(t)
            if (listening) restart()
        }

        override fun onError(error: Int) {
            if (!listening) return
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    clearComposing(); restart()
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    recognizer?.cancel()
                    handler.postDelayed({ if (listening) beginSession() }, 500)
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    stopWith("Allow the microphone in the SpeakFlow app")
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    stopWith("No internet connection")
                else -> stopWith("Speech error ($error). Tap the mic to retry")
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (listening) {
            listening = false
            handler.removeCallbacksAndMessages(null)
            recognizer?.cancel()
            currentInputConnection?.finishComposingText()
            if (::mic.isInitialized) updateMic()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }
}
