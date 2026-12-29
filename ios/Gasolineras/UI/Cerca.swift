import SwiftUI

/// Pestaña «Gasolineras»: las más baratas cerca de un punto
struct ContenidoCerca: View {
    @Bindable var vm: GasVM
    var expandir: () -> Void
    @Environment(\.sup) private var sup

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if vm.plegadoCerca {
                FormularioPlegado(titulo: L("plegado_cerca_titulo", vm.combustible.nombre, vm.radioKm),
                                  detalle: vm.lugarCerca.isEmpty ? L("plegado_cerca_mapa") : L("plegado_cerca_lugar", vm.lugarCerca)) {
                    vm.plegadoCerca = false; expandir()
                }
            } else {
                formulario
            }
            FavoritasFranja(vm: vm)
            if vm.combustible.esElectrico { recarga } else { gasolineras }
        }
    }

    private var formulario: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .top, spacing: 10) {
                Selector(etiqueta: L("combustible"), valor: vm.combustible, opciones: Combustible.allCases, texto: { $0.nombre }, elegir: vm.elegirCombustible)
                    .frame(maxWidth: .infinity)
                Selector(etiqueta: L("distancia"), valor: vm.radioKm, opciones: Almacen.radios, texto: { L("hasta_km", $0) }, elegir: vm.elegirRadio)
                    .frame(width: 140)
            }
            BotonPrincipal(texto: L("buscar_cerca"), icono: "location.fill") { pedirUbicacion() }
            CampoLugarUI(etiqueta: L("busca_lugar"), campo: vm.buscador, placeholder: L("ejemplo_lugar"),
                         escribir: { vm.escribir(vm.buscador, $0) }, elegir: { vm.elegirLugar(vm.buscador, $0) },
                         alBuscar: { vm.buscarTexto() }, alEnfocar: expandir)
            Nota(texto: L("nota_cerca")).padding(.top, -10)
        }
    }

    private func pedirUbicacion() {
        ocultarTeclado()
        vm.cargandoCerca(L("pidiendo_ubicacion"))
        Task { vm.ubicacionCerca(await Ubicacion.compartida.leer()) }
    }

    @ViewBuilder private var gasolineras: some View {
        VStack(alignment: .leading, spacing: 0) {
            switch vm.estadoCerca {
            case .inicio: CajaAviso(texto: L("inicio_cerca"))
            case .cargando(let t): Cargando(texto: t)
            case .aviso(let t, let e):
                CajaAviso(texto: t, error: e)
                if vm.fueraDeEspana {
                    Pildora(texto: L("ejemplo_madrid"), icono: "mappin.and.ellipse", activa: true) { vm.verEjemplo() }.padding(.top, 10)
                }
                if t == L("ubic_denegada") {
                    Pildora(texto: L("abrir_ajustes"), icono: "gear") { Acciones.abrir(UIApplication.openSettingsURLString) }.padding(.top, 10)
                }
            case .listo(let r): ResumenCerca(vm: vm, r: r)
            }
        }
        .padding(.top, 14)
        if let r = vm.estadoCerca.datos {
            let v = vm.visibles(r)
            ForEach(Array(v.lista.enumerated()), id: \.element.id) { i, c in
                TarjetaCerca(vm: vm, r: r, c: c, i: i).id("tarjeta-\(i)").padding(.vertical, 5)
            }
            if v.quedan > 0 {
                Pildora(texto: L("ver_mas", v.quedan)) { vm.verMas() }.frame(maxWidth: .infinity).padding(.top, 6)
            } else if !v.restringidas.isEmpty {
                Text(L("solo_clientes")).font(Letra.titulo).padding(.top, 14).padding(.bottom, 4)
                ForEach(Array(v.restringidas.enumerated()), id: \.element.id) { i, c in
                    TarjetaCerca(vm: vm, r: r, c: c, i: v.lista.count + i).id("tarjeta-\(v.lista.count + i)").padding(.vertical, 5)
                }
            }
            TarjetaDashcams(vm: vm, sitio: .cerca)
        }
    }

    @ViewBuilder private var recarga: some View {
        VStack(alignment: .leading, spacing: 0) {
            switch vm.estadoRecarga {
            case .inicio: CajaAviso(texto: L("inicio_recarga"))
            case .cargando(let t): Cargando(texto: t)
            case .aviso(let t, let e): CajaAviso(texto: t, error: e)
            case .listo(let l):
                Text(LP("recarga_n", l.count, l.count, vm.radioKm)).font(Letra.tituloGrande)
                Nota(texto: L("recarga_nota"))
            }
        }
        .padding(.top, 14)
        if let l = vm.estadoRecarga.datos {
            ForEach(Array(l.enumerated()), id: \.element.id) { i, p in
                TarjetaRecarga(vm: vm, p: p, i: i).id("tarjeta-\(i)").padding(.vertical, 5)
            }
        }
    }
}

/// Resumen de la búsqueda, orden, compartir y filtros
struct ResumenCerca: View {
    @Bindable var vm: GasVM
    var r: ResultadoCerca
    @Environment(\.sup) private var sup
    @State private var marcas = false

    var body: some View {
        let c = vm.combustible, u = c.unidad
        VStack(alignment: .leading, spacing: 4) {
            Text(LP("resumen_n", r.todas.count, r.todas.count, r.radioKm)).font(Letra.tituloGrande)
            Text(lineaMedia(c, u)).font(.subheadline)
            Text(lineaHora()).font(.caption).foregroundStyle(sup.suave)
            ExtrasResumen(vm: vm, fecha: r.fecha)
            Fluir {
                Text(L("ordenar_por")).font(.subheadline.weight(.semibold)).padding(.vertical, 8)
                Pildora(texto: L("precio"), activa: vm.orden == .precio) { vm.elegirOrden(.precio) }
                Pildora(texto: L("distancia"), activa: vm.orden == .distancia) { vm.elegirOrden(.distancia) }
                if let p = vm.puntoCerca {
                    ShareLink(item: URL(string: Exportar.enlaceBusqueda(p, c.clave, r.radioKm))!) {
                        EtiquetaPildora(texto: L("compartir"), icono: "square.and.arrow.up")
                    }
                }
            }
            .padding(.top, 10)
            Fluir {
                Image(systemName: "line.3.horizontal.decrease").padding(.vertical, 9).accessibilityLabel(L("filtros"))
                Pildora(texto: L("filtro_abiertas"), activa: vm.soloAbiertas) { vm.soloAbiertas.toggle(); vm.seleccion = nil }
                Pildora(texto: L("filtro_lowcost"), activa: vm.soloLowCost) { vm.soloLowCost.toggle(); vm.seleccion = nil }
                Pildora(texto: vm.marcasFiltro.isEmpty ? L("filtro_marcas") : L("filtro_marcas_n", vm.marcasFiltro.count),
                        activa: !vm.marcasFiltro.isEmpty) { marcas = true }
                if !r.restringidas.isEmpty {
                    Pildora(texto: L("filtro_sin_restringidas"), activa: vm.ocultarRestringidas) { vm.ocultarRestringidas.toggle() }
                }
                if vm.hayFiltros {
                    Button(L("quitar_filtros")) { vm.quitarFiltros() }.font(.subheadline.weight(.semibold)).padding(.vertical, 8)
                }
            }
            .padding(.top, 8)
            if vm.hayFiltros {
                let v = vm.visibles(r)
                Text(L("con_filtros", v.lista.count + v.quedan + v.restringidas.count)).font(.caption).foregroundStyle(sup.suave)
            }
        }
        .padding(.bottom, 8)
        .sheet(isPresented: $marcas) { ElegirMarcas(vm: vm, todas: vm.marcasDe(r)).environment(\.sup, sup) }
    }

    private func lineaMedia(_ c: Combustible, _ u: String) -> String {
        var s = L("resumen_media", c.nombre, r.media.map(Formato.precio) ?? "–", u)
        if let m = r.mejor { s += L("resumen_barata", Formato.precio(m.e.precio), u) }
        if r.ahorro50 >= 0.5 { s += L("resumen_ahorro", Formato.num(r.ahorro50, 2)) }
        return s + "."
    }

    private func lineaHora() -> String {
        var s = Formato.horaDe(r.fecha).map { L("precios_oficiales_hora", $0) } ?? L("precios_oficiales")
        if !vm.lugarCerca.isEmpty { s += L("cerca_de", vm.lugarCerca) }
        return s + "."
    }
}

/// Píldora que no es un botón (para ShareLink y Link)
struct EtiquetaPildora: View {
    @Environment(\.sup) private var sup
    var texto: String
    var icono: String? = nil
    var body: some View {
        HStack(spacing: 6) {
            if let icono { Image(systemName: icono).font(.footnote) }
            Text(texto).font(.subheadline.weight(.semibold)).lineLimit(1)
        }
        .padding(.horizontal, 14).padding(.vertical, 8).frame(minHeight: 36)
        .foregroundStyle(sup.texto)
        .background(sup.tarjeta, in: Capsule())
        .overlay(Capsule().stroke(sup.borde, lineWidth: 1))
    }
}

private struct ElegirMarcas: View {
    @Bindable var vm: GasVM
    var todas: [String]
    @Environment(\.dismiss) private var cerrar
    @Environment(\.sup) private var sup
    @State private var elegidas: Set<String> = []

    var body: some View {
        NavigationStack {
            List(todas, id: \.self) { m in
                Button {
                    if elegidas.contains(m) { elegidas.remove(m) } else { elegidas.insert(m) }
                } label: {
                    HStack {
                        Text(Formato.titulo(m)).foregroundStyle(sup.texto)
                        Spacer()
                        if elegidas.contains(m) { Image(systemName: "checkmark").foregroundStyle(sup.detalle) }
                    }
                }
            }
            .navigationTitle(L("filtro_marcas"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(L("todas")) { vm.marcasFiltro = []; cerrar() } }
                ToolbarItem(placement: .confirmationAction) { Button(L("aplicar")) { vm.marcasFiltro = elegidas; vm.seleccion = nil; cerrar() } }
            }
        }
        .presentationDetents([.medium, .large])
        .onAppear { elegidas = vm.marcasFiltro }
    }
}

/// Media de la provincia y de España, tendencia, día más barato y gráfica de la provincia
struct ExtrasResumen: View {
    var vm: GasVM
    var fecha: String
    @Environment(\.sup) private var sup

    var body: some View {
        let u = vm.combustible.unidad
        VStack(alignment: .leading, spacing: 3) {
            if vm.sinConexion {
                CajaAviso(texto: L("sin_conexion", Formato.horaDe(fecha) ?? "?")).padding(.top, 6)
            } else if let h = Formato.horasDesde(fecha), h >= 3 {
                Text(L("precios_antiguos", h)).font(.caption).foregroundStyle(Marca.medio)
            }
            let partes = [vm.mediaProvincia.map { L("media_provincia", Formato.precio($0), u) }, vm.mediaEspana.map { L("media_espana", Formato.precio($0), u) }].compactMap { $0 }
            if !partes.isEmpty { Text(partes.joined(separator: " · ")).font(.caption).foregroundStyle(sup.suave) }
            if let t = vm.tendenciaSemana {
                Text(abs(t) < 0.1 ? L("tendencia_igual") : (t < 0 ? L("tendencia_baja", Formato.cts(t)) : L("tendencia_sube", Formato.cts(t))))
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(t < -0.1 ? Marca.barato : (t > 0.1 ? Marca.caro : sup.suave))
            }
            if let d = vm.diaBarato {
                Text(L(vm.diaBaratoComun ? "dia_barato_comun" : "dia_barato", LA("dias_semana", d))).font(.caption).foregroundStyle(sup.suave)
            }
            let serie = vm.serieProvincia
            if serie.count >= 7, let lo = serie.map(\.1).min(), let hi = serie.map(\.1).max() {
                Text(L("grafica_provincia", Tendencia.diasEntre(serie.first!.0, serie.last!.0) + 1, Formato.precio(lo), Formato.precio(hi), u))
                    .font(.caption2).foregroundStyle(sup.suave).padding(.top, 6)
                Grafica(valores: serie.map(\.1)).frame(height: 44).padding(.top, 4)
            }
        }
    }
}

/// Franja con las favoritas y su precio de hoy
struct FavoritasFranja: View {
    var vm: GasVM
    @Environment(\.sup) private var sup

    var body: some View {
        if !vm.favoritas.isEmpty && !vm.combustible.esElectrico {
            VStack(alignment: .leading, spacing: 6) {
                Text(L("tus_favoritas")).font(Letra.tituloPeque)
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(vm.favoritas) { f in
                            let precio = vm.preciosFavoritas[f.id]
                            Button { vm.abrirFicha(f.comoEstacion(precio: precio ?? 0)) } label: {
                                VStack(alignment: .leading, spacing: 1) {
                                    HStack(spacing: 4) {
                                        Image(systemName: "star.fill").font(.caption2).foregroundStyle(Marca.amarillo)
                                        Text(Formato.titulo(f.rotulo)).font(.footnote.weight(.semibold)).lineLimit(1)
                                    }
                                    Text(f.municipio).font(.caption2).foregroundStyle(sup.suave).lineLimit(1)
                                    Text(precio.map { Formato.precio($0) + " " + vm.combustible.unidad } ?? "–").font(Letra.titulo)
                                }
                                .frame(minWidth: 120, maxWidth: 180, alignment: .leading)
                                .padding(.horizontal, 12).padding(.vertical, 8)
                                .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 12))
                                .overlay(RoundedRectangle(cornerRadius: 12).stroke(sup.borde, lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(.top, 12)
        }
    }
}

struct BotonFavorita: View {
    var vm: GasVM
    var e: Estacion
    var body: some View {
        let fav = vm.esFavorita(e.id)
        Pildora(texto: L(fav ? "favorita_si" : "favorita_no"), icono: fav ? "star.fill" : "star", activa: fav) { vm.cambiarFavorita(e) }
    }
}

/// Dirección del Ministerio sin comas sobrantes («Calle Jose Paulete,,» → «Calle Jose Paulete»)
func calle(_ e: Estacion) -> String {
    Formato.titulo(e.direccion).replacingOccurrences(of: "\\s*,(\\s*,)+", with: ",", options: .regularExpression)
        .trimmingCharacters(in: CharacterSet(charactersIn: ", "))
}

func direccion(_ e: Estacion) -> String {
    [calle(e), e.municipio].filter { !$0.isEmpty }.joined(separator: ", ")
}

/// Cabecera de tarjeta: posición, nombre y precio
struct CabeceraTarjeta<D: View>: View {
    var pos: Int
    var destacada: Bool
    var nombre: String
    var precio: Double
    var unidad: String
    @ViewBuilder var debajo: D

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Posicion(n: pos, destacada: destacada)
            Text(nombre).font(Letra.titulo).frame(maxWidth: .infinity, alignment: .leading).padding(.top, 2)
            VStack(alignment: .trailing, spacing: 0) {
                HStack(alignment: .lastTextBaseline, spacing: 3) {
                    Text(Formato.precio(precio)).font(Letra.precio)
                    Text(unidad).font(.caption2)
                }
                debajo
            }
        }
    }
}

struct HorarioFila: View {
    var e: Estacion
    var body: some View {
        if !e.horario.isEmpty {
            HStack(spacing: 6) {
                if !e.abierta24h { ChipAbierta(horario: e.horario) }
                Chip(texto: e.abierta24h ? L("abierta_24") : e.horario)
            }
            .padding(.top, 6)
        }
    }
}

struct TarjetaCerca: View {
    var vm: GasVM
    var r: ResultadoCerca
    var c: Cercana
    var i: Int
    @Environment(\.sup) private var sup

    var body: some View {
        let e = c.e
        let destacada = i == 0 && e.publica && vm.orden == .precio
        Tarjeta(seleccionada: vm.seleccion == i, destacada: destacada, accion: { vm.tocarTarjeta(i, e.punto); vm.abrirFicha(e) }) {
            CabeceraTarjeta(pos: i + 1, destacada: destacada, nombre: Formato.titulo(e.rotulo).isEmpty ? L("gasolinera") : Formato.titulo(e.rotulo),
                            precio: e.precio, unidad: vm.combustible.unidad) {
                if e.publica, let dif = r.difCts(c) {
                    let (txt, color): (String, Color) = abs(dif) < 0.05 ? (L("en_la_media"), sup.suave)
                        : (dif < 0 ? (L("dif_menos", Formato.cts(dif)), Marca.barato) : (L("dif_mas", Formato.cts(dif)), Marca.caro))
                    Text(txt).font(.caption2.weight(.semibold)).foregroundStyle(color)
                }
            }
            Text(Formato.km(c.km) + " · " + direccion(e)).font(.caption).foregroundStyle(sup.suave).padding(.top, 6)
            HorarioFila(e: e)
            Fluir {
                Pildora(texto: L("como_llegar")) { Acciones.abrir(Exportar.apple(e.punto)) }
                Pildora(texto: "Google Maps") { Acciones.abrir(Exportar.google(e.punto)) }
                Pildora(texto: "Waze") { Acciones.abrir(Exportar.waze(e.punto)) }
                BotonFavorita(vm: vm, e: e)
            }
            .padding(.top, 10)
        }
    }
}

struct TarjetaRecarga: View {
    var vm: GasVM
    var p: PuntoRecarga
    var i: Int
    @Environment(\.sup) private var sup

    var body: some View {
        Tarjeta(seleccionada: vm.seleccion == i, accion: { vm.tocarTarjeta(i, p.punto) }) {
            HStack(spacing: 10) {
                Image(systemName: "bolt.car.fill").foregroundStyle(sup.detalle)
                Text(p.nombre.isEmpty ? (p.operador.isEmpty ? L("recarga_punto") : p.operador) : p.nombre).font(Letra.titulo)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(Formato.km(p.km)).font(.subheadline.weight(.semibold)).foregroundStyle(sup.suave)
            }
            let det = [p.operador.isEmpty || p.operador == p.nombre ? nil : p.operador, p.plazas.map { L("recarga_plazas", $0) },
                       p.pago == "gratis" ? L("recarga_gratis") : nil].compactMap { $0 }
            if !det.isEmpty { Text(det.joined(separator: " · ")).font(.caption).foregroundStyle(sup.suave) }
            if !p.conectores.isEmpty {
                Fluir(h: 6, v: 6) {
                    ForEach(p.conectores, id: \.self) { Chip(texto: $0) }
                    if !p.horario.isEmpty { Chip(texto: p.horario == "24H" ? L("abierta_24") : p.horario) }
                }
                .padding(.top, 6)
            }
            Fluir {
                Pildora(texto: L("como_llegar")) { Acciones.abrir(Exportar.apple(p.punto)) }
                Pildora(texto: "Google Maps") { Acciones.abrir(Exportar.google(p.punto)) }
                Pildora(texto: "Waze") { Acciones.abrir(Exportar.waze(p.punto)) }
            }
            .padding(.top, 10)
        }
    }
}

/// El formulario plegado tras un resultado: una línea con lo buscado y el botón «Cambiar»
struct FormularioPlegado: View {
    @Environment(\.sup) private var sup
    var titulo: String
    var detalle: String
    var cambiar: () -> Void

    var body: some View {
        Button(action: cambiar) {
            HStack(spacing: 12) {
                Image(systemName: "slider.horizontal.3").foregroundStyle(sup.detalle)
                VStack(alignment: .leading, spacing: 1) {
                    Text(titulo).font(Letra.tituloPeque).lineLimit(1)
                    if !detalle.isEmpty { Text(detalle).font(.caption).foregroundStyle(sup.suave).lineLimit(2) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                EtiquetaPildora(texto: L("plegado_cambiar"))
            }
            .padding(.leading, 14).padding(.trailing, 8).padding(.vertical, 10)
            .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(sup.borde, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}
