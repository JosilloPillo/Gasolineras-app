package es.dashcams.gasolineras.datos

import org.json.JSONObject
import java.util.Locale

/** Ruta en coche: puntos, km y segundos sin paradas */
data class Ruta(val puntos: List<Punto>, val km: Double, val segundos: Double)

/** Rutas del servidor público de OSRM (datos de OpenStreetMap) */
object Osrm {
    private const val BASE = "https://router.project-osrm.org/route/v1/driving/"

    /** [excluir]: «toll», «motorway» o «ferry» para evitar peajes, autopistas o ferris */
    suspend fun ruta(o: Punto, d: Punto, excluir: String? = null): Ruta {
        fun c(p: Punto) = String.format(Locale.US, "%.5f,%.5f", p.lng, p.lat)
        val ex = if (excluir != null) "&exclude=$excluir" else ""
        val j = JSONObject(Red.get(BASE + c(o) + ";" + c(d) + "?overview=full&geometries=polyline6" + ex, 25_000))
        if (j.optString("code") != "Ok") throw IllegalStateException("OSRM: " + j.optString("code"))
        val r = j.getJSONArray("routes").getJSONObject(0)
        return Ruta(Geo.decodificar(r.getString("geometry"), 6), r.getDouble("distance") / 1000.0, r.getDouble("duration"))
    }
}
