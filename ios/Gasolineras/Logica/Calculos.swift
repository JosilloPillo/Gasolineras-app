import Foundation

// MARK: - Cerca de mí

/// Una gasolinera de «Cerca de mí», con su distancia al punto de búsqueda
struct Cercana: Identifiable, Equatable {
    var e: Estacion
    var km: Double
    var id: String { e.id }
}

/// Color de la etiqueta del mapa: tercio barato, medio, caro o restringida
enum Tercio { case barato, medio, caro, restringida }

struct ResultadoCerca: Equatable {
    var fecha: String
    var radioKm: Int
    var todas: [Cercana]
    var media: Double?
    var min: Double?
    var max: Double?

    var publicas: [Cercana] { todas.filter { $0.e.publica } }
    var restringidas: [Cercana] { todas.filter { !$0.e.publica } }

    /// La más barata de venta al público
    var mejor: Cercana? { publicas.first }

    /// Lo que ahorras en un depósito de 50 litros frente a la media
    var ahorro50: Double {
        guard let m = media, let b = mejor else { return 0 }
        return (m - b.e.precio) * 50
    }

    func tercio(_ c: Cercana) -> Tercio {
        if !c.e.publica { return .restringida }
        guard let lo = min, let hi = max, hi != lo else { return .medio }
        let f = (c.e.precio - lo) / (hi - lo)
        return f <= 0.33 ? .barato : f <= 0.66 ? .medio : .caro
    }

    /// Diferencia con la media en céntimos (negativa = más barata)
    func difCts(_ c: Cercana) -> Double? { media.map { (c.e.precio - $0) * 100 } }
}

enum Cerca {
    /// Junta las listas sin repetir, se queda con las que están dentro del radio y las ordena por precio y distancia
    static func calcular(_ p: Punto, _ radioKm: Int, _ listas: [ListaPrecios]) -> ResultadoCerca {
        var vistos = Set<String>()
        var cerca: [Cercana] = []
        for l in listas {
            for e in l.estaciones where vistos.insert(e.id).inserted {
                let k = Geo.dist(p, e.punto)
                if k <= Double(radioKm) { cerca.append(Cercana(e: e, km: k)) }
            }
        }
        cerca.sort { $0.e.precio != $1.e.precio ? $0.e.precio < $1.e.precio : $0.km < $1.km }
        let pub = cerca.filter { $0.e.publica }
        let pr = (pub.isEmpty ? cerca : pub).map { $0.e.precio }
        return ResultadoCerca(fecha: Formato.masReciente(listas.map(\.fecha)), radioKm: radioKm, todas: cerca,
                              media: pr.isEmpty ? nil : pr.reduce(0, +) / Double(pr.count), min: pr.min(), max: pr.max())
    }
}

// MARK: - Planificador de viaje

/// Gasolinera junto a la ruta: `s` = km de la ruta donde queda, `desv` = km hasta la ruta
struct Junto: Identifiable, Equatable {
    var e: Estacion
    var s: Double
    var desv: Double
    var id: String { e.id }
}

/// Una parada del plan: cuántos litros echar y cuánto cuesta
struct Parada: Identifiable, Equatable {
    var j: Junto
    var litros: Int
    var coste: Double { Double(litros) * j.e.precio }
    var id: String { j.id }
}

struct Coche {
    /// l/100 km
    var consumo: Double
    /// litros que caben
    var deposito: Double
    /// fracción del depósito que llevas ahora (0,1 · 0,25 · 0,5 · 0,75 · 1)
    var nivel: Double
    /// fracción con la que quieres llegar (0,1 · 0,25 · 0,5)
    var reserva: Double
}

struct Plan: Equatable {
    var paradas: [Parada]
    /// litros con los que llegas
    var llegas: Int
    var coste: Double { paradas.reduce(0) { $0 + $1.coste } }
    var litros: Int { paradas.reduce(0) { $0 + $1.litros } }
}

/// El planificador de paradas de la web y de Android, igual: gasolineras junto a la ruta con una rejilla
/// de tramos y plan óptimo por programación dinámica sobre (gasolinera, litros enteros en el depósito).
enum Planificador {
    static let celda = 0.05
    static let parada = 1.5
    static let minimo = 5
    static let valorSobrante = 0.98

    /// Distancia acumulada (km) en cada punto de la ruta
    static func acumulada(_ p: [Punto]) -> [Double] {
        var acc = [Double](repeating: 0, count: p.count)
        if p.count > 1 { for i in 1..<p.count { acc[i] = acc[i - 1] + Geo.dist(p[i - 1], p[i]) } }
        return acc
    }

    /// Un punto de la ruta cada `cadaKm` km, más el final (para saber las provincias)
    static func muestras(_ p: [Punto], _ acc: [Double], cadaKm: Double = 20) -> [Punto] {
        var m: [Punto] = []
        var sig = 0.0
        for i in p.indices where acc[i] >= sig {
            m.append(p[i]); sig += cadaKm
        }
        if let u = p.last { m.append(u) }
        return m
    }

    private struct Celda: Hashable { var a: Int; var b: Int }

    /// Gasolineras de venta al público a `desvioKm` o menos de la ruta, ordenadas por su km en la ruta
    static func juntoARuta(_ p: [Punto], _ acc: [Double], _ estaciones: [Estacion], _ desvioKm: Double) -> [Junto] {
        guard p.count >= 2 else { return [] }
        var rej: [Celda: [Int]] = [:]
        for i in 0..<(p.count - 1) {
            let la = Int(floor(Swift.min(p[i].lat, p[i + 1].lat) / celda)), lb = Int(floor(Swift.max(p[i].lat, p[i + 1].lat) / celda))
            let na = Int(floor(Swift.min(p[i].lng, p[i + 1].lng) / celda)), nb = Int(floor(Swift.max(p[i].lng, p[i + 1].lng) / celda))
            for x in la...lb { for y in na...nb { rej[Celda(a: x, b: y), default: []].append(i) } }
        }
        let cosLat0 = cos(Geo.rad(40))
        func xy(_ q: Punto) -> (Double, Double) { (Geo.rad(q.lng) * Geo.R * cosLat0, Geo.rad(q.lat) * Geo.R) }
        let rango = Int(ceil((desvioKm / 111) / celda)) + 1
        var vistos = Set<String>()
        var junto: [Junto] = []
        for e in estaciones where e.publica && vistos.insert(e.id).inserted {
            let cx = Int(floor(e.lat / celda)), cy = Int(floor(e.lng / celda))
            var seg = Set<Int>()
            for x in (cx - rango)...(cx + rango) { for y in (cy - rango)...(cy + rango) { if let l = rej[Celda(a: x, b: y)] { seg.formUnion(l) } } }
            if seg.isEmpty { continue }
            let q = xy(e.punto)
            var best = Double.infinity, bs = 0.0
            for i in seg {
                let a = xy(p[i]), b = xy(p[i + 1])
                let dx = b.0 - a.0, dy = b.1 - a.1
                let l2 = dx * dx + dy * dy
                var t = l2 > 0 ? ((q.0 - a.0) * dx + (q.1 - a.1) * dy) / l2 : 0
                t = Swift.min(1, Swift.max(0, t))
                let d = hypot(a.0 + t * dx - q.0, a.1 + t * dy - q.1)
                if d < best { best = d; bs = acc[i] + t * (acc[i + 1] - acc[i]) }
            }
            if best <= desvioKm { junto.append(Junto(e: e, s: bs, desv: best)) }
        }
        return junto.sorted { $0.s < $1.s }
    }

    /// Plan de mínimo gasto. En cada gasolinera elegida se echa lo justo para llegar a la siguiente (mínimo
    /// `minimo` litros) o se llena. Cada parada cuesta además `parada` € y el desvío de ida y vuelta.
    /// Lo que sobra al llegar vale `valorSobrante` × el precio más barato. Por el camino nunca se baja del
    /// margen de seguridad (8 % del depósito, mínimo 3 l) y al llegar nunca de lo pedido. nil si no hay forma de llegar.
    static func planificar(_ junto: [Junto], _ totalKm: Double, _ coche: Coche) -> Plan? {
        let lpk = coche.consumo / 100
        let cap = Int(floor(coche.deposito))
        let minL = Int(floor(coche.deposito * coche.reserva))
        let seg = Swift.max(3, Int(floor(coche.deposito * 0.08)))
        let valorSobra = (junto.map { $0.e.precio }.min() ?? 0) * valorSobrante
        let f0 = Swift.min(cap, Swift.max(0, Int(floor(coche.deposito * coche.nivel + 1e-9))))
        let n = junto.count, nn = n + 2, nf = cap + 1
        var s = [Double](repeating: 0, count: nn), pr = s, desv = s
        for (i, j) in junto.enumerated() {
            s[i + 1] = j.s; pr[i + 1] = j.e.precio; desv[i + 1] = 2 * j.desv * lpk * j.e.precio
        }
        s[nn - 1] = totalKm
        var co = [Double](repeating: .infinity, count: nn * nf)
        var padre = [Int](repeating: -1, count: nn * nf)
        var compra = [Int](repeating: 0, count: nn * nf)
        co[f0] = 0
        var mejorFin = Double.infinity
        var finF = -1

        for a in 0..<(nn - 1) {
            for f in 0..<nf {
                let c0 = co[a * nf + f]
                if c0 == .infinity { continue }
                for b in (a + 1)..<nn {
                    let d = (s[b] - s[a]) * lpk
                    let fin = b == nn - 1
                    let minimoB = fin ? minL : seg
                    let need = Int(ceil(d + Double(minimoB - f)))
                    if need > (a == 0 ? 0 : cap - f) {
                        if fin { continue }
                        break // ni llenando se llega: a las siguientes, menos
                    }
                    var ops: [Int]
                    if a == 0 { ops = [0] } else {
                        ops = []
                        for q in [Swift.max(need, minimo), cap - f] where !ops.contains(q) && q >= need && q <= cap - f && q > 0 { ops.append(q) }
                    }
                    for q in ops {
                        let fl = Int(floor(Double(f + q) - d + 1e-9))
                        if fl < minimoB { continue }
                        let cc = c0 + (a == 0 ? 0 : Double(q) * pr[a] + parada + desv[a])
                        if fin {
                            let tot = cc - Double(fl - minL) * valorSobra
                            if tot < mejorFin {
                                mejorFin = tot; finF = fl
                                let k = b * nf + fl
                                padre[k] = a * nf + f; compra[k] = q; co[k] = cc
                            }
                            continue
                        }
                        let k = b * nf + Swift.min(cap, fl)
                        if cc < co[k] { co[k] = cc; padre[k] = a * nf + f; compra[k] = q }
                    }
                }
            }
        }
        if finF < 0 { return nil }
        var paradas: [Parada] = []
        var k = (nn - 1) * nf + finF
        while padre[k] >= 0 {
            let pk = padre[k]
            let a = pk / nf, q = compra[k]
            if a > 0 && q > 0 { paradas.insert(Parada(j: junto[a - 1], litros: q), at: 0) }
            k = pk
        }
        return Plan(paradas: paradas, llegas: finF)
    }
}

// MARK: - Calculadora

/// Lo que cuesta un trayecto
struct Gasto: Equatable {
    /// km totales (con la vuelta si la hay)
    var km: Double
    var litros: Double
    var coste: Double
    var porPersona: Double
    var porKm: Double
}

enum Calculadora {
    /// `consumo` en l/100 km, `precio` en €/l (o €/kg o €/kWh). Con `idaYVuelta` se dobla la distancia.
    static func calcular(_ kmIda: Double, _ consumo: Double, _ precio: Double, idaYVuelta: Bool, personas: Int) -> Gasto {
        let km = idaYVuelta ? kmIda * 2 : kmIda
        let litros = km * consumo / 100
        let coste = litros * precio
        return Gasto(km: km, litros: litros, coste: coste, porPersona: coste / Double(Swift.max(1, personas)), porKm: km > 0 ? coste / km : 0)
    }

    /// Precio medio de las gasolineras junto a la ruta y el más barato
    static func precios(_ junto: [Junto]) -> (Double, Double)? {
        guard !junto.isEmpty else { return nil }
        let p = junto.map { $0.e.precio }
        return (p.reduce(0, +) / Double(p.count), p.min()!)
    }
}

// MARK: - Repostajes y tendencia

/// Lo que dicen los repostajes de un vehículo
struct Resumen {
    /// l/100 km medido entre depósitos llenos (nil si faltan datos)
    var consumoReal: Double?
    /// € gastados por mes (aaaamm → €), los últimos 12 meses
    var porMes: [(Int, Double)]
    var totalEuros: Double
    var totalLitros: Double
    var precioMedio: Double?
    /// € por km entre el primer y el último repostaje con kilómetros
    var eurosKm: Double?
}

enum Consumo {
    /// Consumo real: entre dos repostajes con el depósito lleno, los litros echados desde el primero
    /// (sin contarlo) hasta el segundo (incluido), entre los km recorridos. Se suman todos los tramos.
    static func real(_ rs: [Repostaje]) -> Double? {
        let conKm = rs.filter { $0.km != nil }.sorted { $0.km! < $1.km! }
        var litros = 0.0, km = 0.0, acumulado = 0.0
        var desde: Repostaje?
        for r in conKm {
            guard let d0 = desde else {
                if r.lleno { desde = r }
                continue
            }
            acumulado += r.litros
            if r.lleno {
                let d = r.km! - d0.km!
                if d > 0 { litros += acumulado; km += d }
                desde = r; acumulado = 0
            }
        }
        return km < 50 ? nil : litros / km * 100
    }

    static func mes(_ millis: Int64) -> Int {
        let c = Formato.calMadrid.dateComponents([.year, .month], from: Date(timeIntervalSince1970: Double(millis) / 1000))
        return (c.year ?? 0) * 100 + (c.month ?? 0)
    }

    static func resumen(_ rs: [Repostaje]) -> Resumen {
        var meses: [Int: Double] = [:]
        for r in rs { meses[mes(r.fecha), default: 0] += r.euros }
        let porMes = meses.sorted { $0.key < $1.key }.suffix(12).map { ($0.key, $0.value) }
        let litros = rs.reduce(0) { $0 + $1.litros }, euros = rs.reduce(0) { $0 + $1.euros }
        let conKm = rs.filter { $0.km != nil }.sorted { $0.km! < $1.km! }
        var eurosKm: Double?
        if conKm.count >= 2 {
            let d = conKm.last!.km! - conKm.first!.km!
            // El primer repostaje es combustible para después: no cuenta en el tramo
            if d > 50 { eurosKm = conKm.dropFirst().reduce(0) { $0 + $1.euros } / d }
        }
        return Resumen(consumoReal: real(rs), porMes: Array(porMes), totalEuros: euros, totalLitros: litros,
                       precioMedio: litros > 0 ? euros / litros : nil, eurosKm: eurosKm)
    }
}

/// Histórico de precios
enum Tendencia {
    /// aaaammdd de un instante en España
    static func dia(_ d: Date = Date()) -> Int {
        let c = Formato.calMadrid.dateComponents([.year, .month, .day], from: d)
        return (c.year ?? 0) * 10000 + (c.month ?? 0) * 100 + (c.day ?? 0)
    }

    static func fecha(_ d: Int) -> Date {
        Formato.calMadrid.date(from: DateComponents(year: d / 10000, month: d / 100 % 100, day: d % 100, hour: 12)) ?? Date()
    }

    /// Días entre dos fechas aaaammdd
    static func diasEntre(_ a: Int, _ b: Int) -> Int {
        Int((fecha(b).timeIntervalSince(fecha(a)) / 86400).rounded())
    }

    /// Diferencia en céntimos con el precio de hace unos 7 días (entre 5 y 10), o nil
    static func semana(_ serie: [(Int, Double)], _ hoy: Int) -> Double? {
        guard let h = serie.last(where: { $0.0 == hoy }) else { return nil }
        let antes = serie.filter { (5...10).contains(diasEntre($0.0, hoy)) }.min { abs(diasEntre($0.0, hoy) - 7) < abs(diasEntre($1.0, hoy) - 7) }
        guard let a = antes else { return nil }
        return (h.1 - a.1) * 100
    }

    /// Como `semana`, pero desde el último día de la serie si es de hoy, ayer o anteayer (histórico del servidor)
    static func semanaDesdeUltimo(_ serie: [(Int, Double)], _ hoy: Int) -> Double? {
        guard let u = serie.last, (0...2).contains(diasEntre(u.0, hoy)) else { return nil }
        return semana(serie, u.0)
    }

    /// Día de la semana más barato (0 = lunes) si hay 3 semanas de datos y la diferencia es de medio céntimo o más
    static func diaMasBarato(_ serie: [(Int, Double)]) -> Int? {
        guard serie.count >= 15, diasEntre(serie.first!.0, serie.last!.0) >= 20 else { return nil }
        let cal = Formato.calMadrid
        func semanaDe(_ d: Int) -> Int {
            let c = cal.dateComponents([.yearForWeekOfYear, .weekOfYear], from: fecha(d))
            return (c.yearForWeekOfYear ?? 0) * 100 + (c.weekOfYear ?? 0)
        }
        func diaSemana(_ d: Int) -> Int { (cal.component(.weekday, from: fecha(d)) + 5) % 7 } // domingo = 1 → 6
        var porSemana: [Int: [Double]] = [:]
        for p in serie { porSemana[semanaDe(p.0), default: []].append(p.1) }
        let mediaSemana = porSemana.mapValues { $0.reduce(0, +) / Double($0.count) }
        var difs: [Int: [Double]] = [:]
        for p in serie { difs[diaSemana(p.0), default: []].append(p.1 - mediaSemana[semanaDe(p.0)]!) }
        guard let mejor = difs.mapValues({ $0.reduce(0, +) / Double($0.count) }).min(by: { $0.value < $1.value }) else { return nil }
        return mejor.value <= -0.005 ? mejor.key : nil
    }
}

// MARK: - Horarios y marcas

/// Horarios del Ministerio: «L-D: 24H», «L-V: 06:00-22:00; S: 08:00-14:00», «L-S: 07:00-14:00 y 16:00-21:00»…
/// Días: L M X J V S D. Si no se entiende el horario, se devuelve nil (no se filtra).
enum Horario {
    private static let dias = Array("LMXJVSD")
    private static let reTramo = try! NSRegularExpression(pattern: "^\\s*([LMXJVSD](?:\\s*(?:-|,|Y)\\s*[LMXJVSD])*)\\s*:\\s*(.+)$")
    private static let reHoras = try! NSRegularExpression(pattern: "(\\d{1,2})[:.](\\d{2})\\s*-\\s*(\\d{1,2})[:.](\\d{2})")

    private struct Tramo { var dias: Set<Int>; var rangos: [(Int, Int)]; var todoElDia: Bool }

    private static func diasDe(_ txt: String) -> Set<Int>? {
        var s = Set<Int>()
        let partes = txt.replacingOccurrences(of: " Y ", with: ",").replacingOccurrences(of: " ", with: "").split(separator: ",")
        for parte in partes where !parte.isEmpty {
            if parte.contains("-") {
                let ab = parte.split(separator: "-", omittingEmptySubsequences: false)
                guard ab.count == 2, ab[0].count == 1, ab[1].count == 1,
                      let ia = dias.firstIndex(of: ab[0].first!), let ib = dias.firstIndex(of: ab[1].first!) else { return nil }
                var i = ia
                while true { s.insert(i); if i == ib { break }; i = (i + 1) % 7 }
            } else {
                guard parte.count == 1, let i = dias.firstIndex(of: parte.first!) else { return nil }
                s.insert(i)
            }
        }
        return s.isEmpty ? nil : s
    }

    private static func tramos(_ h: String) -> [Tramo]? {
        let t = h.uppercased().trimmingCharacters(in: .whitespaces)
        if t.isEmpty { return nil }
        var l: [Tramo] = []
        for seg0 in t.split(separator: ";") {
            let seg = seg0.trimmingCharacters(in: .whitespaces)
            if seg.isEmpty { continue }
            let rango = NSRange(seg.startIndex..., in: seg)
            guard let m = reTramo.firstMatch(in: seg, range: rango) else {
                if seg == "24H" || seg == "24 H" { l.append(Tramo(dias: Set(0...6), rangos: [], todoElDia: true)); continue }
                return nil
            }
            guard let r1 = Range(m.range(at: 1), in: seg), let r2 = Range(m.range(at: 2), in: seg), let ds = diasDe(String(seg[r1])) else { return nil }
            let resto = String(seg[r2])
            if resto.contains("24H") || resto.contains("24 H") { l.append(Tramo(dias: ds, rangos: [], todoElDia: true)); continue }
            let rangos: [(Int, Int)] = reHoras.matches(in: resto, range: NSRange(resto.startIndex..., in: resto)).compactMap { r in
                let g = (1...4).compactMap { Range(r.range(at: $0), in: resto).flatMap { Int(resto[$0]) } }
                return g.count == 4 ? (g[0] * 60 + g[1], g[2] * 60 + g[3]) : nil
            }
            if rangos.isEmpty && !resto.contains("CERRAD") { return nil }
            l.append(Tramo(dias: ds, rangos: rangos, todoElDia: false))
        }
        return l.isEmpty ? nil : l
    }

    /// ¿Está abierta? `dia` 0 = lunes … 6 = domingo; `minuto` del día (0–1439). Tiene en cuenta los horarios que pasan de medianoche.
    static func abierta(_ horario: String, dia: Int, minuto: Int) -> Bool? {
        guard let ts = tramos(horario) else { return nil }
        let ayer = (dia + 6) % 7
        for t in ts {
            if t.dias.contains(dia) {
                if t.todoElDia { return true }
                for r in t.rangos {
                    let ini = r.0, fin = r.1 == 0 ? 1440 : r.1
                    if fin > ini {
                        if minuto >= ini && minuto < fin { return true }
                    } else if minuto >= ini { return true } // empieza hoy y acaba mañana
                }
            }
            if t.dias.contains(ayer) && !t.todoElDia {
                for r in t.rangos where r.1 >= 1 && r.1 <= r.0 && minuto < r.1 { return true } // viene de ayer
            }
        }
        return false
    }

    /// Lo mismo con la hora de ahora en España
    static func abiertaAhora(_ horario: String) -> Bool? {
        let cal = Formato.calMadrid
        let c = cal.dateComponents([.weekday, .hour, .minute], from: Date())
        return abierta(horario, dia: ((c.weekday ?? 2) + 5) % 7, minuto: (c.hour ?? 0) * 60 + (c.minute ?? 0))
    }
}

/// Marcas «low cost» y automáticas más conocidas en España
enum Marcas {
    private static let lowCost = [
        "BALLENOIL", "PLENOIL", "PETROPRIX", "BONAREA", "BON AREA", "ALCAMPO", "CARREFOUR", "EROSKI", "COSTCO",
        "GASEXPRESS", "ESTACIO AUTOMATICA", "AUTOMATICA", "LOW COST", "GO FIT", "TAMOIL", "SIMPLY", "E.LECLERC", "LECLERC",
        "PETROCAT", "ENERGY CARBURANTES", "ESCLAT", "VALCARCE", "MEROIL", "HAM", "GAS EXPRESS", "AHORRAMAS", "DISA",
    ]
    private static let conocidas = ["REPSOL", "CEPSA", "MOEVE", "BP", "SHELL", "GALP", "PETRONOR", "CAMPSA", "AVIA", "PETROPRIX",
                                    "BALLENOIL", "PLENOIL", "BONAREA", "ALCAMPO", "CARREFOUR", "EROSKI", "COSTCO", "Q8", "ESCLATOIL", "DISA", "MEROIL", "TAMOIL"]

    /// Nombre normalizado de la marca para agrupar y filtrar
    static func de(_ rotulo: String) -> String {
        let r = rotulo.uppercased().trimmingCharacters(in: .whitespaces).replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
        if let c = conocidas.first(where: { r == $0 || r.hasPrefix($0 + " ") || r.contains(" " + $0) }) { return c }
        return r.split(separator: " ").first.map(String.init) ?? ""
    }

    static func esLowCost(_ rotulo: String) -> Bool {
        let r = rotulo.uppercased()
        return lowCost.contains { r == $0 || r.hasPrefix($0 + " ") || r.contains(" " + $0) || r.hasPrefix($0) }
    }
}

// MARK: - Enlaces y GPX

enum Exportar {
    private static func c5(_ p: Punto) -> String { String(format: "%.5f,%.5f", p.lat, p.lng) }
    private static func c(_ p: Punto) -> String { "\(p.lat),\(p.lng)" }

    static func googleRuta(_ o: Punto, _ d: Punto, _ paradas: [Punto]) -> String {
        let wp = paradas.isEmpty ? "" : "&waypoints=" + Red.enc(paradas.map(c5).joined(separator: "|"))
        return "https://www.google.com/maps/dir/?api=1&origin=\(c5(o))&destination=\(c5(d))&travelmode=driving\(wp)"
    }

    /// Apple Maps y Waze solo aceptan un destino: la primera parada o, si no hay, el destino
    static func appleRuta(_ o: Punto, _ d: Punto, _ paradas: [Punto]) -> String {
        "https://maps.apple.com/?saddr=\(c5(o))&daddr=\(c5(paradas.first ?? d))&dirflg=d"
    }

    static func wazeRuta(_ d: Punto, _ paradas: [Punto]) -> String { waze(paradas.first ?? d) }

    static func google(_ p: Punto) -> String { "https://www.google.com/maps/dir/?api=1&destination=\(c(p))" }
    static func apple(_ p: Punto) -> String { "https://maps.apple.com/?daddr=\(c(p))&dirflg=d" }
    static func waze(_ p: Punto) -> String { "https://waze.com/ul?ll=\(c5(p))&navigate=yes" }

    /// Enlace a la misma búsqueda en la web (la app también lo abre)
    static func enlaceBusqueda(_ p: Punto, _ clave: String, _ km: Int) -> String {
        "https://dashcams.es/gasolineras-baratas?lat=" + String(format: "%.4f", p.lat) + "&lng=" + String(format: "%.4f", p.lng) + "&c=\(clave)&km=\(km)"
    }

    static func xml(_ s: String) -> String {
        s.replacingOccurrences(of: "&", with: "&amp;").replacingOccurrences(of: "<", with: "&lt;")
            .replacingOccurrences(of: ">", with: "&gt;").replacingOccurrences(of: "\"", with: "&quot;")
    }

    /// Un punto con nombre y descripción opcional
    struct Wpt { var p: Punto; var nombre: String; var desc: String? = nil }

    /// GPX 1.1: puntos de salida, paradas y destino; una ruta con ellos y el trazado reducido a unos 3.000 puntos como mucho
    static func gpx(_ nombre: String, salida: Wpt, paradas: [Wpt], destino: Wpt, trazado: [Punto]) -> String {
        var s = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
        s += "<gpx version=\"1.1\" creator=\"dashcams.es\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
        s += "<metadata><name>\(xml(nombre))</name></metadata>\n"
        for w in [salida] + paradas + [destino] {
            s += "<wpt lat=\"\(w.p.lat)\" lon=\"\(w.p.lng)\"><name>\(xml(w.nombre))</name>"
            if let d = w.desc { s += "<desc>\(xml(d))</desc>" }
            s += "</wpt>\n"
        }
        s += "<rte><name>\(xml(nombre))</name>\n"
        for w in [salida] + paradas + [destino] { s += "<rtept lat=\"\(w.p.lat)\" lon=\"\(w.p.lng)\"></rtept>\n" }
        s += "</rte>\n<trk><name>\(xml(nombre))</name><trkseg>\n"
        let paso = max(1, trazado.count / 3000)
        for (i, q) in trazado.enumerated() where i % paso == 0 {
            s += String(format: "<trkpt lat=\"%.5f\" lon=\"%.5f\"></trkpt>\n", q.lat, q.lng)
        }
        s += "</trkseg></trk>\n</gpx>\n"
        return s
    }
}
