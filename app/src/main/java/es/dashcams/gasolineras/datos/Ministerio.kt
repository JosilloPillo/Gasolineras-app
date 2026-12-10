package es.dashcams.gasolineras.datos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** Una gasolinera con el precio del combustible pedido */
data class Estacion(
    val id: String,
    val lat: Double,
    val lng: Double,
    val rotulo: String,
    val direccion: String,
    val municipio: String,
    val horario: String,
    /** true = venta al público; false = restringida a clientes o socios */
    val publica: Boolean,
    val precio: Double,
) {
    val punto get() = Punto(lat, lng)
    val abierta24h get() = horario.contains("24H", ignoreCase = true)
}

/** Lista de una provincia: [fecha] es la hora de los precios tal cual la da el Ministerio */
data class ListaPrecios(val fecha: String, val estaciones: List<Estacion>)

/** Precios oficiales del Ministerio para la Transición Ecológica, por provincia y combustible */
object Ministerio {
    private const val BASE =
        "https://energia.serviciosmin.gob.es/ServiciosRestCarburantes/PreciosCarburantes/EstacionesTerrestres/FiltroProvinciaProducto/"
    private const val CADUCA_MS = 10 * 60 * 1000L

    private class Guardado(val t: Long, val lista: ListaPrecios)
    private val cache = ConcurrentHashMap<String, Guardado>()

    /** Solo en la versión de pruebas y solo si existe: listado de ejemplo para las capturas del emulador */
    var demo: java.io.File? = null

    suspend fun estaciones(provincia: String, c: Combustible): ListaPrecios {
        demo?.takeIf { it.exists() }?.let { f -> return withContext(Dispatchers.Default) { leer(f.readText()) } }
        val k = "$provincia|${c.clave}"
        cache[k]?.let { if (System.currentTimeMillis() - it.t < CADUCA_MS) return it.lista }
        val txt = Red.get(BASE + provincia + "/" + c.idProducto)
        // La lista de una provincia grande pesa ~1 MB: se lee fuera del hilo principal
        val lista = withContext(Dispatchers.Default) { leer(txt) }
        cache[k] = Guardado(System.currentTimeMillis(), lista)
        return lista
    }

    /** Los números llevan coma decimal («1,389») */
    fun num(v: String?): Double? {
        val s = v?.trim().orEmpty()
        if (s.isEmpty()) return null
        return s.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun leer(json: String): ListaPrecios {
        val j = JSONObject(json)
        val arr = j.optJSONArray("ListaEESSPrecio")
        val est = ArrayList<Estacion>()
        if (arr != null) for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            val lat = num(e.optString("Latitud")) ?: continue
            val lng = num(e.optString("Longitud (WGS84)")) ?: continue
            val precio = num(e.optString("PrecioProducto")) ?: continue
            if (lat == 0.0 || lng == 0.0 || precio == 0.0) continue
            est += Estacion(
                id = e.optString("IDEESS"),
                lat = lat, lng = lng,
                rotulo = e.optString("Rótulo").trim(),
                direccion = e.optString("Dirección").trim(),
                municipio = e.optString("Municipio").trim(),
                horario = e.optString("Horario").trim(),
                publica = e.optString("Tipo Venta") != "R",
                precio = precio,
            )
        }
        return ListaPrecios(j.optString("Fecha"), est)
    }

    /** Códigos de provincia válidos (01–52), sin repetir */
    fun provinciasValidas(ids: List<String?>): List<String> =
        ids.filterNotNull().filter { Regex("^\\d\\d$").matches(it) && it.toInt() in 1..52 }.distinct()
}
