package es.dashcams.gasolineras.logica

import es.dashcams.gasolineras.datos.Repostaje
import java.time.Instant
import java.time.ZoneId

/** Lo que dicen los repostajes de un vehículo */
data class Resumen(
    /** l/100 km medido entre depósitos llenos (null si faltan datos) */
    val consumoReal: Double?,
    /** € gastados por mes (aaaamm → €), los últimos 12 meses */
    val porMes: List<Pair<Int, Double>>,
    val totalEuros: Double,
    val totalLitros: Double,
    val precioMedio: Double?,
    /** € por km entre el primer y el último repostaje con kilómetros */
    val eurosKm: Double?,
)

object Consumo {
    /**
     * Consumo real: entre dos repostajes con el depósito lleno, los litros echados desde el primero
     * (sin contarlo) hasta el segundo (incluido), entre los km recorridos. Se suman todos los tramos.
     */
    fun real(rs: List<Repostaje>): Double? {
        val conKm = rs.filter { it.km != null }.sortedBy { it.km }
        var litros = 0.0
        var km = 0.0
        var desde: Repostaje? = null
        var acumulado = 0.0
        for (r in conKm) {
            if (desde == null) {
                if (r.lleno) desde = r
                continue
            }
            acumulado += r.litros
            if (r.lleno) {
                val d = r.km!! - desde.km!!
                if (d > 0) {
                    litros += acumulado; km += d
                }
                desde = r; acumulado = 0.0
            }
        }
        if (km < 50) return null
        return litros / km * 100
    }

    fun resumen(rs: List<Repostaje>, zona: ZoneId = ZoneId.of("Europe/Madrid")): Resumen {
        val porMes = rs.groupBy {
            val f = Instant.ofEpochMilli(it.fecha).atZone(zona)
            f.year * 100 + f.monthValue
        }.mapValues { (_, l) -> l.sumOf { it.euros } }.toList().sortedBy { it.first }.takeLast(12)
        val litros = rs.sumOf { it.litros }
        val euros = rs.sumOf { it.euros }
        val conKm = rs.filter { it.km != null }.sortedBy { it.km }
        val eurosKm = if (conKm.size >= 2) {
            val d = conKm.last().km!! - conKm.first().km!!
            // El primer repostaje es combustible para después: no cuenta en el tramo
            if (d > 50) conKm.drop(1).sumOf { it.euros } / d else null
        } else null
        return Resumen(real(rs), porMes, euros, litros, if (litros > 0) euros / litros else null, eurosKm)
    }
}

/** Histórico de precios guardado en el móvil */
object Tendencia {
    /** aaaammdd de un instante en España */
    fun dia(millis: Long = System.currentTimeMillis()): Int {
        val f = Instant.ofEpochMilli(millis).atZone(ZoneId.of("Europe/Madrid"))
        return f.year * 10000 + f.monthValue * 100 + f.dayOfMonth
    }

    private fun fecha(d: Int) = java.time.LocalDate.of(d / 10000, d / 100 % 100, d % 100)

    /** Diferencia en céntimos con el precio de hace unos 7 días (entre 5 y 10), o null */
    fun semana(serie: List<Pair<Int, Double>>, hoy: Int): Double? {
        val h = serie.lastOrNull { it.first == hoy } ?: return null
        val f = fecha(hoy)
        val antes = serie.filter {
            val dias = java.time.temporal.ChronoUnit.DAYS.between(fecha(it.first), f)
            dias in 5..10
        }.minByOrNull { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(fecha(it.first), f) - 7) } ?: return null
        return (h.second - antes.second) * 100
    }

    /** Días entre dos fechas aaaammdd */
    fun diasEntre(a: Int, b: Int): Long = java.time.temporal.ChronoUnit.DAYS.between(fecha(a), fecha(b))

    /** Como [semana], pero desde el último día de la serie si es de hoy, ayer o anteayer (histórico del servidor) */
    fun semanaDesdeUltimo(serie: List<Pair<Int, Double>>, hoy: Int): Double? {
        val u = serie.lastOrNull() ?: return null
        if (diasEntre(u.first, hoy) !in 0..2) return null
        return semana(serie, u.first)
    }

    /** Día de la semana más barato (0 = lunes) si hay 3 semanas de datos y la diferencia es de medio céntimo o más */
    fun diaMasBarato(serie: List<Pair<Int, Double>>): Int? {
        if (serie.size < 15) return null
        val dias = serie.map { fecha(it.first) }
        if (java.time.temporal.ChronoUnit.DAYS.between(dias.first(), dias.last()) < 20) return null
        // Diferencia con la media de su semana, para quitar la tendencia
        val porSemana = serie.groupBy { fecha(it.first).let { d -> d.year * 100 + d.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR) } }
            .mapValues { (_, l) -> l.map { it.second }.average() }
        val difs = serie.groupBy { fecha(it.first).dayOfWeek.value - 1 }.mapValues { (_, l) ->
            l.map { p ->
                val d = fecha(p.first)
                p.second - porSemana.getValue(d.year * 100 + d.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR))
            }.average()
        }
        val mejor = difs.minByOrNull { it.value } ?: return null
        return if (mejor.value <= -0.005) mejor.key else null
    }
}
