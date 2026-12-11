@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.dashcams.gasolineras.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Ajustes
import es.dashcams.gasolineras.datos.AvisoPrecio
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.logica.Formato

/** Lista de avisos (en Ajustes) */
@Composable
fun SeccionAvisos(vm: GasViewModel) {
    val sup = LocalSuperficies.current
    if (vm.avisos.isEmpty()) {
        Text(stringResource(R.string.avisos_vacio), style = MaterialTheme.typography.bodyMedium, color = sup.suave)
    }
    vm.avisos.forEach { a ->
        Surface(
            shape = RoundedCornerShape(14.dp), color = sup.tarjeta,
            border = BorderStroke(1.dp, if (a.activo) Marca.Amarillo else sup.borde),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.cambiarAvisoActivo(a) }) {
                    Icon(
                        if (a.activo) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = stringResource(if (a.activo) R.string.aviso_pausar else R.string.aviso_activar),
                        tint = if (a.activo) Marca.Marino else sup.suave,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.aviso_resumen, stringResource(a.combustible.nombre), Formato.precio(a.precioMax), a.combustible.unidad),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stringResource(R.string.aviso_zona, a.radioKm, a.lugar.ifBlank { stringResource(R.string.aviso_zona_mapa) }),
                        style = MaterialTheme.typography.bodySmall, color = sup.suave,
                    )
                }
                IconButton(onClick = { vm.borrarAviso(a) }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.borrar)) }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Pildora(
        stringResource(R.string.nuevo_aviso), onClick = { vm.nuevoAviso() },
        icono = { Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
    )
}

/** Ventana para crear un aviso. La zona es la de la última búsqueda (o la gasolinera elegida). */
@Composable
fun EditorAviso(inicial: AvisoPrecio, onGuardar: (AvisoPrecio) -> Unit, onCancelar: () -> Unit) {
    val sup = LocalSuperficies.current
    var c by remember(inicial.id) { mutableStateOf(inicial.combustible) }
    var km by remember(inicial.id) { mutableStateOf(inicial.radioKm) }
    var precio by remember(inicial.id) { mutableStateOf(if (inicial.precioMax > 0) Formato.num(inicial.precioMax, 3) else "") }
    var error by remember(inicial.id) { mutableStateOf<Int?>(null) }
    val sinZona = inicial.lat == 0.0
    AlertDialog(
        onDismissRequest = onCancelar,
        icon = { Icon(Icons.Filled.NotificationsActive, contentDescription = null) },
        title = { Text(stringResource(R.string.nuevo_aviso)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (sinZona) {
                    CajaAviso(stringResource(R.string.aviso_sin_zona))
                    return@Column
                }
                Text(
                    stringResource(R.string.aviso_zona, km, inicial.lugar.ifBlank { stringResource(R.string.aviso_zona_mapa) }),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Selector(
                        stringResource(R.string.combustible), c, Combustible.entries.filter { !it.esElectrico },
                        texto = { stringResource(it.nombre) }, onElegir = { c = it }, modifier = Modifier.weight(1.3f),
                    )
                    Selector(
                        stringResource(R.string.distancia), km, listOf(1) + Ajustes.RADIOS,
                        texto = { stringResource(R.string.hasta_km, it) }, onElegir = { km = it }, modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                CampoTexto(
                    stringResource(R.string.aviso_precio, c.unidad), precio, { precio = it },
                    ayuda = stringResource(R.string.aviso_precio_ayuda), teclado = KeyboardType.Decimal, error = error != null,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.aviso_como), style = MaterialTheme.typography.bodySmall, color = sup.suave)
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    CajaAviso(stringResource(it), error = true)
                }
            }
        },
        confirmButton = {
            if (!sinZona) TextButton(onClick = {
                val p = Ministerio.num(precio)
                error = if (p == null || p < 0.3 || p > 5) R.string.err_precio else null
                if (error == null) onGuardar(inicial.copy(combustible = c, radioKm = km, precioMax = p!!))
            }) { Text(stringResource(R.string.guardar)) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text(stringResource(if (sinZona) R.string.cerrar else R.string.cancelar)) } },
        containerColor = sup.tarjeta,
    )
}
