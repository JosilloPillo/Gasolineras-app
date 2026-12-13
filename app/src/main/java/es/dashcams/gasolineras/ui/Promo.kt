package es.dashcams.gasolineras.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.logica.Tendencia

/**
 * Enlaces a Dashcams España (los que hacemos la app). No hay anuncios de terceros ni enlaces de afiliado
 * en la app: las recomendaciones de dashcams llevan al recomendador de la web, que es donde están.
 */
object Enlaces {
    const val CANAL = "https://www.youtube.com/@DashcamsEsp"
    const val INSTAGRAM = "https://www.instagram.com/dashcams.esp/"
    const val TIKTOK = "https://www.tiktok.com/@dashcams.esp"

    /** Página de dashcams.es con la campaña para saber cuántas visitas llegan desde la app (sin datos personales) */
    fun web(ruta: String, campana: String) =
        "https://dashcams.es$ruta?utm_source=gasolineras-app&utm_medium=app&utm_campaign=$campana"

    fun tienda(campana: String) =
        "https://tienda.dashcams.es/?utm_source=gasolineras-app&utm_medium=app&utm_campaign=$campana"

    fun appDashcam(campana: String) =
        "https://play.google.com/store/apps/details?id=es.dashcams.app&referrer=utm_source%3Dgasolineras-app%26utm_campaign%3D$campana"
}

private class Boton(@StringRes val texto: Int, val url: String)

private class Promo(@StringRes val titulo: Int, @StringRes val texto: Int, val botones: List<Boton>)

private fun promoCerca(): Promo {
    val c = "cerca"
    val todas = listOf(
        Promo(R.string.promo_rec_titulo, R.string.promo_rec_texto, listOf(Boton(R.string.promo_rec_boton, Enlaces.web("/recomendador", c)))),
        Promo(R.string.promo_canal_titulo, R.string.promo_canal_texto, listOf(Boton(R.string.promo_canal_boton, Enlaces.CANAL))),
        Promo(R.string.promo_app_titulo, R.string.promo_app_texto, listOf(Boton(R.string.promo_app_boton, Enlaces.appDashcam(c)))),
        Promo(R.string.promo_tienda_titulo, R.string.promo_tienda_texto, listOf(Boton(R.string.promo_tienda_boton, Enlaces.tienda(c)))),
    )
    // Cambia cada día, igual para todos
    return todas[Math.floorMod(Tendencia.dia(), todas.size)]
}

private fun promoViaje() = Promo(
    R.string.promo_viaje_titulo, R.string.promo_viaje_texto,
    listOf(
        Boton(R.string.promo_rec_boton, Enlaces.web("/recomendador", "viaje")),
        Boton(R.string.promo_viaje_movil, Enlaces.appDashcam("viaje")),
    ),
)

enum class SitioPromo { CERCA, VIAJE }

/** Tarjeta discreta de Dashcams España al final de los resultados; se oculta 30 días con la X */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaDashcams(vm: GasViewModel, acc: Acciones, sitio: SitioPromo) {
    if (!vm.promoVisible) return
    val p = if (sitio == SitioPromo.VIAJE) promoViaje() else promoCerca()
    val sup = LocalSuperficies.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = sup.tarjeta,
        border = BorderStroke(1.dp, sup.borde),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
    ) {
        Column(Modifier.padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo_dashcams), contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.promo_de), style = MaterialTheme.typography.labelSmall, color = sup.suave,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = vm::ocultarPromo) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.promo_ocultar), tint = sup.suave, modifier = Modifier.size(18.dp))
                }
            }
            Column(Modifier.padding(end = 10.dp)) {
                Text(stringResource(p.titulo), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(p.texto), style = MaterialTheme.typography.bodyMedium, color = sup.texto)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    p.botones.forEachIndexed { i, b ->
                        Pildora(stringResource(b.texto), onClick = { acc.abrir(b.url) }, activa = i == 0)
                    }
                }
            }
        }
    }
}
