import XCTest
@testable import Gasolineras

/// Las mismas pruebas que la app Android (app/src/test/.../LogicaTest.kt): si cambian allí, cambian aquí
final class LogicaTests: XCTestCase {
    private func est(_ id: String, _ lat: Double, _ lng: Double, _ precio: Double, publica: Bool = true) -> Estacion {
        Estacion(id: id, lat: lat, lng: lng, rotulo: "REPSOL", direccion: "CALLE MAYOR, 1", municipio: "Pueblo", horario: "L-D: 24H", publica: publica, precio: precio)
    }

    func testGeometria() {
        let d = Geo.dist(Punto(lat: 40.4168, lng: -3.7038), Punto(lat: 41.3874, lng: 2.1686))
        XCTAssert(abs(d - 505) < 5, "\(d)")
        XCTAssertTrue(Geo.enEspana(Punto(lat: 28.1, lng: -15.4)))
        XCTAssertTrue(Geo.enEspana(Punto(lat: 39.57, lng: 2.65)))
        XCTAssertFalse(Geo.enEspana(Punto(lat: 48.85, lng: 2.35)))
        XCTAssertFalse(Geo.enEspana(nil))
        let c = Geo.circulo(Punto(lat: 40, lng: -3), 10)
        XCTAssertEqual(c.count, 9)
        for p in c.dropFirst() { XCTAssertEqual(Geo.dist(c[0], p), 10, accuracy: 0.2) }
        let p = Geo.decodificar("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision: 5)
        XCTAssertEqual(p.count, 3)
        XCTAssertEqual(p[0].lat, 38.5, accuracy: 1e-6); XCTAssertEqual(p[0].lng, -120.2, accuracy: 1e-6)
        XCTAssertEqual(p[1].lat, 40.7, accuracy: 1e-6); XCTAssertEqual(p[1].lng, -120.95, accuracy: 1e-6)
        XCTAssertEqual(p[2].lat, 43.252, accuracy: 1e-6); XCTAssertEqual(p[2].lng, -126.453, accuracy: 1e-6)
    }

    func testFormatos() {
        XCTAssertEqual(Formato.precio(1.389), "1,389")
        XCTAssertEqual(Formato.precio(1.39), "1,390")
        XCTAssertEqual(Formato.euros(55.556), "55,56 €")
        XCTAssertEqual(Formato.km(0.4567), "457 m")
        XCTAssertEqual(Formato.km(5.56), "5,6 km")
        XCTAssertEqual(Formato.km(12.3), "12 km")
        XCTAssertEqual(Formato.km(12345), "12.345 km")
        XCTAssertEqual(Formato.cts(-3.21), "3,2")
        XCTAssertEqual(Formato.cts(3), "3")
        XCTAssertEqual(Formato.titulo("REPSOL - AV. DE LA PAZ (ESQ. SOL)"), "Repsol - Av. De La Paz (Esq. Sol)")
        XCTAssertEqual(Formato.titulo("BALLENOIL"), "Ballenoil")
        XCTAssertEqual(Formato.horaDe("10/12/2026 4:31:05"), "4:31")
        XCTAssertNil(Formato.horaDe(""))
        XCTAssertEqual(Formato.masReciente(["10/12/2026 4:31:05", "10/12/2026 14:00:00", "09/12/2026 23:30:00"]), "10/12/2026 14:00:00")
        XCTAssertTrue(Formato.horasMin(3900) == (1, 5))
        XCTAssertEqual("ruta-" + Formato.nombreArchivo("A Coruña → Lleida"), "ruta-a-coruna-lleida")
        XCTAssertEqual(Formato.leer("1,389"), 1.389)
        XCTAssertEqual(Formato.leer("6.5"), 6.5)
    }

    func testCerca() {
        let p = Punto(lat: 40, lng: -3)
        let l1 = ListaPrecios(fecha: "10/12/2026 4:30:00", estaciones: [
            est("1", 40.01, -3.0, 1.50), est("2", 40.02, -3.0, 1.40), est("3", 41.0, -3.0, 1.10), est("4", 40.03, -3.0, 1.30, publica: false),
        ])
        let l2 = ListaPrecios(fecha: "10/12/2026 5:00:00", estaciones: [est("2", 40.02, -3.0, 1.40), est("5", 40.0, -3.01, 1.40)])
        let r = Cerca.calcular(p, 10, [l1, l2])
        XCTAssertEqual(r.todas.map(\.e.id), ["4", "5", "2", "1"])
        XCTAssertEqual(r.publicas.map(\.e.id), ["5", "2", "1"])
        XCTAssertEqual(r.media!, (1.40 + 1.40 + 1.50) / 3, accuracy: 1e-9)
        XCTAssertEqual(r.fecha, "10/12/2026 5:00:00")
        XCTAssertEqual(r.tercio(r.publicas[0]), .barato)
        XCTAssertEqual(r.tercio(r.publicas[2]), .caro)
        XCTAssertEqual(r.tercio(r.todas[0]), .restringida)
        XCTAssertEqual(r.ahorro50, (r.media! - 1.40) * 50, accuracy: 1e-9)
    }

    // ---------- planificador ----------

    private func rutaRecta(_ km: Int) -> [Punto] { (0...km).map { Punto(lat: 40 + Double($0) / 111.195, lng: -3) } }
    private func junto(_ id: String, _ s: Double, _ precio: Double) -> Junto { Junto(e: est(id, 40 + s / 111.195, -3, precio), s: s, desv: 0) }

    /// Comprueba que el plan es posible: nunca por debajo del margen en ruta y llega con lo pedido
    private func simular(_ total: Double, _ c: Coche, _ plan: Plan) {
        let lpk = c.consumo / 100
        let seg = Double(max(3, Int(floor(c.deposito * 0.08))))
        var litros = floor(c.deposito * c.nivel + 1e-9), km = 0.0
        for p in plan.paradas {
            litros -= (p.j.s - km) * lpk; km = p.j.s
            XCTAssertGreaterThanOrEqual(litros, seg - 1e-6, "llega a \(p.j.e.id)")
            litros += Double(p.litros)
            XCTAssertLessThanOrEqual(litros, c.deposito + 1, "no cabe")
        }
        litros -= (total - km) * lpk
        XCTAssertGreaterThanOrEqual(litros, floor(c.deposito * c.reserva) - 1e-6)
        XCTAssertLessThanOrEqual(Double(plan.llegas), litros + 1e-6)
    }

    func testPlanificador() {
        let c1 = Coche(consumo: 6, deposito: 50, nivel: 1, reserva: 0.25)
        let p1 = Planificador.planificar([junto("a", 100, 1.5)], 300, c1)!
        XCTAssertTrue(p1.paradas.isEmpty)
        simular(300, c1, p1)

        let j = [junto("cara", 100, 1.70), junto("barata", 150, 1.40), junto("media", 300, 1.55)]
        let c2 = Coche(consumo: 6.5, deposito: 50, nivel: 0.5, reserva: 0.25)
        let p2 = Planificador.planificar(j, 600, c2)!
        simular(600, c2, p2)
        XCTAssertTrue(p2.paradas.contains { $0.j.e.id == "barata" })
        XCTAssertFalse(p2.paradas.contains { $0.j.e.id == "cara" })
        XCTAssertTrue(p2.paradas.allSatisfy { $0.litros >= Planificador.minimo })

        XCTAssertNil(Planificador.planificar([junto("a", 400, 1.5)], 800, Coche(consumo: 8, deposito: 40, nivel: 0.1, reserva: 0.25)))

        let c4 = Coche(consumo: 6, deposito: 50, nivel: 0.25, reserva: 0.25)
        let p4 = Planificador.planificar([junto("a", 20, 1.5), junto("b", 200, 1.45)], 300, c4)
        XCTAssertNotNil(p4)
        simular(300, c4, p4!)
    }

    func testJuntoALaRuta() {
        let ruta = rutaRecta(100)
        let acc = Planificador.acumulada(ruta)
        XCTAssertEqual(acc.last!, 100, accuracy: 0.5)
        let cerca = est("cerca", 40 + 50 / 111.195, -3 + 1 / (111.195 * cos(40 * Double.pi / 180)), 1.4)
        let lejos = est("lejos", 40 + 50 / 111.195, -3 + 10 / 85, 1.3)
        let restringida = est("r", 40 + 60 / 111.195, -3, 1.0, publica: false)
        let j = Planificador.juntoARuta(ruta, acc, [lejos, cerca, restringida], 2)
        XCTAssertEqual(j.map(\.e.id), ["cerca"])
        XCTAssertEqual(j[0].s, 50, accuracy: 0.6)
        XCTAssertEqual(j[0].desv, 1, accuracy: 0.1)
        let m = Planificador.muestras(ruta, acc)
        XCTAssertEqual(m.first, ruta.first); XCTAssertEqual(m.last, ruta.last)
        XCTAssertTrue((6...8).contains(m.count))
    }

    func testCalculadora() {
        let g = Calculadora.calcular(356, 5.8, 1.5, idaYVuelta: true, personas: 3)
        XCTAssertEqual(g.km, 712, accuracy: 1e-9)
        XCTAssertEqual(g.litros, 712 * 0.058, accuracy: 1e-9)
        XCTAssertEqual(g.coste, 712 * 0.058 * 1.5, accuracy: 1e-9)
        XCTAssertEqual(g.porPersona, g.coste / 3, accuracy: 1e-9)
        XCTAssertEqual(g.porKm, 0.058 * 1.5, accuracy: 1e-9)
        let solo = Calculadora.calcular(100, 6, 1.4, idaYVuelta: false, personas: 0)
        XCTAssertEqual(solo.coste, 8.4, accuracy: 1e-9)
        XCTAssertEqual(solo.porPersona, 8.4, accuracy: 1e-9)
        let pr = Calculadora.precios([junto("a", 1, 1.5), junto("b", 2, 1.3), junto("c", 3, 1.4)])!
        XCTAssertEqual(pr.0, 1.4, accuracy: 1e-9); XCTAssertEqual(pr.1, 1.3, accuracy: 1e-9)
        XCTAssertNil(Calculadora.precios([]))
    }

    func testHorarios() {
        XCTAssertEqual(Horario.abierta("L-D: 24H", dia: 3, minuto: 100), true)
        let h = "L-V: 06:00-22:00; S: 08:00-14:00"
        XCTAssertEqual(Horario.abierta(h, dia: 0, minuto: 7 * 60), true)
        XCTAssertEqual(Horario.abierta(h, dia: 0, minuto: 23 * 60), false)
        XCTAssertEqual(Horario.abierta(h, dia: 5, minuto: 15 * 60), false)
        XCTAssertEqual(Horario.abierta(h, dia: 5, minuto: 9 * 60), true)
        XCTAssertEqual(Horario.abierta(h, dia: 6, minuto: 10 * 60), false)
        let partido = "L-D: 07:00-14:00 y 16:00-21:00"
        XCTAssertEqual(Horario.abierta(partido, dia: 2, minuto: 15 * 60), false)
        XCTAssertEqual(Horario.abierta(partido, dia: 2, minuto: 17 * 60), true)
        let noche = "L-D: 22:00-06:00"
        XCTAssertEqual(Horario.abierta(noche, dia: 1, minuto: 23 * 60), true)
        XCTAssertEqual(Horario.abierta(noche, dia: 2, minuto: 3 * 60), true)
        XCTAssertEqual(Horario.abierta(noche, dia: 2, minuto: 12 * 60), false)
        XCTAssertEqual(Horario.abierta("L-V: 07:00-15:00; S-D: 09:00-13:00", dia: 6, minuto: 10 * 60), true)
        XCTAssertNil(Horario.abierta("Consultar", dia: 0, minuto: 600))
        XCTAssertNil(Horario.abierta("", dia: 0, minuto: 600))
    }

    func testMarcas() {
        XCTAssertTrue(Marcas.esLowCost("BALLENOIL"))
        XCTAssertTrue(Marcas.esLowCost("Plenoil"))
        XCTAssertFalse(Marcas.esLowCost("REPSOL"))
        XCTAssertEqual(Marcas.de("REPSOL BUTANO"), "REPSOL")
        XCTAssertEqual(Marcas.de("bp"), "BP")
    }

    func testConsumoReal() {
        func r(_ km: Double, _ l: Double, _ lleno: Bool) -> Repostaje { Repostaje(vehiculo: "v", fecha: 0, litros: l, euros: l * 1.5, km: km, lleno: lleno) }
        let rs = [r(1000, 40, true), r(1500, 30, true), r(2000, 10, false), r(2300, 12, true)]
        XCTAssertEqual(Consumo.real(rs)!, 52.0 / 1300 * 100, accuracy: 1e-9)
        XCTAssertNil(Consumo.real([r(1000, 40, true)]))
        let res = Consumo.resumen(rs)
        XCTAssertEqual(res.totalLitros, 92, accuracy: 1e-9)
        XCTAssertEqual(res.precioMedio!, 1.5, accuracy: 1e-9)
        XCTAssertEqual(res.eurosKm!, Double(30 + 10 + 12) * 1.5 / 1300, accuracy: 1e-9)
    }

    func testTendencia() {
        XCTAssertEqual(Tendencia.semana([(20261204, 1.50), (20261211, 1.47)], 20261211)!, -3, accuracy: 1e-9)
        XCTAssertNil(Tendencia.semana([(20261210, 1.50), (20261211, 1.47)], 20261211))
        // Cuatro semanas en las que el lunes siempre es 2 céntimos más barato (2/11/2026 es lunes)
        let serie: [(Int, Double)] = (0..<28).map { i in
            let d = Formato.calMadrid.date(byAdding: .day, value: i, to: Tendencia.fecha(20261102))!
            return (Tendencia.dia(d), i % 7 == 0 ? 1.48 : 1.50)
        }
        XCTAssertEqual(Tendencia.diaMasBarato(serie), 0)
        XCTAssertEqual(Tendencia.semanaDesdeUltimo([(20261203, 1.50), (20261210, 1.47)], 20261211)!, -3, accuracy: 1e-9)
        XCTAssertNil(Tendencia.semanaDesdeUltimo([(20261201, 1.50), (20261208, 1.47)], 20261211))
        XCTAssertEqual(Tendencia.diasEntre(20261130, 20261231), 31)
    }

    func testEnlaces() {
        let o = Punto(lat: 40.4168, lng: -3.7038), d = Punto(lat: 41.3874, lng: 2.1686)
        let p = [Punto(lat: 41.0, lng: -1.0), Punto(lat: 41.2, lng: 0.5)]
        let g = Exportar.googleRuta(o, d, p)
        XCTAssertTrue(g.hasPrefix("https://www.google.com/maps/dir/?api=1&origin=40.41680,-3.70380&destination=41.38740,2.16860&travelmode=driving&waypoints="), g)
        XCTAssertTrue(g.hasSuffix("41.00000%2C-1.00000%7C41.20000%2C0.50000"), g)
        XCTAssertEqual(Exportar.wazeRuta(d, p), "https://waze.com/ul?ll=41.00000,-1.00000&navigate=yes")
        XCTAssertEqual(Exportar.wazeRuta(d, []), "https://waze.com/ul?ll=41.38740,2.16860&navigate=yes")
        let gpx = Exportar.gpx("A → B", salida: .init(p: o, nombre: "Salida: A"), paradas: [.init(p: p[0], nombre: "1. Repsol 1,389 €/l", desc: "Calle & Co")],
                               destino: .init(p: d, nombre: "Destino: B"), trazado: Array(repeating: o, count: 7000))
        XCTAssertTrue(gpx.contains("<desc>Calle &amp; Co</desc>"))
        XCTAssertEqual(gpx.components(separatedBy: "<wpt ").count - 1, 3)
        XCTAssertEqual(gpx.components(separatedBy: "<rtept ").count - 1, 3)
        XCTAssertLessThanOrEqual(gpx.components(separatedBy: "<trkpt ").count - 1, 3500)
    }

    func testLeerMinisterio() {
        let json = """
        {"Fecha":"29/12/2026 17:01:06","ListaEESSPrecio":[{"C.P.":"28864","Dirección":"CARRETERA M-114 KM. 0,7","Horario":"L: 06:00-00:00","Latitud":"40,528028","Localidad":"AJALVIR","Longitud (WGS84)":"-3,480944","Margen":"I","Municipio":"Ajalvir","PrecioProducto":"1,509","Provincia":"MADRID","Remisión":"OM","Rótulo":"REPSOL","Tipo Venta":"P","IDEESS":"3119","IDMunicipio":"4277","IDProvincia":"28","IDCCAA":"13"},{"Latitud":"","Longitud (WGS84)":"","PrecioProducto":""}]}
        """
        let l = Ministerio.leer(Data(json.utf8))
        XCTAssertEqual(l.fecha, "29/12/2026 17:01:06")
        XCTAssertEqual(l.estaciones.count, 1)
        let e = l.estaciones[0]
        XCTAssertEqual(e.id, "3119"); XCTAssertEqual(e.rotulo, "REPSOL"); XCTAssertEqual(e.precio, 1.509, accuracy: 1e-9)
        XCTAssertEqual(e.lat, 40.528028, accuracy: 1e-9); XCTAssertEqual(e.lng, -3.480944, accuracy: 1e-9)
        XCTAssertEqual(e.provincia, "28"); XCTAssertEqual(e.idMunicipio, "4277"); XCTAssertTrue(e.publica)
        XCTAssertEqual(Ministerio.provinciasValidas(["28", nil, "28", "99", "x", "08"]), ["28", "08"])
        XCTAssertEqual(Provincias.masCercana(Punto(lat: 41.39, lng: 2.17)), "08")
    }

    func testTextos() {
        // Que no falte ninguna traducción que usa la app (si falta, NSLocalizedString devuelve la clave)
        for k in ["buscar_cerca", "resumen_media", "plan_linea1", "calc_titulo", "fuera_espana_ejemplo", "abrir_ajustes", "promo_app_boton"] {
            XCTAssertNotEqual(L(k), k, k)
        }
        XCTAssertEqual(LP("resumen_n", 1, 1, 10), "1 gasolinera a menos de 10 km")
        XCTAssertEqual(L("hasta_km", 25), "Hasta 25 km")
        XCTAssertEqual(L("flecha", "Madrid", "Valencia"), "Madrid → Valencia")
    }
}
