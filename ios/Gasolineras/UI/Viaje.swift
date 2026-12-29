import SwiftUI

func nombreNivel(_ x: Double) -> String {
    switch x {
    case 0.1: return L("casi_reserva")
    case 0.25: return L("un_cuarto")
    case 0.5: return L("medio_deposito")
    case 0.75: return L("tres_cuartos")
    default: return L("lleno")
    }
}

func horasTexto(_ segundos: Double) -> String {
    let (h, m) = Formato.horasMin(segundos)
    return h > 0 ? L("h_min", h, m < 10 ? "0\(m)" : "\(m)") : L("min", m)
}

/// Coche, combustible y consumo en pocas palabras
@MainActor func resumenCoche(_ vm: GasVM) -> String {
    let cons = L(vm.combustibleViaje.esElectrico ? "coche_consumo_kwh" : "coche_consumo", vm.consumo.trimmingCharacters(in: .whitespaces))
    return (vm.cocheActivo?.titulo ?? vm.combustibleViaje.nombre) + " · " + cons
}

@MainActor func trayecto(_ vm: GasVM) -> String {
    L("flecha", vm.salida.nombre.isEmpty ? vm.salida.texto : vm.salida.nombre, vm.destino.nombre.isEmpty ? vm.destino.texto : vm.destino.nombre)
}

func textoEvitar(_ e: Set<Evitar>) -> String? {
    e.isEmpty ? nil : Evitar.allCases.filter(e.contains).map(\.enFrase).joined(separator: " · ")
}

/// El vehículo con el que se calcula: rellena combustible, consumo y depósito
struct SelectorCoche: View {
    var vm: GasVM
    var body: some View {
        if vm.coches.isEmpty {
            Pildora(texto: L("guardar_mi_coche"), icono: "car.fill") { vm.nuevoCoche() }
        } else {
            HStack(alignment: .bottom, spacing: 8) {
                Selector(etiqueta: L("coche"), valor: vm.cocheActivo?.id ?? "", opciones: vm.coches.map(\.id) + [""],
                         texto: { id in vm.coches.first { $0.id == id }?.titulo ?? L("otro_coche") },
                         elegir: { id in vm.elegirCoche(vm.coches.first { $0.id == id }) })
                Pildora(texto: L("nuevo"), icono: "plus") { vm.nuevoCoche() }.padding(.bottom, 5)
            }
        }
    }
}

/// Qué evitar en la ruta: se pueden marcar varias
struct SelectorEvitar: View {
    var vm: GasVM
    var body: some View {
        Etiquetado(etiqueta: L("evitar")) {
            Fluir {
                ForEach(Evitar.allCases, id: \.self) { e in
                    let on = vm.evitar.contains(e)
                    Pildora(texto: e.nombre, icono: on ? "checkmark" : nil, activa: on) { vm.cambiarEvitar(e) }
                }
            }
        }
    }
}

/// «Ruta sin peajes» o aviso si no se pudo
struct NotaEvitar: View {
    @Environment(\.sup) private var sup
    var e: Set<Evitar>
    var fallo: Bool
    var body: some View {
        if !e.isEmpty {
            let txt = Evitar.allCases.filter(e.contains).map(\.enFrase).joined(separator: ", ")
            Text(fallo ? L("evitar_fallo", txt) : L("ruta_evitando", txt)).font(.caption).foregroundStyle(fallo ? Marca.medio : sup.suave)
        }
    }
}

/// Pestaña «Viaje»: dónde repostar en un viaje
struct ContenidoViaje: View {
    @Bindable var vm: GasVM
    var expandir: () -> Void
    @Environment(\.sup) private var sup

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if vm.plegadoViaje {
                let partes = [resumenCoche(vm), L("plegado_llevas", nombreNivel(vm.nivel).lowercased()), textoEvitar(vm.evitar)].compactMap { $0 }
                FormularioPlegado(titulo: trayecto(vm), detalle: partes.joined(separator: " · ")) { vm.plegadoViaje = false; expandir() }
            } else {
                formulario
            }
            VStack(alignment: .leading, spacing: 0) {
                switch vm.estadoViaje {
                case .inicio: EmptyView()
                case .cargando(let t): Cargando(texto: t)
                case .aviso(let t, let e): CajaAviso(texto: t, error: e)
                case .listo(let v): ResumenViaje(v: v)
                }
            }
            .padding(.top, 14)
            if let v = vm.estadoViaje.datos {
                ForEach(Array(v.plan.paradas.enumerated()), id: \.element.id) { i, p in
                    TarjetaParada(vm: vm, v: v, p: p, i: i).id("tarjeta-\(i)").padding(.vertical, 5)
                }
                Nota(texto: L("nota_export"))
                TarjetaDashcams(vm: vm, sitio: .viaje)
            }
        }
    }

    private var formulario: some View {
        VStack(alignment: .leading, spacing: 10) {
            CamposTrayecto(vm: vm, expandir: expandir)
            SelectorCoche(vm: vm).padding(.top, 2)
            HStack(alignment: .top, spacing: 10) {
                Selector(etiqueta: L("combustible"), valor: vm.combustibleViaje, opciones: Combustible.deViaje, texto: { $0.nombre }, elegir: vm.elegirCombustibleViaje)
                CampoTexto(etiqueta: L("consumo_medio"), valor: $vm.consumo, ayuda: L("litros_100"), error: vm.campoConError == "cons", teclado: .decimalPad, alEnfocar: expandir)
            }
            HStack(alignment: .top, spacing: 10) {
                CampoTexto(etiqueta: L("deposito"), valor: $vm.deposito, ayuda: L("litros_caben"), error: vm.campoConError == "dep", teclado: .numberPad, alEnfocar: expandir)
                Selector(etiqueta: L("llevas_ahora"), valor: vm.nivel, opciones: [0.1, 0.25, 0.5, 0.75, 1.0], texto: nombreNivel, elegir: { vm.nivel = $0 })
            }
            HStack(alignment: .top, spacing: 10) {
                Selector(etiqueta: L("llegar_con"), valor: vm.reserva, opciones: [0.1, 0.25, 0.5], texto: { $0 == 0.1 ? L("la_reserva") : nombreNivel($0) }, elegir: { vm.reserva = $0 })
                Selector(etiqueta: L("desviarse"), valor: vm.desvio, opciones: [1, 2, 5], texto: { L("n_km", $0) }, elegir: { vm.desvio = $0 })
            }
            SelectorEvitar(vm: vm)
            BotonPrincipal(texto: L("planificar_paradas")) { ocultarTeclado(); vm.planificar() }.padding(.top, 4)
            Nota(texto: L("nota_viaje")).padding(.top, -10)
        }
    }
}

/// Salida (con «Salir desde mi ubicación») y destino
struct CamposTrayecto: View {
    @Bindable var vm: GasVM
    var expandir: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            CampoLugarUI(etiqueta: L("salida"), campo: vm.salida, placeholder: L("placeholder_lugar"),
                         escribir: { vm.escribir(vm.salida, $0) }, elegir: { vm.elegirLugar(vm.salida, $0) },
                         error: vm.campoConError == "o", alEnfocar: expandir)
            Pildora(texto: L("salir_mi_ubicacion"), icono: "location.fill") {
                ocultarTeclado()
                vm.salidaBuscandoUbicacion()
                Task { vm.salidaDesdeUbicacion(await Ubicacion.compartida.leer()) }
            }
            CampoLugarUI(etiqueta: L("destino"), campo: vm.destino, placeholder: L("placeholder_lugar"),
                         escribir: { vm.escribir(vm.destino, $0) }, elegir: { vm.elegirLugar(vm.destino, $0) },
                         error: vm.campoConError == "d", alEnfocar: expandir)
                .padding(.top, 2)
        }
    }
}

private struct ResumenViaje: View {
    var v: Viaje
    @Environment(\.sup) private var sup

    var body: some View {
        let u = v.combustible.unidad
        let pts = v.plan.paradas.map { $0.j.e.punto }
        VStack(alignment: .leading, spacing: 4) {
            Text(L("flecha", v.nombreO, v.nombreD)).font(Letra.tituloGrande)
            Text(L("plan_linea1", Formato.km(v.totalKm), horasTexto(v.ruta.segundos), Formato.litros(v.necesita), v.combustible.enFrase)).font(.subheadline)
            NotaEvitar(e: v.evitar, fallo: v.evitarFallo)
            if v.plan.paradas.isEmpty {
                let m = v.mejor
                Text(L("plan_sin_paradas", Formato.titulo(m.e.rotulo), m.e.municipio, Int(m.s.rounded()), Formato.precio(m.e.precio), u)).font(.subheadline)
            } else {
                let n = v.plan.paradas.count
                Text(LP("plan_paradas", n, n, Formato.litros(Double(v.plan.litros)), Formato.euros(v.plan.coste))
                     + (v.ahorro >= 0.5 ? L("plan_ahorro", Formato.euros(v.ahorro), Formato.precio(v.media), u) : "") + ".")
                    .font(.subheadline.weight(.semibold))
                let entre = Formato.horaDe(v.fecha).map { L("plan_entre_hora", $0, v.junto.count, v.desvioKm) } ?? L("plan_entre", v.junto.count, v.desvioKm)
                Text(L("plan_llegas", Formato.litros(Double(v.plan.llegas))) + " " + entre).font(.caption).foregroundStyle(sup.suave)
            }
            BotonPrincipal(texto: L("abrir_google")) { Acciones.abrir(Exportar.googleRuta(v.o, v.d, pts)) }.padding(.top, 8)
            Fluir {
                Pildora(texto: L(pts.isEmpty ? "apple_maps" : "apple_primera")) { Acciones.abrir(Exportar.appleRuta(v.o, v.d, pts)) }
                Pildora(texto: L(pts.isEmpty ? "waze" : "waze_primera")) { Acciones.abrir(Exportar.wazeRuta(v.d, pts)) }
                ShareLink(item: ArchivoGPX(nombre: "ruta-" + Formato.nombreArchivo(v.nombreO + "-" + v.nombreD) + ".gpx", texto: gpxDelPlan(v)),
                          preview: SharePreview(L("flecha", v.nombreO, v.nombreD))) {
                    EtiquetaPildora(texto: L("compartir_gpx"))
                }
                ShareLink(item: textoDelPlan(v)) { EtiquetaPildora(texto: L("compartir_plan"), icono: "square.and.arrow.up") }
            }
            .padding(.top, 6)
        }
        .padding(.bottom, 6)
    }

    private func textoDelPlan(_ v: Viaje) -> String {
        let u = v.combustible.unidad
        var s = L("flecha", v.nombreO, v.nombreD) + " (" + Formato.km(v.totalKm) + ")\n"
        if v.plan.paradas.isEmpty { s += L("sin_paradas") + "\n" } else {
            for (i, p) in v.plan.paradas.enumerated() {
                let e = p.j.e
                s += "\(i + 1). \(Formato.titulo(e.rotulo)), \(e.municipio): \(Formato.precio(e.precio)) \(u) · \(p.litros) l · \(Formato.euros(p.coste))\n"
                s += Exportar.google(e.punto) + "\n"
            }
            s += L("total", Formato.euros(v.plan.coste)) + "\n"
        }
        s += Exportar.googleRuta(v.o, v.d, v.plan.paradas.map { $0.j.e.punto }) + "\n"
        return s + L("planificado_con")
    }

    private func gpxDelPlan(_ v: Viaje) -> String {
        let u = v.combustible.unidad
        return Exportar.gpx(L("flecha", v.nombreO, v.nombreD),
                            salida: .init(p: v.o, nombre: L("gpx_salida", v.nombreO)),
                            paradas: v.plan.paradas.enumerated().map { i, p in
                                let e = p.j.e
                                return .init(p: e.punto, nombre: "\(i + 1). \(Formato.titulo(e.rotulo)) \(Formato.precio(e.precio)) \(u)",
                                             desc: "\(Formato.titulo(e.direccion)), \(e.municipio) · \(p.litros) l")
                            },
                            destino: .init(p: v.d, nombre: L("gpx_destino", v.nombreD)),
                            trazado: v.ruta.puntos)
    }
}

/// Archivo GPX para compartir (Google Maps, OsmAnd, el navegador del coche…)
struct ArchivoGPX: Transferable {
    var nombre: String
    var texto: String

    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(exportedContentType: .init(filenameExtension: "gpx") ?? .xml) { a in
            let url = FileManager.default.temporaryDirectory.appendingPathComponent(a.nombre)
            try a.texto.write(to: url, atomically: true, encoding: .utf8)
            return SentTransferredFile(url)
        }
    }
}

private struct TarjetaParada: View {
    var vm: GasVM
    var v: Viaje
    var p: Parada
    var i: Int
    @Environment(\.sup) private var sup

    var body: some View {
        let e = p.j.e
        Tarjeta(seleccionada: vm.seleccion == i, accion: { vm.tocarTarjeta(i, e.punto) }) {
            CabeceraTarjeta(pos: i + 1, destacada: true, nombre: Formato.titulo(e.rotulo).isEmpty ? L("gasolinera") : Formato.titulo(e.rotulo),
                            precio: e.precio, unidad: v.combustible.unidad) {
                Text(L("parada_litros", p.litros, Formato.euros(p.coste))).font(.caption.weight(.semibold))
            }
            let desv = p.j.desv >= 0.3 ? L("te_desvias", Formato.km(p.j.desv)) : ""
            Text(L("km_ruta", Int(p.j.s.rounded())) + desv + " · " + direccion(e)).font(.caption).foregroundStyle(sup.suave).padding(.top, 6)
            HorarioFila(e: e)
            Fluir {
                Pildora(texto: "Apple Maps") { Acciones.abrir(Exportar.apple(e.punto)) }
                Pildora(texto: "Google Maps") { Acciones.abrir(Exportar.google(e.punto)) }
                Pildora(texto: "Waze") { Acciones.abrir(Exportar.waze(e.punto)) }
            }
            .padding(.top, 10)
        }
    }
}

// MARK: - Calculadora

struct ContenidoCalculadora: View {
    @Bindable var vm: GasVM
    var expandir: () -> Void
    @Environment(\.sup) private var sup

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if vm.plegadoCalculo {
                let titulo = vm.modoCalculo == .ruta ? trayecto(vm) : (Formato.leer(vm.kmManual).map(Formato.km) ?? vm.kmManual)
                let partes = [resumenCoche(vm), LP("n_personas", vm.personas, vm.personas), vm.idaYVuelta ? L("calc_ida_vuelta").lowercased() : nil,
                              vm.modoCalculo == .ruta ? textoEvitar(vm.evitar) : nil].compactMap { $0 }
                FormularioPlegado(titulo: titulo, detalle: partes.joined(separator: " · ")) { vm.plegadoCalculo = false; expandir() }
            } else {
                formulario
            }
            VStack(alignment: .leading, spacing: 0) {
                switch vm.estadoCalculo {
                case .inicio: Nota(texto: L("calc_nota"))
                case .cargando(let t): Cargando(texto: t)
                case .aviso(let t, let e): CajaAviso(texto: t, error: e)
                case .listo(let r): ResultadoCalculo(r: r)
                }
            }
            .padding(.top, 14)
        }
    }

    private var formulario: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(L("calc_titulo")).font(Letra.tituloGrande)
            HStack(spacing: 8) {
                Pildora(texto: L("calc_por_ruta"), activa: vm.modoCalculo == .ruta) { vm.modoCalculo = .ruta }
                Pildora(texto: L("calc_por_km"), activa: vm.modoCalculo == .km) { vm.modoCalculo = .km }
            }
            if vm.modoCalculo == .ruta {
                CamposTrayecto(vm: vm, expandir: expandir)
                SelectorEvitar(vm: vm)
            } else {
                CampoTexto(etiqueta: L("calc_km"), valor: $vm.kmManual, ayuda: L("calc_km_ayuda"), error: vm.campoConError == "km", teclado: .decimalPad, alEnfocar: expandir)
            }
            SelectorCoche(vm: vm).padding(.top, 2)
            HStack(alignment: .top, spacing: 10) {
                Selector(etiqueta: L("combustible"), valor: vm.combustibleViaje, opciones: Combustible.deVehiculo, texto: { $0.nombre }, elegir: vm.elegirCombustibleViaje)
                CampoTexto(etiqueta: L("consumo_medio"), valor: $vm.consumo, ayuda: L(vm.combustibleViaje.esElectrico ? "kwh_100" : "litros_100"),
                           error: vm.campoConError == "cons", teclado: .decimalPad, alEnfocar: expandir)
            }
            HStack(alignment: .top, spacing: 10) {
                let elec = vm.combustibleViaje.esElectrico
                CampoTexto(etiqueta: L("calc_precio"), valor: $vm.precioManual,
                           ayuda: L(elec ? "calc_precio_ayuda_kwh" : (vm.modoCalculo == .ruta ? "calc_precio_ayuda_ruta" : "calc_precio_ayuda_km")),
                           error: vm.campoConError == "precio", teclado: .decimalPad, placeholder: elec ? "0,20" : L("calc_precio_auto"), alEnfocar: expandir)
                Selector(etiqueta: L("calc_personas"), valor: vm.personas, opciones: Array(1...9), texto: { "\($0)" }, elegir: { vm.personas = $0 })
            }
            Toggle(L("calc_ida_vuelta"), isOn: $vm.idaYVuelta).tint(Marca.amarillo)
            BotonPrincipal(texto: L("calc_boton")) { ocultarTeclado(); vm.calcular() }.padding(.top, 2)
        }
    }
}

private struct ResultadoCalculo: View {
    var r: CalculoViaje
    @Environment(\.sup) private var sup

    var body: some View {
        let u = r.combustible.unidad, g = r.gasto
        Tarjeta(grosor: 2) {
            Text(r.nombreO.isEmpty ? L("calc_tu_trayecto") : L("flecha", r.nombreO, r.nombreD)).font(Letra.titulo)
            Text([Formato.km(r.kmIda), r.segundos.map(horasTexto), r.idaYVuelta ? L("calc_ida_vuelta_km", Formato.km(g.km)) : nil].compactMap { $0 }.joined(separator: " · "))
                .font(.caption).foregroundStyle(sup.suave)
            if !r.nombreO.isEmpty { NotaEvitar(e: r.evitar, fallo: r.evitarFallo) }
            Text(Formato.euros(g.coste)).font(Letra.barlow(40)).padding(.top, 10)
            Text(r.combustible.esElectrico ? L("calc_kwh", Formato.numMax(g.litros, 1), Formato.precio(r.precio))
                 : L("calc_litros", Formato.numMax(g.litros, 1), r.combustible.enFrase, Formato.precio(r.precio), u)).font(.subheadline)
            HStack(spacing: 10) {
                if r.personas > 1 { Dato(etiqueta: L("calc_por_persona", r.personas), valor: Formato.euros(g.porPersona)) }
                Dato(etiqueta: L("calc_por_km_dato"), valor: Formato.num(g.porKm, 3) + " €")
                Dato(etiqueta: L("calc_cada_100"), valor: Formato.euros(g.porKm * 100))
            }
            .padding(.top, 10)
            if let gm = r.gastoMin, let pm = r.precioMin, r.gasto.coste - gm.coste >= 0.5 {
                Text(L("calc_barata", Formato.precio(pm), u, Formato.euros(gm.coste), Formato.euros(r.gasto.coste - gm.coste)))
                    .font(.subheadline.weight(.semibold)).foregroundStyle(Marca.barato).padding(.top, 10)
            }
            Text(fuente).font(.caption).foregroundStyle(sup.suave).padding(.top, 8)
        }
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Marca.amarillo, lineWidth: 2))
    }

    private var fuente: String {
        switch r.fuente {
        case .ruta: return Formato.horaDe(r.fecha).map { L("calc_fuente_ruta_hora", r.nGasolineras, $0) } ?? L("calc_fuente_ruta", r.nGasolineras)
        case .manual: return L("calc_fuente_manual")
        case .ultimo: return L("calc_fuente_ultimo")
        }
    }
}
