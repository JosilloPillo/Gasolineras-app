package es.dashcams.gasolineras.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Ajustes
import es.dashcams.gasolineras.datos.CartoCiudad
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.ListaPrecios
import es.dashcams.gasolineras.datos.Lugar
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.datos.Osrm
import es.dashcams.gasolineras.datos.Punto
import es.dashcams.gasolineras.datos.ResUbicacion
import es.dashcams.gasolineras.datos.Ruta
import es.dashcams.gasolineras.logica.Cerca
import es.dashcams.gasolineras.logica.Coche
import es.dashcams.gasolineras.logica.Formato
import es.dashcams.gasolineras.logica.Junto
import es.dashcams.gasolineras.logica.Plan
import es.dashcams.gasolineras.logica.Planificador
import es.dashcams.gasolineras.logica.ResultadoCerca
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

enum class Pestana { CERCA, VIAJE }
enum class Orden { PRECIO, DISTANCIA }

/** Texto a traducir: un recurso con sus argumentos. Un argumento [Res] se traduce también. */
data class Texto(@StringRes val id: Int, val args: List<Any> = emptyList(), val error: Boolean = false)
data class Res(@StringRes val id: Int)

sealed interface Estado<out T> {
    data object Inicio : Estado<Nothing>
    data class Cargando(val texto: Texto) : Estado<Nothing>
    data class Aviso(val texto: Texto) : Estado<Nothing>
    data class Listo<T>(val datos: T) : Estado<T>
}

data class Viaje(
    val o: Punto,
    val d: Punto,
    val nombreO: String,
    val nombreD: String,
    val combustible: Combustible,
    val ruta: Ruta,
    val totalKm: Double,
    val junto: List<Junto>,
    val plan: Plan,
    val media: Double,
    val fecha: String,
    val desvioKm: Int,
    val consumo: Double,
) {
    val mejor get() = junto.minBy { it.e.precio }
    val necesita get() = totalKm * consumo / 100
    val ahorro get() = plan.litros * media - plan.coste
}

/** Lo que se dibuja en el mapa para un viaje (también cuando no hay plan) */
data class RutaMapa(val puntos: List<Punto>, val o: Punto, val d: Punto, val paradas: List<Junto>)

/** Campo de lugar con buscador (salida, destino o lugar de «Cerca de mí») */
class CampoLugar {
    var texto by mutableStateOf("")
    var sugerencias by mutableStateOf<List<Lugar>>(emptyList())
    var punto by mutableStateOf<Punto?>(null)
    var nombre by mutableStateOf("")
    var trabajo: Job? = null
}

class GasViewModel(app: Application) : AndroidViewModel(app) {
    private val ajustes = Ajustes(app)

    var pestana by mutableStateOf(Pestana.CERCA)
    var satelite by mutableStateOf(ajustes.satelite)
        private set

    /** Sube cada vez que el mapa debe encuadrar los resultados */
    var encuadre by mutableIntStateOf(0)
        private set

    /** Punto en el que centrar el mapa al tocar una tarjeta */
    var centrar by mutableStateOf<Punto?>(null)
        private set

    // ---------------- Cerca de mí ----------------
    var combustible by mutableStateOf(ajustes.combustibleCerca)
        private set
    var radioKm by mutableIntStateOf(ajustes.radioKm)
        private set
    var orden by mutableStateOf(Orden.PRECIO)
        private set
    var cuantas by mutableIntStateOf(15)
        private set
    var seleccion by mutableStateOf<Int?>(null)
    var puntoCerca by mutableStateOf<Punto?>(null)
        private set
    var lugarCerca by mutableStateOf("")
        private set
    var estadoCerca by mutableStateOf<Estado<ResultadoCerca>>(Estado.Inicio)
        private set
    val buscador = CampoLugar()

    // ---------------- Planificar un viaje ----------------
    val salida = CampoLugar()
    val destino = CampoLugar()
    var combustibleViaje by mutableStateOf(ajustes.combustibleViaje)
        private set
    var consumo by mutableStateOf(ajustes.consumo)
    var deposito by mutableStateOf(ajustes.deposito)
    var nivel by mutableStateOf(0.5)
    var reserva by mutableStateOf(0.25)
    var desvio by mutableIntStateOf(2)
    var estadoViaje by mutableStateOf<Estado<Viaje>>(Estado.Inicio)
        private set
    var rutaMapa by mutableStateOf<RutaMapa?>(null)
        private set
    var campoConError by mutableStateOf<String?>(null)
        private set

    private var trabajoCerca: Job? = null
    private var trabajoViaje: Job? = null

    fun cambiarSatelite() {
        satelite = !satelite; ajustes.satelite = satelite
    }

    /** El combustible es el mismo en las dos pestañas (el viaje no tiene GNC ni AdBlue) */
    fun elegirCombustible(c: Combustible) {
        combustible = c; ajustes.combustibleCerca = c
        if (c.enViaje) {
            combustibleViaje = c; ajustes.combustibleViaje = c
        }
        repetirCerca()
    }

    fun elegirCombustibleViaje(c: Combustible) {
        combustibleViaje = c; ajustes.combustibleViaje = c
        combustible = c; ajustes.combustibleCerca = c
    }

    fun elegirRadio(km: Int) {
        radioKm = km; ajustes.radioKm = km
        repetirCerca()
    }

    private fun repetirCerca() {
        val p = puntoCerca ?: return
        buscar(p, lugarCerca)
    }

    fun elegirOrden(o: Orden) {
        orden = o; cuantas = 15; seleccion = null
    }

    fun verMas() {
        cuantas += 15
        encuadre++
    }

    fun avisarCerca(t: Texto) {
        pestana = Pestana.CERCA
        trabajoCerca?.cancel()
        estadoCerca = Estado.Aviso(t)
    }

    fun cargandoCerca(t: Texto) {
        pestana = Pestana.CERCA
        trabajoCerca?.cancel()
        estadoCerca = Estado.Cargando(t)
    }

    fun ubicacionCerca(r: ResUbicacion) {
        when (r) {
            is ResUbicacion.Ok ->
                if (!Geo.enEspana(r.p)) avisarCerca(Texto(R.string.fuera_espana)) else buscar(r.p, "")
            else -> avisarCerca(textoUbicacion(r))
        }
    }

    fun textoUbicacion(r: ResUbicacion): Texto = when (r) {
        ResUbicacion.Denegada -> Texto(R.string.ubic_denegada)
        ResUbicacion.Apagada -> Texto(R.string.ubic_apagada)
        else -> Texto(R.string.ubic_fallo)
    }

    /** Busca las gasolineras de [p] dentro del radio elegido */
    fun buscar(p: Punto, lugar: String) {
        pestana = Pestana.CERCA
        puntoCerca = p; lugarCerca = lugar; cuantas = 15; seleccion = null
        val c = combustible
        val km = radioKm
        trabajoCerca?.cancel()
        estadoCerca = Estado.Cargando(Texto(R.string.buscando))
        trabajoCerca = viewModelScope.launch {
            val provs = try {
                Ministerio.provinciasValidas(enParalelo(Geo.circulo(p, km.toDouble()), 9) { CartoCiudad.provincia(it) })
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                emptyList()
            }
            if (provs.isEmpty()) {
                estadoCerca = Estado.Aviso(Texto(R.string.err_provincia, error = true)); encuadre++; return@launch
            }
            val listas: List<ListaPrecios> = try {
                enParalelo(provs, 4) { Ministerio.estaciones(it, c) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                estadoCerca = Estado.Aviso(Texto(R.string.err_ministerio, error = true)); return@launch
            }
            val res = withContext(Dispatchers.Default) { Cerca.calcular(p, km, listas) }
            estadoCerca = if (res.todas.isEmpty()) {
                Estado.Aviso(
                    if (lugar.isNotEmpty()) Texto(R.string.sin_resultados_lugar, listOf(Res(c.enFrase), km, lugar))
                    else Texto(R.string.sin_resultados, listOf(Res(c.enFrase), km))
                )
            } else Estado.Listo(res)
            encuadre++
        }
    }

    /** Gasolineras de la lista que se ven ahora (y en el mapa) */
    fun visibles(r: ResultadoCerca): VistaCerca {
        val pub = r.publicas
        val lista = if (orden == Orden.PRECIO) pub else pub.sortedBy { it.km }
        val vis = lista.take(cuantas)
        val quedan = lista.size - vis.size
        val restr = if (quedan > 0) emptyList() else r.restringidas
        return VistaCerca(vis, restr, quedan)
    }

    fun tocarTarjeta(i: Int, p: Punto) {
        seleccion = i
        centrar = p
    }

    fun centrado() {
        centrar = null
    }

    // ---------------- buscador de lugares ----------------

    fun escribir(campo: CampoLugar, t: String) {
        campo.texto = t
        campo.punto = null
        campo.nombre = ""
        campo.trabajo?.cancel()
        if (campo === salida || campo === destino) campoConError = null
        val q = t.trim()
        if (q.length < 3) {
            campo.sugerencias = emptyList(); return
        }
        campo.trabajo = viewModelScope.launch {
            delay(250)
            val l = try {
                CartoCiudad.candidatos(q)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                return@launch
            }
            if (campo.texto.trim() == q) campo.sugerencias = l
        }
    }

    fun elegirLugar(campo: CampoLugar, x: Lugar) {
        campo.trabajo?.cancel()
        campo.sugerencias = emptyList()
        campo.texto = x.direccion
        campo.trabajo = viewModelScope.launch {
            val p = CartoCiudad.situar(x)
            if (p == null) {
                if (campo === buscador) avisarCerca(Texto(R.string.no_situar))
                else estadoViaje = Estado.Aviso(Texto(R.string.no_situar))
                return@launch
            }
            campo.punto = p
            campo.nombre = x.nombreCorto
            if (campo === buscador) buscar(p, campo.nombre)
        }
    }

    /** Buscar desde el teclado: la primera sugerencia */
    fun buscarTexto() {
        val campo = buscador
        campo.sugerencias = emptyList()
        campo.punto?.let { buscar(it, campo.nombre); return }
        val t = campo.texto
        if (t.trim().length < 2) return
        cargandoCerca(Texto(R.string.buscando))
        trabajoCerca = viewModelScope.launch {
            val r = CartoCiudad.primera(t)
            if (r == null) {
                estadoCerca = Estado.Aviso(Texto(R.string.no_situar)); return@launch
            }
            campo.punto = r.first; campo.nombre = r.second.nombreCorto
            buscar(r.first, campo.nombre)
        }
    }

    fun cerrarSugerencias() {
        buscador.sugerencias = emptyList(); salida.sugerencias = emptyList(); destino.sugerencias = emptyList()
    }

    // ---------------- viaje ----------------

    fun salidaBuscandoUbicacion(texto: String) {
        salida.trabajo?.cancel()
        salida.sugerencias = emptyList()
        salida.punto = null
        salida.texto = texto
    }

    fun salidaDesdeUbicacion(r: ResUbicacion, nombre: String) {
        when (r) {
            is ResUbicacion.Ok -> if (!Geo.enEspana(r.p)) {
                salida.texto = ""; estadoViaje = Estado.Aviso(Texto(R.string.fuera_espana_corto))
            } else {
                salida.texto = nombre; salida.nombre = nombre; salida.punto = r.p
            }
            else -> {
                salida.texto = ""; estadoViaje = Estado.Aviso(textoUbicacion(r))
            }
        }
    }

    /** Viaje abierto desde un enlace: rellena salida y destino y planifica */
    fun viajeDesdeEnlace(o: Punto, nombreO: String, d: Punto, nombreD: String) {
        pestana = Pestana.VIAJE
        salida.texto = nombreO.ifBlank { "%.4f, %.4f".format(java.util.Locale.US, o.lat, o.lng) }
        salida.nombre = salida.texto; salida.punto = o
        destino.texto = nombreD.ifBlank { "%.4f, %.4f".format(java.util.Locale.US, d.lat, d.lng) }
        destino.nombre = destino.texto; destino.punto = d
        planificar()
    }

    fun planificar() {
        val cons = Ministerio.num(consumo)
        val dep = Ministerio.num(deposito)
        cerrarSugerencias()
        if (cons == null || cons < 2 || cons > 40) {
            campoConError = "cons"; estadoViaje = Estado.Aviso(Texto(R.string.err_consumo)); return
        }
        if (dep == null || dep < 15 || dep > 200) {
            campoConError = "dep"; estadoViaje = Estado.Aviso(Texto(R.string.err_deposito)); return
        }
        campoConError = null
        ajustes.consumo = consumo.trim(); ajustes.deposito = deposito.trim()
        val c = combustibleViaje
        val coche = Coche(cons, dep, nivel, reserva)
        val desv = desvio
        trabajoViaje?.cancel()
        estadoViaje = Estado.Cargando(Texto(R.string.cargando_lugares))
        trabajoViaje = viewModelScope.launch {
            val o = salida.punto ?: CartoCiudad.primera(salida.texto)?.also { (p, l) ->
                salida.punto = p; salida.nombre = l.nombreCorto
            }?.first
            if (o == null) {
                campoConError = "o"; estadoViaje = Estado.Aviso(Texto(R.string.err_salida)); return@launch
            }
            val d = destino.punto ?: CartoCiudad.primera(destino.texto)?.also { (p, l) ->
                destino.punto = p; destino.nombre = l.nombreCorto
            }?.first
            if (d == null) {
                campoConError = "d"; estadoViaje = Estado.Aviso(Texto(R.string.err_destino)); return@launch
            }
            estadoViaje = Estado.Cargando(Texto(R.string.calculando_ruta))
            val ruta = try {
                Osrm.ruta(o, d)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                estadoViaje = Estado.Aviso(Texto(R.string.err_ruta, error = true)); return@launch
            }
            val pts = ruta.puntos
            val acc = withContext(Dispatchers.Default) { Planificador.acumulada(pts) }
            val total = acc.lastOrNull()?.takeIf { it > 0 } ?: ruta.km

            estadoViaje = Estado.Cargando(Texto(R.string.buscando_provincias))
            val muestras = Planificador.muestras(pts, acc)
            val provs = Ministerio.provinciasValidas(enParalelo(muestras, 6) { CartoCiudad.provincia(it) })
            if (provs.isEmpty()) {
                estadoViaje = Estado.Aviso(Texto(R.string.ruta_fuera)); return@launch
            }
            estadoViaje = Estado.Cargando(Texto(R.string.leyendo_precios))
            val listas = try {
                enParalelo(provs, 4) { Ministerio.estaciones(it, c) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                estadoViaje = Estado.Aviso(Texto(R.string.err_ministerio, error = true)); return@launch
            }
            val junto = withContext(Dispatchers.Default) {
                Planificador.juntoARuta(pts, acc, listas.flatMap { it.estaciones }, desv.toDouble())
            }
            val nO = salida.nombre.ifBlank { salida.texto }
            val nD = destino.nombre.ifBlank { destino.texto }
            if (junto.isEmpty()) {
                rutaMapa = RutaMapa(pts, o, d, emptyList()); encuadre++
                estadoViaje = Estado.Aviso(Texto(R.string.sin_gasolineras_ruta, listOf(Res(c.enFrase), desv)))
                return@launch
            }
            val plan = withContext(Dispatchers.Default) { Planificador.planificar(junto, total, coche) }
            if (plan == null) {
                rutaMapa = RutaMapa(pts, o, d, emptyList()); encuadre++
                estadoViaje = Estado.Aviso(Texto(R.string.ruta_imposible))
                return@launch
            }
            val v = Viaje(
                o, d, nO, nD, c, ruta, total, junto, plan,
                media = junto.map { it.e.precio }.average(),
                fecha = Formato.masReciente(listas.map { it.fecha }),
                desvioKm = desv, consumo = cons,
            )
            seleccion = null
            rutaMapa = RutaMapa(pts, o, d, plan.paradas.map { it.j })
            estadoViaje = Estado.Listo(v)
            encuadre++
        }
    }

    private suspend fun <T, R> enParalelo(items: List<T>, n: Int, fn: suspend (T) -> R): List<R> = coroutineScope {
        val sem = Semaphore(n)
        items.map { async { sem.withPermit { fn(it) } } }.awaitAll()
    }
}

data class VistaCerca(
    val lista: List<es.dashcams.gasolineras.logica.Cercana>,
    val restringidas: List<es.dashcams.gasolineras.logica.Cercana>,
    val quedan: Int,
) {
    /** Todo lo que sale en la lista y en el mapa, en el mismo orden (los índices coinciden) */
    val todas get() = lista + restringidas
}
