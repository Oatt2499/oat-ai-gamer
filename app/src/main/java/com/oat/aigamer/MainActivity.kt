package com.oat.aigamer

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var command: EditText
    private lateinit var gameSetup: EditText
    private lateinit var target: EditText
    private lateinit var itemRules: EditText
    private lateinit var rarity: Spinner
    private lateinit var stopRule: Spinner
    private lateinit var log: TextView
    private lateinit var vision: TextView
    private val running = AtomicBoolean(false)
    @Volatile private var stopRequested = false
    private val captureRequest = 801

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("oat_prefs", MODE_PRIVATE)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 22, 18, 18); setBackgroundColor(0xFFF1F7F2.toInt()) }
        val title = TextView(this).apply { text = "OAT AI GAMER"; textSize = 25f; gravity = Gravity.CENTER; setTextColor(0xFF176B45.toInt()) }
        status = TextView(this).apply { textSize = 14f; setPadding(0, 10, 0, 10) }
        val access = button("1. เปิดสิทธิ์ควบคุมหน้าจอ") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        val capture = button("2. อนุญาตอ่านภาพหน้าจอเกม") { requestCapture() }
        target = EditText(this).apply { hint = "ชื่อมอนสเตอร์ / เป้าหมาย"; setText(prefs.getString("target", "")); textSize = 15f }
        itemRules = EditText(this).apply {
            hint = "ระบุชื่อไอเทมและระดับ (หนึ่งรายการต่อบรรทัด) เช่น:\nดาบเพลิง | Legendary\nหินเวท | Epic\nเหรียญทอง | Rare"
            minLines = 3; gravity = Gravity.TOP; textSize = 14f; setPadding(12, 12, 12, 12); setBackgroundColor(-1)
            setText(prefs.getString("item_rules", ""))
        }
        rarity = spinner(listOf("เก็บ Common ขึ้นไป", "เก็บ Rare ขึ้นไป", "เก็บ Epic ขึ้นไป", "เก็บ Legendary เท่านั้น"), prefs.getInt("rarity", 1))
        stopRule = spinner(listOf("หยุดเมื่อกระเป๋าเต็ม", "หยุดเมื่อเลือดต่ำกว่า 30%", "หยุดเมื่อครบเวลาเท่านั้น"), prefs.getInt("stop", 0))
        gameSetup = EditText(this).apply {
            hint = "ตั้งค่าเกมด้วยภาษาไทย เช่น:\nปุ่มโจมตี x=88% y=82%\nปุ่มกระโดด x=91% y=60%\nปุ่มเก็บของ x=80% y=70%\nCommon สีขาว, Rare สีฟ้า, Epic สีม่วง, Legendary สีทอง"
            minLines = 4; gravity = Gravity.TOP; textSize = 14f; setPadding(12, 12, 12, 12); setBackgroundColor(-1)
            setText(prefs.getString("game_setup", ""))
        }
        command = EditText(this).apply {
            hint = "ตัวอย่าง:\nฟาร์ม 30 นาที\nเดินหน้า 3 วิ\nโจมตี 10 ครั้ง\nรอ 2 วิ"
            minLines = 4; gravity = Gravity.TOP; textSize = 15f; setPadding(12, 12, 12, 12); setBackgroundColor(-1)
            setText(prefs.getString("commands", "ฟาร์ม 10 นาที"))
        }
        val save = button("บันทึกชุดคำสั่ง") {
            prefs.edit().putString("target", target.text.toString()).putInt("rarity", rarity.selectedItemPosition)
                .putInt("stop", stopRule.selectedItemPosition).putString("commands", command.text.toString())
                .putString("game_setup", gameSetup.text.toString()).putString("item_rules", itemRules.text.toString()).apply()
            append("บันทึกการตั้งค่าแล้ว")
        }
        val start = button("เริ่มภารกิจ") { save.performClick(); startMission() }
        val stop = button("หยุดฉุกเฉิน") { stopRequested = true; append("ส่งคำสั่งหยุดแล้ว") }
        vision = TextView(this).apply { text = "ภาพหน้าจอ: ยังไม่ได้เริ่มอ่าน"; textSize = 12f; setPadding(0, 10, 0, 10); setTextColor(0xFF355344.toInt()) }
        val inspect = button("ดูข้อความที่อ่านได้จากหน้าจอ") { vision.text = "OCR ล่าสุด:\n" + ScreenCaptureService.latestText.take(1600) }
        log = TextView(this).apply { text = "สถานะภารกิจจะแสดงที่นี่"; textSize = 12f; setPadding(0, 10, 0, 10) }
        listOf(title, status, access, capture, label("เป้าหมาย"), target, label("รายชื่อไอเทมที่อนุญาตให้เก็บ (อ่านชื่อจากหน้าจอก่อน)"), itemRules, label("ระดับขั้นต่ำที่ต้องการ"), rarity,
            label("เงื่อนไขหยุด"), stopRule, label("ตั้งค่าเกมด้วยภาษาไทย (ปุ่มและสีไอเทม)"), gameSetup, label("ชุดคำสั่ง"), command, save, start, stop, inspect, vision, log).forEach { v ->
            root.addView(v, LinearLayout.LayoutParams(-1, if (v === command || v === gameSetup || v === itemRules) 150 else -2).apply { bottomMargin = 6 })
        }
        setContentView(ScrollView(this).apply { addView(root) })
        refreshStatus()
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) refreshStatus() }
    @Deprecated("Activity result API retained for Android 8+ compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequest && resultCode == RESULT_OK && data != null) {
            val i = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            }
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            append("เริ่มอ่านภาพหน้าจอแล้ว")
        } else if (requestCode == captureRequest) append("ยกเลิกการอนุญาตอ่านหน้าจอ")
    }
    private fun requestCapture() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }
    private fun refreshStatus() {
        status.text = "Accessibility: " + (if (GameAccessibilityService.active != null) "พร้อม" else "ยังไม่เปิด") +
            " | Screen OCR: " + (if (ScreenCaptureService.isCapturing) "กำลังอ่าน" else "ยังไม่เริ่ม")
    }
    private fun button(text: String, action: () -> Unit) = Button(this).apply { this.text = text; setOnClickListener { action() } }
    private fun label(text: String) = TextView(this).apply { this.text = text; textSize = 13f; setTextColor(0xFF176B45.toInt()) }
    private fun spinner(items: List<String>, selected: Int) = Spinner(this).apply {
        adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items)
        setSelection(selected.coerceIn(items.indices))
    }
    private fun append(s: String) { runOnUiThread { log.text = (log.text.toString() + "\n" + s).takeLast(3500) } }

    private fun startMission() {
        if (GameAccessibilityService.active == null) { append("กรุณาเปิด Accessibility ก่อน"); return }
        if (!ScreenCaptureService.isCapturing) { append("กรุณาอนุญาตอ่านภาพหน้าจอก่อน เพื่อให้ระบบตรวจเงื่อนไขได้"); return }
        if (!running.compareAndSet(false, true)) return
        stopRequested = false
        val lines = command.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
        val selectedTarget = target.text.toString().trim()
        val selectedRarity = rarity.selectedItem.toString()
        val selectedRarityIndex = rarity.selectedItemPosition
        val selectedRules = itemRules.text.toString()
        val selectedStop = stopRule.selectedItemPosition
        thread(name = "OatMission") {
            append("เริ่มภารกิจ | เป้าหมาย: ${selectedTarget.ifBlank { "ไม่ได้ระบุ" }} | ${selectedRarity}")
            try {
                val farmLine = lines.firstOrNull { it.startsWith("ฟาร์ม") || it.startsWith("farm", true) }
                val minutes = farmLine?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() } ?: 1
                val deadline = System.currentTimeMillis() + minutes.coerceIn(1, 240) * 60_000L
                var cycle = 0
                val lastPickupAt = HashMap<String, Long>()
                while (!stopRequested && System.currentTimeMillis() < deadline) {
                    cycle++
                    val screenText = ScreenCaptureService.latestText
                    collectNamedItems(screenText, selectedRules, selectedRarityIndex, lastPickupAt)
                    if (shouldStop(screenText, selectedStop)) { append("ตรวจพบเงื่อนไขหยุดจากข้อความหน้าจอ"); break }
                    if (selectedTarget.isNotBlank() && !screenText.contains(selectedTarget, true))
                        append("ยังไม่พบข้อความชื่อเป้าหมายใน OCR — ทำการตรวจต่อ")
                    for (line in lines.filterNot { it.startsWith("ฟาร์ม") || it.startsWith("farm", true) }) {
                        if (stopRequested) break
                        execute(line)
                    }
                    if (lines.none { it.startsWith("โจมตี") || it.startsWith("attack", true) }) execute("โจมตี 8 ครั้ง")
                    append("ตรวจสถานะรอบ ${cycle}")
                    var waited = 0
                    while (waited < 5000 && !stopRequested) {
                        Thread.sleep(250); waited += 250
                        if (shouldStop(ScreenCaptureService.latestText, selectedStop)) { stopRequested = true; break }
                    }
                }
                append(if (stopRequested) "ภารกิจหยุดแล้ว" else "ภารกิจจบ/ถึงเงื่อนไขเวลา")
            } catch (e: Exception) { append("ภารกิจผิดพลาด: ${e.message}") }
            finally { running.set(false) }
        }
    }

    private fun collectNamedItems(text: String, rulesText: String, minimumRarity: Int, lastPickupAt: HashMap<String, Long>) {
        if (text.isBlank() || rulesText.isBlank() || stopRequested) return
        val ranks = mapOf("common" to 0, "rare" to 1, "epic" to 2, "legendary" to 3,
            "คอมมอน" to 0, "ทั่วไป" to 0, "แรร์" to 1, "หายาก" to 1, "อีพิค" to 2, "ยอดเยี่ยม" to 2, "เลเจนดารี" to 3, "ตำนาน" to 3)
        val minimum = minimumRarity.coerceIn(0, 3)
        val now = System.currentTimeMillis()
        val normalizedScreen = text.lowercase().replace(Regex("\\s+"), "")
        for (line in rulesText.lines()) {
            val parts = line.split("|", limit = 2)
            val name = parts.firstOrNull()?.trim().orEmpty()
            if (name.isBlank()) continue
            val level = parts.getOrNull(1)?.trim()?.lowercase()?.let { ranks[it] } ?: 0
            if (level < minimum) continue
            val normalizedName = name.lowercase().replace(Regex("\\s+"), "")
            if (normalizedName.length < 2 || !normalizedScreen.contains(normalizedName)) continue
            if (now - (lastPickupAt[name] ?: 0L) < 10000L) continue
            lastPickupAt[name] = now
            val p = configuredPoint("เก็บของ", 0.80f, 0.70f)
            append("OCR พบชื่อไอเทม $name — พบข้อความระดับ " + (parts.getOrNull(1)?.trim() ?: "ไม่ระบุ") + "; กำลังกดปุ่มเก็บของ")
            requireGesture(GameAccessibilityService.tap(p.first, p.second))
        }
    }

    private fun shouldStop(text: String, rule: Int): Boolean {
        if (rule == 0) return Regex("กระเป๋า\\s*(เต็ม|full)|inventory\\s*full|bag\\s*full", RegexOption.IGNORE_CASE).containsMatchIn(text)
        if (rule == 1) {
            val match = Regex("(?:hp|health|เลือด)\\D{0,12}(\\d{1,3})\\s*%", RegexOption.IGNORE_CASE).find(text)
            return match?.groupValues?.get(1)?.toIntOrNull()?.let { it < 30 } ?: false
        }
        return false
    }

    private fun execute(raw: String) {
        val s = raw.lowercase()
        val nums = Regex("-?\\d+(?:\\.\\d+)?").findAll(s).map { it.value.toFloat() }.toList()
        fun wait(ms: Long) { var left = ms; while (left > 0 && !stopRequested) { val part = minOf(left, 100); Thread.sleep(part); left -= part } }
        when {
            s.startsWith("รอ") || s.startsWith("wait") -> { val sec = nums.firstOrNull() ?: 1f; wait((sec * 1000).toLong()) }
            s.startsWith("แตะ") || s.startsWith("tap") -> {
                require(nums.size >= 2) { "แตะต้องมี X Y" }
                requireGesture(GameAccessibilityService.tap(nums[0], nums[1]))
            }
            s.startsWith("ลาก") || s.startsWith("swipe") -> {
                require(nums.size >= 4) { "ลากต้องมี X1 Y1 X2 Y2" }
                requireGesture(GameAccessibilityService.swipe(nums[0], nums[1], nums[2], nums[3], 350))
            }
            s.startsWith("เดินหน้า") || s.startsWith("forward") -> moveStick(nums.firstOrNull() ?: 2f, true)
            s.startsWith("ถอยหลัง") || s.startsWith("back") -> moveStick(nums.firstOrNull() ?: 2f, false)
            s.startsWith("โจมตี") || s.startsWith("attack") -> {
                val n = (nums.firstOrNull() ?: 1f).toInt().coerceIn(1, 200)
                repeat(n) { if (!stopRequested) { val p = configuredPoint("โจมตี", 0.88f, 0.82f)
                    requireGesture(GameAccessibilityService.tap(p.first, p.second)); wait(180) } }
            }
            s.startsWith("กระโดด") || s.startsWith("jump") -> {
                val n = (nums.firstOrNull() ?: 1f).toInt().coerceIn(1, 100)
                repeat(n) { if (!stopRequested) { val p = configuredPoint("กระโดด", 0.91f, 0.60f)
                    requireGesture(GameAccessibilityService.tap(p.first, p.second)); wait(250) } }
            }
            else -> throw IllegalArgumentException("ไม่รู้จักคำสั่ง: $raw")
        }
    }
    private fun moveStick(seconds: Float, forward: Boolean) {
        val duration = (seconds.coerceIn(0.1f, 120f) * 1000).toLong()
        val x = resources.displayMetrics.widthPixels * 0.18f
        val y = resources.displayMetrics.heightPixels * 0.78f
        val dy = if (forward) -resources.displayMetrics.heightPixels * 0.22f else resources.displayMetrics.heightPixels * 0.22f
        var left = duration
        while (left > 0 && !stopRequested) {
            val part = minOf(left, 4500)
            requireGesture(GameAccessibilityService.swipe(x, y, x, y + dy, part))
            Thread.sleep(part); left -= part
        }
    }
    // Parses user-entered Thai button positions. This is explicit setup, not automatic visual AI.
    private fun configuredPoint(buttonName: String, defaultX: Float, defaultY: Float): Pair<Float, Float> {
        val text = if (::gameSetup.isInitialized) gameSetup.text.toString() else ""
        val pattern = Regex("""ปุ่ม\s*${Regex.escape(buttonName)}[^\n]*?x\s*=\s*(\d+(?:\.\d+)?)\s*%?[^\n]*?y\s*=\s*(\d+(?:\.\d+)?)\s*%?""", RegexOption.IGNORE_CASE)
        val match = pattern.find(text)
        val x = (match?.groupValues?.getOrNull(1)?.toFloatOrNull()?.div(100f) ?: defaultX).coerceIn(0f, 1f)
        val y = (match?.groupValues?.getOrNull(2)?.toFloatOrNull()?.div(100f) ?: defaultY).coerceIn(0f, 1f)
        return Pair(x * resources.displayMetrics.widthPixels, y * resources.displayMetrics.heightPixels)
    }

    private fun requireGesture(ok: Boolean) { if (!ok) throw IllegalStateException("ส่ง gesture ไม่สำเร็จ — ตรวจ Accessibility") }
}
