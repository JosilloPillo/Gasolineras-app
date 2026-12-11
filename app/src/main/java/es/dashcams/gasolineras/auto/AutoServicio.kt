package es.dashcams.gasolineras.auto

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.CarLocation
import androidx.car.app.model.ItemList
import androidx.car.app.model.Metadata
import androidx.car.app.model.Place
import androidx.car.app.model.PlaceListMapTemplate
import androidx.car.app.model.PlaceMarker
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.lifecycleScope
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Ajustes
import es.dashcams.gasolineras.datos.CartoCiudad
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.datos.Punto
import es.dashcams.gasolineras.datos.Recarga
import es.dashcams.gasolineras.datos.ResUbicacion
import es.dashcams.gasolineras.datos.Ubicacion
import es.dashcams.gasolineras.logica.Cerca
import es.dashcams.gasolineras.logica.Formato
import kotlinx.coroutines.launch

/** Android Auto: las gasolineras más baratas cerca, en la pantalla del coche */
class AutoServicio : CarAppService() {
    override fun createHostValidator(): HostValidator =
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        else HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = PantallaAuto(carContext)
    }
}

private class Sitio(val p: Punto, val titulo: String, val texto: String)

class PantallaAuto(ctx: CarContext) : Screen(ctx) {
    private var sitios: List<Sitio>? = null
    private var error: String? = null

    init {
        lifecycleScope.launch { cargar() }
    }

    private suspend fun cargar() {
        val ajustes = Ajustes(carContext)
        val c = ajustes.combustibleCerca
        val p = (Ubicacion.leer(carContext) as? ResUbicacion.Ok)?.p?.takeIf { Geo.enEspana(it) } ?: ajustes.ultimoPunto
        if (p == null) {
            error = carContext.getString(R.string.auto_sin_ubicacion); invalidate(); return
        }
        try {
            sitios = if (c.esElectrico) {
                Recarga.cerca(p, 10).take(6).map {
                    Sitio(it.punto, it.nombre.ifBlank { it.operador.ifBlank { carContext.getString(R.string.recarga_punto) } },
                        Formato.km(it.km) + (it.conectores.firstOrNull()?.let { k -> " · $k" } ?: ""))
                }
            } else {
                val km = ajustes.radioKm
                val provs = Ministerio.provinciasValidas(Geo.circulo(p, km.toDouble()).map { CartoCiudad.provincia(it) })
                val r = Cerca.calcular(p, km, provs.map { Ministerio.estaciones(it, c) })
                r.publicas.take(6).map {
                    Sitio(it.e.punto, Formato.titulo(it.e.rotulo), Formato.precio(it.e.precio) + " " + c.unidad + " · " + Formato.km(it.km))
                }
            }
            if (sitios.isNullOrEmpty()) error = carContext.getString(R.string.auto_sin_resultados)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = carContext.getString(R.string.err_ministerio)
        }
        invalidate()
    }

    override fun onGetTemplate(): Template {
        val t = PlaceListMapTemplate.Builder()
            .setTitle(carContext.getString(R.string.app_name))
            .setHeaderAction(Action.APP_ICON)
        val l = sitios
        if (l == null && error == null) return t.setLoading(true).build()
        val items = ItemList.Builder()
        if (l.isNullOrEmpty()) items.setNoItemsMessage(error ?: carContext.getString(R.string.auto_sin_resultados))
        l?.forEach { s ->
            items.addItem(
                Row.Builder()
                    .setTitle(s.titulo)
                    .addText(s.texto)
                    .setMetadata(
                        Metadata.Builder().setPlace(
                            Place.Builder(CarLocation.create(s.p.lat, s.p.lng)).setMarker(PlaceMarker.Builder().build()).build()
                        ).build()
                    )
                    .setOnClickListener {
                        carContext.startCarApp(Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:${s.p.lat},${s.p.lng}")))
                    }
                    .build()
            )
        }
        return t.setItemList(items.build()).build()
    }
}
