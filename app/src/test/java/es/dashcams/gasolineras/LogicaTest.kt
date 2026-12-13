package es.dashcams.gasolineras

import es.dashcams.gasolineras.datos.Estacion
import es.dashcams.gasolineras.datos.Geo
import es.dashcams.gasolineras.datos.ListaPrecios
import es.dashcams.gasolineras.datos.Punto
import es.dashcams.gasolineras.logica.Cerca
import es.dashcams.gasolineras.logica.Coche
import es.dashcams.gasolineras.logica.Exportar
import es.dashcams.gasolineras.logica.Formato
import es.dashcams.gasolineras.logica.Junto
import es.dashcams.gasolineras.logica.Planificador
import es.dashcams.gasolineras.logica.Tercio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

class LogicaTest {

    private fun est(id: String, lat: Double, lng: Double, precio: Double, publica: Boolean = true) =
        Estacion(id, lat, lng, "REPSOL", "CALLE MAYOR, 1", "Pueblo", "L-D: 24H", publica, precio)

    // ---------- geometría ----------

    @Test
    fun distanciaMadridBarcelona() {
        val d = Geo.dist(Punto(40.4168, -3.7038), Punto(41.3874, 2.1686))
        assertTrue("$d", abs(d - 505) < 5)
    }

    @Test
    fun espana() {
        assertTrue(Geo.enEspana(Punto(28.1, -15.4))) // Canarias
        assertTrue(Geo.enEspana(Punto(39.57, 2.65))) // Mallorca
        assertFalse(Geo.enEspana(Punto(48.85, 2.35))) // París
        assertFalse(Geo.enEspana(null))
    }

    @Test
    fun circuloDeNuevePuntos() {
        val c = Geo.circulo(Punto(40.0, -3.0), 10.0)
        assertEquals(9, c.size)
        c.drop(1).forEach { assertEquals(10.0, Geo.dist(c[0], it), 0.2) }
    }

    @Test
    fun polilinea() {
        // Ejemplo de la documentación de Google (precisión 5)
        val p = Geo.decodificar("_p~iF~ps|U_ulLnnqC_mqNvxq`@", 5)
        assertEquals(3, p.size)
        assertEquals(38.5, p[0].lat, 1e-6); assertEquals(-120.2, p[0].lng, 1e-6)
        assertEquals(40.7, p[1].lat, 1e-6); assertEquals(-120.95, p[1].lng, 1e-6)
        assertEquals(43.252, p[2].lat, 1e-6); assertEquals(-126.453, p[2].lng, 1e-6)
    }

    // ---------- formatos ----------

    @Test
    fun formatos() {
        assertEquals("1,389", Formato.precio(1.389))
        assertEquals("1,390", Formato.precio(1.39))
        assertEquals("55,56 €", Formato.euros(55.556))
        assertEquals("457 m", Formato.km(0.4567))
        assertEquals("5,6 km", Formato.km(5.56))
        assertEquals("12 km", Formato.km(12.3))
        assertEquals("12.345 km", Formato.km(12345.0))
        assertEquals("3,2", Formato.cts(-3.21))
        assertEquals("3", Formato.cts(3.0))
        assertEquals("Repsol - Av. De La Paz (Esq. Sol)", Formato.titulo("REPSOL - AV. DE LA PAZ (ESQ. SOL)"))
        assertEquals("Ballenoil", Formato.titulo("BALLENOIL"))
        assertEquals("4:31", Formato.horaDe("10/12/2026 4:31:05"))
        assertNull(Formato.horaDe(""))
        assertEquals("10/12/2026 14:00:00", Formato.masReciente(listOf("10/12/2026 4:31:05", "10/12/2026 14:00:00", "09/12/2026 23:30:00")))
        assertEquals(1 to 5, Formato.horasMin(3900.0))
        assertEquals("ruta-a-coruna-lleida", "ruta-" + Formato.nombreArchivo("A Coruña → Lleida"))
    }

    // ---------- cerca de mí ----------

    @Test
    fun cercaOrdenaYFiltra() {
        val p = Punto(40.0, -3.0)
        val l1 = ListaPrecios(
            "10/12/2026 4:30:00", listOf(
                est("1", 40.01, -3.0, 1.50),
                est("2", 40.02, -3.0, 1.40),
                est("3", 41.0, -3.0, 1.10), // a 111 km: fuera
                est("4", 40.03, -3.0, 1.30, publica = false),
            )
        )
        val l2 = ListaPrecios("10/12/2026 5:00:00", listOf(est("2", 40.02, -3.0, 1.40), est("5", 40.0, -3.01, 1.40)))
        val r = Cerca.calcular(p, 10, listOf(l1, l2))
        assertEquals(listOf("4", "5", "2", "1"), r.todas.map { it.e.id }) // por precio y, a igual precio, por distancia
        assertEquals(listOf("5", "2", "1"), r.publicas.map { it.e.id })
        assertEquals((1.40 + 1.40 + 1.50) / 3, r.media!!, 1e-9) // la media solo con las de venta al público
        assertEquals("10/12/2026 5:00:00", r.fecha)
        assertEquals(Tercio.BARATO, r.tercio(r.publicas[0]))
        assertEquals(Tercio.CARO, r.tercio(r.publicas[2]))
        assertEquals(Tercio.RESTRINGIDA, r.tercio(r.todas[0]))
        assertEquals((r.media!! - 1.40) * 50, r.ahorro50, 1e-9)
    }

    // ---------- planificador ----------

    /** Ruta recta hacia el norte de [km] km, con un punto cada km */
    private fun rutaRecta(km: Int): List<Punto> = (0..km).map { Punto(40.0 + it / 111.195, -3.0) }

    /** Gasolinera junto a la ruta en el km [s] */
    private fun junto(id: String, s: Double, precio: Double) = Junto(est(id, 40.0 + s / 111.195, -3.0, precio), s, 0.0)

    /** Comprueba que el plan es posible: nunca por debajo del margen en ruta y llega con lo pedido */
    private fun simular(junto: List<Junto>, total: Double, c: Coche, plan: es.dashcams.gasolineras.logica.Plan) {
        val lpk = c.consumo / 100
        val seg = max(3, floor(c.deposito * 0.08).toInt())
        var litros = floor(c.deposito * c.nivel + 1e-9)
        var km = 0.0
        for (p in plan.paradas) {
            litros -= (p.j.s - km) * lpk; km = p.j.s
            assertTrue("llega a ${p.j.e.id} con $litros", litros >= seg - 1e-6)
            litros += p.litros
            assertTrue("no cabe: $litros", litros <= c.deposito + 1.0)
        }
        litros -= (total - km) * lpk
        assertTrue("llega con $litros", litros >= floor(c.deposito * c.reserva) - 1e-6)
        // El plan cuenta litros enteros hacia abajo: nunca promete más de lo que llegará
        assertTrue("llegas ${plan.llegas} > $litros", plan.llegas <= litros + 1e-6)
    }

    @Test
    fun sinParadasSiLlega() {
        val j = listOf(junto("a", 100.0, 1.5))
        val c = Coche(6.0, 50.0, 1.0, 0.25)
        val plan = Planificador.planificar(j, 300.0, c)!!
        assertTrue(plan.paradas.isEmpty())
        simular(j, 300.0, c, plan)
    }

    @Test
    fun eligeLaMasBarata() {
        val j = listOf(junto("cara", 100.0, 1.70), junto("barata", 150.0, 1.40), junto("media", 300.0, 1.55))
        val c = Coche(6.5, 50.0, 0.5, 0.25)
        val total = 600.0
        val plan = Planificador.planificar(j, total, c)
        assertNotNull(plan)
        simular(j, total, c, plan!!)
        assertTrue(plan.paradas.any { it.j.e.id == "barata" })
        assertFalse(plan.paradas.any { it.j.e.id == "cara" })
        assertTrue(plan.paradas.all { it.litros >= Planificador.MINIMO })
    }

    @Test
    fun imposibleSinGasolineras() {
        val c = Coche(8.0, 40.0, 0.1, 0.25)
        assertNull(Planificador.planificar(listOf(junto("a", 400.0, 1.5)), 800.0, c))
    }

    @Test
    fun reservaIgualALoQueLlevas() {
        // Antes no encontraba plan si «llegar con» era igual a lo que llevabas: ahora solo se exige al llegar
        val c = Coche(6.0, 50.0, 0.25, 0.25)
        val j = listOf(junto("a", 20.0, 1.5), junto("b", 200.0, 1.45))
        val plan = Planificador.planificar(j, 300.0, c)
        assertNotNull(plan)
        simular(j, 300.0, c, plan!!)
    }

    @Test
    fun gasolinerasJuntoALaRuta() {
        val ruta = rutaRecta(100)
        val acc = Planificador.acumulada(ruta)
        assertEquals(100.0, acc.last(), 0.5)
        val cerca = est("cerca", 40.0 + 50 / 111.195, -3.0 + 1.0 / (111.195 * kotlin.math.cos(Math.toRadians(40.0))), 1.4)
        val lejos = est("lejos", 40.0 + 50 / 111.195, -3.0 + 10.0 / 85.0, 1.3)
        val restringida = est("r", 40.0 + 60 / 111.195, -3.0, 1.0, publica = false)
        val j = Planificador.juntoARuta(ruta, acc, listOf(lejos, cerca, restringida), 2.0)
        assertEquals(listOf("cerca"), j.map { it.e.id })
        assertEquals(50.0, j[0].s, 0.6)
        assertEquals(1.0, j[0].desv, 0.1)
        val m = Planificador.muestras(ruta, acc)
        assertEquals(ruta.first(), m.first()); assertEquals(ruta.last(), m.last())
        assertTrue(m.size in 6..8)
    }

    // ---------- calculadora ----------

    @Test
    fun calculadora() {
        val g = es.dashcams.gasolineras.logica.Calculadora.calcular(356.0, 5.8, 1.5, idaYVuelta = true, personas = 3)
        assertEquals(712.0, g.km, 1e-9)
        assertEquals(712 * 0.058, g.litros, 1e-9)
        assertEquals(712 * 0.058 * 1.5, g.coste, 1e-9)
        assertEquals(g.coste / 3, g.porPersona, 1e-9)
        assertEquals(0.058 * 1.5, g.porKm, 1e-9)
        val solo = es.dashcams.gasolineras.logica.Calculadora.calcular(100.0, 6.0, 1.4, idaYVuelta = false, personas = 0)
        assertEquals(8.4, solo.coste, 1e-9)
        assertEquals(8.4, solo.porPersona, 1e-9) // nunca divide entre 0
        val pr = es.dashcams.gasolineras.logica.Calculadora.precios(listOf(junto("a", 1.0, 1.5), junto("b", 2.0, 1.3)))!!
        assertEquals(1.4, pr.first, 1e-9); assertEquals(1.3, pr.second, 1e-9)
        assertNull(es.dashcams.gasolineras.logica.Calculadora.precios(emptyList()))
    }

    // ---------- horarios, marcas, consumo real y tendencia ----------

    @Test
    fun horarios() {
        val H = es.dashcams.gasolineras.logica.Horario
        assertEquals(true, H.abierta("L-D: 24H", 3, 100))
        val h = "L-V: 06:00-22:00; S: 08:00-14:00"
        assertEquals(true, H.abierta(h, 0, 7 * 60))
        assertEquals(false, H.abierta(h, 0, 23 * 60))
        assertEquals(false, H.abierta(h, 5, 15 * 60))
        assertEquals(true, H.abierta(h, 5, 9 * 60))
        assertEquals(false, H.abierta(h, 6, 10 * 60))
        val partido = "L-D: 07:00-14:00 y 16:00-21:00"
        assertEquals(false, H.abierta(partido, 2, 15 * 60))
        assertEquals(true, H.abierta(partido, 2, 17 * 60))
        val noche = "L-D: 22:00-06:00"
        assertEquals(true, H.abierta(noche, 1, 23 * 60))
        assertEquals(true, H.abierta(noche, 2, 3 * 60))
        assertEquals(false, H.abierta(noche, 2, 12 * 60))
        assertEquals(true, H.abierta("L-V: 07:00-15:00; S-D: 09:00-13:00", 6, 10 * 60))
        assertNull(H.abierta("Consultar", 0, 600))
        assertNull(H.abierta("", 0, 600))
    }

    @Test
    fun marcas() {
        val M = es.dashcams.gasolineras.logica.Marcas
        assertTrue(M.esLowCost("BALLENOIL"))
        assertTrue(M.esLowCost("Plenoil"))
        assertFalse(M.esLowCost("REPSOL"))
        assertEquals("REPSOL", M.de("REPSOL BUTANO"))
        assertEquals("BP", M.de("bp"))
    }

    @Test
    fun consumoReal() {
        fun r(km: Double, l: Double, lleno: Boolean) = es.dashcams.gasolineras.datos.Repostaje(vehiculo = "v", fecha = 0, litros = l, euros = l * 1.5, km = km, lleno = lleno)
        val rs = listOf(r(1000.0, 40.0, true), r(1500.0, 30.0, true), r(2000.0, 10.0, false), r(2300.0, 12.0, true))
        assertEquals(52.0 / 1300 * 100, es.dashcams.gasolineras.logica.Consumo.real(rs)!!, 1e-9)
        assertNull(es.dashcams.gasolineras.logica.Consumo.real(listOf(r(1000.0, 40.0, true))))
        val res = es.dashcams.gasolineras.logica.Consumo.resumen(rs)
        assertEquals(92.0, res.totalLitros, 1e-9)
        assertEquals(1.5, res.precioMedio!!, 1e-9)
        assertEquals((30 + 10 + 12) * 1.5 / 1300, res.eurosKm!!, 1e-9)
    }

    @Test
    fun tendencia() {
        val T = es.dashcams.gasolineras.logica.Tendencia
        assertEquals(-3.0, T.semana(listOf(20261204 to 1.50, 20261211 to 1.47), 20261211)!!, 1e-9)
        assertNull(T.semana(listOf(20261210 to 1.50, 20261211 to 1.47), 20261211))
        // Cuatro semanas en las que el lunes siempre es 2 céntimos más barato
        val serie = (0 until 28).map { i ->
            val d = java.time.LocalDate.of(2026, 11, 2).plusDays(i.toLong()) // 2/11/2026 es lunes
            (d.year * 10000 + d.monthValue * 100 + d.dayOfMonth) to (if (d.dayOfWeek.value == 1) 1.48 else 1.50)
        }
        assertEquals(0, T.diaMasBarato(serie))
        // Histórico del servidor: vale si el último día es de hace dos días como mucho
        assertEquals(-3.0, T.semanaDesdeUltimo(listOf(20261203 to 1.50, 20261210 to 1.47), 20261211)!!, 1e-9)
        assertNull(T.semanaDesdeUltimo(listOf(20261201 to 1.50, 20261208 to 1.47), 20261211))
        assertEquals(31L, T.diasEntre(20261130, 20261231))
    }

    // ---------- exportar ----------

    @Test
    fun enlaces() {
        val o = Punto(40.4168, -3.7038)
        val d = Punto(41.3874, 2.1686)
        val p = listOf(Punto(41.0, -1.0), Punto(41.2, 0.5))
        val g = Exportar.googleRuta(o, d, p)
        assertTrue(g, g.startsWith("https://www.google.com/maps/dir/?api=1&origin=40.41680,-3.70380&destination=41.38740,2.16860&travelmode=driving&waypoints="))
        assertTrue(g, g.endsWith("41.00000%2C-1.00000%7C41.20000%2C0.50000"))
        assertEquals("https://waze.com/ul?ll=41.00000,-1.00000&navigate=yes", Exportar.wazeRuta(d, p))
        assertEquals("https://waze.com/ul?ll=41.38740,2.16860&navigate=yes", Exportar.wazeRuta(d, emptyList()))
        val gpx = Exportar.gpx("A → B", Exportar.Wpt(o, "Salida: A"), listOf(Exportar.Wpt(p[0], "1. Repsol 1,389 €/l", "Calle & Co")), Exportar.Wpt(d, "Destino: B"), List(7000) { o })
        assertTrue(gpx.contains("<desc>Calle &amp; Co</desc>"))
        assertEquals(3, Regex("<wpt ").findAll(gpx).count())
        assertEquals(3, Regex("<rtept ").findAll(gpx).count())
        assertTrue(Regex("<trkpt ").findAll(gpx).count() <= 3500)
    }
}
