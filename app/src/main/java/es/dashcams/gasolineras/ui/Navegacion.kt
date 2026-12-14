package es.dashcams.gasolineras.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.dashcams.gasolineras.R

/** Botonera flotante de abajo: las tres herramientas y los ajustes */
@Composable
fun BarraHerramientas(vm: GasViewModel, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = LocalSuperficies.current.cabecera,
        contentColor = Color.White,
        shadowElevation = 10.dp,
        modifier = modifier.padding(horizontal = 12.dp),
    ) {
        Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            fun ir(p: Pestana) {
                vm.cerrarSugerencias()
                vm.ajustesAbiertos = false
                if (vm.pestana != p) {
                    vm.pestana = p; vm.seleccion = null
                }
            }
            Boton(Icons.Filled.LocalGasStation, stringResource(R.string.nav_gasolineras),
                activo = !vm.ajustesAbiertos && vm.pestana == Pestana.CERCA) { ir(Pestana.CERCA) }
            Boton(Icons.Filled.Directions, stringResource(R.string.nav_viaje),
                activo = !vm.ajustesAbiertos && vm.pestana == Pestana.VIAJE) { ir(Pestana.VIAJE) }
            Boton(Icons.Filled.Calculate, stringResource(R.string.nav_calculadora),
                activo = !vm.ajustesAbiertos && vm.pestana == Pestana.CALCULAR) { ir(Pestana.CALCULAR) }
            Boton(Icons.Filled.Settings, stringResource(R.string.nav_ajustes), activo = vm.ajustesAbiertos) {
                vm.cerrarSugerencias(); vm.ajustesAbiertos = true
            }
        }
    }
}

@Composable
private fun Boton(icono: ImageVector, texto: String, activo: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (activo) Marca.Amarillo else Color.Transparent)
            .clickable(onClick = onClick)
            .widthIn(min = 74.dp)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val color = if (activo) Marca.TextoSobreAmarillo else Color.White
        Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(1.dp))
        Text(
            texto, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFamily = Barlow),
        )
    }
}
