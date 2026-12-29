import Foundation

/// Precios oficiales del Ministerio para la Transición Ecológica.
///
/// El Ministerio solo contesta a conexiones desde España, así que la app de iPhone los pide a
/// dashcams.es/gasolineras-api.php, que reenvía el mismo JSON del Ministerio (y lo guarda media hora).
/// Al servidor solo le llega la provincia (o el municipio) y el combustible, nunca la ubicación.
actor Ministerio {
    static let compartido = Ministerio()
    static let servidor = "https://dashcams.es/gasolineras-api.php"

    private let caduca: TimeInterval = 10 * 60
    /// Copia en disco: se usa si no hay red y tiene menos de 3 días
    private let copiaMax: TimeInterval = 72 * 3600
    private var cache: [String: (Date, ListaPrecios)] = [:]

    private var carpeta: URL? {
        let fm = FileManager.default
        guard let d = fm.urls(for: .cachesDirectory, in: .userDomainMask).first?.appendingPathComponent("precios") else { return nil }
        try? fm.createDirectory(at: d, withIntermediateDirectories: true)
        return d
    }

    func estaciones(_ provincia: String, _ c: Combustible) async throws -> ListaPrecios {
        if c.esElectrico { return ListaPrecios(fecha: "", estaciones: []) }
        let k = "\(provincia)|\(c.clave)"
        if let g = cache[k], Date().timeIntervalSince(g.0) < caduca { return g.1 }
        let copia = carpeta?.appendingPathComponent("prov-\(provincia)-\(c.clave).json")
        let datos: Data
        do {
            datos = try await Red.datos("\(Ministerio.servidor)?lista=prov&prov=\(provincia)&c=\(c.clave)", timeout: 40)
        } catch {
            // Sin red: la última copia guardada, si no es muy vieja
            if let f = copia, let at = try? FileManager.default.attributesOfItem(atPath: f.path),
               let m = at[.modificationDate] as? Date, Date().timeIntervalSince(m) < copiaMax, let d = try? Data(contentsOf: f) {
                var l = Ministerio.leer(d)
                l.sinConexion = true
                return l
            }
            throw error
        }
        let lista = Ministerio.leer(datos)
        cache[k] = (Date(), lista)
        if let f = copia { try? datos.write(to: f, options: .atomic) }
        return lista
    }

    /// Ficha completa: todas las gasolineras de su municipio con todos los precios
    func ficha(_ e: Estacion) async throws -> Ficha? {
        guard !e.idMunicipio.isEmpty, let mun = Int(e.idMunicipio) else { return nil }
        let d = try await Red.datos("\(Ministerio.servidor)?lista=mun&mun=\(mun)", timeout: 30)
        guard let j = try JSONSerialization.jsonObject(with: d) as? [String: Any],
              let arr = j["ListaEESSPrecio"] as? [[String: Any]] else { return nil }
        for o in arr where o.txt("IDEESS") == e.id {
            var precios: [(String, Double)] = []
            for (k, _) in o where k.hasPrefix("Precio ") {
                if let p = Ministerio.num(o.txt(k)), p > 0 {
                    precios.append((String(k.dropFirst("Precio ".count)).trimmingCharacters(in: .whitespaces), p))
                }
            }
            precios.sort { $0.0 < $1.0 }
            return Ficha(estacion: e, precios: precios,
                         localidad: o.txt("Localidad").trimmingCharacters(in: .whitespaces),
                         provinciaNombre: o.txt("Provincia").trimmingCharacters(in: .whitespaces),
                         margen: o.txt("Margen").trimmingCharacters(in: .whitespaces),
                         fecha: j.txt("Fecha"))
        }
        return nil
    }

    /// Los números llevan coma decimal («1,389»)
    nonisolated static func num(_ v: String?) -> Double? {
        let s = (v ?? "").trimmingCharacters(in: .whitespaces)
        if s.isEmpty { return nil }
        guard let d = Double(s.replacingOccurrences(of: ",", with: ".")), d.isFinite else { return nil }
        return d
    }

    nonisolated static func leer(_ datos: Data) -> ListaPrecios {
        guard let j = (try? JSONSerialization.jsonObject(with: datos)) as? [String: Any] else { return ListaPrecios(fecha: "", estaciones: []) }
        let arr = j["ListaEESSPrecio"] as? [[String: Any]] ?? []
        var est: [Estacion] = []
        est.reserveCapacity(arr.count)
        for e in arr {
            guard let lat = num(e.txt("Latitud")), let lng = num(e.txt("Longitud (WGS84)")), let precio = num(e.txt("PrecioProducto")),
                  lat != 0, lng != 0, precio != 0 else { continue }
            est.append(Estacion(
                id: e.txt("IDEESS"), lat: lat, lng: lng,
                rotulo: e.txt("Rótulo").trimmingCharacters(in: .whitespaces),
                direccion: e.txt("Dirección").trimmingCharacters(in: .whitespaces),
                municipio: e.txt("Municipio").trimmingCharacters(in: .whitespaces),
                horario: e.txt("Horario").trimmingCharacters(in: .whitespaces),
                publica: e.txt("Tipo Venta") != "R",
                precio: precio,
                provincia: e.txt("IDProvincia").trimmingCharacters(in: .whitespaces),
                idMunicipio: e.txt("IDMunicipio").trimmingCharacters(in: .whitespaces),
                cp: e.txt("C.P.").trimmingCharacters(in: .whitespaces)))
        }
        return ListaPrecios(fecha: j.txt("Fecha"), estaciones: est)
    }

    /// Códigos de provincia válidos (01–52), sin repetir y en el orden en que llegan
    nonisolated static func provinciasValidas(_ ids: [String?]) -> [String] {
        var vistos = Set<String>()
        var r: [String] = []
        for case let i? in ids where i.count == 2 && i.allSatisfy(\.isNumber) {
            if let n = Int(i), (1...52).contains(n), vistos.insert(i).inserted { r.append(i) }
        }
        return r
    }
}

/// Histórico común de precios medios (dashcams.es/gasolineras-api.php): la misma tendencia para todo el mundo
actor Compartido {
    static let compartido = Compartido()

    /// Series de (aaaammdd, precio medio), de la más antigua a la más reciente
    struct Series {
        var provincia: [(Int, Double)]
        var espana: [(Int, Double)]
    }

    private var cache: [String: (Date, Series)] = [:]

    func series(_ c: Combustible, _ provincia: String) async -> Series? {
        guard !c.esElectrico, provincia.count == 2, provincia.allSatisfy(\.isNumber) else { return nil }
        let k = "\(c.clave)|\(provincia)"
        if let g = cache[k], Date().timeIntervalSince(g.0) < 30 * 60 { return g.1 }
        guard let d = try? await Red.datos("\(Ministerio.servidor)?c=\(c.clave)&prov=\(provincia)", timeout: 10),
              let s = Compartido.leer(d) else { return nil }
        cache[k] = (Date(), s)
        return s
    }

    nonisolated static func leer(_ d: Data) -> Series? {
        guard let j = (try? JSONSerialization.jsonObject(with: d)) as? [String: Any] else { return nil }
        func serie(_ a: Any?) -> [(Int, Double)] {
            guard let a = a as? [[Any]] else { return [] }
            var l: [(Int, Double)] = []
            for p in a where p.count >= 2 {
                let dia = (p[0] as? NSNumber)?.intValue ?? 0
                let v = (p[1] as? NSNumber)?.doubleValue ?? .nan
                if (20000101...29991231).contains(dia), v.isFinite, v > 0 { l.append((dia, v)) }
            }
            return l.sorted { $0.0 < $1.0 }
        }
        return Series(provincia: serie(j["provincia"]), espana: serie(j["espana"]))
    }
}
