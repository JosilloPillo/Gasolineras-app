import SwiftUI

@main
struct GasolinerasApp: App {
    @State private var vm = GasVM()

    var body: some Scene {
        WindowGroup {
            Raiz(vm: vm)
                .onOpenURL { abrir($0) }
                .task { await Capturas.preparar(vm) }
        }
    }

    /// gasolineras://buscar?lat=40.41&lng=-3.70&c=g95&km=10 (y los enlaces de la web con los mismos parámetros)
    @MainActor private func abrir(_ url: URL) {
        let q = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        func v(_ k: String) -> String? { q.first { $0.name == k }?.value }
        if let c = Combustible.deClave(v("c")), c != vm.combustible { vm.elegirCombustible(c) }
        if let km = v("km").flatMap(Int.init), Almacen.radios.contains(km) { vm.elegirRadio(km) }
        if let la = v("lat").flatMap(Double.init), let ln = v("lng").flatMap(Double.init), Geo.enEspana(Punto(lat: la, lng: ln)) {
            vm.ajustesAbiertos = false
            vm.buscar(Punto(lat: la, lng: ln), "")
        }
    }
}

private struct Raiz: View {
    var vm: GasVM
    @Environment(\.colorScheme) private var sistema

    var body: some View {
        let oscuro = vm.tema == .oscuro || (vm.tema == .sistema && sistema == .dark)
        Pantalla(vm: vm)
            .environment(\.sup, oscuro ? .oscuro : .claro)
            .preferredColorScheme(vm.tema == .sistema ? nil : (vm.tema == .oscuro ? .dark : .light))
    }
}

/// Estados de ejemplo para las capturas del App Store (solo con -captura al abrir la app desde el simulador)
enum Capturas {
    @MainActor static func preparar(_ vm: GasVM) async {
        let a = ProcessInfo.processInfo.arguments
        guard let i = a.firstIndex(of: "-captura"), i + 1 < a.count else { return }
        let escena = a[i + 1]
        if a.contains("-oscuro") { vm.elegirTema(.oscuro) }
        if vm.coches.isEmpty {
            var c = CocheGuardado()
            c.marca = "Seat"; c.modelo = "León"; c.anio = "2019"; c.combustible = .g95; c.consumo = 6.2; c.deposito = 50
            vm.guardarCoche(c)
        }
        let madrid = Punto(lat: 40.4169, lng: -3.7035)
        switch escena {
        case "cerca":
            vm.buscar(madrid, "Madrid")
        case "ficha":
            vm.buscar(madrid, "Madrid")
            for _ in 0..<40 {
                try? await Task.sleep(nanoseconds: 500_000_000)
                if let m = vm.estadoCerca.datos?.mejor { vm.abrirFicha(m.e); break }
            }
        case "viaje":
            vm.viajeDesde(madrid, "Madrid", Punto(lat: 39.4699, lng: -0.3763), "Valencia")
        case "calculadora":
            vm.idaYVuelta = true
            vm.personas = 2
            vm.viajeDesde(madrid, "Madrid", Punto(lat: 41.6488, lng: -0.8891), "Zaragoza", calculadora: true)
        case "ajustes":
            vm.ajustesAbiertos = true
        case "repostajes":
            if vm.repostajes.isEmpty, let v = vm.cocheActivo {
                let ahora = Int64(Date().timeIntervalSince1970 * 1000), dia: Int64 = 86_400_000
                let datos: [(Int64, Double, Double, Double)] = [(62, 41.2, 61.4, 41_250), (48, 38.9, 57.6, 41_870), (33, 40.5, 59.9, 42_520),
                                                                 (19, 39.8, 58.1, 43_160), (6, 40.1, 58.9, 43_810)]
                for (d, l, e, k) in datos {
                    vm.guardarRepostaje(Repostaje(vehiculo: v.id, fecha: ahora - d * dia, litros: l, euros: e, km: k, lleno: true, gasolinera: "Repsol, Madrid"))
                }
            }
            vm.repostajesAbiertos = true
        default: break
        }
    }
}
