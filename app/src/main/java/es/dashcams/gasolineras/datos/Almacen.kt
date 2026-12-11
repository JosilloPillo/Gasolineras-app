package es.dashcams.gasolineras.datos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Una gasolinera favorita: se guarda lo justo para pedir su precio y abrirla */
data class Favorita(
    val id: String,
    val rotulo: String,
    val direccion: String,
    val municipio: String,
    val lat: Double,
    val lng: Double,
    val provincia: String,
    val idMunicipio: String,
    val horario: String,
) {
    fun comoEstacion(precio: Double = 0.0) = Estacion(id, lat, lng, rotulo, direccion, municipio, horario, true, precio, provincia, idMunicipio)

    companion object {
        fun de(e: Estacion) = Favorita(e.id, e.rotulo, e.direccion, e.municipio, e.lat, e.lng, e.provincia, e.idMunicipio, e.horario)
    }
}

/** Un repostaje anotado por el usuario */
data class Repostaje(
    val id: String = UUID.randomUUID().toString(),
    val vehiculo: String,
    /** milisegundos */
    val fecha: Long,
    val litros: Double,
    val euros: Double,
    /** Kilómetros del cuentakilómetros (opcional) */
    val km: Double? = null,
    /** Se llenó el depósito (para calcular el consumo real) */
    val lleno: Boolean = true,
    val gasolinera: String = "",
)

/** Aviso de precio: «avísame si el diésel baja de 1,40 € cerca de…» */
data class AvisoPrecio(
    val id: String = UUID.randomUUID().toString(),
    val combustible: Combustible,
    val lat: Double,
    val lng: Double,
    val lugar: String,
    val radioKm: Int,
    val precioMax: Double,
    /** Provincias de la zona (se calculan al crearlo) */
    val provincias: List<String>,
    val activo: Boolean = true,
    /** Día (aaaammdd) y precio del último aviso, para no repetir */
    val ultimoDia: Int = 0,
    val ultimoPrecio: Double = 0.0,
) {
    val punto get() = Punto(lat, lng)
}

/** Lo que se guarda en el móvil, en JSON */
class Almacen(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("almacen", Context.MODE_PRIVATE)

    // ---------- favoritas ----------
    fun favoritas(): List<Favorita> = lista("fav") { o ->
        Favorita(
            o.getString("id"), o.optString("r"), o.optString("d"), o.optString("m"),
            o.getDouble("lat"), o.getDouble("lng"), o.optString("p"), o.optString("im"), o.optString("h"),
        )
    }

    fun guardarFavoritas(l: List<Favorita>) = guardar("fav", l) { f ->
        JSONObject().put("id", f.id).put("r", f.rotulo).put("d", f.direccion).put("m", f.municipio)
            .put("lat", f.lat).put("lng", f.lng).put("p", f.provincia).put("im", f.idMunicipio).put("h", f.horario)
    }

    // ---------- repostajes ----------
    fun repostajes(): List<Repostaje> = lista("rep") { o ->
        Repostaje(
            o.getString("id"), o.getString("v"), o.getLong("f"), o.getDouble("l"), o.getDouble("e"),
            if (o.has("km")) o.getDouble("km") else null, o.optBoolean("lleno", true), o.optString("g"),
        )
    }

    fun guardarRepostajes(l: List<Repostaje>) = guardar("rep", l) { r ->
        JSONObject().put("id", r.id).put("v", r.vehiculo).put("f", r.fecha).put("l", r.litros).put("e", r.euros)
            .put("lleno", r.lleno).put("g", r.gasolinera).also { if (r.km != null) it.put("km", r.km) }
    }

    // ---------- avisos ----------
    fun avisos(): List<AvisoPrecio> = lista("avisos") { o ->
        val pr = o.optJSONArray("provs") ?: JSONArray()
        AvisoPrecio(
            o.getString("id"), Combustible.deClave(o.optString("c")) ?: Combustible.G95,
            o.getDouble("lat"), o.getDouble("lng"), o.optString("lugar"), o.optInt("km", 10), o.getDouble("max"),
            (0 until pr.length()).map { pr.getString(it) }, o.optBoolean("on", true), o.optInt("ud"), o.optDouble("up", 0.0),
        )
    }

    fun guardarAvisos(l: List<AvisoPrecio>) = guardar("avisos", l) { a ->
        JSONObject().put("id", a.id).put("c", a.combustible.clave).put("lat", a.lat).put("lng", a.lng).put("lugar", a.lugar)
            .put("km", a.radioKm).put("max", a.precioMax).put("provs", JSONArray(a.provincias)).put("on", a.activo)
            .put("ud", a.ultimoDia).put("up", a.ultimoPrecio)
    }

    // ---------- histórico: clave → [(día aaaammdd, precio)] ----------
    fun serie(clave: String): List<Pair<Int, Double>> {
        val t = p.getString("h:$clave", null) ?: return emptyList()
        return try {
            val a = JSONArray(t)
            (0 until a.length()).map { val x = a.getJSONArray(it); x.getInt(0) to x.getDouble(1) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Guarda el precio de hoy (sustituye el de hoy si ya había) y se queda con los últimos 180 días */
    fun anotar(clave: String, dia: Int, precio: Double) {
        val s = serie(clave).filter { it.first != dia }.plus(dia to precio).sortedBy { it.first }.takeLast(180)
        val a = JSONArray()
        s.forEach { a.put(JSONArray().put(it.first).put(it.second)) }
        p.edit().putString("h:$clave", a.toString()).apply()
    }

    // ---------- widget ----------
    var widget: String?
        get() = p.getString("widget", null)
        set(v) = p.edit().putString("widget", v).apply()

    fun borrarTodo() = p.edit().clear().apply()

    private fun <T> lista(k: String, f: (JSONObject) -> T): List<T> {
        val t = p.getString(k, null) ?: return emptyList()
        return try {
            val a = JSONArray(t)
            (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { o -> runCatching { f(o) }.getOrNull() } }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun <T> guardar(k: String, l: List<T>, f: (T) -> JSONObject) {
        val a = JSONArray()
        l.forEach { a.put(f(it)) }
        p.edit().putString(k, a.toString()).apply()
    }

    companion object {
        fun claveProvincia(prov: String, c: Combustible) = "p|$prov|${c.clave}"
        fun claveEstacion(id: String, c: Combustible) = "e|$id|${c.clave}"
    }
}
