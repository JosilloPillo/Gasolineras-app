package es.dashcams.gasolineras.datos

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed interface ResUbicacion {
    data class Ok(val p: Punto) : ResUbicacion
    data object Denegada : ResUbicacion
    data object Apagada : ResUbicacion
    data object Fallo : ResUbicacion
}

/** Ubicación aproximada, solo cuando el usuario pulsa el botón. No se guarda ni sale del móvil salvo a CartoCiudad. */
object Ubicacion {
    fun tienePermiso(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun leer(ctx: Context): ResUbicacion {
        if (!tienePermiso(ctx)) return ResUbicacion.Denegada
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!LocationManagerCompat.isLocationEnabled(lm)) return ResUbicacion.Apagada

        val p = withTimeoutOrNull(20_000L) { deServicios(ctx) }
        if (p != null) return ResUbicacion.Ok(p)
        // Móviles sin servicios de Google: la última posición conocida de la red
        return try {
            val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            if (loc != null) ResUbicacion.Ok(Punto(loc.latitude, loc.longitude)) else ResUbicacion.Fallo
        } catch (e: Exception) {
            ResUbicacion.Fallo
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun deServicios(ctx: Context): Punto? = suspendCancellableCoroutine { cont ->
        val cts = CancellationTokenSource()
        try {
            val cliente = LocationServices.getFusedLocationProviderClient(ctx)
            cliente.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                .addOnSuccessListener { loc ->
                    if (cont.isActive) cont.resume(loc?.let { Punto(it.latitude, it.longitude) })
                }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(null)
        }
        cont.invokeOnCancellation { cts.cancel() }
    }
}
