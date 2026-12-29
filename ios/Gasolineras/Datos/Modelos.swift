import Foundation

/// Un punto en grados WGS84
struct Punto: Equatable, Hashable, Codable {
    var lat: Double
    var lng: Double
}

/// Combustibles del Ministerio. `clave` es la misma que usa la web (?c=g95) y el servidor de dashcams.es
enum Combustible: String, CaseIterable, Identifiable, Codable {
    case g95 = "g95", gasoleo = "gA", g98 = "g98", gasoleoPremium = "gAp", g95Premium = "g95p"
    case glp = "glp", gnc = "gnc", adblue = "ad"
    /// Coches eléctricos: puntos de recarga (OpenStreetMap), sin precios oficiales
    case electrico = "elec"

    var id: String { rawValue }
    var clave: String { rawValue }

    /// Clave de los textos: nombre en listas y títulos
    var nombre: String {
        switch self {
        case .g95: return L("c_g95")
        case .gasoleo: return L("c_ga")
        case .g98: return L("c_g98")
        case .gasoleoPremium: return L("c_gap")
        case .g95Premium: return L("c_g95p")
        case .glp: return L("c_glp")
        case .gnc: return L("c_gnc")
        case .adblue: return L("c_ad")
        case .electrico: return L("c_elec")
        }
    }

    /// Dentro de una frase («No hay gasolineras con…»)
    var enFrase: String {
        switch self {
        case .g95: return L("cf_g95")
        case .gasoleo: return L("cf_ga")
        case .g98: return L("cf_g98")
        case .gasoleoPremium: return L("cf_gap")
        case .g95Premium: return L("cf_g95p")
        case .glp: return L("cf_glp")
        case .gnc: return L("cf_gnc")
        case .adblue: return L("cf_ad")
        case .electrico: return L("cf_elec")
        }
    }

    var enViaje: Bool { !(self == .gnc || self == .adblue || self == .electrico) }
    var esElectrico: Bool { self == .electrico }

    /// El gas natural se vende por kilos y la electricidad por kWh
    var unidad: String {
        switch self {
        case .gnc: return "€/kg"
        case .electrico: return "€/kWh"
        default: return "€/l"
        }
    }

    static func deClave(_ c: String?) -> Combustible? { Combustible(rawValue: c ?? "") }
    static var deViaje: [Combustible] { allCases.filter { $0.enViaje } }
    /// Los que puede llevar un vehículo guardado (y la calculadora)
    static var deVehiculo: [Combustible] { deViaje + [.electrico] }
}

/// Una gasolinera con el precio del combustible pedido
struct Estacion: Identifiable, Equatable, Hashable {
    var id: String
    var lat: Double
    var lng: Double
    var rotulo: String
    var direccion: String
    var municipio: String
    var horario: String
    /// true = venta al público; false = restringida a clientes o socios
    var publica: Bool
    var precio: Double
    /// Código de provincia del Ministerio («28»)
    var provincia: String = ""
    var idMunicipio: String = ""
    var cp: String = ""

    var punto: Punto { Punto(lat: lat, lng: lng) }
    var abierta24h: Bool { horario.uppercased().contains("24H") }
}

/// Lista de una provincia: `fecha` es la hora de los precios tal cual la da el Ministerio
struct ListaPrecios {
    var fecha: String
    var estaciones: [Estacion]
    var sinConexion = false
}

/// Todo lo que se sabe de una gasolinera: todos sus combustibles con precio
struct Ficha {
    var estacion: Estacion
    /// Nombre del combustible tal cual lo da el Ministerio («Gasolina 95 E5») y precio
    var precios: [(String, Double)]
    var localidad: String
    var provinciaNombre: String
    var margen: String
    var fecha: String
}

/// Un resultado del buscador de lugares
struct Lugar: Identifiable, Hashable {
    var direccion: String
    var tipo: String
    var municipio: String
    var provincia: String
    var id: String
    var punto: Punto?

    /// Nombre corto: lo que va antes de la primera coma
    var nombreCorto: String {
        direccion.split(separator: ",", maxSplits: 1).first.map { $0.trimmingCharacters(in: .whitespaces) } ?? direccion
    }
}

/// Ruta en coche: puntos, km y segundos sin paradas
struct Ruta {
    var puntos: [Punto]
    var km: Double
    var segundos: Double
}

/// Qué evitar en la ruta (se pueden combinar). `valhalla` es la preferencia del servidor de rutas
enum Evitar: String, CaseIterable, Codable {
    case peajes = "PEAJES", autopistas = "AUTOPISTAS", ferris = "FERRIS"

    var valhalla: String {
        switch self {
        case .peajes: return "use_tolls"
        case .autopistas: return "use_highways"
        case .ferris: return "use_ferry"
        }
    }

    var nombre: String {
        switch self {
        case .peajes: return L("evitar_peajes")
        case .autopistas: return L("evitar_autopistas")
        case .ferris: return L("evitar_ferris")
        }
    }

    var enFrase: String {
        switch self {
        case .peajes: return L("sin_peajes")
        case .autopistas: return L("sin_autopistas")
        case .ferris: return L("sin_ferris")
        }
    }
}

/// Un punto de recarga de OpenStreetMap
struct PuntoRecarga: Identifiable, Equatable {
    var id: String
    var punto: Punto
    var nombre: String
    var operador: String
    /// Número de plazas o tomas si se sabe
    var plazas: Int?
    /// Tipos de conector con su potencia («Tipo 2 · 22 kW»)
    var conectores: [String]
    var horario: String
    var pago: String
    var km: Double = 0
}

enum TipoVehiculo: String, CaseIterable, Codable {
    case coche = "COCHE", moto = "MOTO", furgoneta = "FURGONETA", camion = "CAMION"

    var nombre: String {
        switch self {
        case .coche: return L("tipo_coche")
        case .moto: return L("tipo_moto")
        case .furgoneta: return L("tipo_furgoneta")
        case .camion: return L("tipo_camion")
        }
    }

    /// Icono de SF Symbols
    var icono: String {
        switch self {
        case .coche: return "car.fill"
        case .moto: return "scooter"
        case .furgoneta: return "box.truck.fill"
        case .camion: return "truck.box.fill"
        }
    }
}

/// Un vehículo guardado por el usuario
struct CocheGuardado: Identifiable, Equatable, Codable {
    var tipo: TipoVehiculo = .coche
    var id: String = UUID().uuidString
    /// Nombre propio opcional («El de diario», «La furgo»)
    var nombre: String = ""
    var marca: String = ""
    var modelo: String = ""
    var anio: String = ""
    var combustible: Combustible = .g95
    /// l/100 km (kWh/100 km si es eléctrico)
    var consumo: Double = 6.5
    /// litros que caben (kWh de batería si es eléctrico)
    var deposito: Double = 50

    /// Lo que se muestra: el nombre o, si no tiene, marca y modelo
    var titulo: String {
        let n = nombre.trimmingCharacters(in: .whitespaces)
        return n.isEmpty ? [marca, modelo].filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }.joined(separator: " ") : n
    }
}

/// Una gasolinera favorita: se guarda lo justo para pedir su precio y abrirla
struct Favorita: Identifiable, Equatable, Codable {
    var id: String
    var rotulo: String
    var direccion: String
    var municipio: String
    var lat: Double
    var lng: Double
    var provincia: String
    var idMunicipio: String
    var horario: String

    func comoEstacion(precio: Double = 0) -> Estacion {
        Estacion(id: id, lat: lat, lng: lng, rotulo: rotulo, direccion: direccion, municipio: municipio, horario: horario,
                 publica: true, precio: precio, provincia: provincia, idMunicipio: idMunicipio)
    }

    static func de(_ e: Estacion) -> Favorita {
        Favorita(id: e.id, rotulo: e.rotulo, direccion: e.direccion, municipio: e.municipio, lat: e.lat, lng: e.lng,
                 provincia: e.provincia, idMunicipio: e.idMunicipio, horario: e.horario)
    }
}

/// Un repostaje anotado por el usuario
struct Repostaje: Identifiable, Equatable, Codable {
    var id: String = UUID().uuidString
    var vehiculo: String
    /// milisegundos
    var fecha: Int64
    var litros: Double
    var euros: Double
    /// Kilómetros del cuentakilómetros (opcional)
    var km: Double?
    /// Se llenó el depósito (para calcular el consumo real)
    var lleno: Bool = true
    var gasolinera: String = ""
}
