package es.dashcams.gasolineras.datos

import androidx.annotation.StringRes
import es.dashcams.gasolineras.R

/**
 * Combustibles del Ministerio. [clave] es la misma que usa la web (?c=g95), [idProducto] el código
 * del Ministerio. [nombre] va en listas y títulos; [enFrase] dentro de una frase («No hay gasolineras con…»).
 */
enum class Combustible(
    val clave: String,
    val idProducto: Int,
    @StringRes val nombre: Int,
    @StringRes val enFrase: Int,
    val enViaje: Boolean = true,
) {
    G95("g95", 1, R.string.c_g95, R.string.cf_g95),
    GASOLEO("gA", 4, R.string.c_ga, R.string.cf_ga),
    G98("g98", 3, R.string.c_g98, R.string.cf_g98),
    GASOLEO_PREMIUM("gAp", 5, R.string.c_gap, R.string.cf_gap),
    G95_PREMIUM("g95p", 20, R.string.c_g95p, R.string.cf_g95p),
    GLP("glp", 17, R.string.c_glp, R.string.cf_glp),
    GNC("gnc", 18, R.string.c_gnc, R.string.cf_gnc, enViaje = false),
    ADBLUE("ad", 26, R.string.c_ad, R.string.cf_ad, enViaje = false),

    /** Coches eléctricos: puntos de recarga (OpenStreetMap), sin precios oficiales */
    ELECTRICO("elec", -1, R.string.c_elec, R.string.cf_elec, enViaje = false);

    /** El gas natural se vende por kilos y la electricidad por kWh */
    val unidad: String get() = when (this) {
        GNC -> "€/kg"
        ELECTRICO -> "€/kWh"
        else -> "€/l"
    }

    val esElectrico: Boolean get() = this == ELECTRICO

    companion object {
        fun deClave(c: String?): Combustible? = entries.firstOrNull { it.clave == c }
        val deViaje: List<Combustible> get() = entries.filter { it.enViaje }
        /** Los que puede llevar un vehículo guardado (y la calculadora) */
        val deVehiculo: List<Combustible> get() = deViaje + ELECTRICO
    }
}
