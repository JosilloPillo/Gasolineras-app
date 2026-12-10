package es.dashcams.gasolineras.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import es.dashcams.gasolineras.BuildConfig
import es.dashcams.gasolineras.R
import es.dashcams.gasolineras.datos.Punto
import es.dashcams.gasolineras.logica.Formato
import es.dashcams.gasolineras.logica.Tercio
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay

/** Capas WMTS del IGN (matriz GoogleMapsCompatible, la misma numeración que OpenStreetMap) */
private class IgnWmts(nombre: String, private val servicio: String, private val capa: String, private val formato: String, maxZoom: Int) :
    OnlineTileSourceBase(nombre, 0, maxZoom, 256, if (formato.endsWith("png")) ".png" else ".jpg", arrayOf("https://www.ign.es/wmts/")) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return baseUrl + servicio + "?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&LAYER=" + capa +
            "&STYLE=default&TILEMATRIXSET=GoogleMapsCompatible&TILEMATRIX=" + z + "&TILEROW=" + y + "&TILECOL=" + x +
            "&FORMAT=" + formato
    }
}

private val IGN_MAPA = IgnWmts("IGNBaseTodo", "ign-base", "IGNBaseTodo", "image/jpeg", 17)
private val IGN_FOTO = IgnWmts("PNOA", "pnoa-ma", "OI.OrthoimageCoverage", "image/jpeg", 19)
private val IGN_ETIQUETAS = IgnWmts("IGNBaseOrto", "ign-base", "IGNBaseOrto", "image/png", 17)

/** Una etiqueta de precio en el mapa */
data class Etiqueta(val p: Punto, val texto: String, val tercio: Tercio, val indice: Int, val precio: Double)

/** Todo lo que pinta el mapa */
data class ContenidoMapa(
    val busqueda: Punto? = null,
    val etiquetas: List<Etiqueta> = emptyList(),
    val ruta: List<Punto> = emptyList(),
    val salida: Punto? = null,
    val destino: Punto? = null,
    val seleccion: Int? = null,
)

private class EstadoMapa {
    var eventos: MapEventsOverlay? = null
    var etiquetasSat: TilesOverlay? = null
    var satelite: Boolean? = null
    var contenido: ContenidoMapa? = null
    var encuadre = -1
    val iconos = HashMap<String, BitmapDrawable>()
}

@Composable
fun Mapa(
    contenido: ContenidoMapa,
    satelite: Boolean,
    encuadre: Int,
    centrar: Punto?,
    onCentrado: () -> Unit,
    onTocarMapa: (Punto) -> Unit,
    onTocarEtiqueta: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val estado = remember { EstadoMapa() }
    val mapa = remember {
        Configuration.getInstance().apply {
            userAgentValue = "GasolinerasBaratas/${BuildConfig.VERSION_NAME} (Android; dashcams.es)"
            load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        }
        MapView(ctx).apply {
            setTileSource(IGN_MAPA)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            setMinZoomLevel(5.0)
            setMaxZoomLevel(19.0)
            isTilesScaledToDpi = true
            setScrollableAreaLimitLatitude(46.0, 26.0, 0)
            setScrollableAreaLimitLongitude(-20.0, 6.0, 0)
            controller.setZoom(6.0)
            controller.setCenter(GeoPoint(40.2, -3.7))
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> mapa.onResume()
                Lifecycle.Event.ON_PAUSE -> mapa.onPause()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            mapa.onDetach()
        }
    }

    AndroidView(
        factory = { mapa },
        modifier = modifier,
        update = { m ->
            pintar(m, estado, contenido, satelite, onTocarMapa, onTocarEtiqueta)
            if (estado.encuadre != encuadre) {
                estado.encuadre = encuadre
                encuadrar(m, contenido)
            }
            if (centrar != null) {
                m.controller.animateTo(GeoPoint(centrar.lat, centrar.lng), maxOf(m.zoomLevelDouble, 14.0), 400L)
                onCentrado()
            }
        },
    )
}

private fun pintar(
    m: MapView,
    st: EstadoMapa,
    c: ContenidoMapa,
    satelite: Boolean,
    onTocarMapa: (Punto) -> Unit,
    onTocarEtiqueta: (Int) -> Unit,
) {
    if (st.satelite != satelite) {
        st.satelite = satelite
        m.setTileSource(if (satelite) IGN_FOTO else IGN_MAPA)
        if (satelite && st.etiquetasSat == null) {
            st.etiquetasSat = TilesOverlay(MapTileProviderBasic(m.context, IGN_ETIQUETAS), m.context).apply {
                loadingBackgroundColor = Color.TRANSPARENT
                loadingLineColor = Color.TRANSPARENT
            }
        }
        st.contenido = null // repintar capas
    }
    if (st.contenido == c) return
    st.contenido = c
    val ctx = m.context
    val ov = m.overlays
    ov.clear()
    val eventos = st.eventos ?: MapEventsOverlay(object : MapEventsReceiver {
        override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
            onTocarMapa(Punto(p.latitude, p.longitude)); return true
        }

        override fun longPressHelper(p: GeoPoint): Boolean = false
    }).also { st.eventos = it }
    ov.add(eventos)
    if (satelite) st.etiquetasSat?.let { ov.add(it) }

    if (c.ruta.size > 1) {
        val pts = c.ruta.map { GeoPoint(it.lat, it.lng) }
        val d = ctx.resources.displayMetrics.density
        ov.add(Polyline(m).apply {
            setPoints(pts)
            outlinePaint.color = 0xD92E3170.toInt()
            outlinePaint.strokeWidth = 6 * d
            outlinePaint.strokeCap = Paint.Cap.ROUND
            infoWindow = null
        })
        ov.add(Polyline(m).apply {
            setPoints(pts)
            outlinePaint.color = 0xF2F9BC03.toInt()
            outlinePaint.strokeWidth = 3 * d
            outlinePaint.strokeCap = Paint.Cap.ROUND
            infoWindow = null
        })
    }
    fun punto(p: Punto, color: Int) {
        ov.add(Marker(m).apply {
            position = GeoPoint(p.lat, p.lng)
            icon = st.iconos.getOrPut("p$color") { BitmapDrawable(ctx.resources, circulo(ctx, color)) }
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            setOnMarkerClickListener { _, _ -> true }
        })
    }
    c.salida?.let { punto(it, 0xFF22A447.toInt()) }
    c.destino?.let { punto(it, 0xFFC8161D.toInt()) }
    c.busqueda?.let { punto(it, 0xFF2E3170.toInt()) }

    // Las caras primero y las baratas encima; la seleccionada, encima de todas
    val orden = c.etiquetas.sortedWith(
        compareBy<Etiqueta> { it.indice == c.seleccion }
            .thenBy { it.tercio != Tercio.RESTRINGIDA }
            .thenByDescending { it.precio }
    )
    for (e in orden) {
        val sel = e.indice == c.seleccion
        val clave = "e${e.tercio}|${e.texto}|$sel"
        ov.add(Marker(m).apply {
            position = GeoPoint(e.p.lat, e.p.lng)
            icon = st.iconos.getOrPut(clave) { BitmapDrawable(ctx.resources, etiqueta(ctx, e.texto, e.tercio, sel)) }
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            setOnMarkerClickListener { _, _ -> onTocarEtiqueta(e.indice); true }
        })
    }
    if (st.iconos.size > 400) st.iconos.clear()
    m.invalidate()
}

private fun encuadrar(m: MapView, c: ContenidoMapa) {
    val pts = buildList {
        c.busqueda?.let { add(it) }
        c.salida?.let { add(it) }
        c.destino?.let { add(it) }
        if (c.ruta.isNotEmpty()) addAll(c.ruta) else c.etiquetas.forEach { add(it.p) }
    }.map { GeoPoint(it.lat, it.lng) }
    if (pts.isEmpty()) return
    val hacer = {
        if (pts.size == 1) {
            m.controller.setZoom(12.0); m.controller.setCenter(pts[0])
        } else {
            val bb = BoundingBox.fromGeoPointsSafe(pts)
            val borde = (40 * m.resources.displayMetrics.density).toInt()
            m.zoomToBoundingBox(bb, false, borde)
            if (m.zoomLevelDouble > 15.0) m.controller.setZoom(15.0)
        }
    }
    if (m.width > 0 && m.height > 0) hacer() else m.addOnFirstLayoutListener { _, _, _, _, _ -> hacer() }
}

private fun circulo(ctx: Context, color: Int): Bitmap {
    val d = ctx.resources.displayMetrics.density
    val r = 8 * d
    val borde = 3 * d
    val tam = ((r + borde) * 2).toInt() + 2
    val b = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
    val cv = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = Color.WHITE
    cv.drawCircle(tam / 2f, tam / 2f, r + borde, p)
    p.color = color
    cv.drawCircle(tam / 2f, tam / 2f, r, p)
    return b
}

fun colorTercio(t: Tercio): Int = when (t) {
    Tercio.BARATO -> 0xFF1B8A3A.toInt()
    Tercio.MEDIO -> 0xFFD97A00.toInt()
    Tercio.CARO -> 0xFFC8161D.toInt()
    Tercio.RESTRINGIDA -> 0xFF6B6F86.toInt()
}

/** Etiqueta redondeada con el precio y un piquito abajo */
private fun etiqueta(ctx: Context, texto: String, t: Tercio, sel: Boolean): Bitmap {
    val d = ctx.resources.displayMetrics.density
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 13 * d
        color = Color.WHITE
        typeface = try {
            ResourcesCompat.getFont(ctx, R.font.public_sans_semibold)
        } catch (e: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }
    val padH = 7 * d
    val padV = 4 * d
    val pico = 5 * d
    val borde = if (sel) 2.5f * d else 1.5f * d
    val w = p.measureText(texto) + padH * 2 + borde * 2
    val fm = p.fontMetrics
    val h = (fm.descent - fm.ascent) + padV * 2 + borde * 2
    val b = Bitmap.createBitmap(w.toInt() + 2, (h + pico).toInt() + 2, Bitmap.Config.ARGB_8888)
    val cv = Canvas(b)
    val fondo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (sel) 0xFF1F2147.toInt() else Color.WHITE }
    val rect = RectF(0f, 0f, w, h)
    cv.drawRoundRect(rect, h / 2, h / 2, fondo)
    val path = android.graphics.Path().apply {
        moveTo(w / 2 - pico, h - borde); lineTo(w / 2, h + pico); lineTo(w / 2 + pico, h - borde); close()
    }
    cv.drawPath(path, fondo)
    val dentro = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorTercio(t) }
    val r2 = RectF(borde, borde, w - borde, h - borde)
    cv.drawRoundRect(r2, (h - 2 * borde) / 2, (h - 2 * borde) / 2, dentro)
    cv.drawText(texto, borde + padH, borde + padV - fm.ascent, p)
    return b
}

/** Texto de la etiqueta: «1,389» o, en un viaje, «1 · 1,389» */
fun textoEtiqueta(precio: Double, parada: Int? = null) =
    if (parada != null) "$parada · ${Formato.precio(precio)}" else Formato.precio(precio)
