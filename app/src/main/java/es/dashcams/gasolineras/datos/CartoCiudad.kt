package es.dashcams.gasolineras.datos

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Un resultado del buscador de lugares */
data class Lugar(
    val direccion: String,
    val tipo: String,
    val municipio: String,
    val provincia: String,
    val id: String,
    val punto: Punto?,
) {
    /** Nombre corto: lo que va antes de la primera coma */
    val nombreCorto get() = direccion.substringBefore(',').trim()
}

/** CartoCiudad (IGN): provincia de un punto y buscador de lugares */
object CartoCiudad {
    private const val GEO = "https://www.cartociudad.es/geocoder/api/geocoder/"
    private const val NO_PROCESS = "expendeduria,punto_recarga_electrica,ngbe,refcatastral"
    private val cacheProv = ConcurrentHashMap<String, String>()
    private const val SIN = "-"

    /** Provincia de un punto: las dos primeras cifras del código postal (el mismo código del Ministerio) */
    suspend fun provincia(p: Punto): String? {
        val k = String.format(Locale.US, "%.2f,%.2f", p.lat, p.lng)
        cacheProv[k]?.let { return if (it == SIN) null else it }
        var cp: String? = null
        try {
            val url = GEO + "reverseGeocode?lon=" + String.format(Locale.US, "%.5f", p.lng) +
                "&lat=" + String.format(Locale.US, "%.5f", p.lat)
            val txt = Red.get(url, 10_000).trim()
            if (txt.startsWith("{")) {
                val pc = JSONObject(txt).optString("postalCode").trim()
                if (pc.isNotEmpty() && pc != "null") cp = pc.padStart(5, '0').substring(0, 2)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // sin provincia para este punto
        }
        cacheProv[k] = cp ?: SIN
        return cp
    }

    suspend fun candidatos(texto: String, limite: Int = 8): List<Lugar> {
        val url = GEO + "candidates?limit=$limite&no_process=" + Red.enc(NO_PROCESS) + "&q=" + Red.enc(texto)
        val txt = Red.get(url, 10_000).trim()
        if (!txt.startsWith("[")) return emptyList()
        val arr = JSONArray(txt)
        val lista = ArrayList<Lugar>()
        for (i in 0 until arr.length()) {
            val x = arr.optJSONObject(i) ?: continue
            val dir = x.optString("address").trim()
            if (dir.isEmpty() || dir == "null") continue
            val lat = x.optDouble("lat", 0.0)
            val lng = x.optDouble("lng", 0.0)
            lista += Lugar(
                direccion = dir,
                tipo = x.optString("type"),
                municipio = x.optString("muni").takeIf { it != "null" }.orEmpty(),
                provincia = x.optString("province").takeIf { it != "null" }.orEmpty(),
                id = x.optString("id"),
                punto = if (lat != 0.0 && lng != 0.0 && !lat.isNaN() && !lng.isNaN()) Punto(lat, lng) else null,
            )
        }
        return lista
    }

    /** Coordenadas de un resultado; si no las trae, se piden con find y se usa el centro de su geometría */
    suspend fun situar(x: Lugar): Punto? {
        var p = x.punto
        if (p == null) {
            try {
                val txt = Red.get(GEO + "find?type=" + Red.enc(x.tipo) + "&id=" + Red.enc(x.id), 10_000).trim()
                if (txt.startsWith("{")) {
                    val f = JSONObject(txt)
                    val lat = f.optDouble("lat", 0.0)
                    val lng = f.optDouble("lng", 0.0)
                    if (lat != 0.0 && !lat.isNaN() && !lng.isNaN()) {
                        p = Punto(lat, lng)
                    } else {
                        val geom = f.optString("geom")
                        val nums = Regex("-?\\d+\\.\\d+\\s+-?\\d+\\.\\d+").findAll(geom)
                            .map { m -> m.value.trim().split(Regex("\\s+")).map { it.toDouble() } }.toList()
                        if (nums.isNotEmpty()) {
                            p = Punto(nums.sumOf { it[1] } / nums.size, nums.sumOf { it[0] } / nums.size)
                        }
                    }
                }
            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                // no se ha podido situar
            }
        }
        return if (Geo.enEspana(p)) p else null
    }

    /** Si se escribe y no se elige de la lista, la primera sugerencia */
    suspend fun primera(texto: String): Pair<Punto, Lugar>? {
        if (texto.trim().length < 2) return null
        return try {
            val x = candidatos(texto.trim(), 1).firstOrNull() ?: return null
            situar(x)?.let { it to x }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
    }
}
