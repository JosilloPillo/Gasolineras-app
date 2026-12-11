package es.dashcams.gasolineras.datos

import org.json.JSONObject
import java.util.Locale

/** Ruta en coche: puntos, km y segundos sin paradas */
data class Ruta(val puntos: List<Punto>, val km: Double, val segundos: Double)

/**
 * Rutas que evitan peajes, autopistas o ferris: servidor público de Valhalla (FOSSGIS, datos de OpenStreetMap).
 * OSRM no permite evitar nada en su servidor público.
 */
object Valhalla {
    private const val BASE = "https://valhalla1.openstreetmap.de/route?json="

    suspend fun ruta(o: Punto, d: Punto, evitar: Set<Evitar>): Ruta {
        val opciones = JSONObject()
        evitar.forEach { opciones.put(it.valhalla, 0) }
        val q = JSONObject()
            .put("locations", org.json.JSONArray()
                .put(JSONObject().put("lat", o.lat).put("lon", o.lng))
                .put(JSONObject().put("lat", d.lat).put("lon", d.lng)))
            .put("costing", "auto")
            .put("costing_options", JSONObject().put("auto", opciones))
            .put("units", "kilometers")
            .put("directions_type", "none")
        val j = JSONObject(Red.get(BASE + Red.enc(q.toString()), 30_000))
        val trip = j.getJSONObject("trip")
        val legs = trip.getJSONArray("legs")
        val pts = ArrayList<Punto>()
        for (i in 0 until legs.length()) pts += Geo.decodificar(legs.getJSONObject(i).getString("shape"), 6)
        val sum = trip.getJSONObject("summary")
        return Ruta(pts, sum.getDouble("length"), sum.getDouble("time"))
    }
}

/** Rutas del servidor público de OSRM (datos de OpenStreetMap) */
object Osrm {
    private const val BASE = "https://router.project-osrm.org/route/v1/driving/"

    suspend fun ruta(o: Punto, d: Punto): Ruta {
        fun c(p: Punto) = String.format(Locale.US, "%.5f,%.5f", p.lng, p.lat)
        val j = JSONObject(Red.get(BASE + c(o) + ";" + c(d) + "?overview=full&geometries=polyline6", 25_000))
        if (j.optString("code") != "Ok") throw IllegalStateException("OSRM: " + j.optString("code"))
        val r = j.getJSONArray("routes").getJSONObject(0)
        return Ruta(Geo.decodificar(r.getString("geometry"), 6), r.getDouble("distance") / 1000.0, r.getDouble("duration"))
    }
}
