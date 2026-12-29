import SwiftUI

/// Botón amarillo principal
struct BotonPrincipal: View {
    var texto: String
    var icono: String? = nil
    var accion: () -> Void

    var body: some View {
        Button(action: accion) {
            HStack(spacing: 8) {
                if let icono { Image(systemName: icono) }
                Text(texto).font(Letra.titulo)
            }
            .frame(maxWidth: .infinity, minHeight: 50)
            .foregroundStyle(Marca.textoSobreAmarillo)
            .background(Marca.amarillo, in: RoundedRectangle(cornerRadius: 12))
        }
        .buttonStyle(.plain)
    }
}

/// Botón píldora secundario
struct Pildora: View {
    @Environment(\.sup) private var sup
    var texto: String
    var icono: String? = nil
    var activa = false
    var accion: () -> Void

    var body: some View {
        Button(action: accion) {
            HStack(spacing: 6) {
                if let icono { Image(systemName: icono).font(.footnote) }
                Text(texto).font(.subheadline.weight(.semibold)).lineLimit(1)
            }
            .padding(.horizontal, 14).padding(.vertical, 8)
            .frame(minHeight: 36)
            .foregroundStyle(activa ? sup.sobreActivo : sup.texto)
            .background(activa ? sup.activo : sup.tarjeta, in: Capsule())
            .overlay(Capsule().stroke(activa ? sup.activo : sup.borde, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

/// Etiqueta encima de un campo, con ayuda debajo
struct Etiquetado<C: View>: View {
    @Environment(\.sup) private var sup
    var etiqueta: String
    var ayuda: String? = nil
    @ViewBuilder var contenido: C

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(etiqueta).font(.caption.weight(.semibold)).foregroundStyle(sup.suave)
            contenido
            if let ayuda { Text(ayuda).font(.caption).foregroundStyle(sup.suave) }
        }
    }
}

/// Desplegable: `texto` da el nombre de cada opción
struct Selector<T: Hashable>: View {
    @Environment(\.sup) private var sup
    var etiqueta: String
    var valor: T
    var opciones: [T]
    var texto: (T) -> String
    var elegir: (T) -> Void

    var body: some View {
        Etiquetado(etiqueta: etiqueta) {
            Menu {
                ForEach(opciones, id: \.self) { o in
                    Button { elegir(o) } label: {
                        if o == valor { Label(texto(o), systemImage: "checkmark") } else { Text(texto(o)) }
                    }
                }
            } label: {
                HStack {
                    Text(texto(valor)).lineLimit(1).foregroundStyle(sup.texto)
                    Spacer(minLength: 4)
                    Image(systemName: "chevron.up.chevron.down").font(.caption).foregroundStyle(sup.suave)
                }
                .padding(.horizontal, 12)
                .frame(minHeight: 46)
                .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(sup.borde, lineWidth: 1))
            }
        }
    }
}

struct CampoTexto: View {
    @Environment(\.sup) private var sup
    var etiqueta: String
    @Binding var valor: String
    var ayuda: String? = nil
    var error = false
    var teclado: UIKeyboardType = .default
    var placeholder: String = ""
    var alEnfocar: () -> Void = {}
    @FocusState private var foco: Bool

    var body: some View {
        Etiquetado(etiqueta: etiqueta, ayuda: ayuda) {
            TextField(placeholder, text: $valor)
                .keyboardType(teclado)
                .focused($foco)
                .padding(.horizontal, 12)
                .frame(minHeight: 46)
                .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(error ? Marca.caro : (foco ? sup.detalle : sup.borde), lineWidth: error || foco ? 2 : 1))
                .onChange(of: foco) { _, f in if f { alEnfocar() } }
        }
    }
}

/// Campo de lugar con la lista de sugerencias de CartoCiudad debajo
struct CampoLugarUI: View {
    @Environment(\.sup) private var sup
    var etiqueta: String
    @Bindable var campo: CampoLugar
    var placeholder: String
    var escribir: (String) -> Void
    var elegir: (Lugar) -> Void
    var error = false
    var alBuscar: (() -> Void)? = nil
    var alEnfocar: () -> Void = {}
    @FocusState private var foco: Bool

    var body: some View {
        Etiquetado(etiqueta: etiqueta) {
            VStack(spacing: 4) {
                HStack {
                    TextField(placeholder, text: Binding(get: { campo.texto }, set: { escribir($0) }))
                        .focused($foco)
                        .submitLabel(alBuscar != nil ? .search : .done)
                        .onSubmit { alBuscar?() }
                        .autocorrectionDisabled()
                    if !campo.texto.isEmpty {
                        Button { escribir("") } label: { Image(systemName: "xmark.circle.fill").foregroundStyle(sup.suave) }
                            .accessibilityLabel(L("borrar"))
                    }
                }
                .padding(.horizontal, 12)
                .frame(minHeight: 46)
                .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(error ? Marca.caro : (foco ? sup.detalle : sup.borde), lineWidth: error || foco ? 2 : 1))
                .onChange(of: foco) { _, f in if f { alEnfocar() } }

                if !campo.sugerencias.isEmpty {
                    VStack(spacing: 0) {
                        ForEach(Array(campo.sugerencias.enumerated()), id: \.offset) { i, x in
                            if i > 0 { Divider().background(sup.borde) }
                            Button { foco = false; elegir(x) } label: {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(x.direccion).font(.subheadline.weight(.semibold)).foregroundStyle(sup.texto)
                                    let extra = [nombreTipo(x.tipo), x.municipio != x.direccion ? x.municipio : "", x.provincia].filter { !$0.isEmpty }.joined(separator: " · ")
                                    if !extra.isEmpty { Text(extra).font(.caption).foregroundStyle(sup.suave) }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.horizontal, 12).padding(.vertical, 10)
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 10))
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(sup.borde, lineWidth: 1))
                    .shadow(color: .black.opacity(0.08), radius: 4, y: 2)
                }
            }
        }
    }

    private func nombreTipo(_ t: String) -> String {
        switch t {
        case "municipio": return L("tipo_municipio")
        case "poblacion": return L("tipo_poblacion")
        case "callejero": return L("tipo_calle")
        case "portal": return L("tipo_direccion")
        case "codpost": return L("tipo_cp")
        case "toponimo": return L("tipo_lugar")
        case "carretera": return L("tipo_carretera")
        default: return ""
        }
    }
}

/// Caja de aviso o de error
struct CajaAviso: View {
    @Environment(\.sup) private var sup
    var texto: String
    var error = false

    var body: some View {
        Text(texto).font(.subheadline).foregroundStyle(sup.texto)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background((error ? Marca.caro.opacity(0.10) : Marca.amarillo.opacity(0.16)), in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(error ? Marca.caro.opacity(0.5) : Marca.amarillo, lineWidth: 1))
    }
}

struct Cargando: View {
    @Environment(\.sup) private var sup
    var texto: String

    var body: some View {
        HStack(spacing: 12) {
            ProgressView().tint(sup.detalle)
            Text(texto).font(.subheadline)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 14)
    }
}

struct Nota: View {
    @Environment(\.sup) private var sup
    var texto: String
    var body: some View {
        Text(texto).font(.caption).foregroundStyle(sup.suave).padding(.top, 10).frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Número de posición en un círculo
struct Posicion: View {
    @Environment(\.sup) private var sup
    var n: Int
    var destacada: Bool

    var body: some View {
        Text("\(n)").font(.caption.weight(.bold))
            .foregroundStyle(destacada ? Marca.textoSobreAmarillo : .white)
            .frame(width: 26, height: 26)
            .background(destacada ? Marca.amarillo : sup.cabecera, in: Circle())
    }
}

/// Etiqueta pequeña (horario)
struct Chip: View {
    @Environment(\.sup) private var sup
    var texto: String
    var body: some View {
        Text(texto).font(.caption2).foregroundStyle(sup.texto).lineLimit(2)
            .padding(.horizontal, 8).padding(.vertical, 3)
            .background(sup.chip, in: RoundedRectangle(cornerRadius: 6))
    }
}

/// «Abierta ahora» / «Cerrada ahora» según el horario (nada si no se entiende)
struct ChipAbierta: View {
    var horario: String
    var body: some View {
        if let a = Horario.abiertaAhora(horario) {
            Text(L(a ? "abierta_ahora" : "cerrada_ahora")).font(.caption2.weight(.semibold)).foregroundStyle(.white)
                .padding(.horizontal, 8).padding(.vertical, 3)
                .background(a ? Marca.barato : Marca.caro, in: RoundedRectangle(cornerRadius: 6))
        }
    }
}

/// Tarjeta con borde: amarillo si es la destacada, más grueso si está elegida
struct Tarjeta<C: View>: View {
    @Environment(\.sup) private var sup
    var seleccionada = false
    var destacada = false
    var grosor: CGFloat? = nil
    var accion: (() -> Void)? = nil
    @ViewBuilder var contenido: C

    var body: some View {
        let borde = seleccionada ? sup.detalle : (destacada ? Marca.amarillo : sup.borde)
        let caja = VStack(alignment: .leading, spacing: 0) { contenido }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(sup.tarjeta, in: RoundedRectangle(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(borde, lineWidth: grosor ?? (seleccionada ? 2 : 1)))
            .shadow(color: .black.opacity(seleccionada ? 0.12 : 0), radius: 3, y: 1)
        if let accion {
            Button(action: accion) { caja.contentShape(Rectangle()) }.buttonStyle(.plain)
        } else {
            caja
        }
    }
}

/// Fila que salta de línea cuando no cabe (píldoras, chips)
struct Fluir: Layout {
    var h: CGFloat = 8
    var v: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let ancho = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, fila: CGFloat = 0, maxX: CGFloat = 0
        for s in subviews {
            let t = s.sizeThatFits(.unspecified)
            if x > 0 && x + t.width > ancho { x = 0; y += fila + v; fila = 0 }
            x += t.width + h
            maxX = max(maxX, x - h)
            fila = max(fila, t.height)
        }
        return CGSize(width: proposal.width ?? maxX, height: y + fila)
    }

    func placeSubviews(in b: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = b.minX, y = b.minY, fila: CGFloat = 0
        for s in subviews {
            let t = s.sizeThatFits(.unspecified)
            if x > b.minX && x + t.width > b.maxX { x = b.minX; y += fila + v; fila = 0 }
            s.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(t))
            x += t.width + h
            fila = max(fila, t.height)
        }
    }
}

/// Línea sencilla con la evolución de un precio
struct Grafica: View {
    @Environment(\.sup) private var sup
    var valores: [Double]

    var body: some View {
        Canvas { ctx, size in
            guard valores.count >= 2, let lo = valores.min(), var hi = valores.max() else { return }
            if hi - lo < 0.005 { hi = lo + 0.005 }
            let w = size.width, h = size.height
            for k in 0...2 {
                var l = Path(); l.move(to: CGPoint(x: 0, y: h * CGFloat(k) / 2)); l.addLine(to: CGPoint(x: w, y: h * CGFloat(k) / 2))
                ctx.stroke(l, with: .color(sup.borde), lineWidth: 0.5)
            }
            let pts = valores.enumerated().map { i, v in CGPoint(x: w * CGFloat(i) / CGFloat(valores.count - 1), y: h - CGFloat((v - lo) / (hi - lo)) * h) }
            var p = Path(); p.addLines(pts)
            ctx.stroke(p, with: .color(sup.detalle), style: StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round))
            if let u = pts.last { ctx.fill(Path(ellipseIn: CGRect(x: u.x - 4.5, y: u.y - 4.5, width: 9, height: 9)), with: .color(Marca.amarillo)) }
        }
    }
}

/// Dato con su etiqueta encima
struct Dato: View {
    @Environment(\.sup) private var sup
    var etiqueta: String
    var valor: String
    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(etiqueta).font(.caption2).foregroundStyle(sup.suave)
            Text(valor).font(Letra.titulo)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Título de sección de una pantalla de lista
struct Seccion: View {
    var texto: String
    var body: some View { Text(texto).font(Letra.titulo).padding(.top, 20).padding(.bottom, 8).frame(maxWidth: .infinity, alignment: .leading) }
}
