@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package es.dashcams.gasolineras.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.BuildConfig
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Ajustes
import es.dashcams.gasolineras.datos.CocheGuardado
import es.dashcams.gasolineras.datos.Combustible
import es.dashcams.gasolineras.datos.Ministerio
import es.dashcams.gasolineras.logica.Formato

/** Pantalla de ajustes: mis coches, valores por defecto, mapa, aspecto, idioma y datos */
@Composable
fun PantallaAjustes(vm: GasViewModel, acc: Acciones) {
    val sup = LocalSuperficies.current
    var borrando by remember { mutableStateOf<CocheGuardado?>(null) }
    var borrarTodo by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            // Que los toques no lleguen al mapa que hay debajo
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
            ) {}
            .background(LocalSuperficies.current.cabecera)
            .statusBarsPadding()
            .background(sup.fondo)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(LocalSuperficies.current.cabecera)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(stringResource(R.string.nav_ajustes), style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        ) {
            // ---------- Mis coches ----------
            item { Seccion(stringResource(R.string.mis_coches)) }
            if (vm.coches.isEmpty()) item {
                Text(stringResource(R.string.mis_coches_vacio), style = MaterialTheme.typography.bodyMedium, color = sup.suave)
            }
            items(vm.coches, key = { it.id }) { c ->
                TarjetaCoche(
                    c, activo = vm.cocheActivo?.id == c.id,
                    onElegir = { vm.elegirCoche(c) },
                    onEditar = { vm.editandoCoche = c },
                    onBorrar = { borrando = c },
                    onRepostajes = { vm.elegirCoche(c); vm.repostajesAbiertos = true },
                )
            }
            item {
                Spacer(Modifier.height(8.dp))
                Pildora(
                    stringResource(R.string.anadir_coche), onClick = vm::nuevoCoche,
                    icono = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            // ---------- Repostajes y avisos ----------
            item {
                Seccion(stringResource(R.string.mis_repostajes))
                Text(stringResource(R.string.repostajes_explica), style = MaterialTheme.typography.bodyMedium, color = sup.suave)
                Spacer(Modifier.height(8.dp))
                Pildora(
                    stringResource(R.string.ver_repostajes), onClick = { vm.repostajesAbiertos = true },
                    icono = { Icon(Icons.Filled.LocalGasStation, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Seccion(stringResource(R.string.avisos_precio))
                SeccionAvisos(vm)
            }

            // ---------- Por defecto ----------
            item {
                Seccion(stringResource(R.string.por_defecto))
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
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Selector(
                        stringResource(R.string.llegar_con), vm.reserva, Ajustes.RESERVAS,
                        texto = {
                            stringResource(
                                when (it) {
                                    0.1 -> R.string.la_reserva
                                    0.25 -> R.string.un_cuarto
                                    else -> R.string.medio_deposito
                                }
                            )
                        },
                        onElegir = vm::elegirReserva, modifier = Modifier.weight(1f),
                    )
                    Selector(
                        stringResource(R.string.desviarse), vm.desvio, Ajustes.DESVIOS,
                        texto = { stringResource(R.string.n_km, it) }, onElegir = vm::elegirDesvio, modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                SelectorEvitar(vm)
            }

            // ---------- Mapa y aspecto ----------
            item {
                Seccion(stringResource(R.string.ajustes_mapa))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pildora(stringResource(R.string.mapa), onClick = { vm.elegirSatelite(false) }, activa = !vm.satelite)
                    Pildora(stringResource(R.string.satelite), onClick = { vm.elegirSatelite(true) }, activa = vm.satelite)
                }
                Seccion(stringResource(R.string.ajustes_aspecto))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Ajustes.Tema.SISTEMA to R.string.tema_sistema,
                        Ajustes.Tema.CLARO to R.string.tema_claro,
                        Ajustes.Tema.OSCURO to R.string.tema_oscuro,
                    ).forEach { (t, id) ->
                        Pildora(stringResource(id), onClick = { vm.elegirTema(t) }, activa = vm.tema == t)
                    }
                }
            }

            // ---------- Idioma ----------
            item {
                Seccion(stringResource(R.string.ajustes_idioma))
                Text(stringResource(R.string.ajustes_idioma_texto), style = MaterialTheme.typography.bodyMedium)
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    Spacer(Modifier.height(8.dp))
                    Pildora(stringResource(R.string.cambiar_idioma), onClick = acc::abrirIdioma)
                }
            }

            // ---------- Privacidad, datos y acerca de ----------
            item {
                Seccion(stringResource(R.string.ajustes_privacidad))
                Text(stringResource(R.string.acerca_privacidad), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pildora(stringResource(R.string.politica_privacidad), onClick = { acc.abrir("https://dashcams.es/privacidad#privacidad-gasolineras-app") })
                    Pildora(stringResource(R.string.borrar_datos), onClick = { borrarTodo = true })
                }
                Seccion(stringResource(R.string.acerca))
                Text(stringResource(R.string.acerca_texto), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.hecha_por), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pildora("YouTube", onClick = { acc.abrir(Enlaces.CANAL) })
                    Pildora("Instagram", onClick = { acc.abrir(Enlaces.INSTAGRAM) })
                    Pildora("TikTok", onClick = { acc.abrir(Enlaces.TIKTOK) })
                    Pildora("dashcams.es", onClick = { acc.abrir(Enlaces.web("/", "ajustes")) })
                    Pildora(stringResource(R.string.promo_rec_boton), onClick = { acc.abrir(Enlaces.web("/recomendador", "ajustes")) })
                    Pildora(stringResource(R.string.tienda), onClick = { acc.abrir(Enlaces.tienda("ajustes")) })
                    Pildora(stringResource(R.string.app_dashcam), onClick = { acc.abrir(Enlaces.appDashcam("ajustes")) })
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelSmall, color = sup.suave,
                )
            }
        }
    }

    borrando?.let { c ->
        AlertDialog(
            onDismissRequest = { borrando = null },
            title = { Text(stringResource(R.string.borrar_coche_titulo, c.titulo)) },
            text = { Text(stringResource(R.string.borrar_coche_texto)) },
            confirmButton = { TextButton(onClick = { vm.borrarCoche(c); borrando = null }) { Text(stringResource(R.string.borrar)) } },
            dismissButton = { TextButton(onClick = { borrando = null }) { Text(stringResource(R.string.cancelar)) } },
            containerColor = sup.tarjeta,
        )
    }
    if (borrarTodo) {
        AlertDialog(
            onDismissRequest = { borrarTodo = false },
            title = { Text(stringResource(R.string.borrar_datos)) },
            text = { Text(stringResource(R.string.borrar_datos_texto)) },
            confirmButton = { TextButton(onClick = { vm.borrarDatos(); borrarTodo = false }) { Text(stringResource(R.string.borrar)) } },
            dismissButton = { TextButton(onClick = { borrarTodo = false }) { Text(stringResource(R.string.cancelar)) } },
            containerColor = sup.tarjeta,
        )
    }
}

@Composable
private fun Seccion(texto: String) {
    Text(
        texto, style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun TarjetaCoche(c: CocheGuardado, activo: Boolean, onElegir: () -> Unit, onEditar: () -> Unit, onBorrar: () -> Unit, onRepostajes: () -> Unit) {
    val sup = LocalSuperficies.current
    Surface(
        onClick = onElegir,
        shape = RoundedCornerShape(14.dp),
        color = sup.tarjeta,
        border = androidx.compose.foundation.BorderStroke(if (activo) 2.dp else 1.dp, if (activo) Marca.Amarillo else sup.borde),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = activo, onClick = onElegir, colors = RadioButtonDefaults.colors(selectedColor = LocalSuperficies.current.detalle))
            Icon(iconoVehiculo(c.tipo), contentDescription = null, tint = LocalSuperficies.current.detalle, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(c.titulo, style = MaterialTheme.typography.titleMedium)
                val sub = listOfNotNull(
                    if (c.nombre.isNotBlank()) listOf(c.marca, c.modelo).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null } else null,
                    c.anio.ifBlank { null },
                    stringResource(c.combustible.nombre),
                    stringResource(if (c.combustible.esElectrico) R.string.coche_consumo_kwh else R.string.coche_consumo, Formato.numMax(c.consumo, 2)),
                    stringResource(if (c.combustible.esElectrico) R.string.coche_bateria else R.string.coche_deposito, Formato.numMax(c.deposito, 1)),
                ).joinToString(" · ")
                Text(sub, style = MaterialTheme.typography.bodySmall, color = sup.suave)
            }
            IconButton(onClick = onRepostajes) { Icon(Icons.Filled.LocalGasStation, contentDescription = stringResource(R.string.mis_repostajes)) }
            IconButton(onClick = onEditar) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.editar)) }
            IconButton(onClick = onBorrar) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.borrar)) }
        }
    }
}

/** Ventana para crear o editar un coche */
@Composable
fun EditorCoche(inicial: CocheGuardado, onGuardar: (CocheGuardado) -> Unit, onCancelar: () -> Unit) {
    val sup = LocalSuperficies.current
    var tipo by remember(inicial.id) { mutableStateOf(inicial.tipo) }
    var nombre by remember(inicial.id) { mutableStateOf(inicial.nombre) }
    var marca by remember(inicial.id) { mutableStateOf(inicial.marca) }
    var modelo by remember(inicial.id) { mutableStateOf(inicial.modelo) }
    var anio by remember(inicial.id) { mutableStateOf(inicial.anio) }
    var combustible by remember(inicial.id) { mutableStateOf(inicial.combustible) }
    var consumo by remember(inicial.id) { mutableStateOf(Formato.numMax(inicial.consumo, 2).replace(".", "")) }
    var deposito by remember(inicial.id) { mutableStateOf(Formato.numMax(inicial.deposito, 1).replace(".", "")) }
    var error by remember(inicial.id) { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onCancelar,
        icon = { Icon(iconoVehiculo(tipo), contentDescription = null) },
        title = { Text(stringResource(if (inicial.marca.isBlank() && inicial.modelo.isBlank() && inicial.nombre.isBlank()) R.string.coche_nuevo else R.string.coche_editar)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Etiquetado(stringResource(R.string.coche_tipo)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        es.dashcams.gasolineras.datos.TipoVehiculo.entries.forEach { t ->
                            Pildora(
                                stringResource(nombreTipoVehiculo(t)), onClick = { tipo = t }, activa = tipo == t,
                                icono = { Icon(iconoVehiculo(t), contentDescription = null, modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CampoTexto(stringResource(R.string.coche_marca), marca, { marca = it }, Modifier.weight(1f), placeholder = "Seat")
                    CampoTexto(stringResource(R.string.coche_modelo), modelo, { modelo = it }, Modifier.weight(1f), placeholder = "León")
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CampoTexto(stringResource(R.string.coche_anio), anio, { t -> anio = t.filter { it.isDigit() }.take(4) }, Modifier.weight(1f), teclado = KeyboardType.Number, placeholder = "2019")
                    Selector(
                        stringResource(R.string.combustible), combustible, Combustible.deVehiculo,
                        texto = { stringResource(it.nombre) }, onElegir = { combustible = it }, modifier = Modifier.weight(1.3f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CampoTexto(
                        stringResource(R.string.consumo_medio), consumo, { consumo = it }, Modifier.weight(1f),
                        ayuda = stringResource(if (combustible.esElectrico) R.string.kwh_100 else R.string.litros_100),
                        error = error == R.string.err_consumo, teclado = KeyboardType.Decimal,
                    )
                    CampoTexto(
                        stringResource(if (combustible.esElectrico) R.string.bateria else R.string.deposito), deposito, { deposito = it }, Modifier.weight(1f),
                        ayuda = stringResource(if (combustible.esElectrico) R.string.kwh_caben else R.string.litros_caben),
                        error = error == R.string.err_deposito, teclado = KeyboardType.Number,
                    )
                }
                Spacer(Modifier.height(10.dp))
                CampoTexto(stringResource(R.string.coche_nombre), nombre, { nombre = it }, ayuda = stringResource(R.string.coche_nombre_ayuda))
                error?.let {
                    Spacer(Modifier.height(10.dp))
                    CajaAviso(stringResource(it), error = true)
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.coche_consumo_ayuda), style = MaterialTheme.typography.bodySmall, color = sup.suave)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cons = Ministerio.num(consumo)
                val dep = Ministerio.num(deposito)
                error = when {
                    nombre.isBlank() && marca.isBlank() && modelo.isBlank() -> R.string.err_coche_nombre
                    cons == null || cons < 2 || cons > 40 -> R.string.err_consumo
                    dep == null || dep < (if (combustible.esElectrico) 5 else 15) || dep > 200 -> R.string.err_deposito
                    else -> null
                }
                if (error == null) onGuardar(
                    inicial.copy(
                        tipo = tipo,
                        nombre = nombre.trim(), marca = marca.trim(), modelo = modelo.trim(), anio = anio.trim(),
                        combustible = combustible, consumo = cons!!, deposito = dep!!,
                    )
                )
            }) { Text(stringResource(R.string.guardar)) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) } },
        containerColor = sup.tarjeta,
    )
}

fun iconoVehiculo(t: es.dashcams.gasolineras.datos.TipoVehiculo) = when (t) {
    es.dashcams.gasolineras.datos.TipoVehiculo.COCHE -> Icons.Filled.DirectionsCar
    es.dashcams.gasolineras.datos.TipoVehiculo.MOTO -> Icons.Filled.TwoWheeler
    es.dashcams.gasolineras.datos.TipoVehiculo.FURGONETA -> Icons.Filled.AirportShuttle
    es.dashcams.gasolineras.datos.TipoVehiculo.CAMION -> Icons.Filled.LocalShipping
}

fun nombreTipoVehiculo(t: es.dashcams.gasolineras.datos.TipoVehiculo) = when (t) {
    es.dashcams.gasolineras.datos.TipoVehiculo.COCHE -> R.string.tipo_coche
    es.dashcams.gasolineras.datos.TipoVehiculo.MOTO -> R.string.tipo_moto
    es.dashcams.gasolineras.datos.TipoVehiculo.FURGONETA -> R.string.tipo_furgoneta
    es.dashcams.gasolineras.datos.TipoVehiculo.CAMION -> R.string.tipo_camion
}
