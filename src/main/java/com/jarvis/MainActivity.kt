package com.jarvis

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

fun prefs(c: Context) = EncryptedSharedPreferences.create(
    c, "jarvis",
    MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
)

class MainActivity : Activity() {
    private lateinit var log: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = prefs(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }
        val key = EditText(this).apply {
            hint = "Gemini API key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(p.getString("key", ""))
        }
        val model = EditText(this).apply { setText(p.getString("model", "gemini-flash-latest")) }
        box.addView(key)
        box.addView(model)
        fun button(label: String, action: () -> Unit) = box.addView(Button(this).apply {
            text = label
            setOnClickListener { action() }
        })
        fun toggle(on: Boolean) {
            p.edit().putBoolean("on", on).apply()
            val s = JarvisService.instance
            if (s == null) Toast.makeText(this, "Pehle Accessibility ON karo", Toast.LENGTH_LONG).show()
            else s.showButton(on)
        }
        button("Save key") {
            p.edit().putString("key", key.text.toString().trim())
                .putString("model", model.text.toString().trim()).apply()
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }
        button("Mic permission") { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }
        button("Enable Accessibility") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        button("Start Jarvis") { toggle(true) }
        button("Stop Jarvis") { toggle(false) }
        button("Log refresh") { showLog() }
        log = TextView(this)
        box.addView(log)
        setContentView(ScrollView(this).apply { addView(box) })
    }

    override fun onResume() {
        super.onResume()
        showLog()
    }

    private fun showLog() {
        log.text = prefs(this).getString("log", "")
    }
}
