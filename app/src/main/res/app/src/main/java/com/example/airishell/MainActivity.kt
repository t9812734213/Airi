package com.example.airishell

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var status: TextView
    private lateinit var key: EditText
    private lateinit var base: EditText
    private lateinit var model: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("airi", MODE_PRIVATE)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(pad, pad * 2, pad, pad)
        status = TextView(this)
        status.textSize = 16f
        col.addView(status)
        key = field(col, "API-ключ (необязательно)", prefs.getString("key", ""), true)
        base = field(col, "Адрес API", prefs.getString("base", "https://api.openai.com/v1"), false)
        model = field(col, "Модель", prefs.getString("model", "gpt-4o-mini"), false)
        addButton(col, "1. Микрофон и уведомления") { askPermissions() }
        addButton(col, "2. Показ поверх других приложений") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        addButton(col, "3. Служба управления (спец. возможности)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        addButton(col, "4. Картинка персонажа (по желанию)") {
            val i = Intent(Intent.ACTION_GET_CONTENT)
            i.type = "image/*"
            startActivityForResult(i, 7)
        }
        addButton(col, "ЗАПУСТИТЬ AIRI") { startAssistant() }
        addButton(col, "Остановить") { stopService(Intent(this, AssistantService::class.java)) }
        addButton(col, "Открыть AIRI (веб)") { startActivity(Intent(this, WebActivity::class.java)) }
        val sv = ScrollView(this)
        sv.addView(col)
        setContentView(sv)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onPause() {
        save()
        super.onPause()
    }

    private fun micOk() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun mark(b: Boolean) = if (b) "✓" else "✗"

    private fun refresh() {
        status.text = "Микрофон: ${mark(micOk())}\n" +
            "Поверх приложений: ${mark(Settings.canDrawOverlays(this))}\n" +
            "Служба управления: ${mark(AirAccessibilityService.instance != null)}\n" +
            "Картинка персонажа: ${mark(File(filesDir, "avatar.png").exists())}"
    }

    private fun save() {
        prefs.edit()
            .putString("key", key.text.toString().trim())
            .putString("base", base.text.toString().trim().ifEmpty { "https://api.openai.com/v1" })
            .putString("model", model.text.toString().trim().ifEmpty { "gpt-4o-mini" })
            .apply()
    }

    private fun askPermissions() {
        val need = ArrayList<String>()
        if (!micOk()) need.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isEmpty()) toast("Уже выдано") else requestPermissions(need.toTypedArray(), 1)
    }

    private fun startAssistant() {
        save()
        if (!micOk()) { toast("Сначала шаг 1"); return }
        if (!Settings.canDrawOverlays(this)) { toast("Сначала шаг 2"); return }
        startForegroundService(Intent(this, AssistantService::class.java))
        toast("Запущено. Персонаж на экране, приложение можно свернуть.")
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7 && resultCode == RESULT_OK) {
            val uri = data?.data
            if (uri != null) saveAvatar(uri)
        }
    }

    private fun saveAvatar(uri: Uri) {
        try {
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var s = 1
            while (bounds.outWidth / s > 1024 || bounds.outHeight / s > 1024) s *= 2
            val o = BitmapFactory.Options()
            o.inSampleSize = s
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            if (bmp == null) { toast("Не удалось открыть картинку"); return }
            FileOutputStream(File(filesDir, "avatar.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            toast("Картинка сохранена. Нажми «Остановить», затем «Запустить».")
            refresh()
        } catch (e: Exception) {
            toast("Ошибка картинки: ${e.message}")
        }
    }

    private fun field(p: LinearLayout, hint: String, v: String?, secret: Boolean): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(v ?: "")
        e.setSingleLine(true)
        if (secret) e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        p.addView(e)
        return e
    }

    private fun addButton(p: LinearLayout, t: String, f: () -> Unit) {
        val b = Button(this)
        b.text = t
        b.setOnClickListener { f() }
        p.addView(b)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
