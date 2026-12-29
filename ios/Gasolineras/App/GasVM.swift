import Foundation
import Observation
import SwiftUI

enum Pestana { case cerca, viaje, calcular }
enum ModoCalculo { case ruta, km }
/// De dónde sale el precio de la calculadora
enum FuentePrecio { case ruta, manual, ultimo }
enum Orden { case precio, distancia }

enum Estado<T> {
    case inicio
    case cargando(String)
    case aviso(String, error: Bool = false)
    case listo(T)

    var datos: T? { if case .listo(let d) = self { return d }; return nil }
    var esListo: Bool { datos != nil }
}

struct Viaje {
    var o: Punto, d: Punto
    var nombreO: String, nombreD: String
    var combustible: Combustible
    var ruta: Ruta
    var totalKm: Double
    var junto: [Junto]
    var plan: Plan
    var media: Double
    var fecha: String
    var desvioKm: Int
    var consumo: Double
    var evitar: Set<Evitar> = []
    /// true si no se pudo calcular la ruta evitando lo pedido y se usó la normal
    var evitarFallo = false

    var mejor: Junto { junto.min { $0.e.precio < $1.e.precio }! }
    var necesita: Double { totalKm * consumo / 100 }
    var ahorro: Double { Double(plan.litros) * media - plan.coste }
}

/// Resultado de la calculadora
struct CalculoViaje {
    /// Nombres de salida y destino (vacíos si se calculó por kilómetros)
    var nombreO: String, nombreD: String
    var kmIda: Double
    var segundos: Double?
    var idaYVuelta: Bool
    var personas: Int
    var combustible: Combustible
    var consumo: Double
    var precio: Double
    var fuente: FuentePrecio
    var gasto: Gasto
    /// Si se repostara en la más barata de la ruta
    var precioMin: Double? = nil
    var gastoMin: Gasto? = nil
    var nGasolineras = 0
    var fecha = ""
    var evitar: Set<Evitar> = []
    var evitarFallo = false
}

/// Lo que se dibuja en el mapa para un viaje (también cuando no hay plan)
struct RutaMapa: Equatable {
    var puntos: [Punto]
    var o: Punto, d: Punto
    var paradas: [Junto]
}

struct VistaCerca {
    var lista: [Cercana]
    var restringidas: [Cercana]
    var quedan: Int
    /// Todo lo que sale en la lista y en el mapa, en el mismo orden (los índices coinciden)
    var todas: [Cercana] { lista + restringidas }
}

/// Campo de lugar con buscador (salida, destino o lugar de «Cerca de mí»)
@Observable
final class CampoLugar {
    var texto = ""
    var sugerencias: [Lugar] = []
    var punto: Punto?
    var nombre = ""
    @ObservationIgnored var trabajo: Task<Void, Never>?
}

@MainActor
@Observable
final class GasVM {
    @ObservationIgnored private let alm = Almacen.compartido

    // ---------------- ajustes y coches ----------------
    var ajustesAbiertos = false
    var promoVisible = Date() >= Almacen.compartido.promoOcultaHasta
    var editandoCoche: CocheGuardado?
    private(set) var coches: [CocheGuardado] = Almacen.compartido.coches
    private(set) var cocheActivo: CocheGuardado?
    private(set) var tema: Almacen.Tema = Almacen.compartido.tema
    private(set) var evitar: Set<Evitar> = Almacen.compartido.evitar

    /// Formularios plegados tras un resultado, para dejar ver el mapa
    var plegadoCerca = false
    var plegadoViaje = false
    var plegadoCalculo = false

    var pestana: Pestana = .cerca
    private(set) var satelite = Almacen.compartido.satelite
    /// Sube cada vez que el mapa debe encuadrar los resultados
    private(set) var encuadre = 0
    /// Punto en el que centrar el mapa al tocar una tarjeta
    var centrar: Punto?
    /// Sube cuando la hoja tiene que bajar para dejar ver el mapa
    private(set) var bajarHoja = 0

    // ---------------- Cerca de mí ----------------
    private(set) var combustible: Combustible = Almacen.compartido.combustibleCerca
    private(set) var radioKm = Almacen.compartido.radioKm
    private(set) var orden: Orden = .precio
    private(set) var cuantas = 15
    var seleccion: Int?
    private(set) var puntoCerca: Punto?
    private(set) var lugarCerca = ""
    private(set) var estadoCerca: Estado<ResultadoCerca> = .inicio
    /// Fuera de España: se ofrece un ejemplo en Madrid
    private(set) var fueraDeEspana = false
    let buscador = CampoLugar()

    // ---------------- Planificar un viaje ----------------
    let salida = CampoLugar()
    let destino = CampoLugar()
    private(set) var combustibleViaje: Combustible = Almacen.compartido.combustibleViaje
    var consumo = Almacen.compartido.consumo
    var deposito = Almacen.compartido.deposito
    var nivel = 0.5
    var reserva = Almacen.compartido.reserva
    var desvio = Almacen.compartido.desvioKm
    private(set) var estadoViaje: Estado<Viaje> = .inicio
    private(set) var rutaMapa: RutaMapa?
    private(set) var campoConError: String?

    // ---------------- calculadora (comparte salida, destino y coche con el viaje) ----------------
    var modoCalculo: ModoCalculo = .ruta
    var kmManual = ""
    var idaYVuelta = false
    var personas = 1
    /// Vacío = precio medio de la ruta
    var precioManual = ""
    private(set) var estadoCalculo: Estado<CalculoViaje> = .inicio
    private(set) var rutaCalculo: RutaMapa?

    @ObservationIgnored private var trabajoCerca: Task<Void, Never>?
    @ObservationIgnored private var trabajoViaje: Task<Void, Never>?
    @ObservationIgnored private var trabajoCalculo: Task<Void, Never>?
    @ObservationIgnored private var trabajoFav: Task<Void, Never>?

    // ---------------- favoritas, filtros, histórico, ficha y repostajes ----------------
    private(set) var favoritas: [Favorita] = Almacen.compartido.favoritas
    /// Precio de cada favorita para el combustible elegido
    private(set) var preciosFavoritas: [String: Double] = [:]

    var soloAbiertas = false
    var soloLowCost = false
    var ocultarRestringidas = false
    var marcasFiltro: Set<String> = []

    /// Datos extra de la última búsqueda
    private(set) var mediaProvincia: Double?
    private(set) var mediaEspana: Double?
    private(set) var tendenciaSemana: Double?
    private(set) var diaBarato: Int?
    /// true si `diaBarato` sale del histórico común del servidor
    private(set) var diaBaratoComun = false
    /// Precio medio de la provincia en los últimos días, del histórico común
    private(set) var serieProvincia: [(Int, Double)] = []
    private(set) var sinConexion = false
    private(set) var estadoRecarga: Estado<[PuntoRecarga]> = .inicio

    var fichaAbierta: Estacion?
    private(set) var estadoFicha: Estado<Ficha> = .inicio

    private(set) var repostajes: [Repostaje] = Almacen.compartido.repostajes
    var repostajesAbiertos = false
    var editandoRepostaje: Repostaje?
    /// Precio por litro para rellenar el editor (si se abre desde una gasolinera)
    private(set) var precioRepostaje: Double?

    init() {
        cocheActivo = alm.cocheActivo.flatMap { id in coches.first { $0.id == id } } ?? coches.first
        // Con un coche guardado, sus datos rellenan el viaje y la calculadora
        if let c = cocheActivo { aplicarCoche(c) }
        cargarPreciosFavoritas()
    }

    // MARK: favoritas

    func esFavorita(_ id: String) -> Bool { favoritas.contains { $0.id == id } }

    func cambiarFavorita(_ e: Estacion) {
        if esFavorita(e.id) { favoritas.removeAll { $0.id == e.id } } else { favoritas.append(Favorita.de(e)); preciosFavoritas[e.id] = e.precio }
        alm.favoritas = favoritas
    }

    /// Precio de hoy de cada favorita (por provincia, con el combustible elegido)
    func cargarPreciosFavoritas() {
        let c = combustible
        if favoritas.isEmpty || c.esElectrico { preciosFavoritas = [:]; return }
        trabajoFav?.cancel()
        let porProv = Dictionary(grouping: favoritas.filter { !$0.provincia.isEmpty }, by: \.provincia)
        trabajoFav = Task {
            var m: [String: Double] = [:]
            let hoy = Tendencia.dia()
            for (prov, fs) in porProv {
                guard let l = try? await Ministerio.compartido.estaciones(prov, c) else { continue }
                let ids = Set(fs.map(\.id))
                for e in l.estaciones where ids.contains(e.id) {
                    m[e.id] = e.precio
                    alm.anotar(Almacen.claveEstacion(e.id, c), dia: hoy, precio: e.precio)
                }
            }
            if !Task.isCancelled { preciosFavoritas = m }
        }
    }

    // MARK: filtros

    /// Las marcas más repetidas en los resultados, para el filtro
    func marcasDe(_ r: ResultadoCerca) -> [String] {
        var n: [String: Int] = [:]
        for c in r.todas { n[Marcas.de(c.e.rotulo), default: 0] += 1 }
        return n.filter { !$0.key.isEmpty }.sorted { $0.value > $1.value }.prefix(14).map(\.key)
    }

    private func pasaFiltros(_ c: Cercana) -> Bool {
        if soloAbiertas && Horario.abiertaAhora(c.e.horario) == false { return false }
        if soloLowCost && !Marcas.esLowCost(c.e.rotulo) { return false }
        if !marcasFiltro.isEmpty && !marcasFiltro.contains(Marcas.de(c.e.rotulo)) { return false }
        return true
    }

    var hayFiltros: Bool { soloAbiertas || soloLowCost || ocultarRestringidas || !marcasFiltro.isEmpty }

    func quitarFiltros() {
        soloAbiertas = false; soloLowCost = false; ocultarRestringidas = false; marcasFiltro = []; cuantas = 15
    }

    // MARK: ficha

    func abrirFicha(_ e: Estacion) {
        fichaAbierta = e
        estadoFicha = .cargando(L("ficha_cargando"))
        Task {
            do {
                if let f = try await Ministerio.compartido.ficha(e) { estadoFicha = .listo(f) } else { estadoFicha = .aviso(L("ficha_sin_datos")) }
            } catch { estadoFicha = .aviso(L("ficha_sin_datos")) }
        }
    }

    func cerrarFicha() { fichaAbierta = nil; estadoFicha = .inicio }

    /// Histórico guardado del precio de una gasolinera con el combustible elegido
    func historicoEstacion(_ id: String) -> [(Int, Double)] { alm.serie(Almacen.claveEstacion(id, combustible)) }

    // MARK: repostajes

    func repostajesDe(_ v: CocheGuardado?) -> [Repostaje] { repostajes.filter { $0.vehiculo == v?.id }.sorted { $0.fecha > $1.fecha } }

    func nuevoRepostaje(desde: Estacion? = nil) {
        guard let v = cocheActivo else { nuevoCoche(); return }
        let ultimo = repostajesDe(v).first
        precioRepostaje = desde?.precio
        editandoRepostaje = Repostaje(vehiculo: v.id, fecha: Int64(Date().timeIntervalSince1970 * 1000), litros: 0, euros: 0, km: nil, lleno: true,
                                      gasolinera: desde.map { Formato.titulo($0.rotulo) + ", " + $0.municipio } ?? ultimo?.gasolinera ?? "")
    }

    func guardarRepostaje(_ r: Repostaje) {
        if let i = repostajes.firstIndex(where: { $0.id == r.id }) { repostajes[i] = r } else { repostajes.append(r) }
        alm.repostajes = repostajes
        editandoRepostaje = nil
    }

    func borrarRepostaje(_ r: Repostaje) {
        repostajes.removeAll { $0.id == r.id }
        alm.repostajes = repostajes
    }

    /// Pone el consumo real medido en el vehículo
    func usarConsumoReal(_ v: CocheGuardado, _ real: Double) {
        var c = v
        c.consumo = (real * 10).rounded() / 10
        guardarCoche(c)
    }

    // MARK: coches y preferencias

    private func aplicarCoche(_ c: CocheGuardado) {
        combustibleViaje = c.combustible
        consumo = Formato.numMax(c.consumo, 2).replacingOccurrences(of: ".", with: "")
        deposito = Formato.numMax(c.deposito, 1).replacingOccurrences(of: ".", with: "")
    }

    func elegirCoche(_ c: CocheGuardado?) {
        cocheActivo = c
        alm.cocheActivo = c?.id
        if let c { aplicarCoche(c) }
    }

    func nuevoCoche() {
        var c = CocheGuardado()
        c.combustible = combustibleViaje
        c.consumo = Formato.leer(consumo).flatMap { (2...40).contains($0) ? $0 : nil } ?? 6.5
        c.deposito = Formato.leer(deposito).flatMap { (15...200).contains($0) ? $0 : nil } ?? 50
        editandoCoche = c
    }

    func guardarCoche(_ c: CocheGuardado) {
        let nuevo: Bool
        if let i = coches.firstIndex(where: { $0.id == c.id }) { coches[i] = c; nuevo = false } else { coches.append(c); nuevo = true }
        alm.coches = coches
        editandoCoche = nil
        // El coche nuevo (o el que se edita si es el activo) pasa a ser el de los cálculos
        if nuevo || cocheActivo?.id == c.id || cocheActivo == nil { elegirCoche(c) }
    }

    func borrarCoche(_ c: CocheGuardado) {
        coches.removeAll { $0.id == c.id }
        alm.coches = coches
        if cocheActivo?.id == c.id { elegirCoche(coches.first) }
    }

    func cambiarEvitar(_ e: Evitar) {
        if evitar.contains(e) { evitar.remove(e) } else { evitar.insert(e) }
        alm.evitar = evitar
    }

    func elegirTema(_ t: Almacen.Tema) { tema = t; alm.tema = t }
    func elegirSatelite(_ s: Bool) { satelite = s; alm.satelite = s }
    func elegirReserva(_ r: Double) { reserva = r; alm.reserva = r }
    func elegirDesvio(_ km: Int) { desvio = km; alm.desvioKm = km }

    func ocultarPromo() {
        alm.promoOcultaHasta = Date().addingTimeInterval(30 * 24 * 3600)
        promoVisible = false
    }

    /// Borra coches, preferencias y la caché de precios
    func borrarDatos() {
        alm.borrarTodo()
        coches = []; cocheActivo = nil
        tema = .sistema; satelite = false
        combustible = .g95; combustibleViaje = .g95
        radioKm = 10; reserva = 0.25; desvio = 2; evitar = []
        consumo = "6,5"; deposito = "50"
        favoritas = []; preciosFavoritas = [:]; repostajes = []
        promoVisible = true
    }

    /// El combustible es el mismo en las dos pestañas (el viaje no tiene GNC ni AdBlue)
    func elegirCombustible(_ c: Combustible) {
        let antes = combustible
        combustible = c; alm.combustibleCerca = c
        if antes != c { cargarPreciosFavoritas() }
        if c.enViaje { combustibleViaje = c; alm.combustibleViaje = c }
        repetirCerca()
    }

    func elegirCombustibleViaje(_ c: Combustible) {
        combustibleViaje = c; alm.combustibleViaje = c
        combustible = c; alm.combustibleCerca = c
    }

    func elegirRadio(_ km: Int) {
        radioKm = km; alm.radioKm = km
        repetirCerca()
    }

    private func repetirCerca() {
        guard let p = puntoCerca else { return }
        buscar(p, lugarCerca)
    }

    func elegirOrden(_ o: Orden) { orden = o; cuantas = 15; seleccion = nil }

    func verMas() { cuantas += 15; encuadre += 1 }

    func avisarCerca(_ t: String, error: Bool = false) {
        pestana = .cerca
        trabajoCerca?.cancel()
        estadoCerca = .aviso(t, error: error)
        plegadoCerca = false
    }

    func cargandoCerca(_ t: String) {
        pestana = .cerca
        trabajoCerca?.cancel()
        estadoCerca = .cargando(t)
    }

    func ubicacionCerca(_ r: ResUbicacion) {
        fueraDeEspana = false
        switch r {
        case .ok(let p):
            if Geo.enEspana(p) { buscar(p, "") } else { fueraDeEspana = true; avisarCerca(L("fuera_espana_ejemplo")) }
        default: avisarCerca(textoUbicacion(r))
        }
    }

    func textoUbicacion(_ r: ResUbicacion) -> String {
        switch r {
        case .denegada: return L("ubic_denegada")
        case .apagada: return L("ubic_apagada")
        default: return L("ubic_fallo")
        }
    }

    /// Ejemplo para quien está fuera de España: la Puerta del Sol de Madrid
    func verEjemplo() {
        fueraDeEspana = false
        buscar(Punto(lat: 40.4169, lng: -3.7035), "Madrid")
    }

    /// Busca las gasolineras de `p` dentro del radio elegido
    func buscar(_ p: Punto, _ lugar: String) {
        pestana = .cerca
        puntoCerca = p; lugarCerca = lugar; cuantas = 15; seleccion = nil
        let c = combustible, km = radioKm
        trabajoCerca?.cancel()
        if c.esElectrico {
            estadoCerca = .inicio
            estadoRecarga = .cargando(L("buscando_recarga"))
            trabajoCerca = Task {
                do {
                    let l = try await Recarga.compartido.cerca(p, km)
                    if Task.isCancelled { return }
                    estadoRecarga = l.isEmpty ? .aviso(L("sin_recarga", km)) : .listo(l)
                } catch {
                    if Task.isCancelled { return }
                    estadoRecarga = .aviso(L("err_recarga"), error: true)
                }
                plegadoCerca = estadoRecarga.esListo
                if plegadoCerca { bajarHoja += 1 }
                encuadre += 1
            }
            return
        }
        estadoRecarga = .inicio
        estadoCerca = .cargando(L("buscando"))
        trabajoCerca = Task {
            let ids = (try? await enParalelo(Geo.circulo(p, Double(km)), 9) { await CartoCiudad.compartido.provincia($0) }) ?? []
            if Task.isCancelled { return }
            let provs = Ministerio.provinciasValidas(ids)
            if provs.isEmpty {
                plegadoCerca = false; estadoCerca = .aviso(L("err_provincia"), error: true); encuadre += 1; return
            }
            let listas: [ListaPrecios]
            do {
                listas = try await enParalelo(provs, 4) { try await Ministerio.compartido.estaciones($0, c) }
            } catch {
                if Task.isCancelled { return }
                plegadoCerca = false; estadoCerca = .aviso(L("err_ministerio"), error: true); return
            }
            if Task.isCancelled { return }
            let res = Cerca.calcular(p, km, listas)
            // Media de la provincia del punto (la primera lista es la suya) e histórico
            let hoy = Tendencia.dia()
            sinConexion = listas.contains { $0.sinConexion }
            let pub = listas.first?.estaciones.filter(\.publica).map(\.precio) ?? []
            mediaProvincia = pub.isEmpty ? nil : pub.reduce(0, +) / Double(pub.count)
            tendenciaSemana = nil; diaBarato = nil; diaBaratoComun = false; serieProvincia = []
            if let m = mediaProvincia {
                let clave = Almacen.claveProvincia(provs[0], c)
                if !sinConexion { alm.anotar(clave, dia: hoy, precio: m) }
                let serie = alm.serie(clave)
                tendenciaSemana = Tendencia.semana(serie, hoy)
                diaBarato = Tendencia.diaMasBarato(serie)
            }
            let favIds = Set(favoritas.map(\.id))
            for x in res.todas where favIds.contains(x.e.id) { alm.anotar(Almacen.claveEstacion(x.e.id, c), dia: hoy, precio: x.e.precio) }
            mediaEspana = nil
            estadoCerca = res.todas.isEmpty
                ? .aviso(lugar.isEmpty ? L("sin_resultados", c.enFrase, km) : L("sin_resultados_lugar", c.enFrase, km, lugar))
                : .listo(res)
            plegadoCerca = !res.todas.isEmpty
            if plegadoCerca { bajarHoja += 1 }
            if let m = res.media { alm.ultimoPrecio = (c, m) }
            encuadre += 1
            // Histórico común del servidor (misma tendencia para todos); si no responde, se queda lo de este iPhone
            if let s = await Compartido.compartido.series(c, provs[0]), !Task.isCancelled {
                if s.provincia.count >= 2 {
                    if let t = Tendencia.semanaDesdeUltimo(s.provincia, hoy) { tendenciaSemana = t }
                    if let d = Tendencia.diaMasBarato(s.provincia) { diaBarato = d; diaBaratoComun = true }
                    serieProvincia = Array(s.provincia.suffix(90))
                }
                if let e = s.espana.last, (0...1).contains(Tendencia.diasEntre(e.0, hoy)) { mediaEspana = e.1 }
            }
        }
    }

    /// Gasolineras de la lista que se ven ahora (y en el mapa)
    func visibles(_ r: ResultadoCerca) -> VistaCerca {
        let pub = r.publicas.filter(pasaFiltros)
        let lista = orden == .precio ? pub : pub.sorted { $0.km < $1.km }
        let vis = Array(lista.prefix(cuantas))
        let quedan = lista.count - vis.count
        let restr = quedan > 0 || ocultarRestringidas ? [] : r.restringidas.filter(pasaFiltros)
        return VistaCerca(lista: vis, restringidas: restr, quedan: quedan)
    }

    func tocarTarjeta(_ i: Int, _ p: Punto) { seleccion = i; centrar = p }

    // MARK: buscador de lugares

    func escribir(_ campo: CampoLugar, _ t: String) {
        campo.texto = t
        campo.punto = nil
        campo.nombre = ""
        campo.trabajo?.cancel()
        if campo === salida || campo === destino { campoConError = nil }
        let q = t.trimmingCharacters(in: .whitespaces)
        if q.count < 3 { campo.sugerencias = []; return }
        campo.trabajo = Task {
            try? await Task.sleep(nanoseconds: 250_000_000)
            if Task.isCancelled { return }
            guard let l = try? await CartoCiudad.compartido.candidatos(q), !Task.isCancelled else { return }
            if campo.texto.trimmingCharacters(in: .whitespaces) == q { campo.sugerencias = l }
        }
    }

    func elegirLugar(_ campo: CampoLugar, _ x: Lugar) {
        campo.trabajo?.cancel()
        campo.sugerencias = []
        campo.texto = x.direccion
        campo.trabajo = Task {
            guard let p = await CartoCiudad.compartido.situar(x) else {
                if campo === buscador { avisarCerca(L("no_situar")) } else { avisoTrayecto(L("no_situar")) }
                return
            }
            campo.punto = p
            campo.nombre = x.nombreCorto
            if campo === buscador { buscar(p, campo.nombre) }
        }
    }

    /// Buscar desde el teclado: la primera sugerencia
    func buscarTexto() {
        let campo = buscador
        campo.sugerencias = []
        if let p = campo.punto { buscar(p, campo.nombre); return }
        let t = campo.texto
        if t.trimmingCharacters(in: .whitespaces).count < 2 { return }
        cargandoCerca(L("buscando"))
        trabajoCerca = Task {
            guard let r = await CartoCiudad.compartido.primera(t) else {
                if Task.isCancelled { return }
                plegadoCerca = false; estadoCerca = .aviso(L("no_situar")); return
            }
            campo.punto = r.0; campo.nombre = r.1.nombreCorto
            buscar(r.0, campo.nombre)
        }
    }

    func cerrarSugerencias() {
        buscador.sugerencias = []; salida.sugerencias = []; destino.sugerencias = []
    }

    // MARK: viaje

    func salidaBuscandoUbicacion() {
        salida.trabajo?.cancel()
        salida.sugerencias = []
        salida.punto = nil
        salida.texto = L("buscando_tu_ubicacion")
    }

    func salidaDesdeUbicacion(_ r: ResUbicacion) {
        switch r {
        case .ok(let p) where Geo.enEspana(p):
            salida.texto = L("mi_ubicacion"); salida.nombre = salida.texto; salida.punto = p
        case .ok:
            salida.texto = ""; avisoTrayecto(L("fuera_espana_corto"))
        default:
            salida.texto = ""; avisoTrayecto(textoUbicacion(r))
        }
    }

    /// Viaje abierto desde un enlace o una captura: rellena salida y destino y planifica
    func viajeDesde(_ o: Punto, _ nombreO: String, _ d: Punto, _ nombreD: String, calculadora: Bool = false) {
        pestana = calculadora ? .calcular : .viaje
        ajustesAbiertos = false
        salida.texto = nombreO; salida.nombre = nombreO; salida.punto = o
        destino.texto = nombreD; destino.nombre = nombreD; destino.punto = d
        if calculadora { modoCalculo = .ruta; calcular() } else { planificar() }
    }

    private func avisoTrayecto(_ t: String, error: Bool = false) {
        if pestana == .calcular { plegadoCalculo = false; estadoCalculo = .aviso(t, error: error) }
        else { plegadoViaje = false; estadoViaje = .aviso(t, error: error) }
    }

    /// Salida y destino: lo elegido en la lista o, si no, la primera sugerencia
    private func lugares(_ error: (String) -> Void) async -> (Punto, Punto)? {
        var o = salida.punto
        if o == nil, let r = await CartoCiudad.compartido.primera(salida.texto) { salida.punto = r.0; salida.nombre = r.1.nombreCorto; o = r.0 }
        guard let o else { campoConError = "o"; error(L("err_salida")); return nil }
        var d = destino.punto
        if d == nil, let r = await CartoCiudad.compartido.primera(destino.texto) { destino.punto = r.0; destino.nombre = r.1.nombreCorto; d = r.0 }
        guard let d else { campoConError = "d"; error(L("err_destino")); return nil }
        return (o, d)
    }

    /// Ruta evitando lo pedido (Valhalla); si no se puede, la normal de OSRM (y lo dice)
    private func rutaEvitando(_ o: Punto, _ d: Punto, _ ev: Set<Evitar>) async throws -> (Ruta, Bool) {
        if ev.isEmpty { return (try await Rutas.osrm(o, d), false) }
        if let r = try? await Rutas.valhalla(o, d, evitar: ev), r.puntos.count > 1 { return (r, false) }
        return (try await Rutas.osrm(o, d), true)
    }

    private func nombres() -> (String, String) {
        (salida.nombre.isEmpty ? salida.texto : salida.nombre, destino.nombre.isEmpty ? destino.texto : destino.nombre)
    }

    func calcular() {
        cerrarSugerencias()
        guard let cons = Formato.leer(consumo), (2...40).contains(cons) else {
            campoConError = "cons"; plegadoCalculo = false; estadoCalculo = .aviso(L("err_consumo")); return
        }
        let txtPrecio = precioManual.trimmingCharacters(in: .whitespaces)
        let manual: Double? = txtPrecio.isEmpty ? nil : (Formato.leer(txtPrecio) ?? -1)
        let elec = combustibleViaje.esElectrico
        if elec && manual == nil {
            campoConError = "precio"; plegadoCalculo = false; estadoCalculo = .aviso(L("err_precio_kwh")); return
        }
        if let m = manual, m < (elec ? 0.01 : 0.3) || m > 5 {
            campoConError = "precio"; plegadoCalculo = false; estadoCalculo = .aviso(L("err_precio")); return
        }
        campoConError = nil
        alm.consumo = consumo.trimmingCharacters(in: .whitespaces)
        let c = combustibleViaje, ida = idaYVuelta, n = personas, ev = evitar
        trabajoCalculo?.cancel()

        if modoCalculo == .km {
            guard let km = Formato.leer(kmManual), km > 0, km <= 5000 else {
                campoConError = "km"; plegadoCalculo = false; estadoCalculo = .aviso(L("err_km")); return
            }
            let ultimo = alm.ultimoPrecio.flatMap { $0.0 == c ? $0.1 : nil }
            guard let precio = manual ?? ultimo else {
                campoConError = "precio"; plegadoCalculo = false; estadoCalculo = .aviso(L("err_precio_km")); return
            }
            rutaCalculo = nil
            estadoCalculo = .listo(CalculoViaje(nombreO: "", nombreD: "", kmIda: km, segundos: nil, idaYVuelta: ida, personas: n, combustible: c,
                                                consumo: cons, precio: precio, fuente: manual != nil ? .manual : .ultimo,
                                                gasto: Calculadora.calcular(km, cons, precio, idaYVuelta: ida, personas: n)))
            plegadoCalculo = true
            return
        }

        estadoCalculo = .cargando(L("cargando_lugares"))
        trabajoCalculo = Task {
            guard let od = await lugares({ plegadoCalculo = false; estadoCalculo = .aviso($0) }) else { return }
            let (o, d) = od
            estadoCalculo = .cargando(L("calculando_ruta"))
            let rf: (Ruta, Bool)
            do { rf = try await rutaEvitando(o, d, ev) } catch {
                if Task.isCancelled { return }
                plegadoCalculo = false; estadoCalculo = .aviso(L("err_ruta"), error: true); return
            }
            let (ruta, evFallo) = rf
            if Task.isCancelled { return }
            let pts = ruta.puntos
            let acc = Planificador.acumulada(pts)
            let total = (acc.last ?? 0) > 0 ? acc.last! : ruta.km
            rutaCalculo = RutaMapa(puntos: pts, o: o, d: d, paradas: []); encuadre += 1
            let (nO, nD) = nombres()
            @MainActor func listo(_ precio: Double, _ fuente: FuentePrecio, _ min: Double? = nil, _ nGas: Int = 0, _ fecha: String = "") {
                estadoCalculo = .listo(CalculoViaje(
                    nombreO: nO, nombreD: nD, kmIda: total, segundos: ruta.segundos, idaYVuelta: ida, personas: n, combustible: c,
                    consumo: cons, precio: precio, fuente: fuente, gasto: Calculadora.calcular(total, cons, precio, idaYVuelta: ida, personas: n),
                    precioMin: min, gastoMin: min.map { Calculadora.calcular(total, cons, $0, idaYVuelta: ida, personas: n) },
                    nGasolineras: nGas, fecha: fecha, evitar: ev, evitarFallo: evFallo))
                plegadoCalculo = true
                bajarHoja += 1
            }
            if let m = manual { listo(m, .manual); return }
            estadoCalculo = .cargando(L("leyendo_precios"))
            let ids = (try? await enParalelo(Planificador.muestras(pts, acc), 6) { await CartoCiudad.compartido.provincia($0) }) ?? []
            let provs = Ministerio.provinciasValidas(ids)
            let listas = provs.isEmpty ? [] : ((try? await enParalelo(provs, 4) { try await Ministerio.compartido.estaciones($0, c) }) ?? [])
            if Task.isCancelled { return }
            let junto = Planificador.juntoARuta(pts, acc, listas.flatMap(\.estaciones), 2)
            if let pr = Calculadora.precios(junto) {
                alm.ultimoPrecio = (c, pr.0)
                listo(pr.0, .ruta, pr.1, junto.count, Formato.masReciente(listas.map(\.fecha)))
                return
            }
            // Sin precios de la ruta: el último visto de ese combustible, si lo hay
            if let u = alm.ultimoPrecio, u.0 == c { listo(u.1, .ultimo) } else {
                campoConError = "precio"; plegadoCalculo = false
                estadoCalculo = .aviso(L(listas.isEmpty ? "err_ministerio_precio" : "err_precio_km"), error: listas.isEmpty)
            }
        }
    }

    func planificar() {
        if combustibleViaje.esElectrico { plegadoViaje = false; estadoViaje = .aviso(L("viaje_electrico")); return }
        cerrarSugerencias()
        guard let cons = Formato.leer(consumo), (2...40).contains(cons) else {
            campoConError = "cons"; plegadoViaje = false; estadoViaje = .aviso(L("err_consumo")); return
        }
        guard let dep = Formato.leer(deposito), (15...200).contains(dep) else {
            campoConError = "dep"; plegadoViaje = false; estadoViaje = .aviso(L("err_deposito")); return
        }
        campoConError = nil
        alm.consumo = consumo.trimmingCharacters(in: .whitespaces); alm.deposito = deposito.trimmingCharacters(in: .whitespaces)
        alm.reserva = reserva; alm.desvioKm = desvio
        let c = combustibleViaje, coche = Coche(consumo: cons, deposito: dep, nivel: nivel, reserva: reserva), desv = desvio, ev = evitar
        trabajoViaje?.cancel()
        estadoViaje = .cargando(L("cargando_lugares"))
        trabajoViaje = Task {
            guard let od = await lugares({ plegadoViaje = false; estadoViaje = .aviso($0) }) else { return }
            let (o, d) = od
            estadoViaje = .cargando(L("calculando_ruta"))
            let rf: (Ruta, Bool)
            do { rf = try await rutaEvitando(o, d, ev) } catch {
                if Task.isCancelled { return }
                plegadoViaje = false; estadoViaje = .aviso(L("err_ruta"), error: true); return
            }
            let (ruta, evFallo) = rf
            if Task.isCancelled { return }
            let pts = ruta.puntos
            let acc = Planificador.acumulada(pts)
            let total = (acc.last ?? 0) > 0 ? acc.last! : ruta.km
            estadoViaje = .cargando(L("buscando_provincias"))
            let ids = (try? await enParalelo(Planificador.muestras(pts, acc), 6) { await CartoCiudad.compartido.provincia($0) }) ?? []
            let provs = Ministerio.provinciasValidas(ids)
            if provs.isEmpty { plegadoViaje = false; estadoViaje = .aviso(L("ruta_fuera")); return }
            estadoViaje = .cargando(L("leyendo_precios"))
            let listas: [ListaPrecios]
            do { listas = try await enParalelo(provs, 4) { try await Ministerio.compartido.estaciones($0, c) } } catch {
                if Task.isCancelled { return }
                plegadoViaje = false; estadoViaje = .aviso(L("err_ministerio"), error: true); return
            }
            if Task.isCancelled { return }
            let junto = Planificador.juntoARuta(pts, acc, listas.flatMap(\.estaciones), Double(desv))
            let (nO, nD) = nombres()
            if junto.isEmpty {
                rutaMapa = RutaMapa(puntos: pts, o: o, d: d, paradas: []); encuadre += 1
                plegadoViaje = false; estadoViaje = .aviso(L("sin_gasolineras_ruta", c.enFrase, desv)); return
            }
            guard let plan = Planificador.planificar(junto, total, coche) else {
                rutaMapa = RutaMapa(puntos: pts, o: o, d: d, paradas: []); encuadre += 1
                plegadoViaje = false; estadoViaje = .aviso(L("ruta_imposible")); return
            }
            let v = Viaje(o: o, d: d, nombreO: nO, nombreD: nD, combustible: c, ruta: ruta, totalKm: total, junto: junto, plan: plan,
                          media: junto.map { $0.e.precio }.reduce(0, +) / Double(junto.count),
                          fecha: Formato.masReciente(listas.map(\.fecha)), desvioKm: desv, consumo: cons, evitar: ev, evitarFallo: evFallo)
            plegadoViaje = true
            seleccion = nil
            alm.ultimoPrecio = (c, v.media)
            rutaMapa = RutaMapa(puntos: pts, o: o, d: d, paradas: plan.paradas.map(\.j))
            estadoViaje = .listo(v)
            encuadre += 1
            bajarHoja += 1
        }
    }
}
