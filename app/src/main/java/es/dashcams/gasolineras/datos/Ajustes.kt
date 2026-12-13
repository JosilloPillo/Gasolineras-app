package es.dashcams.gasolineras.datos

import android.content.Context

/** Lo único que se guarda, y solo en el móvil: tus coches, tus preferencias y la última búsqueda de «Cerca de mí» */
class Ajustes(ctx: Context) {
    private val p = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    var consumo: String
        get() = p.getString("cons", null) ?: "6,5"
        set(v) = p.edit().putString("cons", v).apply()

    var deposito: String
        get() = p.getString("dep", null) ?: "50"
        set(v) = p.edit().putString("dep", v).apply()

    var combustibleViaje: Combustible
        get() = Combustible.deClave(p.getString("cv", null))?.takeIf { it in Combustible.deVehiculo } ?: Combustible.G95
        set(v) = p.edit().putString("cv", v.clave).apply()

    var combustibleCerca: Combustible
        get() = Combustible.deClave(p.getString("cc", null)) ?: Combustible.G95
        set(v) = p.edit().putString("cc", v.clave).apply()

    var radioKm: Int
        get() = p.getInt("km", 10).takeIf { it in RADIOS } ?: 10
        set(v) = p.edit().putInt("km", v).apply()

    /** Hasta cuándo (milisegundos) no se enseñan las tarjetas de Dashcams España */
    var promoOcultaHasta: Long
        get() = p.getLong("promo_oculta", 0L)
        set(v) = p.edit().putLong("promo_oculta", v).apply()

    var satelite: Boolean
        get() = p.getBoolean("sat", false)
        set(v) = p.edit().putBoolean("sat", v).apply()

    /** Fracción del depósito con la que quieres llegar (0,1 · 0,25 · 0,5) */
    var reserva: Double
        get() = p.getFloat("res", 0.25f).toDouble().takeIf { it in RESERVAS } ?: 0.25
        set(v) = p.edit().putFloat("res", v.toFloat()).apply()

    var desvioKm: Int
        get() = p.getInt("desv", 2).takeIf { it in DESVIOS } ?: 2
        set(v) = p.edit().putInt("desv", v).apply()

    var evitar: Set<Evitar>
        get() = p.getString("evitar", null).orEmpty().split(',').mapNotNull { n -> Evitar.entries.firstOrNull { it.name == n } }.toSet()
        set(v) = p.edit().putString("evitar", v.joinToString(",") { it.name }).apply()

    var tema: Tema
        get() = Tema.entries.firstOrNull { it.name == p.getString("tema", null) } ?: Tema.SISTEMA
        set(v) = p.edit().putString("tema", v.name).apply()

    /** Último precio medio visto (para la calculadora por kilómetros) */
    var ultimoPrecio: Pair<Combustible, Double>?
        get() {
            val c = Combustible.deClave(p.getString("up_c", null)) ?: return null
            val v = p.getFloat("up_v", 0f).toDouble().takeIf { it > 0 } ?: return null
            return c to v
        }
        set(v) {
            if (v == null) p.edit().remove("up_c").remove("up_v").apply()
            else p.edit().putString("up_c", v.first.clave).putFloat("up_v", v.second.toFloat()).apply()
        }

    /** Último punto buscado en «Cerca de mí» */
    var ultimoPunto: Punto?
        get() {
            val la = p.getFloat("up_lat", 0f).toDouble(); val ln = p.getFloat("up_lng", 0f).toDouble()
            return if (la == 0.0) null else Punto(la, ln)
        }
        set(v) {
            if (v == null) p.edit().remove("up_lat").remove("up_lng").apply()
            else p.edit().putFloat("up_lat", v.lat.toFloat()).putFloat("up_lng", v.lng.toFloat()).apply()
        }

    fun borrarTodo() = p.edit().clear().apply()

    enum class Tema { SISTEMA, CLARO, OSCURO }

    companion object {
        val RADIOS = listOf(3, 5, 10, 25, 50)
        val RESERVAS = listOf(0.1, 0.25, 0.5)
        val DESVIOS = listOf(1, 2, 5)
    }
}
