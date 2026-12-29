import SwiftUI

/// Ajustes: mis vehículos, repostajes, valores por defecto, mapa, aspecto, idioma y datos
struct PantallaAjustes: View {
    @Bindable var vm: GasVM
    @Environment(\.sup) private var sup
    @State private var borrando: CocheGuardado?
    @State private var borrarTodo = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(L("nav_ajustes")).font(Letra.barlow(28))

            Seccion(texto: L("mis_coches"))
            if vm.coches.isEmpty { Text(L("mis_coches_vacio")).font(.subheadline).foregroundStyle(sup.suave) }
            ForEach(vm.coches) { c in
                TarjetaCoche(c: c, activo: vm.cocheActivo?.id == c.id,
                             elegir: { vm.elegirCoche(c) }, editar: { vm.editandoCoche = c }, borrar: { borrando = c },
                             repostajes: { vm.elegirCoche(c); vm.repostajesAbiertos = true })
                    .padding(.vertical, 4)
            }
            Pildora(texto: L("anadir_coche"), icono: "plus") { vm.nuevoCoche() }.padding(.top, 8)

            Seccion(texto: L("mis_repostajes"))
            Text(L("repostajes_explica")).font(.subheadline).foregroundStyle(sup.suave)
            Pildora(texto: L("ver_repostajes"), icono: "fuelpump") { vm.repostajesAbiertos = true }.padding(.top, 8)

            Seccion(texto: L("por_defecto"))
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top, spacing: 10) {
                    Selector(etiqueta: L("combustible"), valor: vm.combustible, opciones: Combustible.allCases, texto: { $0.nombre }, elegir: vm.elegirCombustible)
                    Selector(etiqueta: L("distancia"), valor: vm.radioKm, opciones: Almacen.radios, texto: { L("hasta_km", $0) }, elegir: vm.elegirRadio)
                }
                HStack(alignment: .top, spacing: 10) {
                    Selector(etiqueta: L("llegar_con"), valor: vm.reserva, opciones: Almacen.reservas,
                             texto: { $0 == 0.1 ? L("la_reserva") : ($0 == 0.25 ? L("un_cuarto") : L("medio_deposito")) }, elegir: vm.elegirReserva)
                    Selector(etiqueta: L("desviarse"), valor: vm.desvio, opciones: Almacen.desvios, texto: { L("n_km", $0) }, elegir: vm.elegirDesvio)
                }
                SelectorEvitar(vm: vm)
            }

            Seccion(texto: L("ajustes_mapa"))
            HStack(spacing: 8) {
                Pildora(texto: L("mapa"), activa: !vm.satelite) { vm.elegirSatelite(false) }
                Pildora(texto: L("satelite"), activa: vm.satelite) { vm.elegirSatelite(true) }
            }
            Seccion(texto: L("ajustes_aspecto"))
            Fluir {
                ForEach(Almacen.Tema.allCases, id: \.self) { t in
                    Pildora(texto: L(t == .sistema ? "tema_sistema" : (t == .claro ? "tema_claro" : "tema_oscuro")), activa: vm.tema == t) { vm.elegirTema(t) }
                }
            }

            Seccion(texto: L("ajustes_idioma"))
            Text(L("ajustes_idioma_texto")).font(.subheadline)
            Pildora(texto: L("abrir_ajustes"), icono: "globe") { Acciones.abrir(UIApplication.openSettingsURLString) }.padding(.top, 8)

            Seccion(texto: L("ajustes_privacidad"))
            Text(L("acerca_privacidad")).font(.subheadline)
            Fluir {
                Pildora(texto: L("politica_privacidad")) { Acciones.abrir("https://dashcams.es/privacidad#privacidad-gasolineras-ios") }
                Pildora(texto: L("borrar_datos")) { borrarTodo = true }
            }
            .padding(.top, 8)

            Seccion(texto: L("acerca"))
            Text(L("acerca_texto")).font(.subheadline)
            Text(L("hecha_por")).font(Letra.tituloPeque).padding(.top, 12)
            Fluir {
                Pildora(texto: "YouTube") { Acciones.abrir(Enlaces.canal) }
                Pildora(texto: "Instagram") { Acciones.abrir(Enlaces.instagram) }
                Pildora(texto: "TikTok") { Acciones.abrir(Enlaces.tiktok) }
                Pildora(texto: "dashcams.es") { Acciones.abrir(Enlaces.web("/", "ajustes")) }
                Pildora(texto: L("promo_rec_boton")) { Acciones.abrir(Enlaces.web("/recomendador", "ajustes")) }
                Pildora(texto: L("tienda")) { Acciones.abrir(Enlaces.tienda("ajustes")) }
                Pildora(texto: L("app_dashcam")) { Acciones.abrir(Enlaces.appDashcam("ajustes")) }
            }
            .padding(.top, 6)
            Text(L("version", Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0"))
                .font(.caption2).foregroundStyle(sup.suave).padding(.top, 10)
        }
        .alert(borrando.map { L("borrar_coche_titulo", $0.titulo) } ?? "", isPresented: Binding(get: { borrando != nil }, set: { if !$0 { borrando = nil } })) {
            Button(L("borrar"), role: .destructive) { if let c = borrando { vm.borrarCoche(c) }; borrando = nil }
            Button(L("cancelar"), role: .cancel) { borrando = nil }
        } message: { Text(L("borrar_coche_texto")) }
        .alert(L("borrar_datos"), isPresented: $borrarTodo) {
            Button(L("borrar"), role: .destructive) { vm.borrarDatos() }
            Button(L("cancelar"), role: .cancel) {}
        } message: { Text(L("borrar_datos_texto")) }
    }
}

private struct TarjetaCoche: View {
    @Environment(\.sup) private var sup
    var c: CocheGuardado
    var activo: Bool
    var elegir: () -> Void
    var editar: () -> Void
    var borrar: () -> Void
    var repostajes: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            Button(action: elegir) {
                HStack(spacing: 10) {
                    Image(systemName: activo ? "largecircle.fill.circle" : "circle").foregroundStyle(sup.detalle)
                    Image(systemName: c.tipo.icono).foregroundStyle(sup.detalle).frame(width: 24)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(c.titulo).font(Letra.titulo)
                        let marcaModelo = [c.marca, c.modelo].filter { !$0.isEmpty }.joined(separator: " ")
                        let sub = [c.nombre.isEmpty || marcaModelo.isEmpty ? nil : marcaModelo, c.anio.isEmpty ? nil : c.anio, c.combustible.nombre,
                                   L(c.combustible.esElectrico ? "coche_consumo_kwh" : "coche_consumo", Formato.numMax(c.consumo, 2)),
                                   L(c.combustible.esElectrico ? "coche_bateria" : "coche_deposito", Formato.numMax(c.deposito, 1))].compactMap { $0 }
                        Text(sub.joined(separator: " · ")).font(.caption).foregroundStyle(sup.suave)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            Menu {
                Button(L("mis_repostajes"), systemImage: "fuelpump", action: repostajes)
                Button(L("editar"), systemImage: "pencil", action: editar)
                Button(L("borrar"), systemImage: "trash", role: .destructive, action: borrar)
            } label: {
                Image(systemName: "ellipsis.circle").font(.title3).foregroundStyle(sup.suave).frame(width: 40, height: 40)
            }
        }
        .padding(.leading, 12).padding(.vertical, 8)
        .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(activo ? Marca.amarillo : sup.borde, lineWidth: activo ? 2 : 1))
    }
}

/// Ventana para crear o editar un vehículo
struct EditorCoche: View {
    var inicial: CocheGuardado
    var guardar: (CocheGuardado) -> Void
    @Environment(\.dismiss) private var cerrar
    @Environment(\.sup) private var sup
    @State private var c = CocheGuardado()
    @State private var consumo = ""
    @State private var deposito = ""
    @State private var error: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Etiquetado(etiqueta: L("coche_tipo")) {
                        Fluir(h: 6, v: 6) {
                            ForEach(TipoVehiculo.allCases, id: \.self) { t in
                                Pildora(texto: t.nombre, icono: t.icono, activa: c.tipo == t) { c.tipo = t }
                            }
                        }
                    }
                    HStack(alignment: .top, spacing: 10) {
                        CampoTexto(etiqueta: L("coche_marca"), valor: $c.marca, placeholder: "Seat")
                        CampoTexto(etiqueta: L("coche_modelo"), valor: $c.modelo, placeholder: "León")
                    }
                    HStack(alignment: .top, spacing: 10) {
                        CampoTexto(etiqueta: L("coche_anio"), valor: $c.anio, teclado: .numberPad, placeholder: "2019")
                        Selector(etiqueta: L("combustible"), valor: c.combustible, opciones: Combustible.deVehiculo, texto: { $0.nombre }, elegir: { c.combustible = $0 })
                    }
                    HStack(alignment: .top, spacing: 10) {
                        CampoTexto(etiqueta: L("consumo_medio"), valor: $consumo, ayuda: L(c.combustible.esElectrico ? "kwh_100" : "litros_100"),
                                   error: error == L("err_consumo"), teclado: .decimalPad)
                        CampoTexto(etiqueta: L(c.combustible.esElectrico ? "bateria" : "deposito"), valor: $deposito,
                                   ayuda: L(c.combustible.esElectrico ? "kwh_caben" : "litros_caben"), error: error == L("err_deposito"), teclado: .decimalPad)
                    }
                    CampoTexto(etiqueta: L("coche_nombre"), valor: $c.nombre, ayuda: L("coche_nombre_ayuda"))
                    if let error { CajaAviso(texto: error, error: true) }
                    Text(L("coche_consumo_ayuda")).font(.caption).foregroundStyle(sup.suave)
                }
                .padding(16)
            }
            .background(sup.fondo)
            .foregroundStyle(sup.texto)
            .navigationTitle(L(inicial.marca.isEmpty && inicial.modelo.isEmpty && inicial.nombre.isEmpty ? "coche_nuevo" : "coche_editar"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(L("cancelar")) { cerrar() } }
                ToolbarItem(placement: .confirmationAction) { Button(L("guardar")) { aceptar() }.bold() }
            }
        }
        .onAppear {
            c = inicial
            consumo = Formato.numMax(inicial.consumo, 2).replacingOccurrences(of: ".", with: "")
            deposito = Formato.numMax(inicial.deposito, 1).replacingOccurrences(of: ".", with: "")
        }
    }

    private func aceptar() {
        let cons = Formato.leer(consumo), dep = Formato.leer(deposito)
        c.anio = String(c.anio.filter(\.isNumber).prefix(4))
        if c.nombre.trimmingCharacters(in: .whitespaces).isEmpty && c.marca.trimmingCharacters(in: .whitespaces).isEmpty && c.modelo.trimmingCharacters(in: .whitespaces).isEmpty {
            error = L("err_coche_nombre")
        } else if cons == nil || cons! < 2 || cons! > 40 {
            error = L("err_consumo")
        } else if dep == nil || dep! < (c.combustible.esElectrico ? 5 : 15) || dep! > 200 {
            error = L("err_deposito")
        } else {
            var n = c
            n.nombre = n.nombre.trimmingCharacters(in: .whitespaces); n.marca = n.marca.trimmingCharacters(in: .whitespaces)
            n.modelo = n.modelo.trimmingCharacters(in: .whitespaces); n.consumo = cons!; n.deposito = dep!
            guardar(n)
            cerrar()
        }
    }
}
