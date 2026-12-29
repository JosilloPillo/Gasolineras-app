import SwiftUI

/// Abre enlaces y comparte (lo usan todas las pantallas)
enum Acciones {
    @MainActor static func abrir(_ url: String) {
        guard let u = URL(string: url) else { return }
        UIApplication.shared.open(u)
    }
}

/// Alto de la hoja con el mapa a la vista
let detenteBaja = PresentationDetent.fraction(0.46)

struct Pantalla: View {
    @Bindable var vm: GasVM
    @Environment(\.sup) private var sup
    @Environment(\.colorScheme) private var esquema
    @State private var detente: PresentationDetent = detenteBaja

    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .top) {
                Mapa(contenido: contenidoMapa, satelite: vm.satelite, encuadre: vm.encuadre, centrar: $vm.centrar,
                     tocarMapa: { p in
                         vm.cerrarSugerencias()
                         ocultarTeclado()
                         if vm.pestana == .cerca && !vm.ajustesAbiertos { vm.buscar(p, "") }
                     },
                     tocarEtiqueta: { vm.seleccion = $0 })
                    .safeAreaPadding(.top, 56)
                    .safeAreaPadding(.bottom, g.size.height * 0.44)
                    .ignoresSafeArea(edges: .bottom)
                VStack(spacing: 0) {
                    Cabecera()
                    HStack {
                        Text((vm.satelite ? "© Apple · " : "") + "Precios © MITECO" + (contenidoMapa.ruta.isEmpty ? "" : " · Ruta © OpenStreetMap"))
                            .font(.system(size: 10)).foregroundStyle(Color(hex: 0x1D2730))
                            .padding(.horizontal, 5).padding(.vertical, 2)
                            .background(.white.opacity(0.8), in: RoundedRectangle(cornerRadius: 4))
                        Spacer()
                        InterruptorMapa(satelite: vm.satelite) { vm.elegirSatelite($0) }
                    }
                    .padding(10)
                }
            }
        }
        .sheet(isPresented: .constant(true)) {
            Hoja(vm: vm, detente: $detente)
                .environment(\.sup, sup)
                .presentationDetents([detenteBaja, .large], selection: $detente)
                .presentationBackgroundInteraction(.enabled(upThrough: detenteBaja))
                .presentationBackground(sup.fondo)
                .presentationCornerRadius(22)
                .presentationDragIndicator(.visible)
                .interactiveDismissDisabled()
                .preferredColorScheme(vm.tema == .sistema ? nil : (vm.tema == .oscuro ? .dark : .light))
        }
        .onChange(of: vm.bajarHoja) { _, _ in withAnimation { detente = detenteBaja } }
    }

    private var contenidoMapa: ContenidoMapa {
        if vm.pestana == .cerca && vm.combustible.esElectrico {
            let l = vm.estadoRecarga.datos ?? []
            return ContenidoMapa(busqueda: vm.puntoCerca,
                                 etiquetas: l.enumerated().map { Etiqueta(p: $1.punto, texto: textoRecarga($1), tercio: .medio, indice: $0) },
                                 seleccion: vm.seleccion)
        }
        if vm.pestana == .cerca {
            guard let r = vm.estadoCerca.datos else { return ContenidoMapa(busqueda: vm.puntoCerca) }
            let v = vm.visibles(r)
            return ContenidoMapa(busqueda: vm.puntoCerca,
                                 etiquetas: v.todas.enumerated().map { Etiqueta(p: $1.e.punto, texto: textoEtiqueta($1.e.precio), tercio: r.tercio($1), indice: $0) },
                                 seleccion: vm.seleccion)
        }
        let rm = vm.pestana == .calcular ? vm.rutaCalculo : vm.rutaMapa
        return ContenidoMapa(etiquetas: (rm?.paradas ?? []).enumerated().map { Etiqueta(p: $1.e.punto, texto: textoEtiqueta($1.e.precio, parada: $0 + 1), tercio: .barato, indice: $0) },
                             ruta: rm?.puntos ?? [], salida: rm?.o, destino: rm?.d, seleccion: vm.seleccion)
    }
}

func ocultarTeclado() {
    UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
}

/// «22 kW» con la potencia más alta que se sepa, o «EV»
func textoRecarga(_ p: PuntoRecarga) -> String {
    let kw = p.conectores.compactMap { c -> Double? in
        guard let r = c.range(of: "(\\d+(?:[.,]\\d+)?)\\s*kW", options: .regularExpression) else { return nil }
        return Double(c[r].replacingOccurrences(of: "kW", with: "").replacingOccurrences(of: ",", with: ".").trimmingCharacters(in: .whitespaces))
    }.max()
    return kw.map { Formato.numMax($0, 0) + " kW" } ?? "EV"
}

private struct Cabecera: View {
    @Environment(\.sup) private var sup
    var body: some View {
        HStack(spacing: 10) {
            Image("Logo").resizable().frame(width: 34, height: 34)
            VStack(alignment: .leading, spacing: 0) {
                (Text(L("titulo_1") + " ").foregroundStyle(.white) + Text(L("titulo_2")).foregroundStyle(Marca.amarillo)).font(Letra.tituloGrande)
                Text(L("de_dashcams")).font(.caption2).foregroundStyle(.white.opacity(0.7))
            }
            Spacer()
        }
        .padding(.horizontal, 14).padding(.vertical, 6)
        .background(sup.cabecera.ignoresSafeArea(edges: .top))
    }
}

private struct InterruptorMapa: View {
    @Environment(\.sup) private var sup
    var satelite: Bool
    var elegir: (Bool) -> Void
    var body: some View {
        HStack(spacing: 0) {
            ForEach([false, true], id: \.self) { s in
                let on = satelite == s
                Button { elegir(s) } label: {
                    Text(L(s ? "satelite" : "mapa")).font(.caption.weight(.semibold))
                        .foregroundStyle(on ? sup.sobreActivo : sup.texto)
                        .padding(.horizontal, 12).padding(.vertical, 7)
                        .background(on ? sup.activo : .clear, in: Capsule())
                }
                .buttonStyle(.plain)
            }
        }
        .background(sup.tarjeta, in: Capsule())
        .overlay(Capsule().stroke(sup.borde, lineWidth: 1))
    }
}

/// La hoja de abajo: formulario, resultados y la botonera
struct Hoja: View {
    @Bindable var vm: GasVM
    @Binding var detente: PresentationDetent
    @Environment(\.sup) private var sup

    var body: some View {
        ScrollViewReader { lector in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0) {
                    Color.clear.frame(height: 1).id("arriba")
                    if vm.ajustesAbiertos {
                        PantallaAjustes(vm: vm)
                    } else {
                        switch vm.pestana {
                        case .cerca: ContenidoCerca(vm: vm, expandir: expandir)
                        case .viaje: ContenidoViaje(vm: vm, expandir: expandir)
                        case .calcular: ContenidoCalculadora(vm: vm, expandir: expandir)
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 18)
                .padding(.bottom, 110)
            }
            .scrollDismissesKeyboard(.interactively)
            .foregroundStyle(sup.texto)
            .tint(sup.detalle)
            .onChange(of: vm.seleccion) { _, i in
                guard let i else { return }
                withAnimation { lector.scrollTo("tarjeta-\(i)", anchor: .top) }
            }
            .onChange(of: vm.bajarHoja) { _, _ in lector.scrollTo("arriba", anchor: .top) }
            .onChange(of: vm.ajustesAbiertos) { _, a in if a { detente = .large } }
            .onAppear { if vm.ajustesAbiertos { detente = .large } }
        }
        .safeAreaInset(edge: .bottom) { BarraHerramientas(vm: vm).padding(.bottom, 4) }
        .background(sup.fondo)
        .fullScreenCover(item: $vm.fichaAbierta) { _ in FichaGasolinera(vm: vm).environment(\.sup, sup) }
        .fullScreenCover(isPresented: $vm.repostajesAbiertos) { PantallaRepostajes(vm: vm).environment(\.sup, sup) }
        // Con «Mis repostajes» abierto, el editor de vehículos lo abre esa pantalla
        .sheet(item: Binding(get: { vm.repostajesAbiertos ? nil : vm.editandoCoche }, set: { vm.editandoCoche = $0 })) { c in
            EditorCoche(inicial: c, guardar: vm.guardarCoche).environment(\.sup, sup)
        }
    }

    private func expandir() { withAnimation { detente = .large } }
}

/// Botonera flotante de abajo: las tres herramientas y los ajustes
struct BarraHerramientas: View {
    @Bindable var vm: GasVM
    @Environment(\.sup) private var sup

    var body: some View {
        HStack(spacing: 2) {
            boton("fuelpump.fill", L("nav_gasolineras"), !vm.ajustesAbiertos && vm.pestana == .cerca) { ir(.cerca) }
            boton("arrow.triangle.turn.up.right.diamond.fill", L("nav_viaje"), !vm.ajustesAbiertos && vm.pestana == .viaje) { ir(.viaje) }
            boton("plus.forwardslash.minus", L("nav_calculadora"), !vm.ajustesAbiertos && vm.pestana == .calcular) { ir(.calcular) }
            boton("gearshape.fill", L("nav_ajustes"), vm.ajustesAbiertos) { vm.cerrarSugerencias(); vm.ajustesAbiertos = true }
        }
        .padding(5)
        .background(sup.cabecera, in: Capsule())
        .shadow(color: .black.opacity(0.25), radius: 8, y: 3)
        .frame(maxWidth: .infinity)
    }

    private func ir(_ p: Pestana) {
        vm.cerrarSugerencias()
        vm.ajustesAbiertos = false
        if vm.pestana != p { vm.pestana = p; vm.seleccion = nil }
    }

    private func boton(_ icono: String, _ texto: String, _ activo: Bool, _ accion: @escaping () -> Void) -> some View {
        Button(action: accion) {
            VStack(spacing: 1) {
                Image(systemName: icono).font(.system(size: 18, weight: .semibold)).frame(height: 22)
                Text(texto).font(Letra.barlow(12, negrita: false)).lineLimit(1)
            }
            .foregroundStyle(activo ? Marca.textoSobreAmarillo : .white)
            .frame(minWidth: 72)
            .padding(.horizontal, 6).padding(.vertical, 6)
            .background(activo ? Marca.amarillo : .clear, in: Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(activo ? .isSelected : [])
    }
}
