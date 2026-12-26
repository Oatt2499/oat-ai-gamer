package com.oat.aigamer

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var command: EditText
    private lateinit var log: TextView
    private val running = AtomicBoolean(false)
    @Volatile private var stopRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(22, 28, 22, 20)
            setBackgroundColor(0xFFF3F8F4.toInt())
        }
        val title = TextView(this).apply { text = "OAT AI GAMER"; textSize = 26f; setTextColor(0xFF176B45.toInt()); gravity = Gravity.CENTER }
        status = TextView(this).apply { text = "สถานะ: ยังไม่เชื่อมต่อ Accessibility"; textSize = 14f; setPadding(0, 14, 0, 14) }
        val enable = button("เปิดสิทธิ์ควบคุมหน้าจอ") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        command = EditText(this).apply {
            hint = "ตัวอย่าง: เดินหน้า 3 วิ\nโจมตี 10 ครั้ง\nรอ 2 วิ\nแตะ 500 800"
            minLines = 3; gravity = Gravity.TOP; textSize = 16f
            setPadding(14, 12, 14, 12); setBackgroundColor(0xFFFFFFFF.toInt())
        }
        val run = button("เริ่มทำคำสั่ง") { startCommands() }
        val stop = button("หยุดทันที") { stopRequested = true; running.set(false); append("สั่งหยุดแล้ว") }
        val help = TextView(this).apply {
            text = "คำสั่งที่รองรับในรุ่นทดสอบ:\n• เดินหน้า N วิ / ถอยหลัง N วิ\n• โจมตี N ครั้ง / กระโดด N ครั้ง\n• แตะ X Y\n• ลาก X1 Y1 X2 Y2\n• รอ N วิ\n\nต้องเปิด Accessibility ก่อน และใช้พิกัดตามขนาดหน้าจอจริง"
            textSize = 13f; setPadding(0, 12, 0, 12); setTextColor(0xFF33443A.toInt())
        }
        log = TextView(this).apply { text = "บันทึกการทำงานจะแสดงที่นี่"; textSize = 13f; setPadding(0, 10, 0, 10) }
        listOf(title, status, enable, command, run, stop, help, log).forEach { v ->
            root.addView(v, LinearLayout.LayoutParams(-1, if (v === command) 150 else -2).apply { bottomMargin = 9 })
        }
        setContentView(ScrollView(this).apply { addView(root) })
    }
    override fun onResume() {
        super.onResume()
        status.text = if (GameAccessibilityService.active != null) "สถานะ: พร้อมควบคุมหน้าจอ" else "สถานะ: กรุณาเปิด Accessibility"
    }
    private fun button(label: String, action: () -> Unit) = Button(this).apply { text = label; setOnClickListener { action() } }
    private fun append(s: String) { runOnUiThread { log.text = (log.text.toString() + "\n" + s).takeLast(3500) } }
    private fun startCommands() {
        if (GameAccessibilityService.active == null) { append("ยังไม่ได้เปิด Accessibility"); return }
        if (!running.compareAndSet(false, true)) return
        stopRequested = false
        val lines = command.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
        thread(name = "OatCommandRunner") {
            append("เริ่มภารกิจ (${lines.size} คำสั่ง)")
            try {
                for (line in lines) { if (stopRequested) break; execute(line) }
                append(if (stopRequested) "ภารกิจหยุดแล้ว" else "จบชุดคำสั่ง")
            } catch (e: Exception) { append("คำสั่งผิดพลาด: ${e.message}") }
            finally { running.set(false) }
        }
    }
    private fun execute(raw: String) {
        val s = raw.lowercase()
        val nums = Regex("-?\\d+(?:\\.\\d+)?").findAll(s).map { it.value.toFloat() }.toList()
        fun wait(ms: Long) { var left = ms; while (left > 0 && !stopRequested) { val part = minOf(left, 100); Thread.sleep(part); left -= part } }
        when {
            s.startsWith("รอ") || s.startsWith("wait") -> { val sec = nums.firstOrNull() ?: 1f; wait((sec * 1000).toLong()); append("รอ ${sec}s") }
            s.startsWith("แตะ") || s.startsWith("tap") -> {
                if (nums.size < 2) throw IllegalArgumentException("แตะต้องมี X Y")
                requireGesture(GameAccessibilityService.tap(nums[0], nums[1])); append("แตะ ${nums[0]}, ${nums[1]}")
            }
            s.startsWith("ลาก") || s.startsWith("swipe") -> {
                if (nums.size < 4) throw IllegalArgumentException("ลากต้องมี X1 Y1 X2 Y2")
                requireGesture(GameAccessibilityService.swipe(nums[0], nums[1], nums[2], nums[3], 350)); append("ลากหน้าจอ")
            }
            s.startsWith("เดินหน้า") || s.startsWith("forward") -> repeatAction(nums.firstOrNull() ?: 2f, "เดินหน้า")
            s.startsWith("ถอยหลัง") || s.startsWith("back") -> repeatAction(nums.firstOrNull() ?: 2f, "ถอยหลัง")
            s.startsWith("โจมตี") || s.startsWith("attack") -> {
                val n = (nums.firstOrNull() ?: 1f).toInt().coerceIn(1, 200)
                repeat(n) { if (!stopRequested) { requireGesture(GameAccessibilityService.tap(0.88f * resources.displayMetrics.widthPixels, 0.82f * resources.displayMetrics.heightPixels)); wait(180) } }
                append("โจมตีครบ/หยุดที่ ${n} ครั้ง")
            }
            s.startsWith("กระโดด") || s.startsWith("jump") -> {
                val n = (nums.firstOrNull() ?: 1f).toInt().coerceIn(1, 100)
                repeat(n) { if (!stopRequested) { requireGesture(GameAccessibilityService.tap(0.91f * resources.displayMetrics.widthPixels, 0.60f * resources.displayMetrics.heightPixels)); wait(250) } }
                append("กระโดด ${n} ครั้ง")
            }
            else -> throw IllegalArgumentException("ไม่รู้จักคำสั่ง: $raw")
        }
    }
    private fun repeatAction(seconds: Float, label: String) {
        val duration = (seconds.coerceIn(0.1f, 120f) * 1000).toLong()
        val x = resources.displayMetrics.widthPixels * 0.18f
        val y = resources.displayMetrics.heightPixels * 0.78f
        val dy = if (label == "เดินหน้า") -resources.displayMetrics.heightPixels * 0.22f else resources.displayMetrics.heightPixels * 0.22f
        requireGesture(GameAccessibilityService.swipe(x, y, x, y + dy, duration.coerceAtMost(5000)))
        append("$label ${seconds}s (ท่าทางลาก joystick)")
        wait((duration - 5000).coerceAtLeast(0))
    }
    private fun requireGesture(ok: Boolean) { if (!ok) throw IllegalStateException("ส่ง gesture ไม่สำเร็จ") }
}
