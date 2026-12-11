package es.dashcams.gasolineras.logica

/** Lo que cuesta un trayecto */
data class Gasto(
    /** km totales (con la vuelta si la hay) */
    val km: Double,
    val litros: Double,
    val coste: Double,
    val porPersona: Double,
    val porKm: Double,
)

object Calculadora {
    /** [consumo] en l/100 km, [precio] en €/l (o €/kg). Con [idaYVuelta] se dobla la distancia. */
    fun calcular(kmIda: Double, consumo: Double, precio: Double, idaYVuelta: Boolean, personas: Int): Gasto {
        val km = if (idaYVuelta) kmIda * 2 else kmIda
        val litros = km * consumo / 100
        val coste = litros * precio
        val n = personas.coerceAtLeast(1)
        return Gasto(km, litros, coste, coste / n, if (km > 0) coste / km else 0.0)
    }

    /** Precio medio de las gasolineras junto a la ruta y el más barato */
    fun precios(junto: List<Junto>): Pair<Double, Double>? {
        if (junto.isEmpty()) return null
        return junto.map { it.e.precio }.average() to junto.minOf { it.e.precio }
    }
}
