package es.dashcams.gasolineras.datos

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Un punto en grados WGS84 */
data class Punto(val lat: Double, val lng: Double)

object Geo {
    /** Radio medio de la Tierra en km */
    const val R = 6371.0088

    fun rad(x: Double) = x * Math.PI / 180.0

    /** Distancia en km por la fórmula del semiverseno */
    fun dist(a: Punto, b: Punto): Double {
        val dl = rad(b.lat - a.lat)
        val dn = rad(b.lng - a.lng)
        val h = sin(dl / 2).let { it * it } +
            cos(rad(a.lat)) * cos(rad(b.lat)) * sin(dn / 2).let { it * it }
        return 2 * R * asin(min(1.0, sqrt(h)))
    }

    /** España, con Canarias y Baleares */
    fun enEspana(p: Punto?): Boolean =
        p != null && p.lat > 27 && p.lat < 44.5 && p.lng > -18.5 && p.lng < 4.6

    /** El punto [p] y 8 puntos del borde de un círculo de [km], cada 45° */
    fun circulo(p: Punto, km: Double): List<Punto> {
        val lista = mutableListOf(p)
        val d = km / 111.2
        var a = 0
        while (a < 360) {
            lista += Punto(
                p.lat + d * cos(rad(a.toDouble())),
                p.lng + d * sin(rad(a.toDouble())) / cos(rad(p.lat)),
            )
            a += 45
        }
        return lista
    }

    /** Decodifica una polilínea de Google/OSRM con [precision] decimales (OSRM: polyline6) */
    fun decodificar(s: String, precision: Int = 6): List<Punto> {
        val f = Math.pow(10.0, precision.toDouble())
        val pts = ArrayList<Punto>()
        var i = 0
        var la = 0L
        var ln = 0L
        while (i < s.length) {
            for (k in 0..1) {
                var b: Int
                var sh = 0
                var r = 0L
                do {
                    b = s[i++].code - 63
                    r = r or ((b and 31).toLong() shl sh)
                    sh += 5
                } while (b >= 32 && i < s.length)
                val d = if ((r and 1L) != 0L) (r shr 1).inv() else (r shr 1)
                if (k == 1) ln += d else la += d
            }
            pts += Punto(la / f, ln / f)
        }
        return pts
    }
}
