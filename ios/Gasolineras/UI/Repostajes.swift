import SwiftUI

/// Mis repostajes: consumo real, gasto por mes y la lista
struct PantallaRepostajes: View {
    @Bindable var vm: GasVM
    @Environment(\.sup) private var sup
    @State private var borrando: Repostaje?

    var body: some View {
        let v = vm.cocheActivo
        let lista = vm.repostajesDe(v)
        let res = Consumo.resumen(lista)
        VStack(spacing: 0) {
            BarraTitulo(titulo: L("mis_repostajes")) { vm.repostajesAbiertos = false }
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    SelectorCoche(vm: vm)
                    if let v {
                        BotonPrincipal(texto: L("anadir_repostaje"), icono: "plus") { vm.nuevoRepostaje() }.padding(.top, 12)
                        if lista.isEmpty {
                            Nota(texto: L("repostajes_vacio"))
                        } else {
                            resumen(v, res)
                            if res.porMes.count >= 2 {
                                Text(L("gasto_por_mes")).font(Letra.titulo).padding(.top, 16).padding(.bottom, 8)
                                Barras(meses: Array(res.porMes.suffix(6)))
                            }
                            Text(L("repostajes_lista", lista.count)).font(Letra.titulo).padding(.top, 16).padding(.bottom, 4)
                            ForEach(lista) { r in fila(r, v).padding(.vertical, 4) }
                        }
                    } else {
                        CajaAviso(texto: L("repostajes_sin_vehiculo")).padding(.top, 12)
                    }
                }
                .padding(.horizontal, 16).padding(.top, 12).padding(.bottom, 60)
            }
        }
        .foregroundStyle(sup.texto)
        .background(sup.fondo.ignoresSafeArea())
        .sheet(item: $vm.editandoRepostaje) { r in
            EditorRepostaje(inicial: r, precioSugerido: vm.precioRepostaje, unidad: vm.cocheActivo?.combustible.unidad ?? "€/l", guardar: vm.guardarRepostaje)
                .environment(\.sup, sup)
        }
        .sheet(item: $vm.editandoCoche) { c in EditorCoche(inicial: c, guardar: vm.guardarCoche).environment(\.sup, sup) }
        .alert(L("borrar_repostaje"), isPresented: Binding(get: { borrando != nil }, set: { if !$0 { borrando = nil } })) {
            Button(L("borrar"), role: .destructive) { if let r = borrando { vm.borrarRepostaje(r) }; borrando = nil }
            Button(L("cancelar"), role: .cancel) { borrando = nil }
        } message: {
            Text(borrando.map { Formato.fechaCorta($0.fecha) + " · " + Formato.euros($0.euros) } ?? "")
        }
    }

    private func resumen(_ v: CocheGuardado, _ res: Resumen) -> some View {
        Tarjeta(grosor: 2) {
            HStack(spacing: 10) {
                Dato(etiqueta: L("consumo_real"), valor: res.consumoReal.map { L("coche_consumo", Formato.numMax($0, 1)) } ?? "–")
                Dato(etiqueta: L("precio_medio_pagado"), valor: res.precioMedio.map { Formato.precio($0) + " " + v.combustible.unidad } ?? "–")
            }
            HStack(spacing: 10) {
                let mesActual = Consumo.mes(Int64(Date().timeIntervalSince1970 * 1000))
                Dato(etiqueta: L("este_mes"), valor: Formato.euros(res.porMes.last.flatMap { $0.0 == mesActual ? $0.1 : nil } ?? 0))
                Dato(etiqueta: L("calc_por_km_dato"), valor: res.eurosKm.map { Formato.num($0, 3) + " €" } ?? "–")
            }
            .padding(.top, 8)
            if let real = res.consumoReal {
                if abs(real - v.consumo) >= 0.2 {
                    Text(L("consumo_real_vs", Formato.numMax(real, 1), Formato.numMax(v.consumo, 2))).font(.caption).padding(.top, 8)
                    Pildora(texto: L("usar_consumo_real", Formato.numMax(real, 1)), activa: true) { vm.usarConsumoReal(v, real) }.padding(.top, 6)
                }
            } else {
                Text(L("consumo_real_falta")).font(.caption).foregroundStyle(sup.suave).padding(.top, 8)
            }
        }
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Marca.amarillo, lineWidth: 2))
        .padding(.top, 14)
    }

    private func fila(_ r: Repostaje, _ v: CocheGuardado) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "fuelpump.fill").foregroundStyle(sup.detalle)
            VStack(alignment: .leading, spacing: 2) {
                Text(Formato.fechaCorta(r.fecha) + " · " + Formato.euros(r.euros)).font(Letra.tituloPeque)
                Text([Formato.numMax(r.litros, 2) + " l", r.litros > 0 ? Formato.precio(r.euros / r.litros) + " " + v.combustible.unidad : nil,
                      r.km.map { Formato.numMax($0, 0) + " km" }, r.lleno ? L("lleno").lowercased() : nil, r.gasolinera.isEmpty ? nil : r.gasolinera]
                    .compactMap { $0 }.joined(separator: " · ")).font(.caption).foregroundStyle(sup.suave)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Button { vm.editandoRepostaje = r } label: { Image(systemName: "pencil").frame(width: 36, height: 36) }.accessibilityLabel(L("editar"))
            Button { borrando = r } label: { Image(systemName: "trash").frame(width: 36, height: 36) }.accessibilityLabel(L("borrar"))
        }
        .buttonStyle(.plain)
        .padding(.leading, 14).padding(.vertical, 8).padding(.trailing, 4)
        .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(sup.borde, lineWidth: 1))
    }
}

/// Barras del gasto por mes
private struct Barras: View {
    @Environment(\.sup) private var sup
    var meses: [(Int, Double)]

    var body: some View {
        let max = Swift.max(1, meses.map(\.1).max() ?? 1)
        let actual = Consumo.mes(Int64(Date().timeIntervalSince1970 * 1000))
        HStack(alignment: .bottom, spacing: 8) {
            ForEach(meses, id: \.0) { m, e in
                VStack(spacing: 2) {
                    Text(Formato.num(e, 0) + " €").font(.caption2).foregroundStyle(sup.suave)
                    RoundedRectangle(cornerRadius: 4).fill(m == actual ? Marca.amarillo : sup.detalle)
                        .frame(height: Swift.max(4, 90 * e / max)).padding(.horizontal, 6)
                    Text(LA("meses_corto", m % 100 - 1)).font(.caption2)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .frame(height: 130, alignment: .bottom)
    }
}

/// Ventana para añadir o editar un repostaje
struct EditorRepostaje: View {
    var inicial: Repostaje
    var precioSugerido: Double?
    var unidad: String
    var guardar: (Repostaje) -> Void
    @Environment(\.dismiss) private var cerrar
    @Environment(\.sup) private var sup
    @State private var fecha = Date()
    @State private var litros = ""
    @State private var euros = ""
    @State private var precio = ""
    @State private var km = ""
    @State private var lleno = true
    @State private var gasolinera = ""
    @State private var error: String?

    private func f(_ d: Double?, _ dec: Int) -> String {
        guard let d, d > 0 else { return "" }
        return Formato.numMax(d, dec).replacingOccurrences(of: ".", with: "")
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .top, spacing: 10) {
                        Etiquetado(etiqueta: L("rep_fecha")) {
                            DatePicker("", selection: $fecha, in: ...Date(), displayedComponents: .date).labelsHidden()
                                .environment(\.timeZone, Formato.madrid)
                                .frame(minHeight: 46)
                        }
                        CampoTexto(etiqueta: L("rep_km"), valor: $km, ayuda: L("rep_km_ayuda"), teclado: .numberPad)
                    }
                    HStack(alignment: .top, spacing: 10) {
                        CampoTexto(etiqueta: L("rep_litros"), valor: $litros, teclado: .decimalPad)
                            .onChange(of: litros) { _, t in if let l = Formato.leer(t), let p = Formato.leer(precio) { euros = Formato.num(l * p, 2).replacingOccurrences(of: ".", with: "") } }
                        CampoTexto(etiqueta: L("rep_precio", unidad), valor: $precio, teclado: .decimalPad)
                            .onChange(of: precio) { _, t in if let l = Formato.leer(litros), let p = Formato.leer(t) { euros = Formato.num(l * p, 2).replacingOccurrences(of: ".", with: "") } }
                    }
                    CampoTexto(etiqueta: L("rep_euros"), valor: $euros, teclado: .decimalPad)
                    Toggle(L("rep_lleno"), isOn: $lleno).tint(Marca.amarillo)
                    Text(L("rep_lleno_ayuda")).font(.caption).foregroundStyle(sup.suave)
                    CampoTexto(etiqueta: L("rep_gasolinera"), valor: $gasolinera)
                    if let error { CajaAviso(texto: error, error: true) }
                }
                .padding(16)
            }
            .background(sup.fondo)
            .foregroundStyle(sup.texto)
            .navigationTitle(L(inicial.litros > 0 ? "editar_repostaje" : "anadir_repostaje"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(L("cancelar")) { cerrar() } }
                ToolbarItem(placement: .confirmationAction) { Button(L("guardar")) { aceptar() }.bold() }
            }
        }
        .onAppear {
            fecha = Date(timeIntervalSince1970: Double(inicial.fecha) / 1000)
            litros = f(inicial.litros, 2)
            precio = inicial.litros > 0 ? f(inicial.euros / inicial.litros, 3) : f(precioSugerido, 3)
            euros = f(inicial.euros, 2)
            km = f(inicial.km, 0)
            lleno = inicial.lleno
            gasolinera = inicial.gasolinera
        }
    }

    private func aceptar() {
        guard let l = Formato.leer(litros), l > 0, l <= 1000 else { error = L("err_rep_litros"); return }
        guard let e = Formato.leer(euros), e > 0, e <= 5000 else { error = L("err_rep_euros"); return }
        var r = inicial
        // A mediodía, hora de España, como en Android
        var c = Formato.calMadrid.dateComponents([.year, .month, .day], from: fecha)
        c.hour = 12
        r.fecha = Int64((Formato.calMadrid.date(from: c) ?? fecha).timeIntervalSince1970 * 1000)
        r.litros = l; r.euros = e; r.km = Double(km.filter(\.isNumber)); r.lleno = lleno
        r.gasolinera = gasolinera.trimmingCharacters(in: .whitespaces)
        guardar(r)
        cerrar()
    }
}
