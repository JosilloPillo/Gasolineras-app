package es.dashcams.gasolineras.datos

import org.json.JSONArray
import org.json.JSONObject

/**
 * Histórico común de precios medios (dashcams.es/gasolineras-api.php).
 *
 * El servidor guarda cada día la media de cada provincia y la de España a partir de los datos
 * oficiales del Ministerio, así la tendencia es la misma para todo el mundo. La app solo envía el
 * combustible y el código de provincia (nunca la ubicación).
 */
object Compartido {
    const val URL = "https://dashcams.es/gasolineras-api.php"

    /** Series de (aaaammdd, precio medio), de la más antigua a la más reciente */
    data class Series(val provincia: List<Pair<Int, Double>>, val espana: List<Pair<Int, Double>>)

    private val cache = HashMap<String, Pair<Long, Series>>()

    suspend fun series(c: Combustible, provincia: String): Series? {
        if (c.idProducto < 0 || !Regex("\\d\\d").matches(provincia)) return null
        val k = "${c.clave}|$provincia"
        synchronized(cache) { cache[k] }?.let { if (System.currentTimeMillis() - it.first < 30 * 60_000L) return it.second }
        val s = try {
            leer(Red.get("$URL?c=${c.clave}&prov=$provincia", 10_000))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return null
        } ?: return null
        synchronized(cache) { cache[k] = System.currentTimeMillis() to s }
        return s
    }

    /** Lee la respuesta del servidor; null si no tiene el formato esperado */
    fun leer(txt: String): Series? = try {
        val j = JSONObject(txt)
        Series(serie(j.optJSONArray("provincia")), serie(j.optJSONArray("espana")))
    } catch (e: Exception) {
        null
    }

    private fun serie(a: JSONArray?): List<Pair<Int, Double>> {
        if (a == null) return emptyList()
        val l = ArrayList<Pair<Int, Double>>(a.length())
        for (i in 0 until a.length()) {
            val p = a.optJSONArray(i) ?: continue
            val dia = p.optInt(0)
            val v = p.optDouble(1)
            if (dia in 20000101..29991231 && v.isFinite() && v > 0) l += dia to v
        }
        return l.sortedBy { it.first }
    }
}
