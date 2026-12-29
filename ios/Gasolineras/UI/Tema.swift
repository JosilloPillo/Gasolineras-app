import SwiftUI

/// Textos traducidos (Resources/<idioma>.lproj/Localizable.strings, generados con ios/tools/textos_ios.py)
func L(_ k: String, _ args: CVarArg...) -> String {
    let f = NSLocalizedString(k, comment: "")
    return args.isEmpty ? f : String(format: f, arguments: args)
}

/// Plural: castellano, catalán, euskera y gallego usan «one» solo para 1
func LP(_ k: String, _ n: Int, _ args: CVarArg...) -> String {
    let f = NSLocalizedString(k + (n == 1 ? ".one" : ".other"), comment: "")
    return String(format: f, arguments: args)
}

/// Elemento de una lista de textos (días de la semana, meses…)
func LA(_ k: String, _ i: Int) -> String { NSLocalizedString("\(k).\(i)", comment: "") }

extension Color {
    init(hex: UInt32) {
        self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

/// Colores de la marca (los mismos que la web y la app Dashcams España)
enum Marca {
    static let amarillo = Color(hex: 0xF9BC03)
    static let textoSobreAmarillo = Color(hex: 0x1F2147)
    static let marino = Color(hex: 0x2E3170)
    static let marinoOscuro = Color(hex: 0x181B50)
    static let marinoNoche = Color(hex: 0x0D0E34)
    static let barato = Color(hex: 0x1B8A3A)
    static let medio = Color(hex: 0xD97A00)
    static let caro = Color(hex: 0xC8161D)
    static let restringido = Color(hex: 0x6B6F86)
    static let salida = Color(hex: 0x22A447)

    static func tercio(_ t: Tercio) -> Color {
        switch t {
        case .barato: return barato
        case .medio: return medio
        case .caro: return caro
        case .restringida: return restringido
        }
    }
}

/// Colores de cada modo. El oscuro es el de la web dashcams.es (tema «escudo» en modo oscuro)
struct Superficies {
    var fondo: Color, tarjeta: Color, texto: Color, suave: Color, borde: Color
    /// Cabecera, botonera y barras de arriba
    var cabecera = Marca.marinoOscuro
    /// Botón o pestaña elegida, y su texto
    var activo = Marca.marino, sobreActivo = Color.white
    /// Iconos, bordes de lo seleccionado, gráficas y cargando
    var detalle = Marca.marino
    var chip = Color(hex: 0xDDE3E8)

    static let claro = Superficies(fondo: Color(hex: 0xE8ECEF), tarjeta: Color(hex: 0xF7F9FA), texto: Color(hex: 0x1D2730),
                                   suave: Color(hex: 0x5B6670), borde: Color(hex: 0xD5DBE0))
    static let oscuro = Superficies(fondo: Color(hex: 0x12132A), tarjeta: Color(hex: 0x1C1E3D), texto: Color(hex: 0xECEBF5),
                                    suave: Color(hex: 0xA9ABC8), borde: Color(hex: 0x33365E), cabecera: Color(hex: 0x0C0D22),
                                    activo: Color(hex: 0xFFD34D), sobreActivo: Marca.textoSobreAmarillo, detalle: Color(hex: 0xB9BCF0),
                                    chip: Color(hex: 0x262850))
}

private struct ClaveSuperficies: EnvironmentKey { static let defaultValue = Superficies.claro }

extension EnvironmentValues {
    var sup: Superficies {
        get { self[ClaveSuperficies.self] }
        set { self[ClaveSuperficies.self] = newValue }
    }
}

/// Tipos de letra: Barlow Condensed para títulos y precios (como la web), la del sistema para el resto
enum Letra {
    static func barlow(_ tam: CGFloat, negrita: Bool = true) -> Font {
        .custom(negrita ? "BarlowCondensed-Bold" : "BarlowCondensed-SemiBold", size: tam, relativeTo: .title3)
    }
    static let precio = barlow(26)
    static let tituloGrande = barlow(22)
    static let titulo = barlow(19)
    static let tituloPeque = barlow(16, negrita: false)
}
