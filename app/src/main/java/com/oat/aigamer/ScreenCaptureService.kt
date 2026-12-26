package com.oat.aigamer

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ScreenCaptureService : Service() {
    companion object {
        @Volatile var latestText: String = ""
        @Volatile var isCapturing: Boolean = false
        const val ACTION_START = "com.oat.aigamer.START_CAPTURE"
        const val ACTION_STOP = "com.oat.aigamer.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "resultCode"
        const val EXTRA_RESULT_DATA = "resultData"
    }
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var worker: HandlerThread? = null
    private var handler: Handler? = null
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    @Volatile private var processing = false

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopCapture(); stopSelf(); return START_NOT_STICKY }
        if (intent?.action == ACTION_START && !isCapturing) {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= 29) startForeground(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            else startForeground(41, notification)
            val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_RESULT_DATA)
            if (data == null || code != Activity.RESULT_OK) { stopSelf(); return START_NOT_STICKY }
            startCapture(code, data)
        }
        return START_NOT_STICKY
    }
    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("oat_capture", "Screen analysis", NotificationManager.IMPORTANCE_LOW))
        return if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "oat_capture")
            .setContentTitle("OAT AI GAMER").setContentText("กำลังอ่านภาพหน้าจอเกม")
            .setSmallIcon(android.R.drawable.ic_menu_view).build()
        else @Suppress("DEPRECATION") Notification.Builder(this).setContentTitle("OAT AI GAMER")
            .setContentText("กำลังอ่านภาพหน้าจอเกม").setSmallIcon(android.R.drawable.ic_menu_view).build()
    }
    private fun startCapture(code: Int, data: Intent) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(code, data)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        worker = HandlerThread("OatScreenOCR").also { it.start() }
        handler = Handler(worker!!.looper)
        reader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 2)
        display = projection?.createVirtualDisplay("OatAIGamerCapture", metrics.widthPixels, metrics.heightPixels,
            metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, handler)
        isCapturing = true
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopCapture(); stopSelf() }
        }, handler)
        handler?.post(object : Runnable {
            override fun run() { captureAndRead(); if (isCapturing) handler?.postDelayed(this, 1800) }
        })
    }
    private fun captureAndRead() {
        if (processing) return
        val image = reader?.acquireLatestImage() ?: return
        processing = true
        var bitmap: Bitmap? = null
        try {
            val plane = image.planes[0]
            val paddedWidth = image.width + (plane.rowStride - plane.pixelStride * image.width) / plane.pixelStride
            bitmap = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
            bitmap.copyPixelsFromBuffer(plane.buffer)
            image.close()
            val cropped = Bitmap.createBitmap(bitmap, 0, 0, image.width, image.height)
            bitmap.recycle(); bitmap = null
            recognizer.process(InputImage.fromBitmap(cropped, 0))
                .addOnSuccessListener { latestText = it.text.take(6000) }
                .addOnFailureListener { latestText = "OCR_ERROR: ${it.message}" }
                .addOnCompleteListener { cropped.recycle(); processing = false }
        } catch (e: Exception) {
            try { image.close() } catch (_: Exception) {}
            bitmap?.recycle()
            latestText = "CAPTURE_ERROR: ${e.message}"
            processing = false
        }
    }
    private fun stopCapture() {
        isCapturing = false
        try { display?.release() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        display = null; reader = null; projection = null
        if (worker != null) worker?.quitSafely()
        worker = null; handler = null
    }
    override fun onDestroy() { stopCapture(); super.onDestroy() }
}
