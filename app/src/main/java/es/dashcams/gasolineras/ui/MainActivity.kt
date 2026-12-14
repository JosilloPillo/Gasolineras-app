package es.dashcams.gasolineras.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.FileProvider
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Ajustes
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.Punto
import java.io.File

class MainActivity : ComponentActivity(), Acciones {
    private val vm: GasViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Cabecera azul marino: iconos de la barra de estado siempre claros
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            val oscuro = when (vm.tema) {
                Ajustes.Tema.CLARO -> false
                Ajustes.Tema.OSCURO -> true
                Ajustes.Tema.SISTEMA -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            TemaGasolineras(oscuro) { Pantalla(vm, this) }
        }
        if (savedInstanceState == null) abrirEnlace(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        abrirEnlace(intent)
    }

    /** dashcams.es/gasolineras-baratas?lat=&lng=&c=&km= abre la misma búsqueda */
    private fun abrirEnlace(i: Intent?) {
        val u = i?.data ?: return
        // Solo en la versión de pruebas: coche de ejemplo para las capturas del emulador
        if ((es.dashcams.gasolineras.BuildConfig.DEBUG || es.dashcams.gasolineras.BuildConfig.BUILD_TYPE == "comprobacion") && u.getQueryParameter("demo_coche") == "1" && vm.coches.isEmpty()) {
            vm.guardarCoche(
                es.dashcams.gasolineras.datos.CocheGuardado(
                    marca = "Seat", modelo = "León", anio = "2019", combustible = Combustible.GASOLEO, consumo = 5.8, deposito = 50.0,
                )
            )
        }
        // Solo en la versión de pruebas: repostajes de ejemplo para las capturas
        if ((es.dashcams.gasolineras.BuildConfig.DEBUG || es.dashcams.gasolineras.BuildConfig.BUILD_TYPE == "comprobacion") && u.getQueryParameter("demo_rep") == "1" && vm.repostajes.isEmpty()) {
            vm.cocheActivo?.let { v ->
                val dia = 24 * 3600 * 1000L
                val hoy = System.currentTimeMillis()
                listOf(
                    Triple(80, 42.0 to 61.3, 41200.0), Triple(62, 38.5 to 57.4, 41850.0), Triple(45, 40.2 to 59.0, 42510.0),
                    Triple(30, 18.0 to 26.6, 42800.0), Triple(16, 31.0 to 45.6, 43190.0), Triple(3, 39.0 to 55.8, 43800.0),
                ).forEachIndexed { i, (d, le, km) ->
                    vm.guardarRepostaje(
                        es.dashcams.gasolineras.datos.Repostaje(
                            vehiculo = v.id, fecha = hoy - d * dia, litros = le.first, euros = le.second, km = km,
                            lleno = i != 3, gasolinera = if (i % 2 == 0) "Ballenoil, Madrid" else "Repsol, Getafe",
                        )
                    )
                }
            }
        }
        if (u.getQueryParameter("ficha") == "primera") vm.abrirPrimeraFicha = true
        // ?evitar=peajes,autopistas,ferris
        u.getQueryParameter("evitar")?.let { t ->
            val pedido = t.split(',').mapNotNull { n ->
                when (n.trim().lowercase()) {
                    "peajes" -> es.dashcams.gasolineras.datos.Evitar.PEAJES
                    "autopistas" -> es.dashcams.gasolineras.datos.Evitar.AUTOPISTAS
                    "ferris" -> es.dashcams.gasolineras.datos.Evitar.FERRIS
                    else -> null
                }
            }.toSet()
            es.dashcams.gasolineras.datos.Evitar.entries.forEach { e -> if ((e in pedido) != (e in vm.evitar)) vm.cambiarEvitar(e) }
        }
        when (u.getQueryParameter("modo")) {
            "ajustes" -> { vm.ajustesAbiertos = true; return }
            "repostajes" -> { vm.repostajesAbiertos = true; return }
            "calculadora" -> {
                vm.pestana = Pestana.CALCULAR; vm.ajustesAbiertos = false
                u.getQueryParameter("personas")?.toIntOrNull()?.takeIf { it in 1..9 }?.let { vm.personas = it }
                if (u.getQueryParameter("iv") == "1") vm.idaYVuelta = true
            }
            else -> vm.ajustesAbiertos = false
        }
        if (u.getQueryParameter("modo") == "viaje") vm.pestana = Pestana.VIAJE
        Combustible.deClave(u.getQueryParameter("c"))?.let { vm.elegirCombustible(it) }
        u.getQueryParameter("km")?.toIntOrNull()?.takeIf { it in Ajustes.RADIOS }?.let { vm.elegirRadio(it) }
        // Viaje: ?modo=viaje&o=lat,lng&d=lat,lng&on=Nombre&dn=Nombre planifica directamente
        if (u.getQueryParameter("modo") == "viaje" || u.getQueryParameter("modo") == "calculadora") {
            fun punto(s: String?) = s?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() }
                ?.takeIf { it.size == 2 }?.let { Punto(it[0], it[1]) }?.takeIf { Geo.enEspana(it) }
            val o = punto(u.getQueryParameter("o"))
            val d = punto(u.getQueryParameter("d"))
            if (o != null && d != null) {
                vm.viajeDesdeEnlace(o, u.getQueryParameter("on").orEmpty(), d, u.getQueryParameter("dn").orEmpty(), u.getQueryParameter("modo") == "calculadora")
            }
            return
        }
        val lat = u.getQueryParameter("lat")?.toDoubleOrNull()
        val lng = u.getQueryParameter("lng")?.toDoubleOrNull()
        if (lat != null && lng != null) {
            val p = Punto(lat, lng)
            if (Geo.enEspana(p)) vm.buscar(p, "")
        }
    }

    override fun abrir(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.error_abrir, Toast.LENGTH_SHORT).show()
        }
    }

    override fun abrirIdioma() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                startActivity(Intent(android.provider.Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:$packageName")))
            }
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.error_abrir, Toast.LENGTH_SHORT).show()
        }
    }

    override fun compartirTexto(texto: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        try {
            startActivity(Intent.createChooser(i, null))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.error_abrir, Toast.LENGTH_SHORT).show()
        }
    }

    override fun compartirGpx(nombreArchivo: String, gpx: String) {
        try {
            val dir = File(cacheDir, "gpx").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val f = File(dir, nombreArchivo.ifBlank { "ruta.gpx" })
            f.writeText(gpx, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(this, "$packageName.archivos", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/gpx+xml"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, getString(R.string.compartir_gpx)))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.error_abrir, Toast.LENGTH_SHORT).show()
        }
    }
}
