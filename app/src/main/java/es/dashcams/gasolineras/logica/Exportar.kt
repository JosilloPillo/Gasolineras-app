package es.dashcams.gasolineras.logica

import es.dashcams.gasolineras.datos.Punto
import java.net.URLEncoder
import java.util.Locale

/** Enlaces a navegadores y archivo GPX de un viaje */
object Exportar {
    private fun c5(p: Punto) = String.format(Locale.US, "%.5f,%.5f", p.lat, p.lng)
    private fun c(p: Punto) = "${p.lat},${p.lng}"

    fun googleRuta(o: Punto, d: Punto, paradas: List<Punto>): String {
        val wp = if (paradas.isEmpty()) "" else
            "&waypoints=" + URLEncoder.encode(paradas.joinToString("|") { c5(it) }, "UTF-8")
        return "https://www.google.com/maps/dir/?api=1&origin=${c5(o)}&destination=${c5(d)}&travelmode=driving$wp"
    }

    /** Apple Maps y Waze solo aceptan un destino: la primera parada o, si no hay, el destino */
    fun appleRuta(o: Punto, d: Punto, paradas: List<Punto>) =
        "https://maps.apple.com/?saddr=${c5(o)}&daddr=${c5(paradas.firstOrNull() ?: d)}&dirflg=d"

    fun wazeRuta(d: Punto, paradas: List<Punto>) = waze(paradas.firstOrNull() ?: d)

    fun google(p: Punto) = "https://www.google.com/maps/dir/?api=1&destination=${c(p)}"
    fun apple(p: Punto) = "https://maps.apple.com/?daddr=${c(p)}&dirflg=d"
    fun waze(p: Punto) = "https://waze.com/ul?ll=${c5(p)}&navigate=yes"

    /** Enlace a la misma búsqueda en la web (la app también lo abre) */
    fun enlaceBusqueda(p: Punto, clave: String, km: Int) =
        "https://dashcams.es/gasolineras-baratas?lat=" + String.format(Locale.US, "%.4f", p.lat) +
            "&lng=" + String.format(Locale.US, "%.4f", p.lng) + "&c=$clave&km=$km"

    fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** Un punto con nombre y descripción opcional */
    data class Wpt(val p: Punto, val nombre: String, val desc: String? = null)

    /**
     * GPX 1.1: puntos de salida, paradas y destino; una ruta con ellos y el trazado de OSRM reducido
     * a unos 3.000 puntos como mucho.
     */
    fun gpx(nombre: String, salida: Wpt, paradas: List<Wpt>, destino: Wpt, trazado: List<Punto>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"dashcams.es\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        sb.append("<metadata><name>").append(xml(nombre)).append("</name></metadata>\n")
        fun wpt(w: Wpt) {
            sb.append("<wpt lat=\"${w.p.lat}\" lon=\"${w.p.lng}\"><name>").append(xml(w.nombre)).append("</name>")
            if (w.desc != null) sb.append("<desc>").append(xml(w.desc)).append("</desc>")
            sb.append("</wpt>\n")
        }
        wpt(salida); paradas.forEach { wpt(it) }; wpt(destino)
        sb.append("<rte><name>").append(xml(nombre)).append("</name>\n")
        (listOf(salida) + paradas + destino).forEach {
            sb.append("<rtept lat=\"${it.p.lat}\" lon=\"${it.p.lng}\"></rtept>\n")
        }
        sb.append("</rte>\n<trk><name>").append(xml(nombre)).append("</name><trkseg>\n")
        val paso = maxOf(1, trazado.size / 3000)
        trazado.forEachIndexed { i, q ->
            if (i % paso == 0) sb.append(String.format(Locale.US, "<trkpt lat=\"%.5f\" lon=\"%.5f\"></trkpt>\n", q.lat, q.lng))
        }
        sb.append("</trkseg></trk>\n</gpx>\n")
        return sb.toString()
    }
}
