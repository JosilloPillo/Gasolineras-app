import MapKit
import SwiftUI

/// Una etiqueta de precio en el mapa
struct Etiqueta: Identifiable {
    var p: Punto
    var texto: String
    var tercio: Tercio
    var indice: Int
    var id: Int { indice }
}

/// Todo lo que pinta el mapa
struct ContenidoMapa {
    var busqueda: Punto?
    var etiquetas: [Etiqueta] = []
    var ruta: [Punto] = []
    var salida: Punto?
    var destino: Punto?
    var seleccion: Int?
}

/// Texto de la etiqueta: «1,389» o, en un viaje, «1 · 1,389»
func textoEtiqueta(_ precio: Double, parada: Int? = nil) -> String {
    parada.map { "\($0) · " + Formato.precio(precio) } ?? Formato.precio(precio)
}

extension Punto {
    var coord: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}

struct Mapa: View {
    var contenido: ContenidoMapa
    var satelite: Bool
    var encuadre: Int
    @Binding var centrar: Punto?
    var tocarMapa: (Punto) -> Void
    var tocarEtiqueta: (Int) -> Void

    /// España entera al abrir
    @State private var camara: MapCameraPosition = .region(MKCoordinateRegion(
        center: CLLocationCoordinate2D(latitude: 40.2, longitude: -3.6), span: MKCoordinateSpan(latitudeDelta: 9, longitudeDelta: 11)))

    var body: some View {
        MapReader { proxy in
            Map(position: $camara, interactionModes: [.pan, .zoom]) {
                if contenido.ruta.count > 1 {
                    MapPolyline(coordinates: contenido.ruta.map(\.coord)).stroke(Color(hex: 0x2E6BD8), lineWidth: 5)
                }
                if let b = contenido.busqueda {
                    Annotation("", coordinate: b.coord) { punto(Color(hex: 0x2E3170)) }
                }
                if let s = contenido.salida {
                    Annotation("", coordinate: s.coord) { punto(Marca.salida) }
                }
                if let d = contenido.destino {
                    Annotation("", coordinate: d.coord) { punto(Marca.caro) }
                }
                ForEach(contenido.etiquetas) { e in
                    Annotation("", coordinate: e.p.coord, anchor: .bottom) {
                        EtiquetaPrecio(texto: e.texto, tercio: e.tercio, elegida: contenido.seleccion == e.indice)
                            .onTapGesture { tocarEtiqueta(e.indice) }
                    }
                    .annotationTitles(.hidden)
                }
            }
            .mapStyle(satelite ? .hybrid(elevation: .flat) : .standard(pointsOfInterest: .excludingAll))
            .onTapGesture { pos in
                if let c = proxy.convert(pos, from: .local) { tocarMapa(Punto(lat: c.latitude, lng: c.longitude)) }
            }
        }
        .onChange(of: encuadre) { _, _ in encuadrar() }
        .onChange(of: centrar) { _, p in
            guard let p else { return }
            withAnimation(.easeInOut(duration: 0.4)) {
                camara = .camera(MapCamera(centerCoordinate: p.coord, distance: 4000))
            }
            centrar = nil
        }
    }

    private func punto(_ c: Color) -> some View {
        Circle().fill(c).frame(width: 16, height: 16).overlay(Circle().stroke(.white, lineWidth: 3)).shadow(radius: 1)
    }

    /// Encaja en pantalla los resultados (o la ruta)
    private func encuadrar() {
        var pts = contenido.ruta.isEmpty ? contenido.etiquetas.map(\.p) : contenido.ruta
        if let b = contenido.busqueda { pts.append(b) }
        if let s = contenido.salida { pts.append(s) }
        if let d = contenido.destino { pts.append(d) }
        guard let primero = pts.first else { return }
        var mnLat = primero.lat, mxLat = primero.lat, mnLng = primero.lng, mxLng = primero.lng
        for p in pts { mnLat = min(mnLat, p.lat); mxLat = max(mxLat, p.lat); mnLng = min(mnLng, p.lng); mxLng = max(mxLng, p.lng) }
        let dLat = max(0.012, (mxLat - mnLat) * 1.35), dLng = max(0.012, (mxLng - mnLng) * 1.35)
        withAnimation(.easeInOut(duration: 0.5)) {
            camara = .region(MKCoordinateRegion(center: CLLocationCoordinate2D(latitude: (mnLat + mxLat) / 2, longitude: (mnLng + mxLng) / 2),
                                                span: MKCoordinateSpan(latitudeDelta: dLat, longitudeDelta: dLng)))
        }
    }
}

/// Etiqueta redondeada con el precio y un piquito abajo
struct EtiquetaPrecio: View {
    var texto: String
    var tercio: Tercio
    var elegida: Bool

    var body: some View {
        VStack(spacing: -1) {
            Text(texto)
                .font(.system(size: 13, weight: .bold))
                .foregroundStyle(.white)
                .padding(.horizontal, 7).padding(.vertical, 3)
                .background(Marca.tercio(tercio), in: Capsule())
                .overlay(Capsule().stroke(elegida ? Marca.textoSobreAmarillo : .white, lineWidth: elegida ? 2.5 : 1.5))
            Triangulo().fill(elegida ? Marca.textoSobreAmarillo : .white).frame(width: 10, height: 6)
        }
        .shadow(color: .black.opacity(0.25), radius: 1.5, y: 1)
        .zIndex(elegida ? 10 : 0)
    }
}

private struct Triangulo: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY)); p.addLine(to: CGPoint(x: r.midX, y: r.maxY)); p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.closeSubpath()
        return p
    }
}
