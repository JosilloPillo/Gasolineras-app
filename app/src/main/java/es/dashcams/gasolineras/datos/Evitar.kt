package es.dashcams.gasolineras.datos

import androidx.annotation.StringRes
import es.dashcams.gasolineras.R

/** Qué evitar en la ruta (se pueden combinar). [valhalla] es la preferencia del servidor de rutas */
enum class Evitar(val valhalla: String, @StringRes val nombre: Int, @StringRes val enFrase: Int) {
    PEAJES("use_tolls", R.string.evitar_peajes, R.string.sin_peajes),
    AUTOPISTAS("use_highways", R.string.evitar_autopistas, R.string.sin_autopistas),
    FERRIS("use_ferry", R.string.evitar_ferris, R.string.sin_ferris),
}
