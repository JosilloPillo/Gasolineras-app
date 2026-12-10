package es.dashcams.gasolineras.logica

import es.dashcams.gasolineras.datos.Estacion
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.Punto
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Gasolinera junto a la ruta: [s] = km de la ruta donde queda, [desv] = km hasta la ruta */
data class Junto(val e: Estacion, val s: Double, val desv: Double)

/** Una parada del plan: cuántos litros echar y cuánto cuesta */
data class Parada(val j: Junto, val litros: Int) {
    val coste get() = litros * j.e.precio
}

data class Coche(
    /** l/100 km */
    val consumo: Double,
    /** litros que caben */
    val deposito: Double,
    /** fracción del depósito que llevas ahora (0,1 · 0,25 · 0,5 · 0,75 · 1) */
    val nivel: Double,
    /** fracción con la que quieres llegar (0,1 · 0,25 · 0,5) */
    val reserva: Double,
)

data class Plan(
    val paradas: List<Parada>,
    /** litros con los que llegas */
    val llegas: Int,
) {
    val coste get() = paradas.sumOf { it.coste }
    val litros get() = paradas.sumOf { it.litros }
}

/**
 * El planificador de paradas de la web, igual: gasolineras junto a la ruta con una rejilla de tramos
 * y plan óptimo por programación dinámica sobre (gasolinera, litros enteros en el depósito).
 */
object Planificador {
    const val CELDA = 0.05
    const val PARADA = 1.5
    const val MINIMO = 5
    const val VALOR_SOBRANTE = 0.98

    /** Distancia acumulada (km) en cada punto de la ruta */
    fun acumulada(p: List<Punto>): DoubleArray {
        val acc = DoubleArray(p.size)
        for (i in 1 until p.size) acc[i] = acc[i - 1] + Geo.dist(p[i - 1], p[i])
        return acc
    }

    /** Un punto de la ruta cada [cadaKm] km, más el final (para saber las provincias) */
    fun muestras(p: List<Punto>, acc: DoubleArray, cadaKm: Double = 20.0): List<Punto> {
        val m = ArrayList<Punto>()
        var sig = 0.0
        for (i in p.indices) if (acc[i] >= sig) {
            m += p[i]; sig += cadaKm
        }
        if (p.isNotEmpty()) m += p.last()
        return m
    }

    private fun clave(a: Int, b: Int): Long = (a.toLong() shl 32) or (b.toLong() and 0xffffffffL)

    /** Gasolineras de venta al público a [desvioKm] o menos de la ruta, ordenadas por su km en la ruta */
    fun juntoARuta(p: List<Punto>, acc: DoubleArray, estaciones: List<Estacion>, desvioKm: Double): List<Junto> {
        if (p.size < 2) return emptyList()
        val rej = HashMap<Long, MutableList<Int>>()
        for (i in 0 until p.size - 1) {
            val la = floor(min(p[i].lat, p[i + 1].lat) / CELDA).toInt()
            val lb = floor(max(p[i].lat, p[i + 1].lat) / CELDA).toInt()
            val na = floor(min(p[i].lng, p[i + 1].lng) / CELDA).toInt()
            val nb = floor(max(p[i].lng, p[i + 1].lng) / CELDA).toInt()
            for (x in la..lb) for (y in na..nb) rej.getOrPut(clave(x, y)) { ArrayList() }.add(i)
        }
        val lat0 = Geo.rad(40.0)
        val cosLat0 = cos(lat0)
        fun xy(q: Punto) = doubleArrayOf(Geo.rad(q.lng) * Geo.R * cosLat0, Geo.rad(q.lat) * Geo.R)
        val rango = ceil((desvioKm / 111) / CELDA).toInt() + 1
        val vistos = HashSet<String>()
        val junto = ArrayList<Junto>()
        for (e in estaciones) {
            if (!e.publica || !vistos.add(e.id)) continue
            val cx = floor(e.lat / CELDA).toInt()
            val cy = floor(e.lng / CELDA).toInt()
            val seg = HashSet<Int>()
            for (x in cx - rango..cx + rango) for (y in cy - rango..cy + rango) rej[clave(x, y)]?.let { seg.addAll(it) }
            if (seg.isEmpty()) continue
            val q = xy(e.punto)
            var best = Double.POSITIVE_INFINITY
            var bs = 0.0
            for (i in seg) {
                val a = xy(p[i])
                val b = xy(p[i + 1])
                val dx = b[0] - a[0]
                val dy = b[1] - a[1]
                val l2 = dx * dx + dy * dy
                var t = if (l2 > 0) ((q[0] - a[0]) * dx + (q[1] - a[1]) * dy) / l2 else 0.0
                t = t.coerceIn(0.0, 1.0)
                val d = hypot(a[0] + t * dx - q[0], a[1] + t * dy - q[1])
                if (d < best) {
                    best = d; bs = acc[i] + t * (acc[i + 1] - acc[i])
                }
            }
            if (best <= desvioKm) junto += Junto(e, bs, best)
        }
        junto.sortBy { it.s }
        return junto
    }

    /**
     * Plan de mínimo gasto. En cada gasolinera elegida se echa lo justo para llegar a la siguiente (mínimo
     * [MINIMO] litros) o se llena. Cada parada cuesta además [PARADA] € y el desvío de ida y vuelta.
     * Lo que sobra al llegar vale [VALOR_SOBRANTE] × el precio más barato. Por el camino nunca se baja del
     * margen de seguridad (8 % del depósito, mínimo 3 l) y al llegar nunca de lo pedido.
     * Devuelve null si no hay forma de llegar.
     */
    fun planificar(junto: List<Junto>, totalKm: Double, coche: Coche): Plan? {
        val lpk = coche.consumo / 100
        val cap = floor(coche.deposito).toInt()
        val minL = floor(coche.deposito * coche.reserva).toInt()
        val seg = max(3, floor(coche.deposito * 0.08).toInt())
        val valorSobra = (junto.minOfOrNull { it.e.precio } ?: 0.0) * VALOR_SOBRANTE
        val f0 = floor(coche.deposito * coche.nivel + 1e-9).toInt().coerceIn(0, cap)
        val n = junto.size
        val nn = n + 2
        val nf = cap + 1
        val s = DoubleArray(nn).also { a -> junto.forEachIndexed { i, j -> a[i + 1] = j.s }; a[nn - 1] = totalKm }
        val pr = DoubleArray(nn).also { a -> junto.forEachIndexed { i, j -> a[i + 1] = j.e.precio } }
        val desv = DoubleArray(nn).also { a -> junto.forEachIndexed { i, j -> a[i + 1] = 2 * j.desv * lpk * j.e.precio } }
        val co = DoubleArray(nn * nf) { Double.POSITIVE_INFINITY }
        val padre = IntArray(nn * nf) { -1 }
        val compra = ShortArray(nn * nf)
        co[f0] = 0.0
        var mejorFin = Double.POSITIVE_INFINITY
        var finF = -1

        for (a in 0 until nn - 1) {
            for (f in 0 until nf) {
                val c0 = co[a * nf + f]
                if (c0 == Double.POSITIVE_INFINITY) continue
                for (b in a + 1 until nn) {
                    val d = (s[b] - s[a]) * lpk
                    val fin = b == nn - 1
                    val minimo = if (fin) minL else seg
                    val need = ceil(d + minimo - f).toInt()
                    if (need > (if (a == 0) 0 else cap - f)) {
                        if (fin) continue
                        break // ni llenando se llega: a las siguientes, menos
                    }
                    val ops: List<Int> = if (a == 0) listOf(0) else
                        listOf(max(need, MINIMO), cap - f).distinct().filter { it >= need && it <= cap - f && it > 0 }
                    for (q in ops) {
                        val fl = floor(f + q - d + 1e-9).toInt()
                        if (fl < minimo) continue
                        val cc = c0 + if (a == 0) 0.0 else q * pr[a] + PARADA + desv[a]
                        if (fin) {
                            val tot = cc - (fl - minL) * valorSobra
                            if (tot < mejorFin) {
                                mejorFin = tot; finF = fl
                                val k = b * nf + fl
                                padre[k] = a * nf + f; compra[k] = q.toShort(); co[k] = cc
                            }
                            continue
                        }
                        val k = b * nf + min(cap, fl)
                        if (cc < co[k]) {
                            co[k] = cc; padre[k] = a * nf + f; compra[k] = q.toShort()
                        }
                    }
                }
            }
        }
        if (finF < 0) return null
        val paradas = ArrayList<Parada>()
        var k = (nn - 1) * nf + finF
        while (padre[k] >= 0) {
            val pk = padre[k]
            val a = pk / nf
            val q = compra[k].toInt()
            if (a > 0 && q > 0) paradas.add(0, Parada(junto[a - 1], q))
            k = pk
        }
        return Plan(paradas, finF)
    }
}
