@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.dashcams.gasolineras.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.CocheGuardado
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.logica.Formato

/** El vehículo con el que se calcula: rellena combustible, consumo y depósito */
@Composable
fun SelectorCoche(vm: GasViewModel) {
    if (vm.coches.isEmpty()) {
        Pildora(
            stringResource(R.string.guardar_mi_coche), onClick = vm::nuevoCoche,
            icono = { Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        return
    }
    val otro = stringResource(R.string.otro_coche)
    Row(verticalAlignment = Alignment.Bottom) {
        Selector(
            stringResource(R.string.coche), vm.cocheActivo, vm.coches + listOf<CocheGuardado?>(null),
            texto = { it?.titulo ?: otro }, onElegir = vm::elegirCoche, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Pildora(
            stringResource(R.string.nuevo), onClick = vm::nuevoCoche,
            icono = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
}

internal fun LazyListScope.contenidoCalculadora(
    vm: GasViewModel,
    pedirUbicacionSalida: () -> Unit,
    expandir: () -> Unit,
) {
    item(key = "cabecera-calculo") {
        val foco = LocalFocusManager.current
        if (vm.plegadoCalculo) PlegadoCalculo(vm, expandir) else Column {
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.calc_titulo), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pildora(stringResource(R.string.calc_por_ruta), onClick = { vm.modoCalculo = ModoCalculo.RUTA }, activa = vm.modoCalculo == ModoCalculo.RUTA)
                Pildora(stringResource(R.string.calc_por_km), onClick = { vm.modoCalculo = ModoCalculo.KM }, activa = vm.modoCalculo == ModoCalculo.KM)
            }
            Spacer(Modifier.height(12.dp))
            if (vm.modoCalculo == ModoCalculo.RUTA) {
                CampoLugarUi(
                    etiqueta = stringResource(R.string.salida), campo = vm.salida,
                    placeholder = stringResource(R.string.placeholder_lugar),
                    onEscribir = { vm.escribir(vm.salida, it) }, onElegir = { vm.elegirLugar(vm.salida, it) },
                    error = vm.campoConError == "o", onFoco = expandir,
                )
                Spacer(Modifier.height(8.dp))
                Pildora(
                    stringResource(R.string.salir_mi_ubicacion), onClick = pedirUbicacionSalida,
                    icono = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Spacer(Modifier.height(10.dp))
                CampoLugarUi(
                    etiqueta = stringResource(R.string.destino), campo = vm.destino,
                    placeholder = stringResource(R.string.placeholder_lugar),
                    onEscribir = { vm.escribir(vm.destino, it) }, onElegir = { vm.elegirLugar(vm.destino, it) },
                    error = vm.campoConError == "d", onFoco = expandir,
                )
                Spacer(Modifier.height(10.dp))
                SelectorEvitar(vm)
            } else {
                CampoTexto(
                    stringResource(R.string.calc_km), vm.kmManual, { vm.kmManual = it },
                    ayuda = stringResource(R.string.calc_km_ayuda), error = vm.campoConError == "km",
                    teclado = KeyboardType.Decimal, onFoco = expandir,
                )
            }
            Spacer(Modifier.height(12.dp))
            SelectorCoche(vm)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Selector(
                    stringResource(R.string.combustible), vm.combustibleViaje, Combustible.deVehiculo,
                    texto = { stringResource(it.nombre) }, onElegir = vm::elegirCombustibleViaje, modifier = Modifier.weight(1f),
                )
                CampoTexto(
                    stringResource(R.string.consumo_medio), vm.consumo, { vm.consumo = it },
                    modifier = Modifier.weight(1f), ayuda = stringResource(if (vm.combustibleViaje.esElectrico) R.string.kwh_100 else R.string.litros_100),
                    error = vm.campoConError == "cons", teclado = KeyboardType.Decimal, onFoco = expandir,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val elec = vm.combustibleViaje.esElectrico
                CampoTexto(
                    stringResource(R.string.calc_precio), vm.precioManual, { vm.precioManual = it },
                    modifier = Modifier.weight(1f),
                    ayuda = stringResource(
                        when {
                            elec -> R.string.calc_precio_ayuda_kwh
                            vm.modoCalculo == ModoCalculo.RUTA -> R.string.calc_precio_ayuda_ruta
                            else -> R.string.calc_precio_ayuda_km
                        }
                    ),
                    placeholder = if (elec) "0,20" else stringResource(R.string.calc_precio_auto),
                    error = vm.campoConError == "precio", teclado = KeyboardType.Decimal, onFoco = expandir,
                )
                Selector(
                    stringResource(R.string.calc_personas), vm.personas, (1..9).toList(),
                    texto = { it.toString() }, onElegir = { vm.personas = it }, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.calc_ida_vuelta), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = vm.idaYVuelta, onCheckedChange = { vm.idaYVuelta = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = LocalSuperficies.current.cabecera, checkedThumbColor = Marca.Amarillo, checkedBorderColor = LocalSuperficies.current.cabecera,
                        // Apagado también se tiene que ver bien
                        uncheckedTrackColor = LocalSuperficies.current.borde,
                        uncheckedThumbColor = LocalSuperficies.current.suave,
                        uncheckedBorderColor = LocalSuperficies.current.suave,
                    ),
                )
            }
            Spacer(Modifier.height(12.dp))
            BotonPrincipal(
                stringResource(R.string.calc_boton), onClick = { foco.clearFocus(); vm.calcular() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    item(key = "estado-calculo") {
        Column(Modifier.padding(top = 14.dp)) {
            when (val e = vm.estadoCalculo) {
                Estado.Inicio -> Nota(stringResource(R.string.calc_nota))
                is Estado.Cargando -> Cargando(e.texto.str())
                is Estado.Aviso -> CajaAviso(e.texto.str(), e.texto.error)
                is Estado.Listo -> ResultadoCalculo(e.datos)
            }
        }
    }
}

@Composable
private fun ResultadoCalculo(r: CalculoViaje) {
    val sup = LocalSuperficies.current
    val u = r.combustible.unidad
    val g = r.gasto
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = sup.tarjeta,
        border = androidx.compose.foundation.BorderStroke(2.dp, Marca.Amarillo),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            val titulo = if (r.nombreO.isNotEmpty()) stringResource(R.string.flecha, r.nombreO, r.nombreD) else stringResource(R.string.calc_tu_trayecto)
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            val linea = buildString {
                append(Formato.km(r.kmIda))
                if (r.segundos != null) append(" · ").append(horasTexto(r.segundos))
                if (r.idaYVuelta) append(" · ").append(stringResource(R.string.calc_ida_vuelta_km, Formato.km(g.km)))
            }
            Text(linea, style = MaterialTheme.typography.bodySmall, color = sup.suave)
            if (r.nombreO.isNotEmpty()) NotaEvitar(r.evitar, r.evitarFallo)
            Spacer(Modifier.height(10.dp))
            Text(Formato.euros(g.coste), style = MaterialTheme.typography.headlineSmall.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize * 1.5f))
            Text(
                if (r.combustible.esElectrico) stringResource(R.string.calc_kwh, Formato.numMax(g.litros, 1), Formato.precio(r.precio))
                else stringResource(R.string.calc_litros, Formato.numMax(g.litros, 1), stringResource(r.combustible.enFrase), Formato.precio(r.precio), u),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (r.personas > 1) Dato(stringResource(R.string.calc_por_persona, r.personas), Formato.euros(g.porPersona), Modifier.weight(1f))
                Dato(stringResource(R.string.calc_por_km_dato), Formato.num(g.porKm, 3) + " €", Modifier.weight(1f))
                Dato(stringResource(R.string.calc_cada_100), Formato.euros(g.porKm * 100), Modifier.weight(1f))
            }
            if (r.gastoMin != null && r.precioMin != null && r.gasto.coste - r.gastoMin.coste >= 0.5) {
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.calc_barata, Formato.precio(r.precioMin), u, Formato.euros(r.gastoMin.coste), Formato.euros(r.gasto.coste - r.gastoMin.coste)),
                    style = MaterialTheme.typography.bodyMedium, color = Marca.Barato, fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))
            val hora = Formato.horaDe(r.fecha)
            Text(
                when (r.fuente) {
                    FuentePrecio.RUTA -> if (hora != null) stringResource(R.string.calc_fuente_ruta_hora, r.nGasolineras, hora) else stringResource(R.string.calc_fuente_ruta, r.nGasolineras)
                    FuentePrecio.MANUAL -> stringResource(R.string.calc_fuente_manual)
                    FuentePrecio.ULTIMO -> stringResource(R.string.calc_fuente_ultimo)
                },
                style = MaterialTheme.typography.bodySmall, color = sup.suave,
            )
        }
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(etiqueta, style = MaterialTheme.typography.labelSmall, color = LocalSuperficies.current.suave)
        Text(valor, style = MaterialTheme.typography.titleMedium)
    }
}

/** Qué evitar en la ruta: se pueden marcar varias */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SelectorEvitar(vm: GasViewModel) {
    Etiquetado(stringResource(R.string.evitar)) {
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            es.dashcams.gasolineras.datos.Evitar.entries.forEach { e ->
                val on = e in vm.evitar
                Pildora(
                    stringResource(e.nombre), onClick = { vm.cambiarEvitar(e) }, activa = on,
                    icono = if (on) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                )
            }
        }
    }
}

/** «Ruta sin peajes» o aviso si no se pudo */
@Composable
fun NotaEvitar(e: Set<es.dashcams.gasolineras.datos.Evitar>, fallo: Boolean) {
    if (e.isEmpty()) return
    val txt = es.dashcams.gasolineras.datos.Evitar.entries.filter { it in e }.map { stringResource(it.enFrase) }.joinToString(", ")
    Text(
        if (fallo) stringResource(R.string.evitar_fallo, txt) else stringResource(R.string.ruta_evitando, txt),
        style = MaterialTheme.typography.bodySmall,
        color = if (fallo) Marca.Medio else LocalSuperficies.current.suave,
    )
}
