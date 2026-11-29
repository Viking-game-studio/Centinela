package com.zonasegura

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * Mira la pantalla (con tu permiso, cada vez que la activás) y busca la tarjeta de un pedido.
 * Lo que lee se analiza en el celular: no se guarda ni se envía la imagen. Solo si parece un
 * pedido de Uber se guarda el texto en el registro.
 */
class CaptureService : Service() {

    companion object {
        @Volatile
        var running = false

        /** true mientras Centinela está abierta en pantalla: en ese caso no se lee nada. */
        @Volatile
        var appVisible = false
    }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null

    private val busy = AtomicBoolean(false)
    private var lastFrame = 0L
    private var prev: IntArray? = null
    private var recheck = 0
    private var lastDiag = 0L
    private var lastRaw = 0L

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            shutdown()
            return START_NOT_STICKY
        }
        val act = intent?.action ?: ""
        if (act.startsWith("REPORT_")) {
            if (running) QuickReport.here(applicationContext, act.removePrefix("REPORT_").toIntOrNull() ?: 3)
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY

        startAsForeground()

        val code = intent?.getIntExtra("code", 0) ?: 0
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>("data")
        if (data == null) {
            shutdown()
            return START_NOT_STICKY
        }
        try {
            startCapture(code, data)
        } catch (e: Exception) {
            LogStore.add(applicationContext, "No pude iniciar la captura: ${e.message}")
            shutdown()
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel("captura") == null) {
            nm.createNotificationChannel(
                NotificationChannel("captura", "Lectura de pantalla", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, CaptureService::class.java).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val action = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_pause), "Detener", stop
        ).build()
        fun report(kind: Int, label: String): Notification.Action {
            val pi = PendingIntent.getService(
                this, 10 + kind,
                Intent(this, CaptureService::class.java).setAction("REPORT_$kind"),
                PendingIntent.FLAG_IMMUTABLE
            )
            return Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_menu_mylocation), label, pi
            ).build()
        }
        val n = Notification.Builder(this, "captura")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Centinela está vigilando los pedidos")
            .setContentText("Reporte rápido: tocá un botón donde estás")
            .addAction(report(1, "🚩 Robo"))
            .addAction(report(2, "🌑 Oscura"))
            .addAction(action)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (QuickReport.hasLocation(this)) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            startForeground(2001, n, type)
        } else {
            startForeground(2001, n)
        }
    }

    private fun startCapture(code: Int, data: Intent) {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val proj = mpm.getMediaProjection(code, data)
        projection = proj

        val th = HandlerThread("captura")
        th.start()
        thread = th
        val handler = Handler(th.looper)

        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                shutdown()
            }
        }, handler)

        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(dm)
        val w = dm.widthPixels
        val h = dm.heightPixels

        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        reader = r
        r.setOnImageAvailableListener({ rd -> onFrame(rd) }, handler)
        display = proj.createVirtualDisplay(
            "zonasegura", w, h, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler
        )
        running = true
        QuickBubble.show(applicationContext)
        LogStore.add(applicationContext, "Lectura por captura de pantalla iniciada")
    }

    private fun onFrame(rd: ImageReader) {
        var img: Image? = null
        try {
            img = rd.acquireLatestImage() ?: return
            if (appVisible) {
                prev = null
                return
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrame < 1500 || busy.get()) return
            lastFrame = now

            val full = toBitmap(img)
            img.close()
            img = null

            // Solo miramos la parte de abajo, donde Uber muestra la tarjeta del pedido
            val top = (full.height * 0.40).toInt()
            val crop = Bitmap.createBitmap(full, 0, top, full.width, full.height - top)
            full.recycle()

            // ¿Cambió la imagen? Si no cambió, no hace falta volver a leerla.
            val small = Bitmap.createScaledBitmap(crop, 32, 32, true)
            val px = IntArray(1024)
            small.getPixels(px, 0, 32, 0, 0, 32, 32)
            small.recycle()
            val lum = IntArray(1024)
            for (i in 0 until 1024) {
                val c = px[i]
                lum[i] = (((c shr 16) and 255) + ((c shr 8) and 255) + (c and 255)) / 3
            }
            val p = prev
            prev = lum
            var diff = 100
            if (p != null) {
                var sum = 0
                for (i in 0 until 1024) sum += abs(lum[i] - p[i])
                diff = sum / 1024
            }
            if (diff > 4) {
                recheck = 2
            } else if (recheck > 0) {
                recheck--
            } else {
                crop.recycle()
                return
            }

            busy.set(true)
            recognizer.process(InputImage.fromBitmap(crop, 0))
                .addOnSuccessListener { res -> handleText(res) }
                .addOnCompleteListener {
                    busy.set(false)
                    crop.recycle()
                }
        } catch (e: Exception) {
            busy.set(false)
        } finally {
            img?.close()
        }
    }

    private fun handleText(res: Text) {
        val text = res.textBlocks.joinToString("\n") { b -> b.lines.joinToString(" ") { it.text } }
        if (text.isBlank()) {
            OfferAnalyzer.onFrame(applicationContext, null)
            return
        }
        // Por las dudas: ignorar si lo leído es la propia pantalla de Centinela
        if (text.contains("Registro de pedidos", true) || text.contains("Probar alarma", true) ||
            text.contains("lectura por captura", true) || text.contains("Vigilancia de pedidos", true)
        ) return
        if (OfferAnalyzer.looksLikeOffer(text)) {
            OfferAnalyzer.onFrame(applicationContext, text)
            return
        }
        OfferAnalyzer.onFrame(applicationContext, null)
        // Para diagnóstico: si leyó algo con "km" y "min" pero incompleto, lo anoto (máx. cada 20 s)
        val now = SystemClock.elapsedRealtime()
        if (text.contains("km", true) && text.contains("min", true) && now - lastRaw > 20000) {
            lastRaw = now
            LogStore.add(
                applicationContext,
                "Leí algo parecido a un pedido pero incompleto: " + text.replace("\n", " | ").take(300)
            )
        }
    }

    private fun toBitmap(img: Image): Bitmap {
        val p = img.planes[0]
        val w = img.width
        val h = img.height
        val rowPadding = p.rowStride - p.pixelStride * w
        val bmp = Bitmap.createBitmap(w + rowPadding / p.pixelStride, h, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(p.buffer)
        return if (rowPadding == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, w, h)
    }

    @Synchronized
    private fun release() {
        running = false
        QuickBubble.hide(applicationContext)
        try {
            display?.release()
        } catch (_: Exception) {
        }
        display = null
        try {
            reader?.close()
        } catch (_: Exception) {
        }
        reader = null
        val p = projection
        projection = null
        try {
            p?.stop()
        } catch (_: Exception) {
        }
        thread?.quitSafely()
        thread = null
    }

    private fun shutdown() {
        release()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }
}
