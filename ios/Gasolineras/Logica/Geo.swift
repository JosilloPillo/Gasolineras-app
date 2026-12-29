import Foundation

enum Geo {
    /// Radio medio de la Tierra en km
    static let R = 6371.0088

    static func rad(_ x: Double) -> Double { x * .pi / 180 }

    /// Distancia en km por la fórmula del semiverseno
    static func dist(_ a: Punto, _ b: Punto) -> Double {
        let dl = rad(b.lat - a.lat), dn = rad(b.lng - a.lng)
        let h = pow(sin(dl / 2), 2) + cos(rad(a.lat)) * cos(rad(b.lat)) * pow(sin(dn / 2), 2)
        return 2 * R * asin(min(1, sqrt(h)))
    }

    /// España, con Canarias y Baleares
    static func enEspana(_ p: Punto?) -> Bool {
        guard let p else { return false }
        return p.lat > 27 && p.lat < 44.5 && p.lng > -18.5 && p.lng < 4.6
    }

    /// El punto `p` y 8 puntos del borde de un círculo de `km`, cada 45°
    static func circulo(_ p: Punto, _ km: Double) -> [Punto] {
        var l = [p]
        let d = km / 111.2
        for a in stride(from: 0, to: 360, by: 45) {
            l.append(Punto(lat: p.lat + d * cos(rad(Double(a))), lng: p.lng + d * sin(rad(Double(a))) / cos(rad(p.lat))))
        }
        return l
    }

    /// Decodifica una polilínea de Google/OSRM con `precision` decimales (OSRM y Valhalla: 6)
    static func decodificar(_ s: String, precision: Int = 6) -> [Punto] {
        let f = pow(10.0, Double(precision))
        let b = Array(s.utf8)
        var pts: [Punto] = []
        var i = 0
        var la: Int64 = 0, ln: Int64 = 0
        while i < b.count {
            for k in 0...1 {
                var r: Int64 = 0, sh: Int64 = 0, c: Int64 = 0
                repeat {
                    guard i < b.count else { break }
                    c = Int64(b[i]) - 63
                    i += 1
                    r |= (c & 31) << sh
                    sh += 5
                } while c >= 32
                let d = (r & 1) != 0 ? ~(r >> 1) : (r >> 1)
                if k == 1 { ln += d } else { la += d }
            }
            pts.append(Punto(lat: Double(la) / f, lng: Double(ln) / f))
        }
        return pts
    }
}
