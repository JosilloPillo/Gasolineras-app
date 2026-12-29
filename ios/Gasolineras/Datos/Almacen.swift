import Foundation

/// Lo único que se guarda, y solo en el iPhone: vehículos, favoritas, repostajes, preferencias e histórico de precios vistos
final class Almacen {
    static let compartido = Almacen()
    private let d = UserDefaults.standard
    private let codif = JSONEncoder()
    private let decod = JSONDecoder()

    enum Tema: String, CaseIterable { case sistema = "SISTEMA", claro = "CLARO", oscuro = "OSCURO" }

    static let radios = [3, 5, 10, 25, 50]
    static let reservas = [0.1, 0.25, 0.5]
    static let desvios = [1, 2, 5]

    private func leer<T: Decodable>(_ k: String, _ t: T.Type) -> T? {
        guard let data = d.data(forKey: k) else { return nil }
        return try? decod.decode(T.self, from: data)
    }

    private func guardar<T: Encodable>(_ k: String, _ v: T) {
        if let data = try? codif.encode(v) { d.set(data, forKey: k) }
    }

    // ---------- preferencias ----------
    var consumo: String {
        get { d.string(forKey: "cons") ?? "6,5" }
        set { d.set(newValue, forKey: "cons") }
    }
    var deposito: String {
        get { d.string(forKey: "dep") ?? "50" }
        set { d.set(newValue, forKey: "dep") }
    }
    var combustibleViaje: Combustible {
        get { Combustible.deClave(d.string(forKey: "cv")).flatMap { Combustible.deVehiculo.contains($0) ? $0 : nil } ?? .g95 }
        set { d.set(newValue.clave, forKey: "cv") }
    }
    var combustibleCerca: Combustible {
        get { Combustible.deClave(d.string(forKey: "cc")) ?? .g95 }
        set { d.set(newValue.clave, forKey: "cc") }
    }
    var radioKm: Int {
        get { let v = d.integer(forKey: "km"); return Almacen.radios.contains(v) ? v : 10 }
        set { d.set(newValue, forKey: "km") }
    }
    /// Hasta cuándo no se enseñan las tarjetas de Dashcams España
    var promoOcultaHasta: Date {
        get { Date(timeIntervalSince1970: d.double(forKey: "promo_oculta")) }
        set { d.set(newValue.timeIntervalSince1970, forKey: "promo_oculta") }
    }
    var satelite: Bool {
        get { d.bool(forKey: "sat") }
        set { d.set(newValue, forKey: "sat") }
    }
    /// Fracción del depósito con la que quieres llegar (0,1 · 0,25 · 0,5)
    var reserva: Double {
        get { let v = d.double(forKey: "res"); return Almacen.reservas.contains(v) ? v : 0.25 }
        set { d.set(newValue, forKey: "res") }
    }
    var desvioKm: Int {
        get { let v = d.integer(forKey: "desv"); return Almacen.desvios.contains(v) ? v : 2 }
        set { d.set(newValue, forKey: "desv") }
    }
    var evitar: Set<Evitar> {
        get { Set((d.string(forKey: "evitar") ?? "").split(separator: ",").compactMap { Evitar(rawValue: String($0)) }) }
        set { d.set(newValue.map(\.rawValue).sorted().joined(separator: ","), forKey: "evitar") }
    }
    var tema: Tema {
        get { Tema(rawValue: d.string(forKey: "tema") ?? "") ?? .sistema }
        set { d.set(newValue.rawValue, forKey: "tema") }
    }
    /// Último precio medio visto (para la calculadora por kilómetros)
    var ultimoPrecio: (Combustible, Double)? {
        get {
            guard let c = Combustible.deClave(d.string(forKey: "up_c")) else { return nil }
            let v = d.double(forKey: "up_v")
            return v > 0 ? (c, v) : nil
        }
        set {
            if let v = newValue { d.set(v.0.clave, forKey: "up_c"); d.set(v.1, forKey: "up_v") } else { d.removeObject(forKey: "up_c"); d.removeObject(forKey: "up_v") }
        }
    }

    // ---------- vehículos ----------
    var coches: [CocheGuardado] {
        get { leer("coches", [CocheGuardado].self) ?? [] }
        set { guardar("coches", newValue) }
    }
    var cocheActivo: String? {
        get { d.string(forKey: "activo") }
        set { d.set(newValue, forKey: "activo") }
    }

    // ---------- favoritas y repostajes ----------
    var favoritas: [Favorita] {
        get { leer("fav", [Favorita].self) ?? [] }
        set { guardar("fav", newValue) }
    }
    var repostajes: [Repostaje] {
        get { leer("rep", [Repostaje].self) ?? [] }
        set { guardar("rep", newValue) }
    }

    // ---------- histórico: clave → [(día aaaammdd, precio)] ----------
    private struct PuntoSerie: Codable { var d: Int; var p: Double }

    func serie(_ clave: String) -> [(Int, Double)] {
        (leer("h:\(clave)", [PuntoSerie].self) ?? []).map { ($0.d, $0.p) }
    }

    /// Guarda el precio de hoy (sustituye el de hoy si ya había) y se queda con los últimos 180 días
    func anotar(_ clave: String, dia: Int, precio: Double) {
        var s = serie(clave).filter { $0.0 != dia }
        s.append((dia, precio))
        s.sort { $0.0 < $1.0 }
        guardar("h:\(clave)", s.suffix(180).map { PuntoSerie(d: $0.0, p: $0.1) })
    }

    static func claveProvincia(_ prov: String, _ c: Combustible) -> String { "p|\(prov)|\(c.clave)" }
    static func claveEstacion(_ id: String, _ c: Combustible) -> String { "e|\(id)|\(c.clave)" }

    func borrarTodo() {
        for k in d.dictionaryRepresentation().keys where !k.hasPrefix("Apple") && !k.hasPrefix("NS") && !k.hasPrefix("AK") {
            d.removeObject(forKey: k)
        }
        if let c = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first?.appendingPathComponent("precios") {
            try? FileManager.default.removeItem(at: c)
        }
    }
}
