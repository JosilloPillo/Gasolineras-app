package es.dashcams.gasolineras.datos

import android.content.Context

/** Lo único que se guarda, y solo en el móvil: los datos del coche y la última búsqueda de «Cerca de mí» */
class Ajustes(ctx: Context) {
    private val p = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    var consumo: String
        get() = p.getString("cons", null) ?: "6,5"
        set(v) = p.edit().putString("cons", v).apply()

    var deposito: String
        get() = p.getString("dep", null) ?: "50"
        set(v) = p.edit().putString("dep", v).apply()

    var combustibleViaje: Combustible
        get() = Combustible.deClave(p.getString("cv", null))?.takeIf { it.enViaje } ?: Combustible.G95
        set(v) = p.edit().putString("cv", v.clave).apply()

    var combustibleCerca: Combustible
        get() = Combustible.deClave(p.getString("cc", null)) ?: Combustible.G95
        set(v) = p.edit().putString("cc", v.clave).apply()

    var radioKm: Int
        get() = p.getInt("km", 10).takeIf { it in RADIOS } ?: 10
        set(v) = p.edit().putInt("km", v).apply()

    var satelite: Boolean
        get() = p.getBoolean("sat", false)
        set(v) = p.edit().putBoolean("sat", v).apply()

    companion object {
        val RADIOS = listOf(3, 5, 10, 25, 50)
    }
}
