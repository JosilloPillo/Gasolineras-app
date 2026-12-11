package es.dashcams.gasolineras.fondo

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.logica.Formato
import es.dashcams.gasolineras.ui.MainActivity

/** Widget de la pantalla de inicio: la más barata cerca y tu favorita */
class GasWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WidgetDatos.leer(context)
        val textos = Textos(
            vacio = context.getString(R.string.widget_vacio),
            barata = context.getString(R.string.widget_barata),
            favorita = context.getString(R.string.widget_favorita),
            combustible = d?.let { context.getString(it.combustible.nombre) }.orEmpty(),
        )
        provideContent { Contenido(d, textos) }
    }

    private class Textos(val vacio: String, val barata: String, val favorita: String, val combustible: String)

    @Composable
    private fun Contenido(d: WidgetDatos?, t: Textos) {
        val blanco = ColorProvider(Color.White)
        val amarillo = ColorProvider(Color(0xFFF9BC03))
        val suave = ColorProvider(Color(0xFFB9BCE0))
        Column(
            GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF181B50))
                .cornerRadius(20.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(R.drawable.logo), contentDescription = null, modifier = GlanceModifier.size(20.dp))
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    if (d != null) t.combustible + (if (d.hora.isNotEmpty()) " · ${d.hora}" else "") else "Gasolineras baratas",
                    style = TextStyle(color = suave, fontSize = 12.sp),
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            if (d == null || (d.precio == null && d.precioFavorita == null)) {
                Text(t.vacio, style = TextStyle(color = blanco, fontSize = 13.sp))
                return@Column
            }
            if (d.precio != null) {
                Text(t.barata + (if (d.lugar.isNotEmpty()) " · ${d.lugar}" else ""), style = TextStyle(color = suave, fontSize = 11.sp), maxLines = 1)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Formato.precio(d.precio), style = TextStyle(color = amarillo, fontSize = 26.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.width(4.dp))
                    Text(d.combustible.unidad, style = TextStyle(color = amarillo, fontSize = 12.sp))
                }
                Text(d.nombre, style = TextStyle(color = blanco, fontSize = 12.sp), maxLines = 1)
            }
            if (d.precioFavorita != null && d.favorita.isNotEmpty()) {
                Spacer(GlanceModifier.height(6.dp))
                Text(t.favorita + ": " + d.favorita, style = TextStyle(color = suave, fontSize = 11.sp), maxLines = 1)
                Text(Formato.precio(d.precioFavorita) + " " + d.combustible.unidad, style = TextStyle(color = blanco, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

class GasWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GasWidget()
}
