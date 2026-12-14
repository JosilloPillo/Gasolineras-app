@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package es.dashcams.gasolineras.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.datos.Repostaje
import es.dashcams.gasolineras.logica.Consumo
import es.dashcams.gasolineras.logica.Formato

/** Mis repostajes: consumo real, gasto por mes y la lista */
@Composable
fun PantallaRepostajes(vm: GasViewModel) {
    val sup = LocalSuperficies.current
    val v = vm.cocheActivo
    val lista = vm.repostajesDe(v)
    val res = Consumo.resumen(lista)
    var borrando by remember { mutableStateOf<Repostaje?>(null) }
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
            IconButton(onClick = { vm.repostajesAbiertos = false }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.volver), tint = Color.White)
            }
            Text(stringResource(R.string.mis_repostajes), style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp)) {
            item {
                SelectorCoche(vm)
                Spacer(Modifier.height(12.dp))
                if (v == null) {
                    CajaAviso(stringResource(R.string.repostajes_sin_vehiculo))
                    return@item
                }
                BotonPrincipal(
                    stringResource(R.string.anadir_repostaje), onClick = { vm.nuevoRepostaje() }, modifier = Modifier.fillMaxWidth(),
                    icono = { Icon(Icons.Filled.Add, contentDescription = null) },
                )
                Spacer(Modifier.height(14.dp))
                if (lista.isEmpty()) {
                    Nota(stringResource(R.string.repostajes_vacio))
                    return@item
                }
                // Resumen
                Surface(shape = RoundedCornerShape(16.dp), color = sup.tarjeta, border = BorderStroke(2.dp, Marca.Amarillo), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Dato2(stringResource(R.string.consumo_real), res.consumoReal?.let { stringResource(R.string.coche_consumo, Formato.numMax(it, 1)) } ?: "–", Modifier.weight(1f))
                            Dato2(stringResource(R.string.precio_medio_pagado), res.precioMedio?.let { Formato.precio(it) + " " + v.combustible.unidad } ?: "–", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Dato2(stringResource(R.string.este_mes), Formato.euros(res.porMes.lastOrNull()?.takeIf { it.first == mesActual() }?.second ?: 0.0), Modifier.weight(1f))
                            Dato2(stringResource(R.string.calc_por_km_dato), res.eurosKm?.let { Formato.num(it, 3) + " €" } ?: "–", Modifier.weight(1f))
                        }
                        val real = res.consumoReal
                        if (real == null) {
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.consumo_real_falta), style = MaterialTheme.typography.bodySmall, color = sup.suave)
                        } else if (kotlin.math.abs(real - v.consumo) >= 0.2) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.consumo_real_vs, Formato.numMax(real, 1), Formato.numMax(v.consumo, 2)),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(6.dp))
                            Pildora(stringResource(R.string.usar_consumo_real, Formato.numMax(real, 1)), onClick = { vm.usarConsumoReal(v, real) }, activa = true)
                        }
                    }
                }
                if (res.porMes.size >= 2) {
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.gasto_por_mes), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Barras(res.porMes.takeLast(6))
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.repostajes_lista, lista.size), style = MaterialTheme.typography.titleMedium)
            }
            if (v != null) items(lista, key = { it.id }) { r ->
                Surface(
                    onClick = { vm.editandoRepostaje = r },
                    shape = RoundedCornerShape(12.dp), color = sup.tarjeta, border = BorderStroke(1.dp, sup.borde),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = LocalSuperficies.current.detalle, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                Formato.fechaCorta(r.fecha) + " · " + Formato.euros(r.euros),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                listOfNotNull(
                                    Formato.numMax(r.litros, 2) + " l",
                                    if (r.litros > 0) Formato.precio(r.euros / r.litros) + " " + v.combustible.unidad else null,
                                    r.km?.let { Formato.numMax(it, 0) + " km" },
                                    if (r.lleno) stringResource(R.string.lleno).lowercase() else null,
                                    r.gasolinera.ifBlank { null },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = sup.suave,
                            )
                        }
                        IconButton(onClick = { vm.editandoRepostaje = r }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.editar)) }
                        IconButton(onClick = { borrando = r }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.borrar)) }
                    }
                }
            }
        }
    }
    borrando?.let { r ->
        AlertDialog(
            onDismissRequest = { borrando = null },
            title = { Text(stringResource(R.string.borrar_repostaje)) },
            text = { Text(Formato.fechaCorta(r.fecha) + " · " + Formato.euros(r.euros)) },
            confirmButton = { TextButton(onClick = { vm.borrarRepostaje(r); borrando = null }) { Text(stringResource(R.string.borrar)) } },
            dismissButton = { TextButton(onClick = { borrando = null }) { Text(stringResource(R.string.cancelar)) } },
            containerColor = sup.tarjeta,
        )
    }
}

private fun mesActual(): Int {
    val f = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Madrid"))
    return f.year * 100 + f.monthValue
}

@Composable
private fun Dato2(etiqueta: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(etiqueta, style = MaterialTheme.typography.labelSmall, color = LocalSuperficies.current.suave)
        Text(valor, style = MaterialTheme.typography.titleMedium)
    }
}

/** Barras del gasto por mes */
@Composable
private fun Barras(meses: List<Pair<Int, Double>>) {
    val nombres = LocalContext.current.resources.getStringArray(R.array.meses_corto)
    val max = meses.maxOf { it.second }.coerceAtLeast(1.0)
    val sup = LocalSuperficies.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        meses.forEach { (m, e) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Formato.num(e, 0) + " €", style = MaterialTheme.typography.labelSmall, color = sup.suave)
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                ) {
                    val h = (size.height * (e / max)).toFloat().coerceAtLeast(4f)
                    drawRoundRect(
                        if (m == mesActual()) Marca.Amarillo else LocalSuperficies.current.detalle,
                        Offset(size.width * 0.15f, size.height - h), Size(size.width * 0.7f, h), CornerRadius(8f, 8f),
                    )
                }
                Text(nombres.getOrElse(m % 100 - 1) { "" }, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Ventana para añadir o editar un repostaje */
@Composable
fun EditorRepostaje(inicial: Repostaje, precioSugerido: Double?, unidad: String, onGuardar: (Repostaje) -> Unit, onCancelar: () -> Unit) {
    val sup = LocalSuperficies.current
    fun f(d: Double?, dec: Int) = d?.takeIf { it > 0 }?.let { Formato.numMax(it, dec).replace(".", "") } ?: ""
    var fecha by remember(inicial.id) { mutableStateOf(Formato.fechaCorta(inicial.fecha)) }
    var litros by remember(inicial.id) { mutableStateOf(f(inicial.litros, 2)) }
    var euros by remember(inicial.id) { mutableStateOf(f(inicial.euros, 2)) }
    var precio by remember(inicial.id) {
        mutableStateOf(if (inicial.litros > 0) f(inicial.euros / inicial.litros, 3) else f(precioSugerido, 3))
    }
    var km by remember(inicial.id) { mutableStateOf(f(inicial.km, 0)) }
    var lleno by remember(inicial.id) { mutableStateOf(inicial.lleno) }
    var gasolinera by remember(inicial.id) { mutableStateOf(inicial.gasolinera) }
    var error by remember(inicial.id) { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onCancelar,
        icon = { Icon(Icons.Filled.LocalGasStation, contentDescription = null) },
        title = { Text(stringResource(if (inicial.litros > 0) R.string.editar_repostaje else R.string.anadir_repostaje)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CampoTexto(stringResource(R.string.rep_fecha), fecha, { fecha = it }, Modifier.weight(1f), placeholder = "dd/mm/aaaa")
                    CampoTexto(stringResource(R.string.rep_km), km, { km = it.filter { c -> c.isDigit() } }, Modifier.weight(1f),
                        teclado = KeyboardType.Number, ayuda = stringResource(R.string.rep_km_ayuda))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CampoTexto(stringResource(R.string.rep_litros), litros, { t ->
                        litros = t
                        val l = Ministerio.num(t); val p = Ministerio.num(precio)
                        if (l != null && p != null) euros = Formato.num(l * p, 2).replace(".", "")
                    }, Modifier.weight(1f), teclado = KeyboardType.Decimal)
                    CampoTexto(stringResource(R.string.rep_precio, unidad), precio, { t ->
                        precio = t
                        val l = Ministerio.num(litros); val p = Ministerio.num(t)
                        if (l != null && p != null) euros = Formato.num(l * p, 2).replace(".", "")
                    }, Modifier.weight(1f), teclado = KeyboardType.Decimal)
                }
                Spacer(Modifier.height(10.dp))
                CampoTexto(stringResource(R.string.rep_euros), euros, { t ->
                    euros = t
                    val l = Ministerio.num(litros); val e = Ministerio.num(t)
                    if (l != null && l > 0 && e != null) precio = Formato.num(e / l, 3).replace(".", "")
                }, teclado = KeyboardType.Decimal)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.rep_lleno), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(
                        checked = lleno, onCheckedChange = { lleno = it },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = LocalSuperficies.current.cabecera, checkedThumbColor = Marca.Amarillo, checkedBorderColor = LocalSuperficies.current.cabecera,
                            uncheckedTrackColor = sup.borde, uncheckedThumbColor = sup.suave, uncheckedBorderColor = sup.suave,
                        ),
                    )
                }
                Text(stringResource(R.string.rep_lleno_ayuda), style = MaterialTheme.typography.bodySmall, color = sup.suave)
                Spacer(Modifier.height(10.dp))
                CampoTexto(stringResource(R.string.rep_gasolinera), gasolinera, { gasolinera = it })
                error?.let {
                    Spacer(Modifier.height(10.dp))
                    CajaAviso(stringResource(it), error = true)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val l = Ministerio.num(litros)
                val e = Ministerio.num(euros)
                val k = km.toDoubleOrNull()
                val ms = leerFecha(fecha)
                error = when {
                    l == null || l <= 0 || l > 1000 -> R.string.err_rep_litros
                    e == null || e <= 0 || e > 5000 -> R.string.err_rep_euros
                    ms == null -> R.string.err_rep_fecha
                    else -> null
                }
                if (error == null) onGuardar(inicial.copy(fecha = ms!!, litros = l!!, euros = e!!, km = k, lleno = lleno, gasolinera = gasolinera.trim()))
            }) { Text(stringResource(R.string.guardar)) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) } },
        containerColor = sup.tarjeta,
    )
}

/** «11/12/2026» → milisegundos (a mediodía, hora de España) */
private fun leerFecha(t: String): Long? {
    val m = Regex("^\\s*(\\d{1,2})/(\\d{1,2})/(\\d{2,4})\\s*$").find(t) ?: return null
    val (d, mes, a) = m.destructured
    val anio = a.toInt().let { if (it < 100) it + 2000 else it }
    return try {
        java.time.LocalDate.of(anio, mes.toInt(), d.toInt()).atTime(12, 0).atZone(java.time.ZoneId.of("Europe/Madrid")).toInstant().toEpochMilli()
    } catch (e: Exception) {
        null
    }
}
