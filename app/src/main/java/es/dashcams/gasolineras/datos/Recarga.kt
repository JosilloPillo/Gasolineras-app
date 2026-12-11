package es.dashcams.gasolineras.datos

import org.json.JSONObject
import java.util.Locale

/** Un punto de recarga de OpenStreetMap */
data class PuntoRecarga(
    val id: String,
    val punto: Punto,
    val nombre: String,
    val operador: String,
    /** Número de plazas o tomas si se sabe */
    val plazas: Int?,
    /** Tipos de conector con su potencia («Tipo 2 · 22 kW») */
    val conectores: List<String>,
    val horario: String,
    val pago: String,
    val km: Double = 0.0,
)

/** Puntos de recarga cercanos desde OpenStreetMap (Overpass). No hay precios oficiales. */
object Recarga {
    private val servidores = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
    )
    /** Copia por zona durante 30 minutos para no repetir consultas */
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<PuntoRecarga>>>()
    private val nombres = linkedMapOf(
        "type2" to "Tipo 2", "type2_combo" to "CCS", "chademo" to "CHAdeMO", "type1" to "Tipo 1",
        "schuko" to "Schuko", "tesla_supercharger" to "Tesla", "type2_cable" to "Tipo 2 (cable)", "cee_blue" to "CEE azul",
    )

    suspend fun cerca(p: Punto, radioKm: Int): List<PuntoRecarga> {
        val k = String.format(Locale.US, "%.3f,%.3f,%d", p.lat, p.lng, radioKm)
        cache[k]?.let { if (System.currentTimeMillis() - it.first < 30 * 60_000L) return it.second }
        val q = "[out:json][timeout:25];nwr[\"amenity\"=\"charging_station\"](around:" + (radioKm * 1000) + "," +
            String.format(Locale.US, "%.5f,%.5f", p.lat, p.lng) + ");out center tags 200;"
        var ultimo: Exception? = null
        for (s in servidores) {
            try {
                val l = leer(Red.get(s + "?data=" + Red.enc(q), 25_000), p)
                cache[k] = System.currentTimeMillis() to l
                return l
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                ultimo = e
            }
        }
        throw ultimo ?: IllegalStateException("Overpass")
    }

    fun leer(json: String, centro: Punto): List<PuntoRecarga> {
        val arr = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val l = ArrayList<PuntoRecarga>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val lat = if (o.has("lat")) o.getDouble("lat") else o.optJSONObject("center")?.optDouble("lat") ?: continue
            val lng = if (o.has("lon")) o.getDouble("lon") else o.optJSONObject("center")?.optDouble("lon") ?: continue
            val t = o.optJSONObject("tags") ?: JSONObject()
            val con = ArrayList<String>()
            for ((k, n) in nombres) {
                val v = t.optString("socket:$k")
                if (v.isNotBlank() && v != "no") {
                    val kw = t.optString("socket:$k:output").replace(Regex("(?i)\\s*kw"), "").trim()
                    val cuantos = v.toIntOrNull()
                    con += buildString {
                        if (cuantos != null && cuantos > 1) append("$cuantos × ")
                        append(n)
                        if (kw.isNotEmpty()) append(" · $kw kW")
                    }
                }
            }
            val pt = Punto(lat, lng)
            l += PuntoRecarga(
                id = o.optString("type") + o.optLong("id"),
                punto = pt,
                nombre = t.optString("name").ifBlank { t.optString("brand") },
                operador = t.optString("operator").ifBlank { t.optString("network") },
                plazas = t.optString("capacity").toIntOrNull(),
                conectores = con,
                horario = t.optString("opening_hours").let { if (it == "24/7") "24H" else it },
                pago = t.optString("fee").let { if (it == "no") "gratis" else "" },
                km = Geo.dist(centro, pt),
            )
        }
        return l.sortedBy { it.km }
    }
}
