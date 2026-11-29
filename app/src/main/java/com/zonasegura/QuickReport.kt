package com.zonasegura

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Reporte rápido: guarda una zona circular de 150 m donde estás parado ahora. */
object QuickReport {
    const val ROBO = 1
    const val OSCURA = 2
    const val CONFLICTIVA = 3

    fun hasLocation(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Crea el reporte con tu ubicación actual. Avisa con un mensaje en pantalla y una vibración corta. */
    fun here(ctx: Context, kind: Int, done: ((String) -> Unit)? = null) {
        val app = ctx.applicationContext
        thread {
            val loc = locate(app)
            val msg: String
            if (loc == null) {
                msg = if (hasLocation(app)) "No pude obtener tu ubicación" else "Falta el permiso de ubicación"
            } else {
                val (note, level) = when (kind) {
                    ROBO -> Pair("Robo / asalto", 3)
                    OSCURA -> Pair("Zona oscura o sola", 2)
                    else -> Pair("Zona conflictiva", 2)
                }
                val zones = ZoneStore.load(app)
                val n = zones.count { it.reported } + 1
                zones.add(
                    Zone(
                        "Reporte $n", circle(loc.latitude, loc.longitude, 150.0),
                        level, true, 0, 0, note, true
                    )
                )
                ZoneStore.save(app, zones)
                msg = "✓ Reporte guardado: $note"
                buzz(app)
            }
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(app, msg, Toast.LENGTH_LONG).show()
                done?.invoke(msg)
            }
        }
    }

    fun circle(lat: Double, lon: Double, radiusM: Double): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>()
        val dLat = radiusM / 111320.0
        val dLon = radiusM / (111320.0 * Math.cos(Math.toRadians(lat)))
        for (k in 0 until 16) {
            val a = Math.PI * 2 * k / 16
            out.add(Pair(lat + dLat * Math.sin(a), lon + dLon * Math.cos(a)))
        }
        return out
    }

    private fun buzz(ctx: Context) {
        try {
            ctx.getSystemService(Vibrator::class.java)
                .vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120), -1))
        } catch (_: Exception) {
        }
    }

    /** Última ubicación conocida si es reciente; si no, pide una nueva (hasta 8 segundos). Usar fuera del hilo principal. */
    private fun locate(ctx: Context): Location? {
        if (!hasLocation(ctx)) return null
        val lm = ctx.getSystemService(LocationManager::class.java)
        var best: Location? = null
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            val l = try { lm.getLastKnownLocation(p) } catch (_: Exception) { null }
            if (l != null && (best == null || l.time > best.time)) best = l
        }
        val fresh = best
        if (fresh != null && System.currentTimeMillis() - fresh.time < 60_000) return fresh

        var result: Location? = null
        val latch = CountDownLatch(1)
        try {
            val provider = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER
            else LocationManager.NETWORK_PROVIDER
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(provider, object : LocationListener {
                override fun onLocationChanged(l: Location) {
                    result = l
                    latch.countDown()
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {
                }

                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
            }, Looper.getMainLooper())
            latch.await(8, TimeUnit.SECONDS)
        } catch (_: Exception) {
        }
        return result ?: best
    }
}
