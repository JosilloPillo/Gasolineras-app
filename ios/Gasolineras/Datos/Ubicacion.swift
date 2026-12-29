import CoreLocation
import Foundation

enum ResUbicacion: Equatable {
    case ok(Punto)
    case denegada
    case apagada
    case fallo
}

/// Ubicación aproximada, solo cuando el usuario pulsa el botón. No se guarda ni sale del iPhone salvo a CartoCiudad.
@MainActor
final class Ubicacion: NSObject, CLLocationManagerDelegate {
    static let compartida = Ubicacion()
    private let lm = CLLocationManager()
    private var esperandoPermiso: CheckedContinuation<Void, Never>?
    private var esperandoPunto: CheckedContinuation<ResUbicacion, Never>?

    override init() {
        super.init()
        lm.delegate = self
        lm.desiredAccuracy = kCLLocationAccuracyHundredMeters
    }

    func leer() async -> ResUbicacion {
        guard CLLocationManager.locationServicesEnabled() else { return .apagada }
        if lm.authorizationStatus == .notDetermined {
            await withCheckedContinuation { c in
                esperandoPermiso = c
                lm.requestWhenInUseAuthorization()
            }
        }
        switch lm.authorizationStatus {
        case .denied, .restricted: return .denegada
        case .notDetermined: return .denegada
        default: break
        }
        // Si hay una posición reciente, no hace falta esperar
        if let l = lm.location, -l.timestamp.timeIntervalSinceNow < 120 {
            return .ok(Punto(lat: l.coordinate.latitude, lng: l.coordinate.longitude))
        }
        return await withCheckedContinuation { c in
            esperandoPunto?.resume(returning: .fallo)
            esperandoPunto = c
            lm.requestLocation()
            Task { [weak self] in
                try? await Task.sleep(nanoseconds: 20_000_000_000)
                self?.terminar(.fallo)
            }
        }
    }

    private func terminar(_ r: ResUbicacion) {
        esperandoPunto?.resume(returning: r)
        esperandoPunto = nil
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        Task { @MainActor in
            if manager.authorizationStatus != .notDetermined {
                self.esperandoPermiso?.resume()
                self.esperandoPermiso = nil
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let l = locations.last else { return }
        let p = Punto(lat: l.coordinate.latitude, lng: l.coordinate.longitude)
        Task { @MainActor in self.terminar(.ok(p)) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        let denegada = (error as? CLError)?.code == .denied
        Task { @MainActor in self.terminar(denegada ? .denegada : .fallo) }
    }
}
