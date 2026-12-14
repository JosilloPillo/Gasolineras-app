@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.dashcams.gasolineras.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.dashcams.gasolineras.BuildConfig
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Ajustes
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.datos.Punto
import es.dashcams.gasolineras.datos.Ubicacion
import es.dashcams.gasolineras.logica.Cercana
import es.dashcams.gasolineras.logica.Exportar
import es.dashcams.gasolineras.logica.Formato
import es.dashcams.gasolineras.logica.Parada
import es.dashcams.gasolineras.logica.ResultadoCerca
import es.dashcams.gasolineras.logica.Tercio
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Lo que la pantalla pide a la actividad: abrir enlaces y compartir */
interface Acciones {
    fun abrir(url: String)
    fun compartirTexto(texto: String)
    fun compartirGpx(nombreArchivo: String, gpx: String)
    /** Idioma de la app en los ajustes de Android (13 o superior) */
    fun abrirIdioma()
}

internal enum class DestinoUbicacion { CERCA, SALIDA }

@Composable
fun Pantalla(vm: GasViewModel, acc: Acciones) {
    val ctx = LocalContext.current
    val sup = LocalSuperficies.current
    val scope = rememberCoroutineScope()
    val hoja = rememberBottomSheetScaffoldState()
    val lista = rememberLazyListState()
    val foco = LocalFocusManager.current

    // ---------- ubicación ----------
    var destinoUbic by remember { mutableStateOf(DestinoUbicacion.CERCA) }
    fun leerUbicacion(d: DestinoUbicacion) {
        scope.launch {
            if (d == DestinoUbicacion.CERCA) vm.cargandoCerca(Texto(R.string.pidiendo_ubicacion))
            else vm.salidaBuscandoUbicacion(ctx.getString(R.string.buscando_tu_ubicacion))
            val r = Ubicacion.leer(ctx)
            if (d == DestinoUbicacion.CERCA) vm.ubicacionCerca(r)
            else vm.salidaDesdeUbicacion(r, ctx.getString(R.string.mi_ubicacion))
        }
    }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) leerUbicacion(destinoUbic)
        else if (destinoUbic == DestinoUbicacion.CERCA) vm.ubicacionCerca(es.dashcams.gasolineras.datos.ResUbicacion.Denegada)
        else vm.salidaDesdeUbicacion(es.dashcams.gasolineras.datos.ResUbicacion.Denegada, "")
    }
    fun pedirUbicacion(d: DestinoUbicacion) {
        foco.clearFocus()
        destinoUbic = d
        if (Ubicacion.tienePermiso(ctx)) leerUbicacion(d) else permiso.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    fun expandir() {
        scope.launch { runCatching { hoja.bottomSheetState.expand() } }
    }

    // ---------- contenido del mapa ----------
    val cerca = vm.estadoCerca
    val vista = (cerca as? Estado.Listo<ResultadoCerca>)?.datos?.let { vm.visibles(it) }
    val recarga = (vm.estadoRecarga as? Estado.Listo<List<es.dashcams.gasolineras.datos.PuntoRecarga>>)?.datos
    val contenido = if (vm.pestana == Pestana.CERCA && vm.combustible.esElectrico) {
        ContenidoMapa(
            busqueda = vm.puntoCerca,
            etiquetas = recarga.orEmpty().mapIndexed { i, p ->
                Etiqueta(p.punto, textoRecarga(p), Tercio.MEDIO, i, p.km)
            },
            seleccion = vm.seleccion,
        )
    } else if (vm.pestana == Pestana.CERCA) {
        val r = (cerca as? Estado.Listo<ResultadoCerca>)?.datos
        ContenidoMapa(
            busqueda = vm.puntoCerca,
            etiquetas = if (r == null || vista == null) emptyList() else vista.todas.mapIndexed { i, c ->
                Etiqueta(c.e.punto, textoEtiqueta(c.e.precio), r.tercio(c), i, c.e.precio)
            },
            seleccion = vm.seleccion,
        )
    } else {
        val rm = if (vm.pestana == Pestana.CALCULAR) vm.rutaCalculo else vm.rutaMapa
        ContenidoMapa(
            ruta = rm?.puntos.orEmpty(),
            salida = rm?.o,
            destino = rm?.d,
            etiquetas = rm?.paradas.orEmpty().mapIndexed { i, j ->
                Etiqueta(j.e.punto, textoEtiqueta(j.e.precio, i + 1), Tercio.BARATO, i, -i.toDouble())
            },
            seleccion = vm.seleccion,
        )
    }

    // Al tocar una etiqueta del mapa, la lista baja hasta su tarjeta
    LaunchedEffect(vm.seleccion, vm.pestana) {
        val i = vm.seleccion ?: return@LaunchedEffect
        // 0 = formulario, 1 = resumen; en «Cerca de mí» las restringidas van tras su título
        val idx = if (vm.pestana == Pestana.CERCA) {
            val v = vista ?: return@LaunchedEffect
            if (i < v.lista.size) 2 + i else 3 + i
        } else 2 + i
        runCatching { lista.animateScrollToItem(idx) }
    }

    // La hoja desplegada del todo se queda por debajo de la barra de estado
    val estadoActual: Estado<*> = when (vm.pestana) {
        Pestana.CERCA -> if (vm.combustible.esElectrico) vm.estadoRecarga else vm.estadoCerca
        Pestana.VIAJE -> vm.estadoViaje
        Pestana.CALCULAR -> vm.estadoCalculo
    }
    // Con resultado: la hoja baja para dejar ver el mapa y la lista vuelve arriba (formulario plegado)
    LaunchedEffect(estadoActual) {
        when (estadoActual) {
            Estado.Inicio -> {}
            is Estado.Listo<*> -> {
                runCatching { lista.scrollToItem(0) }
                runCatching { hoja.bottomSheetState.partialExpand() }
            }
            else -> runCatching { lista.animateScrollToItem(1) }
        }
    }

    androidx.activity.compose.BackHandler(enabled = vm.ajustesAbiertos) { vm.ajustesAbiertos = false }
    androidx.activity.compose.BackHandler(enabled = vm.repostajesAbiertos) { vm.repostajesAbiertos = false }
    androidx.activity.compose.BackHandler(enabled = vm.fichaAbierta != null) { vm.cerrarFicha() }
    // Permiso de notificaciones al crear un aviso (Android 13 o superior)
    val permisoNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(vm.pedirPermisoAvisos) {
        if (vm.pedirPermisoAvisos > 0 && android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) permisoNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Box(Modifier.fillMaxSize()) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(LocalSuperficies.current.cabecera)
            .statusBarsPadding()
    ) {
        val alto = maxHeight
        val peek = alto * 0.46f
        BottomSheetScaffold(
            scaffoldState = hoja,
            sheetPeekHeight = peek,
            sheetContainerColor = sup.fondo,
            sheetContentColor = sup.texto,
            sheetShadowElevation = 8.dp,
            sheetDragHandle = { BottomSheetDefaults.DragHandle(color = sup.suave.copy(alpha = 0.5f)) },
            topBar = { Cabecera() },
            sheetContent = {
                LazyColumn(
                    state = lista,
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp,
                    ),
                ) {
                    when (vm.pestana) {
                        Pestana.CERCA -> contenidoCerca(vm, acc, vista, ::pedirUbicacion, ::expandir)
                        Pestana.VIAJE -> contenidoViaje(vm, acc, ::pedirUbicacion, ::expandir)
                        Pestana.CALCULAR -> contenidoCalculadora(vm, { pedirUbicacion(DestinoUbicacion.SALIDA) }, ::expandir)
                    }
                    item(key = "pie") { Spacer(Modifier.navigationBarsPadding()) }
                }
            },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(alto - padding.calculateTopPadding() - peek + 20.dp)
                ) {
                    Mapa(
                        contenido = contenido,
                        satelite = vm.satelite,
                        encuadre = vm.encuadre,
                        centrar = vm.centrar,
                        onCentrado = { vm.centrado() },
                        onTocarMapa = { p ->
                            foco.clearFocus()
                            vm.cerrarSugerencias()
                            if (vm.pestana == Pestana.CERCA) vm.buscar(p, "")
                        },
                        onTocarEtiqueta = { i -> vm.seleccion = i },
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Mapa / Satélite
                    Row(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(sup.tarjeta)
                            .border(1.dp, sup.borde, RoundedCornerShape(50))
                    ) {
                        listOf(false to R.string.mapa, true to R.string.satelite).forEach { (sat, id) ->
                            val on = vm.satelite == sat
                            Text(
                                stringResource(id),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (on) sup.sobreActivo else sup.texto,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (on) sup.activo else Color.Transparent)
                                    .clickable { if (!on) vm.cambiarSatelite() }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                    // Atribución (obligatoria)
                    Text(
                        (if (vm.satelite) "PNOA © IGN · Precios © MITECO" else "Mapa © IGN · Precios © MITECO") +
                            if (contenido.ruta.isNotEmpty()) " · Ruta © OpenStreetMap" else "",
                        fontSize = 10.sp,
                        color = Color(0xFF1D2730),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 6.dp, bottom = 26.dp)
                            .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }

    if (vm.ajustesAbiertos) PantallaAjustes(vm, acc)
    if (vm.repostajesAbiertos) PantallaRepostajes(vm)
    if (vm.fichaAbierta != null) FichaGasolinera(vm, acc)
    BarraHerramientas(
        vm,
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
    )
    }
    vm.editandoCoche?.let { EditorCoche(it, onGuardar = vm::guardarCoche, onCancelar = { vm.editandoCoche = null }) }
    vm.editandoRepostaje?.let {
        EditorRepostaje(it, vm.precioRepostaje, vm.cocheActivo?.combustible?.unidad ?: "€/l", onGuardar = vm::guardarRepostaje, onCancelar = { vm.editandoRepostaje = null })
    }
    vm.editandoAviso?.let { EditorAviso(it, onGuardar = vm::guardarAviso, onCancelar = { vm.editandoAviso = null }) }
}

@Composable
private fun Cabecera() {
    Row(
        Modifier
            .fillMaxWidth()
            .background(LocalSuperficies.current.cabecera)
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.logo), contentDescription = null, modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(10.dp))
        val t = stringResource(R.string.titulo_1)
        val t2 = stringResource(R.string.titulo_2)
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    append(t); append(" ")
                    withStyle(SpanStyle(color = Marca.Amarillo)) { append(t2) }
                },
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Text(
                stringResource(R.string.de_dashcams), style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
internal fun Nota(texto: String) {
    Text(
        texto, style = MaterialTheme.typography.bodySmall, color = LocalSuperficies.current.suave,
        modifier = Modifier.padding(top = 10.dp),
    )
}

// =====================================================================================
// CERCA DE MÍ
// =====================================================================================

private fun LazyListScope.contenidoCerca(
    vm: GasViewModel,
    acc: Acciones,
    vista: VistaCerca?,
    pedirUbicacion: (DestinoUbicacion) -> Unit,
    expandir: () -> Unit,
) {
    item(key = "cabecera-cerca") {
      Column {
        if (vm.plegadoCerca) PlegadoCerca(vm, expandir) else Column {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Selector(
                    stringResource(R.string.combustible), vm.combustible, Combustible.entries,
                    texto = { stringResource(it.nombre) }, onElegir = vm::elegirCombustible, modifier = Modifier.weight(1.4f),
                )
                Selector(
                    stringResource(R.string.distancia), vm.radioKm, Ajustes.RADIOS,
                    texto = { stringResource(R.string.hasta_km, it) }, onElegir = vm::elegirRadio, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            BotonPrincipal(
                stringResource(R.string.buscar_cerca), onClick = { pedirUbicacion(DestinoUbicacion.CERCA) },
                modifier = Modifier.fillMaxWidth(),
                icono = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
            )
            Spacer(Modifier.height(12.dp))
            CampoLugarUi(
                etiqueta = stringResource(R.string.busca_lugar),
                campo = vm.buscador,
                placeholder = stringResource(R.string.ejemplo_lugar),
                onEscribir = { vm.escribir(vm.buscador, it) },
                onElegir = { vm.elegirLugar(vm.buscador, it) },
                imeBuscar = { vm.buscarTexto() },
                onFoco = expandir,
            )
            Nota(stringResource(R.string.nota_cerca))
        }
        FavoritasFranja(vm)
      }
    }
    if (vm.combustible.esElectrico) {
        item(key = "estado-recarga") {
            Column(Modifier.padding(top = 14.dp)) {
                when (val e = vm.estadoRecarga) {
                    Estado.Inicio -> CajaAviso(stringResource(R.string.inicio_recarga))
                    is Estado.Cargando -> Cargando(e.texto.str())
                    is Estado.Aviso -> CajaAviso(e.texto.str(), e.texto.error)
                    is Estado.Listo -> {
                        Text(
                            LocalContext.current.resources.getQuantityString(R.plurals.recarga_n, e.datos.size, e.datos.size, vm.radioKm),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Nota(stringResource(R.string.recarga_nota))
                    }
                }
            }
        }
        val l = (vm.estadoRecarga as? Estado.Listo<List<es.dashcams.gasolineras.datos.PuntoRecarga>>)?.datos ?: return
        itemsIndexed(l, key = { _, p -> "ev-" + p.id }) { i, p -> TarjetaRecarga(p, i, acc, vm) }
        return
    }
    item(key = "estado-cerca") {
        Column(Modifier.padding(top = 14.dp)) {
            when (val e = vm.estadoCerca) {
                Estado.Inicio -> CajaAviso(stringResource(R.string.inicio_cerca))
                is Estado.Cargando -> Cargando(e.texto.str())
                is Estado.Aviso -> CajaAviso(e.texto.str(), e.texto.error)
                is Estado.Listo -> ResumenCerca(vm, e.datos, acc)
            }
        }
    }
    val r = (vm.estadoCerca as? Estado.Listo<ResultadoCerca>)?.datos ?: return
    val v = vista ?: return
    itemsIndexed(v.lista, key = { _, c -> "c-" + c.e.id }) { i, c ->
        TarjetaCerca(vm, r, c, i, acc)
    }
    if (v.quedan > 0) {
        item(key = "mas") {
            Pildora(
                stringResource(R.string.ver_mas, v.quedan), onClick = vm::verMas,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )
        }
    } else if (v.restringidas.isNotEmpty()) {
        item(key = "sec-restringidas") {
            Text(
                stringResource(R.string.solo_clientes), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
            )
        }
        itemsIndexed(v.restringidas, key = { _, c -> "r-" + c.e.id }) { i, c ->
            TarjetaCerca(vm, r, c, v.lista.size + i, acc)
        }
    }
    item(key = "promo-cerca") { TarjetaDashcams(vm, acc, SitioPromo.CERCA) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResumenCerca(vm: GasViewModel, r: ResultadoCerca, acc: Acciones) {
    val ctx = LocalContext.current
    val res = ctx.resources
    val c = vm.combustible
    val u = c.unidad
    val n = r.todas.size
    val mejor = r.mejor
    val linea = buildString {
        append(res.getString(R.string.resumen_media, res.getString(c.nombre), r.media?.let { Formato.precio(it) } ?: "–", u))
        if (mejor != null) append(res.getString(R.string.resumen_barata, Formato.precio(mejor.e.precio), u))
        if (r.ahorro50 >= 0.5) append(res.getString(R.string.resumen_ahorro, Formato.num(r.ahorro50, 2)))
        append('.')
    }
    val hora = Formato.horaDe(r.fecha)
    val linea2 = buildString {
        append(if (hora != null) res.getString(R.string.precios_oficiales_hora, hora) else res.getString(R.string.precios_oficiales))
        if (vm.lugarCerca.isNotEmpty()) append(res.getString(R.string.cerca_de, vm.lugarCerca))
        append('.')
    }
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(
            res.getQuantityString(R.plurals.resumen_n, n, n, r.radioKm),
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(4.dp))
        Text(linea, style = MaterialTheme.typography.bodyMedium)
        Text(linea2, style = MaterialTheme.typography.bodySmall, color = LocalSuperficies.current.suave)
        ExtrasResumen(vm, r.fecha)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.ordenar_por), style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .padding(end = 2.dp),
            )
            Pildora(stringResource(R.string.precio), onClick = { vm.elegirOrden(Orden.PRECIO) }, activa = vm.orden == Orden.PRECIO)
            Pildora(stringResource(R.string.distancia), onClick = { vm.elegirOrden(Orden.DISTANCIA) }, activa = vm.orden == Orden.DISTANCIA)
            vm.puntoCerca?.let { p ->
                Pildora(
                    stringResource(R.string.compartir), onClick = {
                        acc.compartirTexto(Exportar.enlaceBusqueda(p, c.clave, r.radioKm))
                    },
                    icono = { Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
            Pildora(
                stringResource(R.string.avisame), onClick = { vm.nuevoAviso() },
                icono = { Icon(androidx.compose.material.icons.Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
        }
        FiltrosCerca(vm, r)
        val v = vm.visibles(r)
        if (vm.hayFiltros) Text(
            stringResource(R.string.con_filtros, v.lista.size + v.quedan + v.restringidas.size),
            style = MaterialTheme.typography.bodySmall, color = LocalSuperficies.current.suave, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Tarjeta(seleccionada: Boolean, destacada: Boolean, onClick: () -> Unit, contenido: @Composable () -> Unit) {
    val sup = LocalSuperficies.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = sup.tarjeta,
        border = BorderStroke(
            if (seleccionada) 2.dp else 1.dp,
            when {
                seleccionada -> LocalSuperficies.current.detalle
                destacada -> Marca.Amarillo
                else -> sup.borde
            },
        ),
        shadowElevation = if (seleccionada) 3.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Column(Modifier.padding(14.dp)) { contenido() }
    }
}

@Composable
private fun CabeceraTarjeta(pos: Int, destacada: Boolean, nombre: String, precio: Double, unidad: String, debajo: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Posicion(pos, destacada)
        Spacer(Modifier.width(10.dp))
        Text(
            nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Formato.precio(precio), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.width(3.dp))
                Text(unidad, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(bottom = 4.dp))
            }
            debajo()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaCerca(vm: GasViewModel, r: ResultadoCerca, c: Cercana, i: Int, acc: Acciones) {
    val e = c.e
    val sup = LocalSuperficies.current
    val destacada = i == 0 && e.publica && vm.orden == Orden.PRECIO
    Tarjeta(vm.seleccion == i, destacada, onClick = { vm.tocarTarjeta(i, e.punto); vm.abrirFicha(e) }) {
        CabeceraTarjeta(i + 1, destacada, Formato.titulo(e.rotulo).ifBlank { stringResource(R.string.gasolinera) }, e.precio, vm.combustible.unidad) {
            val dif = r.difCts(c)
            if (e.publica && dif != null) {
                val (txt, color) = when {
                    abs(dif) < 0.05 -> stringResource(R.string.en_la_media) to sup.suave
                    dif < 0 -> stringResource(R.string.dif_menos, Formato.cts(dif)) to Marca.Barato
                    else -> stringResource(R.string.dif_mas, Formato.cts(dif)) to Marca.Caro
                }
                Text(txt, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            Formato.km(c.km) + " · " + direccion(e),
            style = MaterialTheme.typography.bodySmall, color = sup.suave,
        )
        Horario(e.abierta24h, e.horario)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pildora(stringResource(R.string.como_llegar), onClick = { acc.abrir(Exportar.google(e.punto)) })
            Pildora("Waze", onClick = { acc.abrir(Exportar.waze(e.punto)) })
            BotonFavorita(vm, e)
        }
    }
}

/** «22 kW» con la potencia más alta que se sepa, o «EV» */
private fun textoRecarga(p: es.dashcams.gasolineras.datos.PuntoRecarga): String {
    val kw = p.conectores.mapNotNull { Regex("(\\d+(?:[.,]\\d+)?)\\s*kW").find(it)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull() }.maxOrNull()
    return if (kw != null) Formato.numMax(kw, 0) + " kW" else "EV"
}

private fun direccion(e: es.dashcams.gasolineras.datos.Estacion) =
    listOf(Formato.titulo(e.direccion), e.municipio).filter { it.isNotBlank() }.joinToString(", ")

@Composable
private fun Horario(h24: Boolean, horario: String) {
    if (horario.isBlank()) return
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!h24) ChipAbierta(horario)
        Chip(if (h24) stringResource(R.string.abierta_24) else horario)
    }
}

// =====================================================================================
// PLANIFICAR UN VIAJE
// =====================================================================================

private fun LazyListScope.contenidoViaje(
    vm: GasViewModel,
    acc: Acciones,
    pedirUbicacion: (DestinoUbicacion) -> Unit,
    expandir: () -> Unit,
) {
    item(key = "cabecera-viaje") {
        val foco = LocalFocusManager.current
        if (vm.plegadoViaje) PlegadoViaje(vm, expandir) else Column {
            Spacer(Modifier.height(4.dp))
            CampoLugarUi(
                etiqueta = stringResource(R.string.salida),
                campo = vm.salida,
                placeholder = stringResource(R.string.placeholder_lugar),
                onEscribir = { vm.escribir(vm.salida, it) },
                onElegir = { vm.elegirLugar(vm.salida, it) },
                error = vm.campoConError == "o",
                onFoco = expandir,
            )
            Spacer(Modifier.height(8.dp))
            Pildora(
                stringResource(R.string.salir_mi_ubicacion), onClick = { pedirUbicacion(DestinoUbicacion.SALIDA) },
                icono = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
            Spacer(Modifier.height(10.dp))
            CampoLugarUi(
                etiqueta = stringResource(R.string.destino),
                campo = vm.destino,
                placeholder = stringResource(R.string.placeholder_lugar),
                onEscribir = { vm.escribir(vm.destino, it) },
                onElegir = { vm.elegirLugar(vm.destino, it) },
                error = vm.campoConError == "d",
                onFoco = expandir,
            )
            Spacer(Modifier.height(12.dp))
            SelectorCoche(vm)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Selector(
                    stringResource(R.string.combustible), vm.combustibleViaje, Combustible.deViaje,
                    texto = { stringResource(it.nombre) }, onElegir = vm::elegirCombustibleViaje, modifier = Modifier.weight(1f),
                )
                CampoTexto(
                    stringResource(R.string.consumo_medio), vm.consumo, { vm.consumo = it },
                    modifier = Modifier.weight(1f), ayuda = stringResource(R.string.litros_100),
                    error = vm.campoConError == "cons", teclado = KeyboardType.Decimal, onFoco = expandir,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CampoTexto(
                    stringResource(R.string.deposito), vm.deposito, { vm.deposito = it },
                    modifier = Modifier.weight(1f), ayuda = stringResource(R.string.litros_caben),
                    error = vm.campoConError == "dep", teclado = KeyboardType.Number, onFoco = expandir,
                )
                Selector(
                    stringResource(R.string.llevas_ahora), vm.nivel, listOf(0.1, 0.25, 0.5, 0.75, 1.0),
                    texto = { stringResource(nombreNivel(it)) }, onElegir = { vm.nivel = it }, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Selector(
                    stringResource(R.string.llegar_con), vm.reserva, listOf(0.1, 0.25, 0.5),
                    texto = { stringResource(if (it == 0.1) R.string.la_reserva else nombreNivel(it)) },
                    onElegir = { vm.reserva = it }, modifier = Modifier.weight(1f),
                )
                Selector(
                    stringResource(R.string.desviarse), vm.desvio, listOf(1, 2, 5),
                    texto = { stringResource(R.string.n_km, it) }, onElegir = { vm.desvio = it }, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            SelectorEvitar(vm)
            Spacer(Modifier.height(14.dp))
            BotonPrincipal(
                stringResource(R.string.planificar_paradas),
                onClick = { foco.clearFocus(); vm.planificar() },
                modifier = Modifier.fillMaxWidth(),
            )
            Nota(stringResource(R.string.nota_viaje))
        }
    }
    item(key = "estado-viaje") {
        Column(Modifier.padding(top = 14.dp)) {
            when (val e = vm.estadoViaje) {
                Estado.Inicio -> {}
                is Estado.Cargando -> Cargando(e.texto.str())
                is Estado.Aviso -> CajaAviso(e.texto.str(), e.texto.error)
                is Estado.Listo -> ResumenViaje(vm, e.datos, acc)
            }
        }
    }
    val v = (vm.estadoViaje as? Estado.Listo<Viaje>)?.datos ?: return
    itemsIndexed(v.plan.paradas, key = { _, p -> "p-" + p.j.e.id }) { i, p ->
        TarjetaParada(vm, v, p, i, acc)
    }
    item(key = "nota-export") { Nota(stringResource(R.string.nota_export)) }
    item(key = "promo-viaje") { TarjetaDashcams(vm, acc, SitioPromo.VIAJE) }
}

private fun nombreNivel(x: Double): Int = when (x) {
    0.1 -> R.string.casi_reserva
    0.25 -> R.string.un_cuarto
    0.5 -> R.string.medio_deposito
    0.75 -> R.string.tres_cuartos
    else -> R.string.lleno
}

@Composable
internal fun horasTexto(segundos: Double): String {
    val (h, m) = Formato.horasMin(segundos)
    return if (h > 0) stringResource(R.string.h_min, h, m.toString().padStart(2, '0')) else stringResource(R.string.min, m)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResumenViaje(vm: GasViewModel, v: Viaje, acc: Acciones) {
    val res = LocalContext.current.resources
    val u = v.combustible.unidad
    val frase = res.getString(v.combustible.enFrase)
    val hora = Formato.horaDe(v.fecha)
    val paradas = v.plan.paradas
    val pts = paradas.map { it.j.e.punto }
    val horas = horasTexto(v.ruta.segundos)
    Column(Modifier.padding(bottom = 6.dp)) {
        Text(stringResource(R.string.flecha, v.nombreO, v.nombreD), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.plan_linea1, Formato.km(v.totalKm), horas, Formato.litros(v.necesita), frase),
            style = MaterialTheme.typography.bodyMedium,
        )
        NotaEvitar(v.evitar, v.evitarFallo)
        if (paradas.isEmpty()) {
            val m = v.mejor
            Text(
                stringResource(
                    R.string.plan_sin_paradas, Formato.titulo(m.e.rotulo), m.e.municipio, m.s.roundToInt(),
                    Formato.precio(m.e.precio), u,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            val l = buildString {
                append(res.getQuantityString(R.plurals.plan_paradas, paradas.size, paradas.size, Formato.litros(v.plan.litros.toDouble()), Formato.euros(v.plan.coste)))
                if (v.ahorro >= 0.5) append(res.getString(R.string.plan_ahorro, Formato.euros(v.ahorro), Formato.precio(v.media), u))
                append('.')
            }
            Text(l, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.plan_llegas, Formato.litros(v.plan.llegas.toDouble())) + " " +
                    (if (hora != null) stringResource(R.string.plan_entre_hora, hora, v.junto.size, v.desvioKm)
                    else stringResource(R.string.plan_entre, v.junto.size, v.desvioKm)),
                style = MaterialTheme.typography.bodySmall, color = LocalSuperficies.current.suave,
            )
        }
        Spacer(Modifier.height(12.dp))
        BotonPrincipal(
            stringResource(R.string.abrir_google), onClick = { acc.abrir(Exportar.googleRuta(v.o, v.d, pts)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        val textoPlan = textoDelPlan(v)
        val gpx = gpxDelPlan(v)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pildora(
                stringResource(if (pts.isEmpty()) R.string.apple_maps else R.string.apple_primera),
                onClick = { acc.abrir(Exportar.appleRuta(v.o, v.d, pts)) },
            )
            Pildora(
                stringResource(if (pts.isEmpty()) R.string.waze else R.string.waze_primera),
                onClick = { acc.abrir(Exportar.wazeRuta(v.d, pts)) },
            )
            Pildora(stringResource(R.string.compartir_gpx), onClick = {
                acc.compartirGpx("ruta-" + Formato.nombreArchivo(v.nombreO + "-" + v.nombreD) + ".gpx", gpx)
            })
            Pildora(
                stringResource(R.string.compartir_plan), onClick = { acc.compartirTexto(textoPlan) },
                icono = { Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun textoDelPlan(v: Viaje): String {
    val res = LocalContext.current.resources
    val u = v.combustible.unidad
    val sb = StringBuilder()
    sb.append(res.getString(R.string.flecha, v.nombreO, v.nombreD)).append(" (").append(Formato.km(v.totalKm)).append(")\n")
    if (v.plan.paradas.isEmpty()) sb.append(res.getString(R.string.sin_paradas)).append('\n')
    else {
        v.plan.paradas.forEachIndexed { i, p ->
            val e = p.j.e
            sb.append("${i + 1}. ${Formato.titulo(e.rotulo)}, ${e.municipio}: ${Formato.precio(e.precio)} $u · ${p.litros} l · ${Formato.euros(p.coste)}\n")
            sb.append(Exportar.google(e.punto)).append('\n')
        }
        sb.append(res.getString(R.string.total, Formato.euros(v.plan.coste))).append('\n')
    }
    sb.append(Exportar.googleRuta(v.o, v.d, v.plan.paradas.map { it.j.e.punto })).append('\n')
    sb.append(res.getString(R.string.planificado_con))
    return sb.toString()
}

@Composable
private fun gpxDelPlan(v: Viaje): String {
    val res = LocalContext.current.resources
    val u = v.combustible.unidad
    val nombre = res.getString(R.string.flecha, v.nombreO, v.nombreD)
    return Exportar.gpx(
        nombre,
        Exportar.Wpt(v.o, res.getString(R.string.gpx_salida, v.nombreO)),
        v.plan.paradas.mapIndexed { i, p ->
            val e = p.j.e
            Exportar.Wpt(
                e.punto, "${i + 1}. ${Formato.titulo(e.rotulo)} ${Formato.precio(e.precio)} $u",
                "${Formato.titulo(e.direccion)}, ${e.municipio} · ${p.litros} l",
            )
        },
        Exportar.Wpt(v.d, res.getString(R.string.gpx_destino, v.nombreD)),
        v.ruta.puntos,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaParada(vm: GasViewModel, v: Viaje, p: Parada, i: Int, acc: Acciones) {
    val e = p.j.e
    val sup = LocalSuperficies.current
    Tarjeta(vm.seleccion == i, false, onClick = { vm.tocarTarjeta(i, e.punto) }) {
        CabeceraTarjeta(i + 1, true, Formato.titulo(e.rotulo).ifBlank { stringResource(R.string.gasolinera) }, e.precio, v.combustible.unidad) {
            Text(
                stringResource(R.string.parada_litros, p.litros, Formato.euros(p.coste)),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        val desv = if (p.j.desv >= 0.3) stringResource(R.string.te_desvias, Formato.km(p.j.desv)) else ""
        Text(
            stringResource(R.string.km_ruta, p.j.s.roundToInt()) + desv + " · " + direccion(e),
            style = MaterialTheme.typography.bodySmall, color = sup.suave,
        )
        Horario(e.abierta24h, e.horario)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pildora("Google Maps", onClick = { acc.abrir(Exportar.google(e.punto)) })
            Pildora("Apple Maps", onClick = { acc.abrir(Exportar.apple(e.punto)) })
            Pildora("Waze", onClick = { acc.abrir(Exportar.waze(e.punto)) })
        }
    }
}

