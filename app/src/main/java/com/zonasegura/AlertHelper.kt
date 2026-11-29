package com.zonasegura

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator

object AlertHelper {
    private const val CH = "alerta_zona_v2"

    /**
     * Avisa de un pedido en zona insegura: cartel rojo sobre la pantalla, notificación grande,
     * sonido de alarma y vibración. Cada parte se puede apagar desde la app.
     */
    fun alert(ctx: Context, title: String, msg: String, detail: String = "", level: Int = 3) {
        // 1) Cartel rojo sobre Uber
        AlertOverlay.show(ctx, title, msg, detail, level)

        // 2) Notificación grande y roja
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CH) == null) {
                val ch = NotificationChannel(CH, "Alertas de zona insegura", NotificationManager.IMPORTANCE_HIGH)
                ch.enableVibration(true)
                ch.enableLights(true)
                ch.lightColor = Color.RED
                nm.createNotificationChannel(ch)
            }
            val body = if (detail.isEmpty()) msg else "$msg\n$detail"
            val n = Notification.Builder(ctx, CH)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title)
                .setContentText(msg)
                .setStyle(Notification.BigTextStyle().bigText(body))
                .setColor(Color.parseColor(if (level == 3) "#EF4444" else if (level == 2) "#F97316" else "#FACC15"))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setTimeoutAfter(20000)
                .setAutoCancel(true)
                .build()
            nm.notify(1001, n)
        } catch (_: Exception) {
        }

        // 3) Sonido de alarma (se corta solo a los 4 segundos)
        if (Prefs.sound(ctx) && level >= 2) try {
            val uri = if (level == 3) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            } else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val r = RingtoneManager.getRingtone(ctx, uri)
            r.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            r.play()
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    r.stop()
                } catch (_: Exception) {
                }
            }, if (level == 3) 4000L else 2000L)
        } catch (_: Exception) {
        }

        // 4) Vibración fuerte
        if (Prefs.vibrate(ctx)) try {
            val v = ctx.getSystemService(Vibrator::class.java)
            val pattern = when (level) {
                3 -> longArrayOf(0, 600, 250, 600, 250, 600)
                2 -> longArrayOf(0, 400, 200, 400)
                else -> longArrayOf(0, 250)
            }
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {
        }
    }
}
