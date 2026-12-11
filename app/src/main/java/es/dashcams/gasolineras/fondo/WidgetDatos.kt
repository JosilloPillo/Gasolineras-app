package es.dashcams.gasolineras.fondo

import android.content.Context
import androidx.glance.appwidget.updateAll
import es.dashcams.gasolineras.datos.Almacen
import es.dashcams.gasolineras.datos.CartoCiudad
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.datos.Punto
import es.dashcams.gasolineras.logica.Cerca
import es.dashcams.gasolineras.logica.Formato
import org.json.JSONObject

/** Lo que enseña el widget: la más barata cerca del último sitio buscado y la primera favorita */
data class WidgetDatos(
    val combustible: Combustible,
    val lugar: String,
    val nombre: String,
    val precio: Double?,
    val favorita: String,
    val precioFavorita: Double?,
    val hora: String,
) {
    companion object {
        private fun zona(ctx: Context) = ctx.getSharedPreferences("widget_zona", Context.MODE_PRIVATE)

        fun guardarZona(ctx: Context, p: Punto, lugar: String, km: Int, c: Combustible) {
            zona(ctx).edit().putFloat("lat", p.lat.toFloat()).putFloat("lng", p.lng.toFloat())
                .putString("lugar", lugar).putInt("km", km).putString("c", c.clave).apply()
        }

        fun leer(ctx: Context): WidgetDatos? {
            val t = Almacen(ctx).widget ?: return null
            return try {
                val o = JSONObject(t)
                WidgetDatos(
                    Combustible.deClave(o.optString("c")) ?: Combustible.G95, o.optString("lugar"), o.optString("nombre"),
                    o.optDouble("precio").takeIf { !it.isNaN() }, o.optString("fav"), o.optDouble("pfav").takeIf { !it.isNaN() },
                    o.optString("hora"),
                )
            } catch (e: Exception) {
                null
            }
        }

        /** Vuelve a calcular con precios de ahora y repinta el widget */
        suspend fun actualizarWidget(ctx: Context) {
            val z = zona(ctx)
            val la = z.getFloat("lat", 0f).toDouble()
            val c = Combustible.deClave(z.getString("c", null)) ?: Combustible.G95
            val alm = Almacen(ctx)
            var nombre = ""
            var precio: Double? = null
            var hora = ""
            if (la != 0.0 && !c.esElectrico) {
                val p = Punto(la, z.getFloat("lng", 0f).toDouble())
                val km = z.getInt("km", 10)
                val provs = Ministerio.provinciasValidas(Geo.circulo(p, km.toDouble()).map { CartoCiudad.provincia(it) })
                val listas = provs.mapNotNull { runCatching { Ministerio.estaciones(it, c) }.getOrNull() }
                val r = Cerca.calcular(p, km, listas)
                r.mejor?.let { nombre = Formato.titulo(it.e.rotulo) + " · " + it.e.municipio; precio = it.e.precio }
                hora = Formato.horaDe(r.fecha).orEmpty()
            }
            val fav = alm.favoritas().firstOrNull()
            var precioFav: Double? = null
            if (fav != null && fav.provincia.isNotBlank() && !c.esElectrico) {
                precioFav = runCatching { Ministerio.estaciones(fav.provincia, c) }.getOrNull()?.estaciones?.firstOrNull { it.id == fav.id }?.precio
            }
            alm.widget = JSONObject().put("c", c.clave).put("lugar", z.getString("lugar", "")).put("nombre", nombre)
                .put("precio", precio ?: Double.NaN).put("fav", fav?.let { Formato.titulo(it.rotulo) + " · " + it.municipio } ?: "")
                .put("pfav", precioFav ?: Double.NaN).put("hora", hora).toString()
            GasWidget().updateAll(ctx)
        }
    }
}
