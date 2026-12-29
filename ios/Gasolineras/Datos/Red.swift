import Foundation

/// Peticiones GET sencillas. Todas las llamadas son a servicios públicos sin clave.
enum Red {
    static let agente: String = {
        let v = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0"
        return "GasolinerasBaratas/\(v) (iPhone; dashcams.es)"
    }()

    struct ErrorHTTP: Error { let codigo: Int }

    private static let sesion: URLSession = {
        let c = URLSessionConfiguration.default
        c.requestCachePolicy = .useProtocolCachePolicy
        c.waitsForConnectivity = false
        return URLSession(configuration: c)
    }()

    static func datos(_ url: String, timeout: TimeInterval = 20) async throws -> Data {
        guard let u = URL(string: url) else { throw URLError(.badURL) }
        var r = URLRequest(url: u, timeoutInterval: timeout)
        r.setValue("application/json", forHTTPHeaderField: "Accept")
        r.setValue(agente, forHTTPHeaderField: "User-Agent")
        let (d, resp) = try await sesion.data(for: r)
        let codigo = (resp as? HTTPURLResponse)?.statusCode ?? 0
        guard (200...299).contains(codigo) else { throw ErrorHTTP(codigo: codigo) }
        return d
    }

    static func texto(_ url: String, timeout: TimeInterval = 20) async throws -> String {
        String(decoding: try await datos(url, timeout: timeout), as: UTF8.self)
    }

    static func json(_ url: String, timeout: TimeInterval = 20) async throws -> Any {
        try JSONSerialization.jsonObject(with: try await datos(url, timeout: timeout))
    }

    static func enc(_ s: String) -> String {
        var permitidos = CharacterSet.alphanumerics
        permitidos.insert(charactersIn: "-._~")
        return s.addingPercentEncoding(withAllowedCharacters: permitidos) ?? s
    }
}

/// Lee números y textos de los diccionarios JSON
extension Dictionary where Key == String, Value == Any {
    func txt(_ k: String) -> String {
        if let s = self[k] as? String { return s == "null" ? "" : s }
        if let n = self[k] as? NSNumber { return n.stringValue }
        return ""
    }

    func dbl(_ k: String) -> Double? {
        if let n = self[k] as? NSNumber { return n.doubleValue }
        if let s = self[k] as? String { return Double(s.replacingOccurrences(of: ",", with: ".")) }
        return nil
    }
}

/// Corre `fn` sobre cada elemento con como mucho `n` a la vez, y devuelve los resultados en el mismo orden
func enParalelo<T, R>(_ items: [T], _ n: Int, _ fn: @escaping (T) async throws -> R) async throws -> [R] {
    try await withThrowingTaskGroup(of: (Int, R).self) { g in
        var res = [R?](repeating: nil, count: items.count)
        var i = 0
        for _ in 0..<min(n, items.count) {
            let k = i, x = items[k]
            g.addTask { (k, try await fn(x)) }
            i += 1
        }
        while let (k, r) = try await g.next() {
            res[k] = r
            if i < items.count {
                let k2 = i, x = items[k2]
                g.addTask { (k2, try await fn(x)) }
                i += 1
            }
        }
        return res.compactMap { $0 }
    }
}
