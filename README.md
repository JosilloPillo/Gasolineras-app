# Gasolineras baratas — la app

La app Android de [dashcams.es/gasolineras-baratas](https://dashcams.es/gasolineras-baratas): las gasolineras más
baratas cerca de ti y dónde repostar en un viaje, con los precios oficiales del Ministerio. Gratis, sin anuncios,
sin cuentas y sin servidor propio: todo se calcula en el móvil.

## Qué hace (versión 0.1)

- **Cerca de mí**: eliges combustible (8, los mismos que la web) y distancia (3 a 50 km), y buscas con «Buscar cerca
  de mí», con el buscador de pueblos y direcciones (CartoCiudad) o tocando el mapa. Lista de la más barata a la más
  cara, de 15 en 15, ordenable por precio o distancia, con la diferencia con la media en céntimos y las de venta
  restringida al final. En el mapa, etiquetas de precio verdes, naranjas y rojas por tercios.
- **Planificar un viaje**: salida (o «Salir desde mi ubicación»), destino, combustible, consumo, depósito, lo que
  llevas, con cuánto quieres llegar y cuánto te desvías. El planificador es el mismo de la web (programación dinámica,
  1,50 € por parada, mínimo 5 litros, margen de seguridad del 8 %).
- Exporta la ruta a **Google Maps** (entera, con las paradas), **Apple Maps** y **Waze** (primera parada), comparte el
  **GPX** (OsmAnd, Garmin…) y comparte el plan como texto.
- Mapa del IGN y vista **satélite** (PNOA), con la atribución obligatoria.
- Abre los enlaces de la web (`dashcams.es/gasolineras-baratas?lat=…&lng=…&c=…&km=…`) con la misma búsqueda.
- En castellano, catalán, euskera y gallego (en Android 13 o superior se puede elegir el idioma de la app en Ajustes).
- Modo oscuro automático.

La ubicación es solo la aproximada y solo se pide al pulsar el botón. Lo único que se guarda (en el móvil) son los
datos del coche, el último combustible y la distancia.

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
