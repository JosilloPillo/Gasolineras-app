import Foundation

/// CartoCiudad (IGN): provincia de un punto y buscador de lugares
actor CartoCiudad {
    static let compartido = CartoCiudad()
    private static let geo = "https://www.cartociudad.es/geocoder/api/geocoder/"
    private static let noProcess = "expendeduria,punto_recarga_electrica,ngbe,refcatastral"
    private var cacheProv: [String: String] = [:]

    /// Provincia de un punto: las dos primeras cifras del código postal (el mismo código del Ministerio).
    /// Si CartoCiudad no contesta, la de la capital de provincia más cercana (aproximado, pero sirve para pedir precios).
    func provincia(_ p: Punto) async -> String? {
        let k = String(format: "%.2f,%.2f", p.lat, p.lng)
        if let c = cacheProv[k] { return c == "-" ? nil : c }
        var cp: String?
        let url = CartoCiudad.geo + "reverseGeocode?lon=" + String(format: "%.5f", p.lng) + "&lat=" + String(format: "%.5f", p.lat)
        var contesto = false
        if let t = try? await Red.texto(url, timeout: 10) {
            contesto = true
            let txt = t.trimmingCharacters(in: .whitespacesAndNewlines)
            if txt.hasPrefix("{"), let j = (try? JSONSerialization.jsonObject(with: Data(txt.utf8))) as? [String: Any] {
                let pc = j.txt("postalCode").trimmingCharacters(in: .whitespaces)
                if !pc.isEmpty {
                    let cinco = String(repeating: "0", count: max(0, 5 - pc.count)) + pc
                    cp = String(cinco.prefix(2))
                }
            }
        }
        if cp == nil && !contesto && Geo.enEspana(p) { cp = Provincias.masCercana(p) }
        cacheProv[k] = cp ?? "-"
        return cp
    }

    func candidatos(_ texto: String, limite: Int = 8) async throws -> [Lugar] {
        let url = CartoCiudad.geo + "candidates?limit=\(limite)&no_process=" + Red.enc(CartoCiudad.noProcess) + "&q=" + Red.enc(texto)
        guard let arr = try await Red.json(url, timeout: 10) as? [[String: Any]] else { return [] }
        return arr.compactMap { x in
            let dir = x.txt("address").trimmingCharacters(in: .whitespaces)
            if dir.isEmpty { return nil }
            let lat = x.dbl("lat") ?? 0, lng = x.dbl("lng") ?? 0
            return Lugar(direccion: dir, tipo: x.txt("type"), municipio: x.txt("muni"), provincia: x.txt("province"), id: x.txt("id"),
                         punto: lat != 0 && lng != 0 && !lat.isNaN && !lng.isNaN ? Punto(lat: lat, lng: lng) : nil)
        }
    }

    /// Coordenadas de un resultado; si no las trae, se piden con find y se usa el centro de su geometría
    func situar(_ x: Lugar) async -> Punto? {
        var p = x.punto
        if p == nil, let f = try? await Red.json(CartoCiudad.geo + "find?type=" + Red.enc(x.tipo) + "&id=" + Red.enc(x.id), timeout: 10) as? [String: Any] {
            let lat = f.dbl("lat") ?? 0, lng = f.dbl("lng") ?? 0
            if lat != 0, !lat.isNaN, !lng.isNaN {
                p = Punto(lat: lat, lng: lng)
            } else {
                let geom = f.txt("geom")
                let re = try! NSRegularExpression(pattern: "(-?\\d+\\.\\d+)\\s+(-?\\d+\\.\\d+)")
                let ms = re.matches(in: geom, range: NSRange(geom.startIndex..., in: geom))
                let pares: [(Double, Double)] = ms.compactMap { m in
                    guard let a = Range(m.range(at: 1), in: geom), let b = Range(m.range(at: 2), in: geom),
                          let x = Double(geom[a]), let y = Double(geom[b]) else { return nil }
                    return (x, y)
                }
                if !pares.isEmpty {
                    p = Punto(lat: pares.map(\.1).reduce(0, +) / Double(pares.count), lng: pares.map(\.0).reduce(0, +) / Double(pares.count))
                }
            }
        }
        return Geo.enEspana(p) ? p : nil
    }

    /// Si se escribe y no se elige de la lista, la primera sugerencia
    func primera(_ texto: String) async -> (Punto, Lugar)? {
        let t = texto.trimmingCharacters(in: .whitespaces)
        guard t.count >= 2, let x = try? await candidatos(t, limite: 1).first, let p = await situar(x) else { return nil }
        return (p, x)
    }
}

/// Capitales de provincia, para cuando CartoCiudad no contesta
enum Provincias {
    static let capitales: [(String, Double, Double)] = [
        ("01", 42.85, -2.67), ("02", 38.99, -1.86), ("03", 38.35, -0.48), ("04", 36.84, -2.46), ("05", 40.66, -4.70),
        ("06", 38.88, -6.97), ("07", 39.57, 2.65), ("08", 41.39, 2.17), ("09", 42.34, -3.70), ("10", 39.47, -6.37),
        ("11", 36.53, -6.29), ("12", 39.99, -0.05), ("13", 38.99, -3.93), ("14", 37.88, -4.78), ("15", 43.36, -8.41),
        ("16", 40.07, -2.14), ("17", 41.98, 2.82), ("18", 37.18, -3.60), ("19", 40.63, -3.17), ("20", 43.32, -1.98),
        ("21", 37.26, -6.95), ("22", 42.14, -0.41), ("23", 37.78, -3.79), ("24", 42.60, -5.57), ("25", 41.62, 0.62),
        ("26", 42.47, -2.45), ("27", 43.01, -7.56), ("28", 40.42, -3.70), ("29", 36.72, -4.42), ("30", 37.99, -1.13),
        ("31", 42.82, -1.64), ("32", 42.34, -7.86), ("33", 43.36, -5.85), ("34", 42.01, -4.53), ("35", 28.12, -15.43),
        ("36", 42.43, -8.65), ("37", 40.97, -5.66), ("38", 28.46, -16.25), ("39", 43.46, -3.80), ("40", 40.95, -4.12),
        ("41", 37.39, -5.98), ("42", 41.76, -2.46), ("43", 41.12, 1.25), ("44", 40.34, -1.11), ("45", 39.86, -4.02),
        ("46", 39.47, -0.38), ("47", 41.65, -4.72), ("48", 43.26, -2.93), ("49", 41.50, -5.75), ("50", 41.65, -0.89),
        ("51", 35.89, -5.32), ("52", 35.29, -2.94),
    ]

    static func masCercana(_ p: Punto) -> String {
        capitales.min { Geo.dist(p, Punto(lat: $0.1, lng: $0.2)) < Geo.dist(p, Punto(lat: $1.1, lng: $1.2)) }!.0
    }
}

/// Rutas en coche (datos de OpenStreetMap)
enum Rutas {
    struct Fallo: Error { let motivo: String }

    /// Servidor público de OSRM: la ruta más rápida
    static func osrm(_ o: Punto, _ d: Punto) async throws -> Ruta {
        func c(_ p: Punto) -> String { String(format: "%.5f,%.5f", p.lng, p.lat) }
        let url = "https://router.project-osrm.org/route/v1/driving/" + c(o) + ";" + c(d) + "?overview=full&geometries=polyline6"
        guard let j = try await Red.json(url, timeout: 25) as? [String: Any] else { throw Fallo(motivo: "OSRM") }
        guard j.txt("code") == "Ok", let r = (j["routes"] as? [[String: Any]])?.first else { throw Fallo(motivo: "OSRM: " + j.txt("code")) }
        return Ruta(puntos: Geo.decodificar(r.txt("geometry"), precision: 6), km: (r.dbl("distance") ?? 0) / 1000, segundos: r.dbl("duration") ?? 0)
    }

    /// Servidor público de Valhalla (FOSSGIS): permite evitar peajes, autopistas o ferris
    static func valhalla(_ o: Punto, _ d: Punto, evitar: Set<Evitar>) async throws -> Ruta {
        var opciones: [String: Any] = [:]
        for e in evitar { opciones[e.valhalla] = 0 }
        let q: [String: Any] = [
            "locations": [["lat": o.lat, "lon": o.lng], ["lat": d.lat, "lon": d.lng]],
            "costing": "auto",
            "costing_options": ["auto": opciones],
            "units": "kilometers",
            "directions_type": "none",
        ]
        let txt = String(decoding: try JSONSerialization.data(withJSONObject: q), as: UTF8.self)
        guard let j = try await Red.json("https://valhalla1.openstreetmap.de/route?json=" + Red.enc(txt), timeout: 30) as? [String: Any],
              let trip = j["trip"] as? [String: Any], let legs = trip["legs"] as? [[String: Any]],
              let sum = trip["summary"] as? [String: Any] else { throw Fallo(motivo: "Valhalla") }
        var pts: [Punto] = []
        for l in legs { pts += Geo.decodificar(l.txt("shape"), precision: 6) }
        return Ruta(puntos: pts, km: sum.dbl("length") ?? 0, segundos: sum.dbl("time") ?? 0)
    }
}

/// Puntos de recarga cercanos desde OpenStreetMap (Overpass). No hay precios oficiales.
actor Recarga {
    static let compartido = Recarga()
    private let servidores = [
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
    ]
    private var cache: [String: (Date, [PuntoRecarga])] = [:]
    private static let nombres: [(String, String)] = [
        ("type2", "Tipo 2"), ("type2_combo", "CCS"), ("chademo", "CHAdeMO"), ("type1", "Tipo 1"),
        ("schuko", "Schuko"), ("tesla_supercharger", "Tesla"), ("type2_cable", "Tipo 2 (cable)"), ("cee_blue", "CEE azul"),
    ]

    func cerca(_ p: Punto, _ radioKm: Int) async throws -> [PuntoRecarga] {
        let k = String(format: "%.3f,%.3f,%d", p.lat, p.lng, radioKm)
        if let g = cache[k], Date().timeIntervalSince(g.0) < 30 * 60 { return g.1 }
        let q = "[out:json][timeout:25];nwr[\"amenity\"=\"charging_station\"](around:\(radioKm * 1000)," +
            String(format: "%.5f,%.5f", p.lat, p.lng) + ");out center tags 200;"
        var ultimo: Error = Rutas.Fallo(motivo: "Overpass")
        for s in servidores {
            do {
                let l = Recarga.leer(try await Red.datos(s + "?data=" + Red.enc(q), timeout: 25), centro: p)
                cache[k] = (Date(), l)
                return l
            } catch { ultimo = error }
        }
        throw ultimo
    }

    nonisolated static func leer(_ d: Data, centro: Punto) -> [PuntoRecarga] {
        guard let j = (try? JSONSerialization.jsonObject(with: d)) as? [String: Any], let arr = j["elements"] as? [[String: Any]] else { return [] }
        var l: [PuntoRecarga] = []
        for o in arr {
            let c = o["center"] as? [String: Any]
            guard let lat = o.dbl("lat") ?? c?.dbl("lat"), let lng = o.dbl("lon") ?? c?.dbl("lon") else { continue }
            let t = o["tags"] as? [String: Any] ?? [:]
            var con: [String] = []
            for (k, n) in nombres {
                let v = t.txt("socket:\(k)")
                if !v.isEmpty && v != "no" {
                    let kw = t.txt("socket:\(k):output").replacingOccurrences(of: "(?i)\\s*kw", with: "", options: .regularExpression)
                        .trimmingCharacters(in: .whitespaces)
                    var s = ""
                    if let n = Int(v), n > 1 { s += "\(n) × " }
                    s += n
                    if !kw.isEmpty { s += " · \(kw) kW" }
                    con.append(s)
                }
            }
            let pt = Punto(lat: lat, lng: lng)
            let nombre = t.txt("name").isEmpty ? t.txt("brand") : t.txt("name")
            let oper = t.txt("operator").isEmpty ? t.txt("network") : t.txt("operator")
            let h = t.txt("opening_hours")
            l.append(PuntoRecarga(id: o.txt("type") + o.txt("id"), punto: pt, nombre: nombre, operador: oper, plazas: Int(t.txt("capacity")),
                                  conectores: con, horario: h == "24/7" ? "24H" : h, pago: t.txt("fee") == "no" ? "gratis" : "",
                                  km: Geo.dist(centro, pt)))
        }
        return l.sorted { $0.km < $1.km }
    }
}
