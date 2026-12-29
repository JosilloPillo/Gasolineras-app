import Foundation

/// Formatos de España en todos los idiomas: coma decimal y punto de miles (1,389 €/l · 12.345 km)
enum Formato {
    private static func fmt(_ min: Int, _ max: Int) -> NumberFormatter {
        let f = NumberFormatter()
        // Con el formato de EE. UU. y los separadores cambiados, para que 1.234 también lleve punto (como en Android)
        f.locale = Locale(identifier: "en_US")
        f.numberStyle = .decimal
        f.decimalSeparator = ","
        f.groupingSeparator = "."
        f.usesGroupingSeparator = true
        f.groupingSize = 3
        f.minimumFractionDigits = min
        f.maximumFractionDigits = max
        f.roundingMode = .halfUp
        f.minusSign = "−"
        return f
    }

    private static var formateadores: [String: NumberFormatter] = [:]
    private static let cerrojo = NSLock()

    private static func f(_ min: Int, _ max: Int) -> NumberFormatter {
        cerrojo.lock(); defer { cerrojo.unlock() }
        let k = "\(min)-\(max)"
        if let x = formateadores[k] { return x }
        let x = fmt(min, max)
        formateadores[k] = x
        return x
    }

    /// Número con exactamente `d` decimales
    static func num(_ n: Double, _ d: Int) -> String { f(d, d).string(from: NSNumber(value: n)) ?? "\(n)" }

    /// Número con hasta `d` decimales
    static func numMax(_ n: Double, _ d: Int) -> String { f(0, d).string(from: NSNumber(value: n)) ?? "\(n)" }

    static func precio(_ n: Double) -> String { num(n, 3) }
    static func euros(_ n: Double) -> String { num(n, 2) + " €" }
    static func litros(_ n: Double) -> String { num(n, 0) }

    /// Menos de 1 km en metros; por debajo de 10 km con un decimal
    static func km(_ n: Double) -> String {
        n < 1 ? "\(Int((n * 1000).rounded())) m" : numMax(n, n < 10 ? 1 : 0) + " km"
    }

    /// Diferencia con la media en céntimos (ya sin signo)
    static func cts(_ dif: Double) -> String { numMax(abs(dif), 1) }

    /// «Rótulo» en mayúsculas → «Tipo Título»
    static func titulo(_ s: String) -> String {
        var r = ""
        var anterior: Character?
        for c in s.lowercased() {
            if c.isLetter && (anterior == nil || anterior!.isWhitespace || "-/(".contains(anterior!)) {
                r.append(contentsOf: String(c).uppercased())
            } else {
                r.append(c)
            }
            anterior = c
        }
        return r
    }

    /// Hora («4:31») de una fecha del Ministerio («10/12/2026 4:31:05»)
    static func horaDe(_ fecha: String) -> String? {
        let partes = fecha.trimmingCharacters(in: .whitespaces).split(separator: " ")
        guard partes.count >= 2 else { return nil }
        let p = partes[1].split(separator: ":")
        guard p.count >= 2, let h = Int(p[0]) else { return nil }
        let m = String(p[1])
        return "\(h):" + (m.count < 2 ? "0" + m : m)
    }

    private static let reFecha = try! NSRegularExpression(pattern: "(\\d{1,2})/(\\d{1,2})/(\\d{4})\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?")

    private static func partes(_ fecha: String) -> [Int]? {
        guard let m = reFecha.firstMatch(in: fecha, range: NSRange(fecha.startIndex..., in: fecha)) else { return nil }
        return (1...6).map { i in
            guard let r = Range(m.range(at: i), in: fecha) else { return 0 }
            return Int(fecha[r]) ?? 0
        }
    }

    /// Clave para comparar fechas del Ministerio y quedarse con la más reciente
    static func ordenFecha(_ fecha: String) -> Int64 {
        guard let g = partes(fecha) else { return 0 }
        return Int64(g[2]) * 10_000_000_000 + Int64(g[1]) * 100_000_000 + Int64(g[0]) * 1_000_000 + Int64(g[3]) * 10_000 + Int64(g[4]) * 100 + Int64(g[5])
    }

    static let madrid = TimeZone(identifier: "Europe/Madrid")!

    static var calMadrid: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = madrid
        c.firstWeekday = 2
        c.minimumDaysInFirstWeek = 4
        return c
    }

    /// Horas desde una fecha del Ministerio (hora de España), o nil si no se entiende
    static func horasDesde(_ fecha: String, ahora: Date = Date()) -> Int? {
        guard let g = partes(fecha) else { return nil }
        let dc = DateComponents(year: g[2], month: g[1], day: g[0], hour: g[3], minute: g[4])
        guard let f = calMadrid.date(from: dc) else { return nil }
        return Int(ahora.timeIntervalSince(f) / 3600)
    }

    /// «11/12/2026» de un instante
    static func fechaCorta(_ millis: Int64) -> String {
        let c = calMadrid.dateComponents([.day, .month, .year], from: Date(timeIntervalSince1970: Double(millis) / 1000))
        return String(format: "%02d/%02d/%04d", c.day ?? 0, c.month ?? 0, c.year ?? 0)
    }

    static func masReciente(_ fechas: [String]) -> String { fechas.max { ordenFecha($0) < ordenFecha($1) } ?? "" }

    /// Horas y minutos
    static func horasMin(_ segundos: Double) -> (Int, Int) {
        let m = Int((segundos / 60).rounded())
        return (m / 60, m % 60)
    }

    /// Nombre de archivo sin tildes, en minúsculas y con guiones
    static func nombreArchivo(_ s: String) -> String {
        let sin = s.lowercased().folding(options: .diacriticInsensitive, locale: Locale(identifier: "es"))
        let r = sin.replacingOccurrences(of: "[^a-z0-9]+", with: "-", options: .regularExpression)
        return r.trimmingCharacters(in: CharacterSet(charactersIn: "-"))
    }

    /// Número escrito por el usuario con coma o punto decimal
    static func leer(_ s: String) -> Double? { Ministerio.num(s.replacingOccurrences(of: " ", with: "")) }
}
