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
import es.dashcams.gasolineras.datos.Almacen
import es.dashcams.gasolineras.datos.AvisoPrecio
import es.dashcams.gasolineras.datos.Estacion
import es.dashcams.gasolineras.datos.Favorita
import es.dashcams.gasolineras.datos.Ficha
import es.dashcams.gasolineras.datos.PuntoRecarga
import es.dashcams.gasolineras.datos.Recarga
import es.dashcams.gasolineras.datos.Repostaje
import es.dashcams.gasolineras.logica.Cercana
import es.dashcams.gasolineras.logica.Horario
import es.dashcams.gasolineras.logica.Marcas
import es.dashcams.gasolineras.logica.Tendencia
import kotlin.math.roundToInt
import es.dashcams.gasolineras.datos.CartoCiudad
import es.dashcams.gasolineras.datos.CocheGuardado
import es.dashcams.gasolineras.datos.Garaje
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.datos.Evitar
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.ListaPrecios
import es.dashcams.gasolineras.datos.Lugar
import es.dashcams.gasolineras.datos.Compartido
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

enum class Pestana { CERCA, VIAJE, CALCULAR }
enum class ModoCalculo { RUTA, KM }

/** De dónde sale el precio de la calculadora */
enum class FuentePrecio { RUTA, MANUAL, ULTIMO }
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
    val evitar: Set<Evitar> = emptySet(),
    /** true si no se pudo calcular la ruta evitando lo pedido y se usó la normal */
    val evitarFallo: Boolean = false,
) {
    val mejor get() = junto.minBy { it.e.precio }
    val necesita get() = totalKm * consumo / 100
    val ahorro get() = plan.litros * media - plan.coste
}

/** Resultado de la calculadora */
data class CalculoViaje(
    /** Nombres de salida y destino (vacíos si se calculó por kilómetros) */
    val nombreO: String,
    val nombreD: String,
    val kmIda: Double,
    val segundos: Double?,
    val idaYVuelta: Boolean,
    val personas: Int,
    val combustible: Combustible,
    val consumo: Double,
    val precio: Double,
    val fuente: FuentePrecio,
    val gasto: es.dashcams.gasolineras.logica.Gasto,
    /** Si se repostara en la más barata de la ruta */
    val precioMin: Double? = null,
    val gastoMin: es.dashcams.gasolineras.logica.Gasto? = null,
    val nGasolineras: Int = 0,
    val fecha: String = "",
    val evitar: Set<Evitar> = emptySet(),
    val evitarFallo: Boolean = false,
)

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
    private val garaje = Garaje(app)

    // ---------------- ajustes y coches ----------------
    var ajustesAbiertos by mutableStateOf(false)

    /** Tarjetas de Dashcams España: se pueden ocultar 30 días */
    var promoVisible by mutableStateOf(System.currentTimeMillis() >= ajustes.promoOcultaHasta)
        private set

    fun ocultarPromo() {
        ajustes.promoOcultaHasta = System.currentTimeMillis() + 30L * 24 * 3600 * 1000
        promoVisible = false
    }
    /** Coche que se está editando (null = editor cerrado) */
    var editandoCoche by mutableStateOf<CocheGuardado?>(null)
    var coches by mutableStateOf(garaje.leer())
        private set
    var cocheActivo by mutableStateOf(garaje.activo?.let { id -> coches.firstOrNull { it.id == id } } ?: coches.firstOrNull())
        private set
    var tema by mutableStateOf(ajustes.tema)
        private set

    /** Qué evitar en las rutas del viaje y la calculadora */
    var evitar by mutableStateOf<Set<Evitar>>(ajustes.evitar)
        private set

    /** Formularios plegados tras un resultado, para dejar ver el mapa */
    var plegadoCerca by mutableStateOf(false)
    var plegadoViaje by mutableStateOf(false)
    var plegadoCalculo by mutableStateOf(false)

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
    var reserva by mutableStateOf(ajustes.reserva)
    var desvio by mutableIntStateOf(ajustes.desvioKm)
    var estadoViaje by mutableStateOf<Estado<Viaje>>(Estado.Inicio)
        private set
    var rutaMapa by mutableStateOf<RutaMapa?>(null)
        private set
    var campoConError by mutableStateOf<String?>(null)
        private set

    // ---------------- calculadora (comparte salida, destino y coche con el viaje) ----------------
    var modoCalculo by mutableStateOf(ModoCalculo.RUTA)
    var kmManual by mutableStateOf("")
    var idaYVuelta by mutableStateOf(false)
    var personas by mutableIntStateOf(1)
    /** Vacío = precio medio de la ruta */
    var precioManual by mutableStateOf("")
    var estadoCalculo by mutableStateOf<Estado<CalculoViaje>>(Estado.Inicio)
        private set
    var rutaCalculo by mutableStateOf<RutaMapa?>(null)
        private set

    private var trabajoCerca: Job? = null
    private var trabajoViaje: Job? = null
    private var trabajoCalculo: Job? = null

    // ---------------- favoritas, filtros, histórico, ficha, repostajes y avisos ----------------
    private val almacen = Almacen(app)

    var favoritas by mutableStateOf(almacen.favoritas())
        private set
    /** Precio de cada favorita para el combustible elegido */
    var preciosFavoritas by mutableStateOf<Map<String, Double>>(emptyMap())
        private set

    var soloAbiertas by mutableStateOf(false)
    var soloLowCost by mutableStateOf(false)
    var ocultarRestringidas by mutableStateOf(false)
    var marcasFiltro by mutableStateOf<Set<String>>(emptySet())

    /** Datos extra de la última búsqueda */
    var mediaProvincia by mutableStateOf<Double?>(null)
        private set
    var mediaEspana by mutableStateOf<Double?>(null)
        private set
    var tendenciaSemana by mutableStateOf<Double?>(null)
        private set
    var diaBarato by mutableStateOf<Int?>(null)
        private set
    /** true si [diaBarato] sale del histórico común del servidor (y no solo de lo que ha visto este móvil) */
    var diaBaratoComun by mutableStateOf(false)
        private set
    /** Precio medio de la provincia en los últimos días, del histórico común */
    var serieProvincia by mutableStateOf<List<Pair<Int, Double>>>(emptyList())
        private set
    var sinConexion by mutableStateOf(false)
        private set
    var estadoRecarga by mutableStateOf<Estado<List<PuntoRecarga>>>(Estado.Inicio)
        private set

    /** Abre la ficha de la más barata al terminar la búsqueda (enlaces) */
    var abrirPrimeraFicha = false

    var fichaAbierta by mutableStateOf<Estacion?>(null)
        private set
    var estadoFicha by mutableStateOf<Estado<Ficha>>(Estado.Inicio)
        private set

    var repostajes by mutableStateOf(almacen.repostajes())
        private set
    var repostajesAbiertos by mutableStateOf(false)
    var editandoRepostaje by mutableStateOf<Repostaje?>(null)

    var avisos by mutableStateOf(almacen.avisos())
        private set
    var editandoAviso by mutableStateOf<AvisoPrecio?>(null)
    /** La pantalla pide permiso de notificaciones cuando esto sube */
    var pedirPermisoAvisos by mutableIntStateOf(0)
        private set

    init {
        // Con un coche guardado, sus datos rellenan el viaje y la calculadora
        cocheActivo?.let { aplicarCoche(it) }
        cargarPreciosFavoritas()
    }

    // ---------- favoritas ----------

    fun esFavorita(id: String) = favoritas.any { it.id == id }

    fun cambiarFavorita(e: Estacion) {
        favoritas = if (esFavorita(e.id)) favoritas.filter { it.id != e.id } else favoritas + Favorita.de(e)
        almacen.guardarFavoritas(favoritas)
        if (esFavorita(e.id)) preciosFavoritas = preciosFavoritas + (e.id to e.precio)
        actualizarFondo()
    }

    private var trabajoFav: Job? = null

    /** Precio de hoy de cada favorita (por provincia, con el combustible elegido) */
    fun cargarPreciosFavoritas() {
        val c = combustible
        if (favoritas.isEmpty() || c.esElectrico) {
            preciosFavoritas = emptyMap(); return
        }
        trabajoFav?.cancel()
        trabajoFav = viewModelScope.launch {
            val porProv = favoritas.filter { it.provincia.isNotBlank() }.groupBy { it.provincia }
            val m = HashMap<String, Double>()
            val hoy = Tendencia.dia()
            for ((prov, fs) in porProv) {
                val l = try {
                    Ministerio.estaciones(prov, c)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    continue
                }
                val ids = fs.map { it.id }.toSet()
                l.estaciones.filter { it.id in ids }.forEach {
                    m[it.id] = it.precio
                    almacen.anotar(Almacen.claveEstacion(it.id, c), hoy, it.precio)
                }
            }
            preciosFavoritas = m
        }
    }

    // ---------- filtros ----------

    /** Las marcas más repetidas en los resultados, para el filtro */
    fun marcasDe(r: ResultadoCerca): List<String> =
        r.todas.groupingBy { Marcas.de(it.e.rotulo) }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
            .filter { it.isNotBlank() }.take(14)

    private fun pasaFiltros(c: Cercana): Boolean {
        if (soloAbiertas && Horario.abiertaAhora(c.e.horario) == false) return false
        if (soloLowCost && !Marcas.esLowCost(c.e.rotulo)) return false
        if (marcasFiltro.isNotEmpty() && Marcas.de(c.e.rotulo) !in marcasFiltro) return false
        return true
    }

    val hayFiltros get() = soloAbiertas || soloLowCost || ocultarRestringidas || marcasFiltro.isNotEmpty()

    fun quitarFiltros() {
        soloAbiertas = false; soloLowCost = false; ocultarRestringidas = false; marcasFiltro = emptySet(); cuantas = 15
    }

    // ---------- ficha ----------

    fun abrirFicha(e: Estacion) {
        fichaAbierta = e
        estadoFicha = Estado.Cargando(Texto(R.string.ficha_cargando))
        viewModelScope.launch {
            estadoFicha = try {
                Ministerio.ficha(e)?.let { Estado.Listo(it) } ?: Estado.Aviso(Texto(R.string.ficha_sin_datos))
            } catch (ex: Exception) {
                if (ex is kotlinx.coroutines.CancellationException) throw ex
                Estado.Aviso(Texto(R.string.ficha_sin_datos))
            }
        }
    }

    fun cerrarFicha() {
        fichaAbierta = null; estadoFicha = Estado.Inicio
    }

    /** Histórico guardado del precio de una gasolinera con el combustible elegido */
    fun historicoEstacion(id: String) = almacen.serie(Almacen.claveEstacion(id, combustible))

    // ---------- repostajes ----------

    fun repostajesDe(v: CocheGuardado?) = repostajes.filter { it.vehiculo == v?.id }.sortedByDescending { it.fecha }

    fun nuevoRepostaje(desde: Estacion? = null) {
        val v = cocheActivo
        if (v == null) {
            nuevoCoche(); return
        }
        val ultimo = repostajesDe(v).firstOrNull()
        editandoRepostaje = Repostaje(
            vehiculo = v.id, fecha = System.currentTimeMillis(),
            litros = 0.0, euros = 0.0, km = null, lleno = true,
            gasolinera = desde?.let { Formato.titulo(it.rotulo) + ", " + it.municipio } ?: ultimo?.gasolinera.orEmpty(),
        )
        precioRepostaje = desde?.precio
    }

    /** Precio por litro para rellenar el editor (si se abre desde una gasolinera) */
    var precioRepostaje by mutableStateOf<Double?>(null)
        private set

    fun guardarRepostaje(r: Repostaje) {
        val l = repostajes.toMutableList()
        val i = l.indexOfFirst { it.id == r.id }
        if (i >= 0) l[i] = r else l += r
        repostajes = l; almacen.guardarRepostajes(l)
        editandoRepostaje = null
    }

    fun borrarRepostaje(r: Repostaje) {
        repostajes = repostajes.filter { it.id != r.id }; almacen.guardarRepostajes(repostajes)
    }

    /** Pone el consumo real medido en el vehículo */
    fun usarConsumoReal(v: CocheGuardado, consumoReal: Double) {
        guardarCoche(v.copy(consumo = (consumoReal * 10).roundToInt() / 10.0))
    }

    // ---------- avisos de precio ----------

    fun nuevoAviso() {
        val p = puntoCerca
        val r = (estadoCerca as? Estado.Listo<ResultadoCerca>)?.datos
        val min = r?.mejor?.e?.precio
        editandoAviso = AvisoPrecio(
            combustible = if (combustible.esElectrico) Combustible.G95 else combustible,
            lat = p?.lat ?: 0.0, lng = p?.lng ?: 0.0,
            lugar = lugarCerca.ifBlank { "" },
            radioKm = radioKm,
            precioMax = min?.let { kotlin.math.floor(it * 100 - 1) / 100 } ?: 0.0,
            provincias = emptyList(),
        )
    }

    /** Aviso para una gasolinera concreta (y las de su alrededor, 1 km) */
    fun nuevoAvisoAqui(e: Estacion) {
        editandoAviso = AvisoPrecio(
            combustible = if (combustible.esElectrico) Combustible.G95 else combustible,
            lat = e.lat, lng = e.lng, lugar = Formato.titulo(e.rotulo) + ", " + e.municipio, radioKm = 1,
            precioMax = kotlin.math.floor(e.precio * 100 - 1) / 100, provincias = listOfNotNull(e.provincia.takeIf { it.isNotBlank() }),
        )
    }

    fun guardarAviso(a: AvisoPrecio) {
        editandoAviso = null
        viewModelScope.launch {
            val provs = Ministerio.provinciasValidas(enParalelo(Geo.circulo(a.punto, a.radioKm.toDouble()), 9) { CartoCiudad.provincia(it) })
            val nuevo = a.copy(provincias = provs.ifEmpty { a.provincias }, ultimoDia = 0, ultimoPrecio = 0.0)
            val l = avisos.toMutableList()
            val i = l.indexOfFirst { it.id == a.id }
            if (i >= 0) l[i] = nuevo else l += nuevo
            avisos = l; almacen.guardarAvisos(l)
            pedirPermisoAvisos++
            es.dashcams.gasolineras.fondo.Vigilante.programar(getApplication())
        }
    }

    fun borrarAviso(a: AvisoPrecio) {
        avisos = avisos.filter { it.id != a.id }; almacen.guardarAvisos(avisos)
    }

    fun cambiarAvisoActivo(a: AvisoPrecio) {
        avisos = avisos.map { if (it.id == a.id) it.copy(activo = !it.activo) else it }; almacen.guardarAvisos(avisos)
    }

    /** Guarda la zona para el widget y Android Auto, y actualiza el widget */
    private fun actualizarFondo() {
        viewModelScope.launch {
            runCatching { es.dashcams.gasolineras.fondo.WidgetDatos.actualizarWidget(getApplication()) }
        }
    }

    private fun aplicarCoche(c: CocheGuardado) {
        combustibleViaje = c.combustible
        consumo = Formato.numMax(c.consumo, 2).replace(".", "")
        deposito = Formato.numMax(c.deposito, 1).replace(".", "")
    }

    fun elegirCoche(c: CocheGuardado?) {
        cocheActivo = c
        garaje.activo = c?.id
        c?.let { aplicarCoche(it) }
    }

    fun nuevoCoche() {
        editandoCoche = CocheGuardado(
            combustible = combustibleViaje,
            consumo = Ministerio.num(consumo)?.takeIf { it in 2.0..40.0 } ?: 6.5,
            deposito = Ministerio.num(deposito)?.takeIf { it in 15.0..200.0 } ?: 50.0,
        )
    }

    fun guardarCoche(c: CocheGuardado) {
        val lista = coches.toMutableList()
        val i = lista.indexOfFirst { it.id == c.id }
        if (i >= 0) lista[i] = c else lista += c
        coches = lista
        garaje.guardar(lista)
        editandoCoche = null
        // El coche nuevo (o el que se edita si es el activo) pasa a ser el de los cálculos
        if (i < 0 || cocheActivo?.id == c.id || cocheActivo == null) elegirCoche(c)
    }

    fun borrarCoche(c: CocheGuardado) {
        coches = coches.filter { it.id != c.id }
        garaje.guardar(coches)
        if (cocheActivo?.id == c.id) elegirCoche(coches.firstOrNull())
    }

    /** Activa o quita una cosa a evitar */
    fun cambiarEvitar(e: Evitar) {
        evitar = if (e in evitar) evitar - e else evitar + e
        ajustes.evitar = evitar
    }

    /** Ruta evitando lo pedido (Valhalla); si no se puede, la normal de OSRM (y lo dice) */
    private suspend fun rutaEvitando(o: Punto, d: Punto, ev: Set<Evitar>): Pair<Ruta, Boolean> {
        if (ev.isEmpty()) return Osrm.ruta(o, d) to false
        return try {
            es.dashcams.gasolineras.datos.Valhalla.ruta(o, d, ev).also { require(it.puntos.size > 1) } to false
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Osrm.ruta(o, d) to true
        }
    }

    fun elegirTema(t: Ajustes.Tema) {
        tema = t; ajustes.tema = t
    }

    fun elegirSatelite(sat: Boolean) {
        if (satelite != sat) cambiarSatelite()
    }

    fun elegirReserva(r: Double) {
        reserva = r; ajustes.reserva = r
    }

    fun elegirDesvio(km: Int) {
        desvio = km; ajustes.desvioKm = km
    }

    /** Borra coches, preferencias y la caché de precios */
    fun borrarDatos() {
        ajustes.borrarTodo(); garaje.borrarTodo()
        coches = emptyList(); cocheActivo = null
        tema = Ajustes.Tema.SISTEMA
        satelite = false
        combustible = Combustible.G95; combustibleViaje = Combustible.G95
        radioKm = 10; reserva = 0.25; desvio = 2; evitar = emptySet()
        consumo = "6,5"; deposito = "50"
        almacen.borrarTodo()
        favoritas = emptyList(); preciosFavoritas = emptyMap(); repostajes = emptyList(); avisos = emptyList()
    }

    fun cambiarSatelite() {
        satelite = !satelite; ajustes.satelite = satelite
    }

    /** El combustible es el mismo en las dos pestañas (el viaje no tiene GNC ni AdBlue) */
    fun elegirCombustible(c: Combustible) {
        val antes = combustible
        combustible = c; ajustes.combustibleCerca = c
        if (antes != c) cargarPreciosFavoritas()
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
        plegadoCerca = false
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
        ajustes.ultimoPunto = p
        if (c.esElectrico) {
            estadoCerca = Estado.Inicio
            estadoRecarga = Estado.Cargando(Texto(R.string.buscando_recarga))
            trabajoCerca = viewModelScope.launch {
                estadoRecarga = try {
                    val l = Recarga.cerca(p, km)
                    if (l.isEmpty()) Estado.Aviso(Texto(R.string.sin_recarga, listOf(km))) else Estado.Listo(l)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    Estado.Aviso(Texto(R.string.err_recarga, error = true))
                }
                plegadoCerca = estadoRecarga is Estado.Listo<*>
                encuadre++
            }
            return
        }
        estadoRecarga = Estado.Inicio
        estadoCerca = Estado.Cargando(Texto(R.string.buscando))
        trabajoCerca = viewModelScope.launch {
            val provs = try {
                Ministerio.provinciasValidas(enParalelo(Geo.circulo(p, km.toDouble()), 9) { CartoCiudad.provincia(it) })
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                emptyList()
            }
            if (provs.isEmpty()) {
                plegadoCerca = false; estadoCerca = Estado.Aviso(Texto(R.string.err_provincia, error = true)); encuadre++; return@launch
            }
            val listas: List<ListaPrecios> = try {
                enParalelo(provs, 4) { Ministerio.estaciones(it, c) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                plegadoCerca = false; estadoCerca = Estado.Aviso(Texto(R.string.err_ministerio, error = true)); return@launch
            }
            val res = withContext(Dispatchers.Default) { Cerca.calcular(p, km, listas) }
            // Media de la provincia del punto (la primera lista es la suya) e histórico
            val hoy = Tendencia.dia()
            sinConexion = listas.any { it.sinConexion }
            mediaProvincia = listas.firstOrNull()?.estaciones?.filter { it.publica }?.map { it.precio }?.takeIf { it.isNotEmpty() }?.average()
            tendenciaSemana = null; diaBarato = null; diaBaratoComun = false; serieProvincia = emptyList()
            mediaProvincia?.let { m ->
                val clave = Almacen.claveProvincia(provs.first(), c)
                if (!sinConexion) almacen.anotar(clave, hoy, m)
                val serie = almacen.serie(clave)
                tendenciaSemana = Tendencia.semana(serie, hoy)
                diaBarato = Tendencia.diaMasBarato(serie)
            }
            val favIds = favoritas.map { it.id }.toSet()
            res.todas.filter { it.e.id in favIds }.forEach { almacen.anotar(Almacen.claveEstacion(it.e.id, c), hoy, it.e.precio) }
            mediaEspana = null
            // Histórico común del servidor (misma tendencia para todos); si no responde, se queda lo de este móvil.
            // Va dentro de la búsqueda: si se hace otra, se cancela.
            launch {
                val s = Compartido.series(c, provs.first())
                if (s != null && s.provincia.size >= 2) {
                    Tendencia.semanaDesdeUltimo(s.provincia, hoy)?.let { tendenciaSemana = it }
                    Tendencia.diaMasBarato(s.provincia)?.let { diaBarato = it; diaBaratoComun = true }
                    serieProvincia = s.provincia.takeLast(90)
                }
                val esp = s?.espana?.lastOrNull()?.takeIf { Tendencia.diasEntre(it.first, hoy) in 0..1 }?.second
                mediaEspana = esp ?: Ministerio.mediaEspana(c)
            }
            es.dashcams.gasolineras.fondo.WidgetDatos.guardarZona(getApplication(), p, lugar, km, c)
            estadoCerca = if (res.todas.isEmpty()) {
                Estado.Aviso(
                    if (lugar.isNotEmpty()) Texto(R.string.sin_resultados_lugar, listOf(Res(c.enFrase), km, lugar))
                    else Texto(R.string.sin_resultados, listOf(Res(c.enFrase), km))
                )
            } else Estado.Listo(res)
            plegadoCerca = res.todas.isNotEmpty()
            res.media?.let { ajustes.ultimoPrecio = c to it }
            encuadre++
            actualizarFondo()
            if (abrirPrimeraFicha) {
                abrirPrimeraFicha = false
                res.mejor?.let { abrirFicha(it.e) }
            }
        }
    }

    /** Gasolineras de la lista que se ven ahora (y en el mapa) */
    fun visibles(r: ResultadoCerca): VistaCerca {
        val pub = r.publicas.filter { pasaFiltros(it) }
        val lista = if (orden == Orden.PRECIO) pub else pub.sortedBy { it.km }
        val vis = lista.take(cuantas)
        val quedan = lista.size - vis.size
        val restr = if (quedan > 0 || ocultarRestringidas) emptyList() else r.restringidas.filter { pasaFiltros(it) }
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
                else avisoTrayecto(Texto(R.string.no_situar))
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
                plegadoCerca = false; estadoCerca = Estado.Aviso(Texto(R.string.no_situar)); return@launch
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
                salida.texto = ""; avisoTrayecto(Texto(R.string.fuera_espana_corto))
            } else {
                salida.texto = nombre; salida.nombre = nombre; salida.punto = r.p
            }
            else -> {
                salida.texto = ""; avisoTrayecto(textoUbicacion(r))
            }
        }
    }

    /** Viaje abierto desde un enlace: rellena salida y destino y planifica */
    fun viajeDesdeEnlace(o: Punto, nombreO: String, d: Punto, nombreD: String, calculadora: Boolean = false) {
        pestana = if (calculadora) Pestana.CALCULAR else Pestana.VIAJE
        ajustesAbiertos = false
        salida.texto = nombreO.ifBlank { "%.4f, %.4f".format(java.util.Locale.US, o.lat, o.lng) }
        salida.nombre = salida.texto; salida.punto = o
        destino.texto = nombreD.ifBlank { "%.4f, %.4f".format(java.util.Locale.US, d.lat, d.lng) }
        destino.nombre = destino.texto; destino.punto = d
        if (calculadora) {
            modoCalculo = ModoCalculo.RUTA; calcular()
        } else planificar()
    }

    private fun avisoTrayecto(t: Texto) {
        if (pestana == Pestana.CALCULAR) {
            plegadoCalculo = false; estadoCalculo = Estado.Aviso(t)
        } else {
            plegadoViaje = false; estadoViaje = Estado.Aviso(t)
        }
    }

    /** Salida y destino: lo elegido en la lista o, si no, la primera sugerencia */
    private suspend fun lugares(error: (Texto) -> Unit): Pair<Punto, Punto>? {
        val o = salida.punto ?: CartoCiudad.primera(salida.texto)?.also { (p, l) ->
            salida.punto = p; salida.nombre = l.nombreCorto
        }?.first
        if (o == null) {
            campoConError = "o"; error(Texto(R.string.err_salida)); return null
        }
        val d = destino.punto ?: CartoCiudad.primera(destino.texto)?.also { (p, l) ->
            destino.punto = p; destino.nombre = l.nombreCorto
        }?.first
        if (d == null) {
            campoConError = "d"; error(Texto(R.string.err_destino)); return null
        }
        return o to d
    }

    fun calcular() {
        cerrarSugerencias()
        val cons = Ministerio.num(consumo)
        if (cons == null || cons < 2 || cons > 40) {
            campoConError = "cons"; plegadoCalculo = false; estadoCalculo = Estado.Aviso(Texto(R.string.err_consumo)); return
        }
        val manual = precioManual.trim().takeIf { it.isNotEmpty() }?.let { Ministerio.num(it) ?: -1.0 }
        val elec = combustibleViaje.esElectrico
        if (elec && manual == null) {
            campoConError = "precio"; plegadoCalculo = false; estadoCalculo = Estado.Aviso(Texto(R.string.err_precio_kwh)); return
        }
        if (manual != null && (manual < (if (elec) 0.01 else 0.3) || manual > 5)) {
            campoConError = "precio"; plegadoCalculo = false; estadoCalculo = Estado.Aviso(Texto(R.string.err_precio)); return
        }
        campoConError = null
        ajustes.consumo = consumo.trim()
        val c = combustibleViaje
        val ida = idaYVuelta
        val n = personas
        trabajoCalculo?.cancel()
        val ev = evitar

        if (modoCalculo == ModoCalculo.KM) {
            val km = Ministerio.num(kmManual)
            if (km == null || km <= 0 || km > 5000) {
                campoConError = "km"; plegadoCalculo = false; estadoCalculo = Estado.Aviso(Texto(R.string.err_km)); return
            }
            val ultimo = ajustes.ultimoPrecio?.takeIf { it.first == c }?.second
            val precio = manual ?: ultimo
            if (precio == null) {
                campoConError = "precio"; plegadoCalculo = false; estadoCalculo = Estado.Aviso(Texto(R.string.err_precio_km)); return
            }
            rutaCalculo = null
            estadoCalculo = Estado.Listo(
                CalculoViaje(
                    "", "", km, null, ida, n, c, cons, precio,
                    if (manual != null) FuentePrecio.MANUAL else FuentePrecio.ULTIMO,
                    es.dashcams.gasolineras.logica.Calculadora.calcular(km, cons, precio, ida, n),
                )
            )
            plegadoCalculo = true
            return
        }

        estadoCalculo = Estado.Cargando(Texto(R.string.cargando_lugares))
        trabajoCalculo = viewModelScope.launch {
            val (o, d) = lugares { plegadoCalculo = false; estadoCalculo = Estado.Aviso(it) } ?: return@launch
            estadoCalculo = Estado.Cargando(Texto(R.string.calculando_ruta))
            val (ruta, evFallo) = try {
                rutaEvitando(o, d, ev)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                plegadoCalculo = false; estadoCalculo = Estado.Aviso(Texto(R.string.err_ruta, error = true)); return@launch
            }
            val pts = ruta.puntos
            val acc = withContext(Dispatchers.Default) { Planificador.acumulada(pts) }
            val total = acc.lastOrNull()?.takeIf { it > 0 } ?: ruta.km
            rutaCalculo = RutaMapa(pts, o, d, emptyList()); encuadre++
            val nO = salida.nombre.ifBlank { salida.texto }
            val nD = destino.nombre.ifBlank { destino.texto }
            fun listo(precio: Double, fuente: FuentePrecio, min: Double? = null, nGas: Int = 0, fecha: String = "") {
                estadoCalculo = Estado.Listo(
                    CalculoViaje(
                        nO, nD, total, ruta.segundos, ida, n, c, cons, precio, fuente,
                        es.dashcams.gasolineras.logica.Calculadora.calcular(total, cons, precio, ida, n),
                        min, min?.let { es.dashcams.gasolineras.logica.Calculadora.calcular(total, cons, it, ida, n) },
                        nGas, fecha, ev, evFallo,
                    )
                )
                plegadoCalculo = true
            }
            if (manual != null) {
                listo(manual, FuentePrecio.MANUAL); return@launch
            }
            estadoCalculo = Estado.Cargando(Texto(R.string.leyendo_precios))
            val provs = Ministerio.provinciasValidas(enParalelo(Planificador.muestras(pts, acc), 6) { CartoCiudad.provincia(it) })
            val listas = try {
                if (provs.isEmpty()) emptyList() else enParalelo(provs, 4) { Ministerio.estaciones(it, c) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                emptyList()
            }
            val junto = withContext(Dispatchers.Default) {
                Planificador.juntoARuta(pts, acc, listas.flatMap { it.estaciones }, 2.0)
            }
            val pr = es.dashcams.gasolineras.logica.Calculadora.precios(junto)
            if (pr != null) {
                ajustes.ultimoPrecio = c to pr.first
                listo(pr.first, FuentePrecio.RUTA, pr.second, junto.size, Formato.masReciente(listas.map { it.fecha }))
                return@launch
            }
            // Sin precios de la ruta: el último visto de ese combustible, si lo hay
            val ultimo = ajustes.ultimoPrecio?.takeIf { it.first == c }?.second
            if (ultimo != null) listo(ultimo, FuentePrecio.ULTIMO)
            else {
                campoConError = "precio"
                plegadoCalculo = false; estadoCalculo = Estado.Aviso(Texto(if (listas.isEmpty()) R.string.err_ministerio_precio else R.string.err_precio_km, error = listas.isEmpty()))
            }
        }
    }

    fun planificar() {
        if (combustibleViaje.esElectrico) {
            plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.viaje_electrico)); return
        }
        val cons = Ministerio.num(consumo)
        val dep = Ministerio.num(deposito)
        cerrarSugerencias()
        if (cons == null || cons < 2 || cons > 40) {
            campoConError = "cons"; plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.err_consumo)); return
        }
        if (dep == null || dep < 15 || dep > 200) {
            campoConError = "dep"; plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.err_deposito)); return
        }
        campoConError = null
        ajustes.consumo = consumo.trim(); ajustes.deposito = deposito.trim()
        ajustes.reserva = reserva; ajustes.desvioKm = desvio
        val c = combustibleViaje
        val coche = Coche(cons, dep, nivel, reserva)
        val desv = desvio
        val ev = evitar
        trabajoViaje?.cancel()
        estadoViaje = Estado.Cargando(Texto(R.string.cargando_lugares))
        trabajoViaje = viewModelScope.launch {
            val (o, d) = lugares { plegadoViaje = false; estadoViaje = Estado.Aviso(it) } ?: return@launch
            estadoViaje = Estado.Cargando(Texto(R.string.calculando_ruta))
            val (ruta, evFallo) = try {
                rutaEvitando(o, d, ev)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.err_ruta, error = true)); return@launch
            }
            val pts = ruta.puntos
            val acc = withContext(Dispatchers.Default) { Planificador.acumulada(pts) }
            val total = acc.lastOrNull()?.takeIf { it > 0 } ?: ruta.km

            estadoViaje = Estado.Cargando(Texto(R.string.buscando_provincias))
            val muestras = Planificador.muestras(pts, acc)
            val provs = Ministerio.provinciasValidas(enParalelo(muestras, 6) { CartoCiudad.provincia(it) })
            if (provs.isEmpty()) {
                plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.ruta_fuera)); return@launch
            }
            estadoViaje = Estado.Cargando(Texto(R.string.leyendo_precios))
            val listas = try {
                enParalelo(provs, 4) { Ministerio.estaciones(it, c) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.err_ministerio, error = true)); return@launch
            }
            val junto = withContext(Dispatchers.Default) {
                Planificador.juntoARuta(pts, acc, listas.flatMap { it.estaciones }, desv.toDouble())
            }
            val nO = salida.nombre.ifBlank { salida.texto }
            val nD = destino.nombre.ifBlank { destino.texto }
            if (junto.isEmpty()) {
                rutaMapa = RutaMapa(pts, o, d, emptyList()); encuadre++
                plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.sin_gasolineras_ruta, listOf(Res(c.enFrase), desv)))
                return@launch
            }
            val plan = withContext(Dispatchers.Default) { Planificador.planificar(junto, total, coche) }
            if (plan == null) {
                rutaMapa = RutaMapa(pts, o, d, emptyList()); encuadre++
                plegadoViaje = false; estadoViaje = Estado.Aviso(Texto(R.string.ruta_imposible))
                return@launch
            }
            val v = Viaje(
                o, d, nO, nD, c, ruta, total, junto, plan,
                media = junto.map { it.e.precio }.average(),
                fecha = Formato.masReciente(listas.map { it.fecha }),
                desvioKm = desv, consumo = cons, evitar = ev, evitarFallo = evFallo,
            )
            plegadoViaje = true
            seleccion = null
            ajustes.ultimoPrecio = c to v.media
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
