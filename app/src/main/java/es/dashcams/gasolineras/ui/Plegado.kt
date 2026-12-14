package es.dashcams.gasolineras.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Evitar
import es.dashcams.gasolineras.logica.Formato

/** El formulario plegado tras un resultado: una línea con lo buscado y el botón «Cambiar» */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormularioPlegado(titulo: String, detalle: String, onCambiar: () -> Unit) {
    val sup = LocalSuperficies.current
    Surface(
        onClick = onCambiar,
        shape = RoundedCornerShape(14.dp),
        color = sup.tarjeta,
        border = BorderStroke(1.dp, sup.borde),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Tune, contentDescription = null, tint = LocalSuperficies.current.detalle, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detalle.isNotBlank()) Text(
                    detalle, style = MaterialTheme.typography.bodySmall, color = sup.suave,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Pildora(stringResource(R.string.plegado_cambiar), onClick = onCambiar)
        }
    }
}

@Composable
fun PlegadoCerca(vm: GasViewModel, expandir: () -> Unit) {
    FormularioPlegado(
        stringResource(R.string.plegado_cerca_titulo, stringResource(vm.combustible.nombre), vm.radioKm),
        if (vm.lugarCerca.isNotEmpty()) stringResource(R.string.plegado_cerca_lugar, vm.lugarCerca) else stringResource(R.string.plegado_cerca_mapa),
        onCambiar = { vm.plegadoCerca = false; expandir() },
    )
}

/** Coche, combustible y consumo en pocas palabras */
@Composable
private fun resumenCoche(vm: GasViewModel): String {
    val c = vm.cocheActivo
    val cons = stringResource(if (vm.combustibleViaje.esElectrico) R.string.coche_consumo_kwh else R.string.coche_consumo, vm.consumo.trim())
    return if (c != null) "${c.titulo} · $cons" else "${stringResource(vm.combustibleViaje.nombre)} · $cons"
}

@Composable
private fun trayecto(vm: GasViewModel): String =
    stringResource(R.string.flecha, vm.salida.nombre.ifBlank { vm.salida.texto }, vm.destino.nombre.ifBlank { vm.destino.texto })

@Composable
private fun textoEvitar(e: Set<Evitar>): String? =
    if (e.isEmpty()) null else Evitar.entries.filter { it in e }.map { stringResource(it.enFrase) }.joinToString(" · ")

@Composable
fun PlegadoViaje(vm: GasViewModel, expandir: () -> Unit) {
    val partes = listOfNotNull(resumenCoche(vm), stringResource(R.string.plegado_llevas, stringResource(nivelTexto(vm.nivel)).lowercase()), textoEvitar(vm.evitar))
    FormularioPlegado(trayecto(vm), partes.joinToString(" · "), onCambiar = { vm.plegadoViaje = false; expandir() })
}

@Composable
fun PlegadoCalculo(vm: GasViewModel, expandir: () -> Unit) {
    val res = LocalContext.current.resources
    val titulo = if (vm.modoCalculo == ModoCalculo.RUTA) trayecto(vm)
    else (Ministerio_num(vm.kmManual)?.let { Formato.km(it) } ?: vm.kmManual)
    val partes = listOfNotNull(
        resumenCoche(vm),
        res.getQuantityString(R.plurals.n_personas, vm.personas, vm.personas),
        if (vm.idaYVuelta) stringResource(R.string.calc_ida_vuelta).lowercase() else null,
        if (vm.modoCalculo == ModoCalculo.RUTA) textoEvitar(vm.evitar) else null,
    )
    FormularioPlegado(titulo, partes.joinToString(" · "), onCambiar = { vm.plegadoCalculo = false; expandir() })
}

private fun Ministerio_num(s: String) = es.dashcams.gasolineras.datos.Ministerio.num(s)

internal fun nivelTexto(x: Double): Int = when (x) {
    0.1 -> R.string.casi_reserva
    0.25 -> R.string.un_cuarto
    0.5 -> R.string.medio_deposito
    0.75 -> R.string.tres_cuartos
    else -> R.string.lleno
}
