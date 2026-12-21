# Gasolineras baratas — la app

La app Android de [dashcams.es/gasolineras-baratas](https://dashcams.es/gasolineras-baratas): las gasolineras más
baratas cerca de ti y dónde repostar en un viaje, con los precios oficiales del Ministerio. Gratis, sin anuncios,
sin cuentas y sin servidor propio: todo se calcula en el móvil.

## Qué hace (versión 0.6)

- **Gasolineras**: las más baratas cerca (8 combustibles, 3 a 50 km), filtros (abiertas ahora, low cost, marcas,
  sin las de clientes), media de la provincia y de España, tendencia semanal común (histórico en dashcams.es/gasolineras-api.php) con gráfica, favoritas con su
  precio de hoy y ficha de cada gasolinera con todos sus combustibles, horario e histórico.
- **Viaje**: planificador de paradas con evitar peajes, autopistas o ferris (Valhalla) y exportación a Google Maps,
  Apple Maps, Waze y GPX.
- **Calculadora**: gasto de un trayecto (o por km), ida y vuelta, por persona, con el precio medio de la ruta.
- **Mis vehículos** (coche, moto, furgoneta, camión o eléctrico) y **repostajes**: consumo real, gasto por mes y €/km.
- **Avisos de precio** en segundo plano (WorkManager, sin servidor) y **widget** de la pantalla de inicio.
- **Eléctricos**: puntos de recarga de OpenStreetMap; consumo en kWh en la calculadora.
- **Android Auto**: desactivado desde la 1.0.1 (Google lo rechazó: la lista salía vacía fuera de España y pedía abrir la app
  en el móvil). El código sigue en `auto/` para una versión futura.
- **Sin conexión**: si no hay red, usa la última copia de los precios (hasta 3 días) y lo avisa.
- Castellano, catalán, euskera y gallego; tema claro, oscuro o el del móvil.

## Cómo conseguir el APK

Cada vez que se sube código a `main`, GitHub lo prueba y lo compila solo:

1. En **Releases** (a la derecha) abre la versión más reciente y descarga el `.apk` desde el móvil.
2. Ábrelo e instálalo (Android pedirá permitir «instalar apps de fuentes desconocidas» para el navegador).
3. Las versiones nuevas se instalan encima.

**Última versión siempre en:** https://github.com/JosilloPillo/Gasolineras-app/releases/latest/download/GasolinerasBaratas.apk

Si una compilación falla, aparece en rojo en la pestaña **Actions**, con un resumen de los errores.

## Para Google Play

- La versión firmada (`.aab`) se genera sola cuando estén los secretos `FIRMA_KEYSTORE_BASE64`, `FIRMA_PASSWORD` y
  `FIRMA_ALIAS` en Settings › Secrets and variables › Actions (una clave de subida nueva para esta app).
- Icono de 512 px para la ficha: `marca/icono-google-play-512.png`.
- Seguridad de los datos: ubicación aproximada, usada en el dispositivo y enviada a un tercero (CartoCiudad, IGN) para
  saber la provincia; no se comparte con fines publicitarios; no se recogen otros datos.

## Estructura

- `datos/`: llamadas al Ministerio, CartoCiudad y OSRM, ubicación y ajustes.
- `logica/`: búsqueda cercana, planificador, formatos y exportaciones (probados en `app/src/test`).
- `ui/`: pantallas en Jetpack Compose y mapa con osmdroid.
- Textos en cuatro idiomas: se editan en `tools/textos.py` y se generan con `python3 tools/textos.py`.

Tipografías Barlow Condensed y Public Sans con licencia OFL (ver `OFL-*.txt`).
