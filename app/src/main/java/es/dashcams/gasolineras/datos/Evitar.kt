package es.dashcams.gasolineras.datos

import androidx.annotation.StringRes
import es.dashcams.gasolineras.R

/** Qué evitar en la ruta. [osrm] es la clase que excluye el servidor de rutas (solo una a la vez) */
enum class Evitar(val osrm: String?, @StringRes val nombre: Int, @StringRes val enFrase: Int) {
    NADA(null, R.string.evitar_nada, R.string.evitar_nada),
    PEAJES("toll", R.string.evitar_peajes, R.string.sin_peajes),
    AUTOPISTAS("motorway", R.string.evitar_autopistas, R.string.sin_autopistas),
    FERRIS("ferry", R.string.evitar_ferris, R.string.sin_ferris),
}
