package es.dashcams.gasolineras.logica

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Formatos de España en todos los idiomas: coma decimal y punto de miles (1,389 €/l · 12.345 km) */
object Formato {
    private val simbolos = DecimalFormatSymbols(Locale.ROOT).apply {
        decimalSeparator = ','
        groupingSeparator = '.'
        minusSign = '−'
    }

    private fun fmt(patron: String) = DecimalFormat(patron, simbolos).apply {
        roundingMode = java.math.RoundingMode.HALF_UP
    }

    /** Número con exactamente [d] decimales */
    fun num(n: Double, d: Int): String =
        fmt(if (d == 0) "#,##0" else "#,##0." + "0".repeat(d)).format(n)

    /** Número con hasta [d] decimales */
    fun numMax(n: Double, d: Int): String =
        fmt(if (d == 0) "#,##0" else "#,##0." + "#".repeat(d)).format(n)

    fun precio(n: Double) = num(n, 3)
    fun euros(n: Double) = num(n, 2) + " €"
    fun litros(n: Double) = num(n, 0)

    /** Menos de 1 km en metros; por debajo de 10 km con un decimal */
    fun km(n: Double): String =
        if (n < 1) "${(n * 1000).roundToInt()} m"
        else numMax(n, if (n < 10) 1 else 0) + " km"

    /** Diferencia con la media en céntimos (ya sin signo) */
    fun cts(dif: Double): String = numMax(abs(dif), 1)

    /** «Rótulo» en mayúsculas → «Tipo Título» */
    fun titulo(s: String): String {
        val b = StringBuilder(s.lowercase(Locale.ROOT))
        var anterior: Char? = null
        for (i in b.indices) {
            val c = b[i]
            if (Character.isLetter(c) && (anterior == null || anterior.isWhitespace() || anterior in "-/(")) {
                b.setCharAt(i, c.uppercaseChar())
            }
            anterior = c
        }
        return b.toString()
    }

    /** Hora («4:31») de una fecha del Ministerio («10/12/2026 4:31:05») */
    fun horaDe(fecha: String): String? {
        val t = fecha.trim().split(' ').getOrNull(1) ?: return null
        val p = t.split(':')
        if (p.size < 2) return null
        return p[0].toIntOrNull()?.let { h -> "$h:${p[1].padStart(2, '0')}" }
    }

    /** Clave para comparar fechas del Ministerio y quedarse con la más reciente */
    fun ordenFecha(fecha: String): Long {
        val m = Regex("(\\d{1,2})/(\\d{1,2})/(\\d{4})\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?").find(fecha) ?: return 0
        val g = m.groupValues
        return (((((g[3].toLong() * 100 + g[2].toLong()) * 100 + g[1].toLong()) * 100 + g[4].toLong()) * 100 +
            g[5].toLong()) * 100) + (g[6].toLongOrNull() ?: 0)
    }

    /** Horas desde una fecha del Ministerio (hora de España), o null si no se entiende */
    fun horasDesde(fecha: String, ahora: java.time.ZonedDateTime = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Madrid"))): Int? {
        val m = Regex("(\\d{1,2})/(\\d{1,2})/(\\d{4})\\s+(\\d{1,2}):(\\d{2})").find(fecha) ?: return null
        val g = m.groupValues.drop(1).map { it.toInt() }
        return try {
            val f = java.time.LocalDateTime.of(g[2], g[1], g[0], g[3], g[4]).atZone(java.time.ZoneId.of("Europe/Madrid"))
            java.time.Duration.between(f, ahora).toHours().toInt()
        } catch (e: Exception) {
            null
        }
    }

    /** «11/12/2026» de un instante */
    fun fechaCorta(millis: Long): String {
        val f = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.of("Europe/Madrid"))
        return "%02d/%02d/%04d".format(f.dayOfMonth, f.monthValue, f.year)
    }

    fun masReciente(fechas: List<String>): String = fechas.maxByOrNull { ordenFecha(it) }.orEmpty()

    /** Horas y minutos: [h, min] */
    fun horasMin(segundos: Double): Pair<Int, Int> {
        val m = (segundos / 60).roundToLong().toInt()
        return (m / 60) to (m % 60)
    }

    /** Nombre de archivo sin tildes, en minúsculas y con guiones */
    fun nombreArchivo(s: String): String {
        val sinTildes = java.text.Normalizer.normalize(s.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return sinTildes.replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }
}
