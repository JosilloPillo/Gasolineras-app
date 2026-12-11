package es.dashcams.gasolineras.datos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class TipoVehiculo { COCHE, MOTO, FURGONETA, CAMION }

/** Un vehículo guardado por el usuario (coche, moto, furgoneta o camión) */
data class CocheGuardado(
    val tipo: TipoVehiculo = TipoVehiculo.COCHE,
    val id: String = UUID.randomUUID().toString(),
    /** Nombre propio opcional («El de diario», «La furgo») */
    val nombre: String = "",
    val marca: String = "",
    val modelo: String = "",
    val anio: String = "",
    val combustible: Combustible = Combustible.G95,
    /** l/100 km */
    val consumo: Double = 6.5,
    /** litros que caben */
    val deposito: Double = 50.0,
) {
    /** Lo que se muestra: el nombre o, si no tiene, marca y modelo */
    val titulo: String get() = nombre.ifBlank { listOf(marca, modelo).filter { it.isNotBlank() }.joinToString(" ") }
}

/** Mis vehículos: se guardan solo en el móvil */
class Garaje(ctx: Context) {
    private val p = ctx.getSharedPreferences("garaje", Context.MODE_PRIVATE)

    fun leer(): List<CocheGuardado> {
        val txt = p.getString("coches", null) ?: return emptyList()
        return try {
            val a = JSONArray(txt)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                CocheGuardado(
                    tipo = TipoVehiculo.entries.firstOrNull { it.name == o.optString("tipo") } ?: TipoVehiculo.COCHE,
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nombre = o.optString("nombre"),
                    marca = o.optString("marca"),
                    modelo = o.optString("modelo"),
                    anio = o.optString("anio"),
                    combustible = Combustible.deClave(o.optString("c"))?.takeIf { it in Combustible.deVehiculo } ?: Combustible.G95,
                    consumo = o.optDouble("consumo", 6.5).takeIf { it in 2.0..40.0 } ?: 6.5,
                    deposito = o.optDouble("deposito", 50.0).takeIf { it in 15.0..200.0 } ?: 50.0,
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun guardar(coches: List<CocheGuardado>) {
        val a = JSONArray()
        coches.forEach { c ->
            a.put(
                JSONObject()
                    .put("id", c.id).put("tipo", c.tipo.name).put("nombre", c.nombre).put("marca", c.marca).put("modelo", c.modelo)
                    .put("anio", c.anio).put("c", c.combustible.clave).put("consumo", c.consumo).put("deposito", c.deposito)
            )
        }
        p.edit().putString("coches", a.toString()).apply()
    }

    var activo: String?
        get() = p.getString("activo", null)
        set(v) = p.edit().putString("activo", v).apply()

    fun borrarTodo() = p.edit().clear().apply()
}
