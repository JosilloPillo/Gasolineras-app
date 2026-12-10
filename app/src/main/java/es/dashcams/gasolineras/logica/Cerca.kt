package es.dashcams.gasolineras.logica

import es.dashcams.gasolineras.datos.Estacion
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.ListaPrecios
import es.dashcams.gasolineras.datos.Punto

/** Una gasolinera de «Cerca de mí», con su distancia al punto de búsqueda */
data class Cercana(val e: Estacion, val km: Double)

/** Color de la etiqueta del mapa: tercio barato, medio, caro o restringida */
enum class Tercio { BARATO, MEDIO, CARO, RESTRINGIDA }

data class ResultadoCerca(
    val fecha: String,
    val radioKm: Int,
    val todas: List<Cercana>,
    val media: Double?,
    val min: Double?,
    val max: Double?,
) {
    val publicas get() = todas.filter { it.e.publica }
    val restringidas get() = todas.filter { !it.e.publica }

    /** La más barata de venta al público */
    val mejor get() = publicas.firstOrNull()

    /** Lo que ahorras en un depósito de 50 litros frente a la media */
    val ahorro50: Double get() {
        val m = media ?: return 0.0
        val b = mejor ?: return 0.0
        return (m - b.e.precio) * 50
    }

    fun tercio(c: Cercana): Tercio {
        if (!c.e.publica) return Tercio.RESTRINGIDA
        val lo = min ?: return Tercio.MEDIO
        val hi = max ?: return Tercio.MEDIO
        if (hi == lo) return Tercio.MEDIO
        val f = (c.e.precio - lo) / (hi - lo)
        return when {
            f <= .33 -> Tercio.BARATO
            f <= .66 -> Tercio.MEDIO
            else -> Tercio.CARO
        }
    }

    /** Diferencia con la media en céntimos (negativa = más barata) */
    fun difCts(c: Cercana): Double? = media?.let { (c.e.precio - it) * 100 }
}

object Cerca {
    /** Junta las listas sin repetir, se queda con las que están dentro del radio y las ordena por precio y distancia */
    fun calcular(p: Punto, radioKm: Int, listas: List<ListaPrecios>): ResultadoCerca {
        val vistos = HashSet<String>()
        val cerca = ArrayList<Cercana>()
        for (l in listas) for (e in l.estaciones) {
            if (!vistos.add(e.id)) continue
            val k = Geo.dist(p, e.punto)
            if (k <= radioKm) cerca += Cercana(e, k)
        }
        cerca.sortWith(compareBy<Cercana> { it.e.precio }.thenBy { it.km })
        val pub = cerca.filter { it.e.publica }
        val pr = (pub.ifEmpty { cerca }).map { it.e.precio }
        return ResultadoCerca(
            fecha = Formato.masReciente(listas.map { it.fecha }),
            radioKm = radioKm,
            todas = cerca,
            media = if (pr.isEmpty()) null else pr.average(),
            min = pr.minOrNull(),
            max = pr.maxOrNull(),
        )
    }
}
