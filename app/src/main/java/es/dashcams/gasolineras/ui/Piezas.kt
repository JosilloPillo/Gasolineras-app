@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.dashcams.gasolineras.ui

import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Lugar

/** Traduce un [Texto] con sus argumentos */
fun Resources.texto(t: Texto): String =
    getString(t.id, *t.args.map { if (it is Res) getString(it.id) else it }.toTypedArray())

@Composable
fun Texto.str(): String = LocalContext.current.resources.texto(this)

/** Botón amarillo principal */
@Composable
fun BotonPrincipal(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, icono: (@Composable () -> Unit)? = null) {
    Surface(
        onClick = onClick,
        color = Marca.Amarillo,
        contentColor = Marca.TextoSobreAmarillo,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.heightIn(min = 50.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icono != null) {
                icono(); Spacer(Modifier.width(8.dp))
            }
            Text(texto, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Botón píldora secundario */
@Composable
fun Pildora(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, activa: Boolean = false, icono: (@Composable () -> Unit)? = null) {
    val sup = LocalSuperficies.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (activa) sup.activo else sup.tarjeta,
        contentColor = if (activa) sup.sobreActivo else sup.texto,
        border = BorderStroke(1.dp, if (activa) sup.activo else sup.borde),
        modifier = modifier.heightIn(min = 36.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icono != null) {
                icono(); Spacer(Modifier.width(6.dp))
            }
            Text(texto, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
fun Etiquetado(etiqueta: String, modifier: Modifier = Modifier, ayuda: String? = null, contenido: @Composable () -> Unit) {
    Column(modifier) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = LocalSuperficies.current.suave)
        Spacer(Modifier.height(4.dp))
        contenido()
        if (ayuda != null) {
            Spacer(Modifier.height(2.dp))
            Text(ayuda, style = MaterialTheme.typography.bodySmall, color = LocalSuperficies.current.suave)
        }
    }
}

/** Desplegable: [texto] da el nombre de cada opción */
@Composable
fun <T> Selector(
    etiqueta: String,
    valor: T,
    opciones: List<T>,
    texto: @Composable (T) -> String,
    onElegir: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var abierto by remember { mutableStateOf(false) }
    val sup = LocalSuperficies.current
    Etiquetado(etiqueta, modifier) {
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(sup.tarjeta)
                    .border(1.dp, sup.borde, RoundedCornerShape(10.dp))
                    .clickable { abierto = true }
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    texto(valor), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
                opciones.forEach { o ->
                    DropdownMenuItem(
                        text = { Text(texto(o), fontWeight = if (o == valor) FontWeight.SemiBold else FontWeight.Normal) },
                        onClick = { abierto = false; onElegir(o) },
                    )
                }
            }
        }
    }
}

@Composable
fun CampoTexto(
    etiqueta: String,
    valor: String,
    onCambio: (String) -> Unit,
    modifier: Modifier = Modifier,
    ayuda: String? = null,
    error: Boolean = false,
    teclado: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    onFoco: () -> Unit = {},
) {
    Etiquetado(etiqueta, modifier, ayuda) {
        OutlinedTextField(
            value = valor,
            onValueChange = onCambio,
            singleLine = true,
            isError = error,
            placeholder = if (placeholder != null) {
                { Text(placeholder) }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = teclado, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(10.dp),
            colors = colores(),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) onFoco() },
        )
    }
}

@Composable
private fun colores() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalSuperficies.current.detalle,
    unfocusedBorderColor = LocalSuperficies.current.borde,
    focusedContainerColor = LocalSuperficies.current.tarjeta,
    unfocusedContainerColor = LocalSuperficies.current.tarjeta,
    cursorColor = LocalSuperficies.current.detalle,
)

/** Campo de lugar con la lista de sugerencias de CartoCiudad debajo */
@Composable
fun CampoLugarUi(
    etiqueta: String,
    campo: CampoLugar,
    placeholder: String,
    onEscribir: (String) -> Unit,
    onElegir: (Lugar) -> Unit,
    modifier: Modifier = Modifier,
    error: Boolean = false,
    imeBuscar: (() -> Unit)? = null,
    onFoco: () -> Unit = {},
) {
    val sup = LocalSuperficies.current
    Etiquetado(etiqueta, modifier) {
        OutlinedTextField(
            value = campo.texto,
            onValueChange = onEscribir,
            singleLine = true,
            isError = error,
            placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = if (campo.texto.isNotEmpty()) {
                {
                    IconButton(onClick = { onEscribir("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = LocalContext.current.getString(R.string.borrar))
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = if (imeBuscar != null) ImeAction.Search else ImeAction.Done),
            keyboardActions = KeyboardActions(onSearch = { imeBuscar?.invoke() }),
            shape = RoundedCornerShape(10.dp),
            colors = colores(),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) onFoco() },
        )
        if (campo.sugerencias.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = sup.tarjeta,
                border = BorderStroke(1.dp, sup.borde),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                Column {
                    campo.sugerencias.forEachIndexed { i, x ->
                        if (i > 0) HorizontalDivider(color = sup.borde)
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onElegir(x) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(x.direccion, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            val extra = listOf(
                                nombreTipo(x.tipo),
                                if (x.municipio.isNotEmpty() && x.municipio != x.direccion) x.municipio else "",
                                x.provincia,
                            ).filter { it.isNotEmpty() }.joinToString(" · ")
                            if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.bodySmall, color = sup.suave)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun nombreTipo(t: String): String {
    val id = when (t) {
        "municipio" -> R.string.tipo_municipio
        "poblacion" -> R.string.tipo_poblacion
        "callejero" -> R.string.tipo_calle
        "portal" -> R.string.tipo_direccion
        "codpost" -> R.string.tipo_cp
        "toponimo" -> R.string.tipo_lugar
        "carretera" -> R.string.tipo_carretera
        else -> return ""
    }
    return LocalContext.current.getString(id)
}

/** Caja de aviso o de error */
@Composable
fun CajaAviso(texto: String, error: Boolean = false, modifier: Modifier = Modifier) {
    val sup = LocalSuperficies.current
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (error) Marca.Caro.copy(alpha = 0.10f) else Marca.Amarillo.copy(alpha = 0.16f))
            .border(1.dp, if (error) Marca.Caro.copy(alpha = 0.5f) else Marca.Amarillo, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = sup.texto)
    }
}

@Composable
fun Cargando(texto: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp, color = LocalSuperficies.current.detalle)
        Spacer(Modifier.width(12.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Número de posición en un círculo */
@Composable
fun Posicion(n: Int, destacada: Boolean) {
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (destacada) Marca.Amarillo else LocalSuperficies.current.cabecera),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            n.toString(), style = MaterialTheme.typography.labelMedium,
            color = if (destacada) Marca.TextoSobreAmarillo else Color.White,
        )
    }
}

/** Etiqueta pequeña (horario) */
@Composable
fun Chip(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.labelSmall,
        color = LocalSuperficies.current.texto,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
