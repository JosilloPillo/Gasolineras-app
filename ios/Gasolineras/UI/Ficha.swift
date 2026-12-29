import SwiftUI

/// Barra de arriba de las pantallas completas (ficha, repostajes)
struct BarraTitulo: View {
    @Environment(\.sup) private var sup
    var titulo: String
    var volver: () -> Void
    var body: some View {
        HStack(spacing: 4) {
            Button(action: volver) {
                Image(systemName: "chevron.backward").font(.title3.weight(.semibold)).frame(width: 44, height: 44)
            }
            .accessibilityLabel(L("volver"))
            Text(titulo).font(Letra.tituloGrande).lineLimit(1)
            Spacer()
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 4).padding(.vertical, 2)
        .background(sup.cabecera.ignoresSafeArea(edges: .top))
    }
}

/// Pantalla con todo de una gasolinera: todos sus precios, horario, histórico y acciones
struct FichaGasolinera: View {
    @Bindable var vm: GasVM
    @Environment(\.sup) private var sup

    var body: some View {
        if let e = vm.fichaAbierta {
            VStack(spacing: 0) {
                BarraTitulo(titulo: Formato.titulo(e.rotulo).isEmpty ? L("gasolinera") : Formato.titulo(e.rotulo)) { vm.cerrarFicha() }
                ScrollView {
                    VStack(alignment: .leading, spacing: 0) { contenido(e) }
                        .padding(.horizontal, 16).padding(.top, 12).padding(.bottom, 60)
                }
            }
            .foregroundStyle(sup.texto)
            .background(sup.fondo.ignoresSafeArea())
        }
    }

    @ViewBuilder private func contenido(_ e: Estacion) -> some View {
        let f = vm.estadoFicha.datos
        Text([Formato.titulo(e.direccion), [e.cp, e.municipio].filter { !$0.isEmpty }.joined(separator: " "), f.map { Formato.titulo($0.provinciaNombre) } ?? ""]
            .filter { !$0.isEmpty }.joined(separator: ", ")).font(.subheadline)
        Fluir(h: 6, v: 6) {
            ChipAbierta(horario: e.horario)
            if !e.horario.isEmpty { Chip(texto: e.abierta24h ? L("abierta_24") : e.horario) }
            if !e.publica { Chip(texto: L("solo_clientes")) }
        }
        .padding(.top, 6)
        Fluir {
            Pildora(texto: L("como_llegar")) { Acciones.abrir(Exportar.apple(e.punto)) }
            Pildora(texto: "Google Maps") { Acciones.abrir(Exportar.google(e.punto)) }
            Pildora(texto: "Waze") { Acciones.abrir(Exportar.waze(e.punto)) }
            BotonFavorita(vm: vm, e: e)
            ShareLink(item: textoCompartir(e)) { EtiquetaPildora(texto: L("compartir"), icono: "square.and.arrow.up") }
            Pildora(texto: L("he_repostado"), icono: "fuelpump") {
                vm.cerrarFicha()
                // Primero se cierra la ficha y luego se abre «Mis repostajes» con el editor
                Task {
                    try? await Task.sleep(nanoseconds: 600_000_000)
                    vm.repostajesAbiertos = true
                    try? await Task.sleep(nanoseconds: 600_000_000)
                    vm.nuevoRepostaje(desde: e)
                }
            }
        }
        .padding(.top, 12)
        Text(L("ficha_precios")).font(Letra.titulo).padding(.top, 16).padding(.bottom, 6)
        switch vm.estadoFicha {
        case .cargando(let t): Cargando(texto: t)
        case .aviso(let t, _):
            if e.precio > 0 { FilaPrecio(nombre: vm.combustible.nombre, precio: e.precio, unidad: vm.combustible.unidad) }
            Nota(texto: t)
        case .listo(let ff):
            VStack(spacing: 0) {
                ForEach(Array(ff.precios.enumerated()), id: \.offset) { i, p in
                    if i > 0 { Divider().background(sup.borde) }
                    let gnc = p.0.lowercased().contains("natural") && p.0.lowercased().contains("comprimido")
                    FilaPrecio(nombre: p.0, precio: p.1, unidad: gnc ? "€/kg" : "€/l")
                }
            }
            .padding(.vertical, 4)
            .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(sup.borde, lineWidth: 1))
            if let h = Formato.horaDe(ff.fecha) { Nota(texto: L("precios_oficiales_hora", h) + ".") }
        case .inicio: EmptyView()
        }
        let serie = vm.historicoEstacion(e.id)
        if serie.count >= 2, let lo = serie.map(\.1).min(), let hi = serie.map(\.1).max() {
            Text(L("ficha_historico", vm.combustible.nombre)).font(Letra.titulo).padding(.top, 16).padding(.bottom, 8)
            Grafica(valores: serie.map(\.1)).frame(height: 90)
            Text(L("ficha_historico_rango", Formato.precio(lo), Formato.precio(hi), serie.count)).font(.caption).foregroundStyle(sup.suave)
        }
    }

    private func textoCompartir(_ e: Estacion) -> String {
        L("compartir_gasolinera", Formato.titulo(e.rotulo), direccion(e), vm.combustible.nombre, Formato.precio(e.precio), vm.combustible.unidad)
            + "\n" + Exportar.google(e.punto) + "\n" + L("visto_en")
    }
}

private struct FilaPrecio: View {
    var nombre: String
    var precio: Double
    var unidad: String
    var body: some View {
        HStack(alignment: .lastTextBaseline, spacing: 3) {
            Text(nombre).frame(maxWidth: .infinity, alignment: .leading)
            Text(Formato.precio(precio)).font(Letra.titulo)
            Text(unidad).font(.caption2)
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(L("precio_accesible", nombre, Formato.precio(precio), unidad))
    }
}

// MARK: - Tarjetas de Dashcams España

/// Enlaces a Dashcams España (los que hacemos la app). No hay anuncios de terceros ni enlaces de afiliado en la app.
enum Enlaces {
    static let canal = "https://www.youtube.com/@DashcamsEsp"
    static let instagram = "https://www.instagram.com/dashcams.esp/"
    static let tiktok = "https://www.tiktok.com/@dashcams.esp"

    /// Página de dashcams.es con la campaña, para saber cuántas visitas llegan desde la app (sin datos personales)
    static func web(_ ruta: String, _ campana: String) -> String {
        "https://dashcams.es\(ruta)?utm_source=gasolineras-ios&utm_medium=app&utm_campaign=\(campana)"
    }

    static func tienda(_ campana: String) -> String { web("/tienda", campana) }

    /// La app Dashcams España en el App Store
    static func appDashcam(_ campana: String) -> String {
        "https://apps.apple.com/es/app/id6847801420?pt=gasolineras&ct=\(campana)"
    }
}

enum SitioPromo { case cerca, viaje }

/// Tarjeta discreta de Dashcams España al final de los resultados; se oculta 30 días con la X
struct TarjetaDashcams: View {
    var vm: GasVM
    var sitio: SitioPromo
    @Environment(\.sup) private var sup

    private struct Promo { var titulo: String; var texto: String; var botones: [(String, String)] }

    private var promo: Promo {
        if sitio == .viaje {
            return Promo(titulo: "promo_viaje_titulo", texto: "promo_viaje_texto",
                         botones: [("promo_rec_boton", Enlaces.web("/recomendador", "viaje")), ("promo_viaje_movil", Enlaces.appDashcam("viaje"))])
        }
        let c = "cerca"
        let todas = [
            Promo(titulo: "promo_rec_titulo", texto: "promo_rec_texto", botones: [("promo_rec_boton", Enlaces.web("/recomendador", c))]),
            Promo(titulo: "promo_canal_titulo", texto: "promo_canal_texto", botones: [("promo_canal_boton", Enlaces.canal)]),
            Promo(titulo: "promo_app_titulo", texto: "promo_app_texto", botones: [("promo_app_boton", Enlaces.appDashcam(c))]),
            Promo(titulo: "promo_tienda_titulo", texto: "promo_tienda_texto", botones: [("promo_tienda_boton", Enlaces.tienda(c))]),
        ]
        // Cambia cada día, igual para todos
        return todas[((Tendencia.dia() % todas.count) + todas.count) % todas.count]
    }

    var body: some View {
        if vm.promoVisible {
            let p = promo
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 8) {
                    Image("LogoDashcams").resizable().frame(width: 22, height: 22)
                    Text(L("promo_de")).font(.caption2).foregroundStyle(sup.suave)
                    Spacer()
                    Button { vm.ocultarPromo() } label: { Image(systemName: "xmark").font(.footnote).foregroundStyle(sup.suave).frame(width: 36, height: 36) }
                        .accessibilityLabel(L("promo_ocultar"))
                }
                Text(L(p.titulo)).font(Letra.titulo)
                Text(L(p.texto)).font(.subheadline)
                Fluir {
                    ForEach(Array(p.botones.enumerated()), id: \.offset) { i, b in
                        Pildora(texto: L(b.0), activa: i == 0) { Acciones.abrir(b.1) }
                    }
                }
                .padding(.top, 6)
            }
            .padding(.leading, 14).padding(.trailing, 6).padding(.vertical, 10)
            .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(sup.borde, lineWidth: 1))
            .padding(.top, 14)
        }
    }
}
