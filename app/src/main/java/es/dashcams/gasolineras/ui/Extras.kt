@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package es.dashcams.gasolineras.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ElectricCar
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Estacion
import es.dashcams.gasolineras.datos.PuntoRecarga
import es.dashcams.gasolineras.logica.Exportar
import es.dashcams.gasolineras.logica.Formato
import es.dashcams.gasolineras.logica.Horario
import es.dashcams.gasolineras.logica.ResultadoCerca
import es.dashcams.gasolineras.logica.Tendencia
import kotlin.math.abs

// ---------------------------------------------------------------- favoritas

/** Franja con las favoritas y su precio de hoy */
@Composable
fun FavoritasFranja(vm: GasViewModel) {
    if (vm.favoritas.isEmpty() || vm.combustible.esElectrico) return
    val sup = LocalSuperficies.current
    Column(Modifier.padding(top = 12.dp)) {
        Text(stringResource(R.string.tus_favoritas), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 8.dp)) {
            items(vm.favoritas, key = { it.id }) { f ->
                val precio = vm.preciosFavoritas[f.id]
                Surface(
                    onClick = { vm.abrirFicha(f.comoEstacion(precio ?: 0.0)) },
                    shape = RoundedCornerShape(12.dp),
                    color = sup.tarjeta,
                    border = BorderStroke(1.dp, sup.borde),
                    modifier = Modifier.widthIn(min = 130.dp, max = 190.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = Marca.Amarillo, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(Formato.titulo(f.rotulo), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(f.municipio, style = MaterialTheme.typography.labelSmall, color = sup.suave, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (precio != null) Formato.precio(precio) + " " + vm.combustible.unidad else "–",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BotonFavorita(vm: GasViewModel, e: Estacion) {
    val fav = vm.esFavorita(e.id)
    Pildora(
        stringResource(if (fav) R.string.favorita_si else R.string.favorita_no),
        onClick = { vm.cambiarFavorita(e) }, activa = fav,
        icono = {
            Icon(if (fav) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null,
                tint = if (fav) Marca.Amarillo else LocalSuperficies.current.texto, modifier = Modifier.size(16.dp))
        },
    )
}

// ---------------------------------------------------------------- resumen

/** Media de la provincia y de España, tendencia y aviso de precios guardados */
@Composable
fun ExtrasResumen(vm: GasViewModel, fecha: String) {
    val sup = LocalSuperficies.current
    val u = vm.combustible.unidad
    if (vm.sinConexion) {
        Spacer(Modifier.height(6.dp))
        CajaAviso(stringResource(R.string.sin_conexion, Formato.horaDe(fecha) ?: "?"))
    } else {
        val horas = Formato.horasDesde(fecha)
        if (horas != null && horas >= 3) {
            Text(stringResource(R.string.precios_antiguos, horas), style = MaterialTheme.typography.bodySmall, color = Marca.Medio)
        }
    }
    val partes = listOfNotNull(
        vm.mediaProvincia?.let { stringResource(R.string.media_provincia, Formato.precio(it), u) },
        vm.mediaEspana?.let { stringResource(R.string.media_espana, Formato.precio(it), u) },
    )
    if (partes.isNotEmpty()) Text(partes.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = sup.suave)
    vm.tendenciaSemana?.let { t ->
        val txt = when {
            abs(t) < 0.1 -> stringResource(R.string.tendencia_igual)
            t < 0 -> stringResource(R.string.tendencia_baja, Formato.cts(t))
            else -> stringResource(R.string.tendencia_sube, Formato.cts(t))
        }
        Text(txt, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
            color = if (t < -0.1) Marca.Barato else if (t > 0.1) Marca.Caro else sup.suave)
    }
    vm.diaBarato?.let { d ->
        val dias = LocalContext.current.resources.getStringArray(R.array.dias_semana)
        Text(stringResource(if (vm.diaBaratoComun) R.string.dia_barato_comun else R.string.dia_barato, dias.getOrElse(d) { "" }),
            style = MaterialTheme.typography.bodySmall, color = sup.suave)
    }
    val serie = vm.serieProvincia
    if (serie.size >= 7) {
        val dias = (Tendencia.diasEntre(serie.first().first, serie.last().first) + 1).toInt()
        val lo = serie.minOf { it.second }
        val hi = serie.maxOf { it.second }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.grafica_provincia, dias, Formato.precio(lo), Formato.precio(hi), u),
            style = MaterialTheme.typography.labelSmall, color = sup.suave)
        Grafica(serie.map { it.second }, Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(top = 4.dp))
    }
}

/** Filtros: abiertas ahora, low cost, solo clientes y marcas */
@Composable
fun FiltrosCerca(vm: GasViewModel, r: ResultadoCerca) {
    var marcas by remember { mutableStateOf(false) }
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.FilterList, contentDescription = stringResource(R.string.filtros), modifier = Modifier
            .align(Alignment.CenterVertically)
            .size(20.dp))
        Pildora(stringResource(R.string.filtro_abiertas), onClick = { vm.soloAbiertas = !vm.soloAbiertas; vm.seleccion = null }, activa = vm.soloAbiertas)
        Pildora(stringResource(R.string.filtro_lowcost), onClick = { vm.soloLowCost = !vm.soloLowCost; vm.seleccion = null }, activa = vm.soloLowCost)
        Pildora(
            if (vm.marcasFiltro.isEmpty()) stringResource(R.string.filtro_marcas) else stringResource(R.string.filtro_marcas_n, vm.marcasFiltro.size),
            onClick = { marcas = true }, activa = vm.marcasFiltro.isNotEmpty(),
        )
        if (r.restringidas.isNotEmpty()) Pildora(
            stringResource(R.string.filtro_sin_restringidas), onClick = { vm.ocultarRestringidas = !vm.ocultarRestringidas },
            activa = vm.ocultarRestringidas,
        )
        if (vm.hayFiltros) TextButton(onClick = { vm.quitarFiltros() }) { Text(stringResource(R.string.quitar_filtros)) }
    }
    if (marcas) {
        val todas = vm.marcasDe(r)
        var elegidas by remember { mutableStateOf(vm.marcasFiltro) }
        AlertDialog(
            onDismissRequest = { marcas = false },
            title = { Text(stringResource(R.string.filtro_marcas)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    todas.forEach { m ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { elegidas = if (m in elegidas) elegidas - m else elegidas + m },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = m in elegidas, onCheckedChange = { elegidas = if (it) elegidas + m else elegidas - m },
                                colors = CheckboxDefaults.colors(checkedColor = LocalSuperficies.current.detalle),
                            )
                            Text(Formato.titulo(m), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { vm.marcasFiltro = elegidas; vm.seleccion = null; marcas = false }) { Text(stringResource(R.string.aplicar)) } },
            dismissButton = { TextButton(onClick = { vm.marcasFiltro = emptySet(); marcas = false }) { Text(stringResource(R.string.todas)) } },
            containerColor = LocalSuperficies.current.tarjeta,
        )
    }
}

/** «Abierta ahora» / «Cerrada ahora» según el horario (nada si no se entiende) */
@Composable
fun ChipAbierta(horario: String) {
    val a = Horario.abiertaAhora(horario) ?: return
    Text(
        stringResource(if (a) R.string.abierta_ahora else R.string.cerrada_ahora),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (a) Marca.Barato else Marca.Caro)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

// ---------------------------------------------------------------- puntos de recarga

@Composable
fun TarjetaRecarga(p: PuntoRecarga, i: Int, acc: Acciones, vm: GasViewModel) {
    val sup = LocalSuperficies.current
    Surface(
        onClick = { vm.tocarTarjeta(i, p.punto) },
        shape = RoundedCornerShape(14.dp),
        color = sup.tarjeta,
        border = BorderStroke(if (vm.seleccion == i) 2.dp else 1.dp, if (vm.seleccion == i) LocalSuperficies.current.detalle else sup.borde),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ElectricCar, contentDescription = null, tint = LocalSuperficies.current.detalle)
                Spacer(Modifier.width(10.dp))
                Text(
                    p.nombre.ifBlank { p.operador.ifBlank { stringResource(R.string.recarga_punto) } },
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                )
                Text(Formato.km(p.km), style = MaterialTheme.typography.labelLarge, color = sup.suave)
            }
            val det = listOfNotNull(
                p.operador.takeIf { it.isNotBlank() && it != p.nombre },
                p.plazas?.let { stringResource(R.string.recarga_plazas, it) },
                if (p.pago == "gratis") stringResource(R.string.recarga_gratis) else null,
            )
            if (det.isNotEmpty()) Text(det.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = sup.suave)
            if (p.conectores.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    p.conectores.forEach { Chip(it) }
                    if (p.horario.isNotBlank()) Chip(if (p.horario == "24H") stringResource(R.string.abierta_24) else p.horario)
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pildora(stringResource(R.string.como_llegar), onClick = { acc.abrir(Exportar.google(p.punto)) })
                Pildora("Waze", onClick = { acc.abrir(Exportar.waze(p.punto)) })
            }
        }
    }
}

// ---------------------------------------------------------------- ficha de la gasolinera

/** Pantalla con todo de una gasolinera: todos sus precios, horario, histórico y acciones */
@Composable
fun FichaGasolinera(vm: GasViewModel, acc: Acciones) {
    val e = vm.fichaAbierta ?: return
    val sup = LocalSuperficies.current
    Column(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .background(LocalSuperficies.current.cabecera)
            .statusBarsPadding()
            .background(sup.fondo)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(LocalSuperficies.current.cabecera)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.cerrarFicha() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.volver), tint = Color.White)
            }
            Text(
                Formato.titulo(e.rotulo).ifBlank { stringResource(R.string.gasolinera) },
                style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        ) {
            item {
                val f = (vm.estadoFicha as? Estado.Listo<es.dashcams.gasolineras.datos.Ficha>)?.datos
                Text(
                    listOfNotNull(
                        Formato.titulo(e.direccion).ifBlank { null },
                        listOf(e.cp, e.municipio).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null },
                        f?.provinciaNombre?.let { Formato.titulo(it) }?.ifBlank { null },
                    ).joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChipAbierta(e.horario)
                    if (e.horario.isNotBlank()) Chip(if (e.abierta24h) stringResource(R.string.abierta_24) else e.horario)
                    if (!e.publica) Chip(stringResource(R.string.solo_clientes))
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pildora(stringResource(R.string.como_llegar), onClick = { acc.abrir(Exportar.google(e.punto)) })
                    Pildora("Waze", onClick = { acc.abrir(Exportar.waze(e.punto)) })
                    BotonFavorita(vm, e)
                    val compartir = stringResource(
                        R.string.compartir_gasolinera, Formato.titulo(e.rotulo), listOf(Formato.titulo(e.direccion), e.municipio).filter { it.isNotBlank() }.joinToString(", "),
                        stringResource(vm.combustible.nombre), Formato.precio(e.precio), vm.combustible.unidad,
                    ) + "\n" + Exportar.google(e.punto) + "\n" + stringResource(R.string.visto_en)
                    Pildora(
                        stringResource(R.string.compartir), onClick = { acc.compartirTexto(compartir) },
                        icono = { Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    Pildora(
                        stringResource(R.string.he_repostado), onClick = { vm.cerrarFicha(); vm.nuevoRepostaje(e); vm.repostajesAbiertos = true },
                        icono = { Icon(Icons.Filled.LocalGasStation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    if (e.precio > 0) Pildora(
                        stringResource(R.string.avisame), onClick = {
                            vm.cerrarFicha(); vm.nuevoAvisoAqui(e)
                        },
                        icono = { Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.ficha_precios), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                when (val st = vm.estadoFicha) {
                    is Estado.Cargando -> Cargando(st.texto.str())
                    is Estado.Aviso -> {
                        if (e.precio > 0) FilaPrecio(stringResource(vm.combustible.nombre), e.precio, vm.combustible.unidad)
                        Nota(st.texto.str())
                    }
                    is Estado.Listo -> {
                        val ff = st.datos
                        Surface(shape = RoundedCornerShape(14.dp), color = sup.tarjeta, border = BorderStroke(1.dp, sup.borde)) {
                            Column(Modifier.padding(vertical = 4.dp)) {
                                ff.precios.forEachIndexed { i, (n, p) ->
                                    if (i > 0) HorizontalDivider(color = sup.borde)
                                    FilaPrecio(n, p, if (n.contains("natural", ignoreCase = true) && n.contains("comprimido", ignoreCase = true)) "€/kg" else "€/l")
                                }
                            }
                        }
                        Formato.horaDe(ff.fecha)?.let { Nota(stringResource(R.string.precios_oficiales_hora, it) + ".") }
                    }
                    Estado.Inicio -> {}
                }
                val serie = vm.historicoEstacion(e.id)
                if (serie.size >= 2) {
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.ficha_historico, stringResource(vm.combustible.nombre)), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Grafica(serie.map { it.second }, Modifier
                        .fillMaxWidth()
                        .height(90.dp))
                    Text(
                        stringResource(R.string.ficha_historico_rango, Formato.precio(serie.minOf { it.second }), Formato.precio(serie.maxOf { it.second }), serie.size),
                        style = MaterialTheme.typography.bodySmall, color = sup.suave,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilaPrecio(nombre: String, precio: Double, unidad: String) {
    val desc = stringResource(R.string.precio_accesible, nombre, Formato.precio(precio), unidad)
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = desc }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(nombre, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(Formato.precio(precio), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(3.dp))
        Text(unidad, style = MaterialTheme.typography.labelSmall)
    }
}

/** Línea sencilla con la evolución de un precio */
@Composable
fun Grafica(valores: List<Double>, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    if (valores.size < 2) return
    val lo = valores.min()
    val hi = valores.max().let { if (it - lo < 0.005) lo + 0.005 else it }
    val rejilla = LocalSuperficies.current.borde
    val linea = if (color == Color.Unspecified) LocalSuperficies.current.detalle else color
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (k in 0..2) drawLine(rejilla, Offset(0f, h * k / 2f), Offset(w, h * k / 2f), 1f)
            val pts = valores.mapIndexed { i, v -> Offset(w * i / (valores.size - 1), (h - (v - lo) / (hi - lo) * h).toFloat()) }
            for (i in 1 until pts.size) drawLine(linea, pts[i - 1], pts[i], 5f, StrokeCap.Round)
            drawCircle(Marca.Amarillo, 9f, pts.last())
        }
    }
}
