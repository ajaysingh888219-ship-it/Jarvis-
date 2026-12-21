package com.jarvis

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class JarvisService : AccessibilityService() {
    companion object { var instance: JarvisService? = null }

    private val main = Handler(Looper.getMainLooper())
    private lateinit var tts: TextToSpeech
    private var button: Button? = null
    @Volatile private var busy = false
    @Volatile private var stop = false
    @Volatile private var spoken: CountDownLatch? = null
    private val nodes = mutableListOf<AccessibilityNodeInfo>()
    private val risky = Regex("send|post|share|publish|delete|remove|pay|buy|भेज|पोस्ट|हटा|भुगतान",
        RegexOption.IGNORE_CASE)

    override fun onServiceConnected() {
        instance = this
        tts = TextToSpeech(this) {
            tts.language = Locale("hi", "IN")
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { spoken?.countDown() }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { spoken?.countDown() }
            })
        }
        showButton(prefs(this).getBoolean("on", false))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        stop = true
        instance = null
        tts.shutdown()
        super.onDestroy()
    }

    fun showButton(show: Boolean) {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        button?.let { wm.removeView(it) }
        button = null
        if (!show) { stop = true; return }
        val b = Button(this).apply { text = "🎤"; textSize = 24f }
        b.setOnClickListener {
            if (busy) stop = true
            else {
                busy = true
                stop = false
                Thread { run() }.start()
            }
        }
        val lp = WindowManager.LayoutParams(-2, -2,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, -3)
        lp.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        wm.addView(b, lp)
        button = b
    }

    private fun log(s: String) {
        val p = prefs(this)
        p.edit().putString("log", (s + "\n" + p.getString("log", "")).take(4000)).apply()
    }

    private fun say(s: String) {
        log("Jarvis: $s")
        val latch = CountDownLatch(1)
        spoken = latch
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "j")
        latch.await(10, TimeUnit.SECONDS)
    }

    private fun listen(): String {
        val result = LinkedBlockingQueue<String>()
        var rec: SpeechRecognizer? = null
        main.post {
            rec = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onResults(b: Bundle) {
                        result.offer(b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: "")
                    }
                    override fun onError(error: Int) { log("Mic error $error"); result.offer("") }
                    override fun onReadyForSpeech(p: Bundle?) { button?.text = "👂" }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(v: Float) {}
                    override fun onBufferReceived(b: ByteArray?) {}
                    override fun onEndOfSpeech() { button?.text = "🎤" }
                    override fun onPartialResults(p: Bundle?) {}
                    override fun onEvent(t: Int, p: Bundle?) {}
                })
                startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN"))
            }
        }
        val text = result.poll(20, TimeUnit.SECONDS) ?: ""
        main.post { rec?.destroy(); button?.text = "🎤" }
        return text
    }

    private fun confirmed(): Boolean {
        say("Confirm karoon?")
        val a = listen().lowercase().trim().split(" ")
        val no = a.any { it in listOf("nahi", "nahin", "नहीं", "no", "mat", "मत") }
        return !no && a.any { it in listOf("haan", "han", "हाँ", "हां", "yes") }
    }

    private fun label(n: AccessibilityNodeInfo): String =
        listOfNotNull(n.text, n.contentDescription).joinToString(" ") +
            (0 until n.childCount).joinToString("") { i -> n.getChild(i)?.let { " " + label(it) } ?: "" }

    private fun screen(): String {
        nodes.clear()
        val out = StringBuilder()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || nodes.size >= 150) return
            val t = listOfNotNull(n.text, n.contentDescription).joinToString(" ")
            if (n.isVisibleToUser && !n.isPassword &&
                (t.isNotBlank() || n.isClickable || n.isEditable || n.isScrollable)) {
                val r = Rect().also { n.getBoundsInScreen(it) }
                out.append("${nodes.size}: \"${t.take(80)}\" ${n.className?.toString()?.substringAfterLast('.')}")
                if (n.isClickable) out.append(" click")
                if (n.isEditable) out.append(" input")
                if (n.isScrollable) out.append(" scroll")
                out.append(" @${r.centerX()},${r.centerY()}\n")
                nodes.add(n)
            }
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(rootInActiveWindow)
        return out.toString()
    }

    private fun gesture(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build(), null, null)
    }

    private fun openApp(name: String): Boolean {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(query, 0)
        val app = apps.firstOrNull { it.loadLabel(packageManager).toString().equals(name, true) }
            ?: apps.firstOrNull { it.loadLabel(packageManager).toString().contains(name, true) }
            ?: return false
        val i = packageManager.getLaunchIntentForPackage(app.activityInfo.packageName) ?: return false
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    /** Returns a note for the history. */
    private fun act(a: JSONObject): String {
        val type = a.getString("action")
        val text = a.optString("text")
        val node = nodes.getOrNull(a.optInt("index", -1))
        val r = Rect().also { node?.getBoundsInScreen(it) }
        val x = if (node != null) r.exactCenterX() else a.optDouble("x", 0.0).toFloat()
        val y = if (node != null) r.exactCenterY() else a.optDouble("y", 0.0).toFloat()
        val tapping = type == "tap" || type == "long_press"
        val danger = a.optBoolean("confirm") ||
            (tapping && (node == null || risky.containsMatchIn(label(node))))
        if (danger && !confirmed()) { stop = true; return "user refused" }
        if (stop) return "stopped"
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        var ok = true
        when (type) {
            "open_app" -> ok = openApp(text)
            "tap" -> gesture(x, y, x, y, 60)
            "long_press" -> gesture(x, y, x, y, 800)
            "type" -> {
                val target = node?.takeIf { it.isEditable }
                    ?: rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                val args = Bundle()
                args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
                ok = target?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) == true
            }
            "scroll" -> when (a.optString("direction")) {
                "up" -> gesture(w / 2, h * 0.3f, w / 2, h * 0.7f, 300)
                "left" -> gesture(w * 0.2f, h / 2, w * 0.8f, h / 2, 300)
                "right" -> gesture(w * 0.8f, h / 2, w * 0.2f, h / 2, 300)
                else -> gesture(w / 2, h * 0.7f, w / 2, h * 0.3f, 300)
            }
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "wait" -> Thread.sleep(a.optLong("seconds", 2).coerceIn(1, 10) * 1000)
            "open_url" -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(text))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "ask_user" -> { say(text); return "asked: $text, answer: ${listen()}" }
            else -> ok = false
        }
        return "$type $text ${node?.let { label(it).take(40) } ?: ""} ${if (ok) "ok" else "FAILED"}"
    }

    private fun run() {
        try {
            say("Boliye")
            val command = listen()
            if (command.isBlank()) return say("Sunai nahi diya")
            log("Aap: $command")
            val p = prefs(this)
            val history = StringBuilder()
            repeat(40) {
                if (stop) return
                val a = Gemini.next(p.getString("key", "")!!, p.getString("model", "gemini-flash-latest")!!,
                    command, history.toString(), screen())
                if (stop) return
                if (a.getString("action") == "done") return say(a.optString("text", "Ho gaya"))
                a.optString("say").takeIf { s -> s.isNotBlank() }?.let { s -> say(s) }
                history.appendLine(act(a))
                Thread.sleep(1500)
            }
            say("40 step ho gaye, ruk raha hoon")
        } catch (e: Exception) {
            log("Error: ${e.message}")
            say("Kuch gadbad hui, log dekhiye")
        } finally {
            busy = false
        }
    }
}
