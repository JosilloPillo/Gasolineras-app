package es.dashcams.gasolineras.logica

/**
 * Horarios del Ministerio: «L-D: 24H», «L-V: 06:00-22:00; S: 08:00-14:00», «L-S: 07:00-14:00 y 16:00-21:00»…
 * Días: L M X J V S D. Si no se entiende el horario, se devuelve null (no se filtra).
 */
object Horario {
    private const val DIAS = "LMXJVSD"
    private val reTramo = Regex("""^\s*([LMXJVSD](?:\s*(?:-|,|Y)\s*[LMXJVSD])*)\s*:\s*(.+)$""")
    private val reHoras = Regex("""(\d{1,2})[:.](\d{2})\s*-\s*(\d{1,2})[:.](\d{2})""")

    private class Tramo(val dias: Set<Int>, val rangos: List<IntRange>, val todoElDia: Boolean)

    private fun dias(txt: String): Set<Int>? {
        val s = HashSet<Int>()
        val partes = txt.replace(" Y ", ",").replace(" ", "").split(',').filter { it.isNotEmpty() }
        for (parte in partes) {
            if (parte.contains('-')) {
                val ab = parte.split('-')
                if (ab.size != 2 || ab[0].length != 1 || ab[1].length != 1) return null
                val ia = DIAS.indexOf(ab[0])
                val ib = DIAS.indexOf(ab[1])
                if (ia < 0 || ib < 0) return null
                var i = ia
                while (true) {
                    s += i
                    if (i == ib) break
                    i = (i + 1) % 7
                }
            } else {
                if (parte.length != 1) return null
                val i = DIAS.indexOf(parte)
                if (i < 0) return null
                s += i
            }
        }
        return s.takeIf { it.isNotEmpty() }
    }

    private fun tramos(h: String): List<Tramo>? {
        val t = h.uppercase().trim()
        if (t.isEmpty()) return null
        val l = ArrayList<Tramo>()
        for (seg in t.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
            if (!reTramo.matches(seg) && (seg == "24H" || seg == "24 H")) {
                l += Tramo((0..6).toSet(), emptyList(), true); continue
            }
            val m = reTramo.find(seg) ?: return null
            val dias = dias(m.groupValues[1]) ?: return null
            val resto = m.groupValues[2]
            if (resto.contains("24H") || resto.contains("24 H")) {
                l += Tramo(dias, emptyList(), true); continue
            }
            val rangos = reHoras.findAll(resto).map { r ->
                val g = r.groupValues.drop(1).map { it.toInt() }
                (g[0] * 60 + g[1])..(g[2] * 60 + g[3])
            }.toList()
            if (rangos.isEmpty() && !resto.contains("CERRAD")) return null
            l += Tramo(dias, rangos, false)
        }
        return l.takeIf { it.isNotEmpty() }
    }

    /**
     * ¿Está abierta? [dia] 0 = lunes … 6 = domingo; [minuto] del día (0–1439).
     * Tiene en cuenta los horarios que pasan de medianoche (22:00-06:00).
     */
    fun abierta(horario: String, dia: Int, minuto: Int): Boolean? {
        val ts = tramos(horario) ?: return null
        val ayer = (dia + 6) % 7
        for (t in ts) {
            if (dia in t.dias) {
                if (t.todoElDia) return true
                for (r in t.rangos) {
                    val ini = r.first
                    val fin = if (r.last == 0) 1440 else r.last
                    if (fin > ini) {
                        if (minuto in ini until fin) return true
                    } else if (minuto >= ini) return true // empieza hoy y acaba mañana
                }
            }
            if (ayer in t.dias && !t.todoElDia) {
                for (r in t.rangos) {
                    if (r.last in 1..r.first && minuto < r.last) return true // viene de ayer
                }
            }
        }
        return false
    }

    /** Lo mismo con la hora de ahora en España */
    fun abiertaAhora(horario: String): Boolean? {
        val ahora = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Madrid"))
        return abierta(horario, ahora.dayOfWeek.value - 1, ahora.hour * 60 + ahora.minute)
    }
}

/** Marcas «low cost» y automáticas más conocidas en España */
object Marcas {
    private val lowCost = listOf(
        "BALLENOIL", "PLENOIL", "PETROPRIX", "BONAREA", "BON AREA", "ALCAMPO", "CARREFOUR", "EROSKI", "COSTCO",
        "GASEXPRESS", "ESTACIO AUTOMATICA", "AUTOMATICA", "LOW COST", "GO FIT", "TAMOIL", "SIMPLY", "E.LECLERC", "LECLERC",
        "PETROCAT", "ENERGY CARBURANTES", "ESCLAT", "VALCARCE", "MEROIL", "HAM", "GAS EXPRESS", "AHORRAMAS", "DISA",
    )

    /** Nombre normalizado de la marca para agrupar y filtrar */
    fun de(rotulo: String): String {
        val r = rotulo.uppercase().trim().replace(Regex("\\s+"), " ")
        val conocidas = listOf("REPSOL", "CEPSA", "MOEVE", "BP", "SHELL", "GALP", "PETRONOR", "CAMPSA", "AVIA", "PETROPRIX",
            "BALLENOIL", "PLENOIL", "BONAREA", "ALCAMPO", "CARREFOUR", "EROSKI", "COSTCO", "Q8", "ESCLATOIL", "DISA", "MEROIL", "TAMOIL")
        conocidas.firstOrNull { r == it || r.startsWith("$it ") || r.contains(" $it") }?.let { return it }
        return r.split(' ').firstOrNull().orEmpty()
    }

    fun esLowCost(rotulo: String): Boolean {
        val r = rotulo.uppercase()
        return lowCost.any { r == it || r.startsWith("$it ") || r.contains(" $it") || r.startsWith(it) }
    }
}
