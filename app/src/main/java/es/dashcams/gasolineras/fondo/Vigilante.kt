package es.dashcams.gasolineras.fondo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Almacen
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.logica.Formato
import es.dashcams.gasolineras.logica.Tendencia
import es.dashcams.gasolineras.ui.MainActivity
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Cada pocas horas, con red: mira los avisos de precio, anota el precio de las favoritas
 * (para el histórico) y actualiza el widget. Todo se hace en el móvil.
 */
class Vigilante(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        Ministerio.carpeta = java.io.File(ctx.filesDir, "precios")
        val alm = Almacen(ctx)
        val hoy = Tendencia.dia()
        val avisos = alm.avisos()
        val nuevos = avisos.map { a ->
            if (!a.activo || a.provincias.isEmpty()) return@map a
            val est = a.provincias.flatMap { runCatching { Ministerio.estaciones(it, a.combustible).estaciones }.getOrDefault(emptyList()) }
            val mejor = est.filter { it.publica && Geo.dist(a.punto, it.punto) <= a.radioKm }.minByOrNull { it.precio } ?: return@map a
            val yaAvisado = a.ultimoDia == hoy && a.ultimoPrecio <= mejor.precio + 0.0005
            if (mejor.precio <= a.precioMax + 1e-9 && !yaAvisado) {
                notificar(ctx, a.id.hashCode(), ctx.getString(
                    R.string.aviso_notif_titulo, ctx.getString(a.combustible.nombre), Formato.precio(mejor.precio), a.combustible.unidad,
                ), ctx.getString(
                    R.string.aviso_notif_texto, Formato.titulo(mejor.rotulo), mejor.municipio, Formato.precio(a.precioMax),
                ), "https://dashcams.es/gasolineras-baratas?lat=" + String.format(Locale.US, "%.4f", a.lat) +
                    "&lng=" + String.format(Locale.US, "%.4f", a.lng) + "&c=${a.combustible.clave}&km=${a.radioKm}")
                a.copy(ultimoDia = hoy, ultimoPrecio = mejor.precio)
            } else a
        }
        if (nuevos != avisos) alm.guardarAvisos(nuevos)

        // Histórico de las favoritas con el combustible de la última búsqueda
        val c = es.dashcams.gasolineras.datos.Ajustes(ctx).combustibleCerca
        if (!c.esElectrico) {
            alm.favoritas().filter { it.provincia.isNotBlank() }.groupBy { it.provincia }.forEach { (prov, fs) ->
                val l = runCatching { Ministerio.estaciones(prov, c) }.getOrNull() ?: return@forEach
                val ids = fs.map { it.id }.toSet()
                l.estaciones.filter { it.id in ids }.forEach { alm.anotar(Almacen.claveEstacion(it.id, c), hoy, it.precio) }
            }
        }
        runCatching { WidgetDatos.actualizarWidget(ctx) }
        return Result.success()
    }

    companion object {
        const val CANAL = "avisos"

        fun programar(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<Vigilante>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("vigilante", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun crearCanal(ctx: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                nm.createNotificationChannel(
                    NotificationChannel(CANAL, ctx.getString(R.string.aviso_canal), NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
        }

        fun notificar(ctx: Context, id: Int, titulo: String, texto: String, enlace: String) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val abrir = PendingIntent.getActivity(
                ctx, id,
                Intent(Intent.ACTION_VIEW, Uri.parse(enlace), ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(ctx, CANAL)
                .setSmallIcon(R.drawable.ic_notificacion)
                .setColor(0xFF181B50.toInt())
                .setContentTitle(titulo)
                .setContentText(texto)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(ctx).notify(id, n)
            } catch (e: SecurityException) {
                // sin permiso
            }
        }
    }
}
