package es.dashcams.gasolineras.datos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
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
    /** Código de provincia del Ministerio («28») */
    val provincia: String = "",
    val idMunicipio: String = "",
    val cp: String = "",
) {
    val punto get() = Punto(lat, lng)
    val abierta24h get() = horario.contains("24H", ignoreCase = true)
}

/**
 * Lista de una provincia: [fecha] es la hora de los precios tal cual la da el Ministerio.
 * [sinConexion] = se ha leído de la copia guardada porque no había red.
 */
data class ListaPrecios(val fecha: String, val estaciones: List<Estacion>, val sinConexion: Boolean = false)

/** Todo lo que se sabe de una gasolinera: todos sus combustibles con precio */
data class Ficha(
    val estacion: Estacion,
    /** Nombre del combustible tal cual lo da el Ministerio («Gasolina 95 E5») y precio */
    val precios: List<Pair<String, Double>>,
    val localidad: String,
    val provinciaNombre: String,
    val margen: String,
    val fecha: String,
)

/** Precios oficiales del Ministerio para la Transición Ecológica */
object Ministerio {
    private const val RAIZ = "https://energia.serviciosmin.gob.es/ServiciosRestCarburantes/PreciosCarburantes/EstacionesTerrestres/"
    private const val CADUCA_MS = 10 * 60 * 1000L
    /** Copia en disco: se usa si no hay red y tiene menos de 3 días */
    private const val COPIA_MAX_MS = 72 * 3600 * 1000L

    private class Guardado(val t: Long, val lista: ListaPrecios)
    private val cache = ConcurrentHashMap<String, Guardado>()
    private val medias = ConcurrentHashMap<String, Pair<Long, Double>>()

    /** Carpeta para la copia sin conexión (la pone la app al arrancar) */
    var carpeta: File? = null

    /** Solo en la versión de pruebas y solo si existe: listado de ejemplo para las capturas del emulador */
    var demo: File? = null

    private fun demoTxt(): String? = demo?.takeIf { it.exists() }?.readText()

    suspend fun estaciones(provincia: String, c: Combustible): ListaPrecios {
        if (c.idProducto < 0) return ListaPrecios("", emptyList())
        demoTxt()?.let { t -> return withContext(Dispatchers.Default) { leer(t) } }
        val k = "$provincia|${c.clave}"
        cache[k]?.let { if (System.currentTimeMillis() - it.t < CADUCA_MS) return it.lista }
        val copia = carpeta?.let { File(it, "prov-$provincia-${c.clave}.json") }
        val txt = try {
            Red.get(RAIZ + "FiltroProvinciaProducto/" + provincia + "/" + c.idProducto)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Sin red: la última copia guardada, si no es muy vieja
            val f = copia?.takeIf { it.exists() && System.currentTimeMillis() - it.lastModified() < COPIA_MAX_MS } ?: throw e
            return withContext(Dispatchers.IO) { leer(f.readText()).copy(sinConexion = true) }
        }
        // La lista de una provincia grande pesa ~1 MB: se lee fuera del hilo principal
        val lista = withContext(Dispatchers.Default) { leer(txt) }
        cache[k] = Guardado(System.currentTimeMillis(), lista)
        if (copia != null) withContext(Dispatchers.IO) { runCatching { copia.parentFile?.mkdirs(); copia.writeText(txt) } }
        return lista
    }

    /** Precio medio en toda España (venta al público). Pesa varios MB: se guarda una hora. */
    suspend fun mediaEspana(c: Combustible): Double? {
        if (c.idProducto < 0) return null
        medias[c.clave]?.let { if (System.currentTimeMillis() - it.first < 3600_000L) return it.second }
        val txt = demoTxt() ?: try {
            Red.get(RAIZ + "FiltroProducto/" + c.idProducto, 40_000)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return null
        }
        val m = withContext(Dispatchers.Default) {
            leer(txt).estaciones.filter { it.publica }.map { it.precio }.takeIf { it.isNotEmpty() }?.average()
        } ?: return null
        medias[c.clave] = System.currentTimeMillis() to m
        return m
    }

    /** Ficha completa: se piden todas las gasolineras de su municipio con todos los precios */
    suspend fun ficha(e: Estacion): Ficha? {
        val esDemo = demo?.exists() == true
        val txt = demoTxt() ?: run {
            if (e.idMunicipio.isBlank()) return null
            Red.get(RAIZ + "FiltroMunicipio/" + e.idMunicipio)
        }
        return withContext(Dispatchers.Default) {
            val j = JSONObject(txt)
            val arr = j.optJSONArray("ListaEESSPrecio") ?: return@withContext null
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("IDEESS") != e.id) continue
                val precios = ArrayList<Pair<String, Double>>()
                val claves = o.keys()
                while (claves.hasNext()) {
                    val k = claves.next()
                    if (k.startsWith("Precio ")) {
                        val p = num(o.optString(k))
                        if (p != null && p > 0) precios += k.removePrefix("Precio ").trim() to p
                    } else if (k == "PrecioProducto" && esDemo) {
                        num(o.optString(k))?.let { p -> precios += "Gasolina 95 E5" to p; precios += "Gasoleo A" to p - 0.05 }
                    }
                }
                precios.sortBy { p -> p.first }
                return@withContext Ficha(
                    e, precios,
                    localidad = o.optString("Localidad").trim(),
                    provinciaNombre = o.optString("Provincia").trim(),
                    margen = o.optString("Margen").trim(),
                    fecha = j.optString("Fecha"),
                )
            }
            null
        }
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
                provincia = e.optString("IDProvincia").trim(),
                idMunicipio = e.optString("IDMunicipio").trim(),
                cp = e.optString("C.P.").trim(),
            )
        }
        return ListaPrecios(j.optString("Fecha"), est)
    }

    /** Códigos de provincia válidos (01–52), sin repetir */
    fun provinciasValidas(ids: List<String?>): List<String> =
        ids.filterNotNull().filter { Regex("^\\d\\d$").matches(it) && it.toInt() in 1..52 }.distinct()
}
