package es.dashcams.gasolineras

import android.app.Application
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.fondo.Vigilante
import java.io.File

class GasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Copia de los precios para cuando no hay red
        Ministerio.carpeta = File(filesDir, "precios")
        if (BuildConfig.DEBUG || BuildConfig.BUILD_TYPE == "comprobacion") Ministerio.demo = File(filesDir, "demo-ministerio.json")
        Vigilante.crearCanal(this)
        Vigilante.programar(this)
    }
}
