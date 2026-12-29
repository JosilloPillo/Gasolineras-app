#!/usr/bin/env python3
"""Genera los textos de la app de iPhone a partir de los de Android (tools/textos.py, en la raíz del repositorio).

Escribe Gasolineras/Resources/<idioma>.lproj/Localizable.strings e InfoPlist.strings (es, ca, eu, gl).
Lo que en iPhone tiene que decir otra cosa (App Store en vez de Google Play, mapas de Apple…) va en IOS, abajo.
Uso: python3 ios/tools/textos_ios.py   (lo ejecuta también GitHub Actions antes de compilar)

Formatos: los %1$s de Android pasan a %1$@ (texto en Swift). Los plurales salen como «clave.one» y «clave.other»
y las listas como «clave.0», «clave.1»…
"""
import importlib.util
import os
import re

AQUI = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("textos", os.path.join(AQUI, "..", "..", "tools", "textos.py"))
textos = importlib.util.module_from_spec(spec)
spec.loader.exec_module(textos)

IDIOMAS = ["es", "ca", "eu", "gl"]

# Textos propios de iPhone (sustituyen o se añaden a los de Android): clave: (es, ca, eu, gl)
IOS = {
    "promo_app_boton": ("Ver en el App Store", "Veure a l'App Store", "Ikusi App Storen", "Ver na App Store"),
    "nota_cerca": (
        "También puedes tocar el mapa. Tu ubicación no sale del iPhone: solo pedimos los precios de tu provincia y las distancias se calculan aquí.",
        "També pots tocar el mapa. La teva ubicació no surt de l'iPhone: només demanem els preus de la teva província i les distàncies es calculen aquí.",
        "Mapa ere uki dezakezu. Zure kokapena ez da iPhonetik ateratzen: zure probintziako prezioak bakarrik eskatzen ditugu, eta distantziak hemen kalkulatzen dira.",
        "Tamén podes tocar o mapa. A túa localización non sae do iPhone: só pedimos os prezos da túa provincia e as distancias calcúlanse aquí."),
    "acerca_texto": (
        "Las gasolineras más baratas cerca de ti y dónde repostar en un viaje, con los precios oficiales del Ministerio para la Transición Ecológica, que se actualizan cada media hora. Mapas de Apple, buscador de CartoCiudad (IGN) y rutas de OSRM y Valhalla (OpenStreetMap). Gratis. Hecha por Dashcams España.",
        "Les benzineres més barates a prop teu i on repostar en un viatge, amb els preus oficials del Ministeri per a la Transició Ecològica, que s'actualitzen cada mitja hora. Mapes d'Apple, cercador de CartoCiudad (IGN) i rutes d'OSRM i Valhalla (OpenStreetMap). Gratis. Feta per Dashcams España.",
        "Zure inguruko gasolindegi merkeenak eta bidaia batean non erregaia hartu, Trantsizio Ekologikorako Ministerioaren prezio ofizialekin, ordu erdiro eguneratzen direnak. Appleren mapak, CartoCiudad (IGN) bilatzailea eta OSRM eta Valhallaren ibilbideak (OpenStreetMap). Doan. Dashcams Españak egina.",
        "As gasolineiras máis baratas preto de ti e onde repostar nunha viaxe, cos prezos oficiais do Ministerio para a Transición Ecolóxica, que se actualizan cada media hora. Mapas de Apple, buscador de CartoCiudad (IGN) e rutas de OSRM e Valhalla (OpenStreetMap). Gratis. Feita por Dashcams España."),
    "acerca_privacidad": (
        "Sin cuentas. Para saber la provincia, CartoCiudad (IGN) recibe el punto de búsqueda y algunos puntos alrededor; dashcams.es recibe la provincia y el combustible para darte los precios oficiales del Ministerio y la tendencia común (no guarda nada de quien pregunta); OSRM o Valhalla reciben la salida y el destino al planificar un viaje, y OpenStreetMap la zona al buscar puntos de recarga. Solo se guardan en el iPhone tus vehículos, repostajes y preferencias.",
        "Sense comptes. Per saber la província, CartoCiudad (IGN) rep el punt de cerca i alguns punts al voltant; dashcams.es rep la província i el combustible per donar-te els preus oficials del Ministeri i la tendència comuna (no desa res de qui pregunta); OSRM o Valhalla reben la sortida i la destinació quan planifiques un viatge, i OpenStreetMap la zona quan busques punts de recàrrega. Només es desen a l'iPhone els teus vehicles, repostatges i preferències.",
        "Konturik gabe. Probintzia jakiteko, CartoCiudad-ek (IGN) bilaketa-puntua eta inguruko puntu batzuk jasotzen ditu; dashcams.es-ek probintzia eta erregaia jasotzen ditu Ministerioaren prezio ofizialak eta joera komuna emateko (ez du galdetzen duenaren ezer gordetzen); OSRM-k edo Valhalla-k irteera eta helmuga jasotzen dituzte bidaia bat planifikatzean, eta OpenStreetMap-ek eremua karga-puntuak bilatzean. Zure ibilgailuak, hornikuntzak eta hobespenak bakarrik gordetzen dira iPhonean.",
        "Sen contas. Para saber a provincia, CartoCiudad (IGN) recibe o punto de busca e algúns puntos arredor; dashcams.es recibe a provincia e o combustible para darche os prezos oficiais do Ministerio e a tendencia común (non garda nada de quen pregunta); OSRM ou Valhalla reciben a saída e o destino ao planificar unha viaxe, e OpenStreetMap a zona ao buscar puntos de recarga. Só se gardan no iPhone os teus vehículos, repostaxes e preferencias."),
    "ajustes_idioma_texto": (
        "La app está en castellano, catalán, euskera y gallego, y usa el idioma del iPhone. Puedes cambiarlo solo para esta app en Ajustes del iPhone.",
        "L'app està en castellà, català, basc i gallec, i fa servir l'idioma de l'iPhone. Pots canviar-lo només per a aquesta app a Configuració de l'iPhone.",
        "Aplikazioa gaztelaniaz, katalanez, euskaraz eta galegoz dago, eta iPhonearen hizkuntza erabiltzen du. Aplikazio honetarako bakarrik alda dezakezu iPhonearen Ezarpenetan.",
        "A app está en castelán, catalán, éuscaro e galego, e usa o idioma do iPhone. Podes cambialo só para esta app en Axustes do iPhone."),
    "tema_sistema": ("Como el iPhone", "Com l'iPhone", "iPhonea bezala", "Coma o iPhone"),
    "abrir_ajustes": ("Abrir Ajustes", "Obrir Configuració", "Ireki Ezarpenak", "Abrir Axustes"),
    "ubic_denegada": (
        "No tenemos permiso para usar tu ubicación. Puedes dárnoslo en Ajustes del iPhone, o buscar un lugar o tocar el mapa.",
        "No tenim permís per fer servir la teva ubicació. Ens el pots donar a Configuració de l'iPhone, o cercar un lloc o tocar el mapa.",
        "Ez dugu zure kokapena erabiltzeko baimenik. iPhonearen Ezarpenetan eman diezagukezu, edo leku bat bilatu edo mapa ukitu.",
        "Non temos permiso para usar a túa localización. Podes darnolo en Axustes do iPhone, ou buscar un lugar ou tocar o mapa."),
    "ubic_apagada": (
        "La localización del iPhone está apagada. Actívala en Ajustes › Privacidad › Localización, o busca un lugar.",
        "La localització de l'iPhone està desactivada. Activa-la a Configuració › Privadesa › Localització, o cerca un lloc.",
        "iPhonearen kokapena itzalita dago. Aktibatu Ezarpenak › Pribatutasuna › Kokapena atalean, edo bilatu leku bat.",
        "A localización do iPhone está apagada. Actívaa en Axustes › Privacidade › Localización, ou busca un lugar."),
    "fuera_espana_ejemplo": (
        "Parece que no estás en España, y aquí solo hay gasolineras españolas. Busca un lugar o mira un ejemplo:",
        "Sembla que no ets a Espanya, i aquí només hi ha benzineres espanyoles. Cerca un lloc o mira un exemple:",
        "Badirudi ez zaudela Espainian, eta hemen Espainiako gasolindegiak bakarrik daude. Bilatu leku bat edo ikusi adibide bat:",
        "Parece que non estás en España, e aquí só hai gasolineiras españolas. Busca un lugar ou mira un exemplo:"),
    "ejemplo_madrid": ("Ver Madrid", "Veure Madrid", "Ikusi Madril", "Ver Madrid"),
}

# Lo que en iPhone no existe (avisos en segundo plano, widget, Android Auto): no se genera
FUERA = re.compile(r"^(aviso_|avisos_|nuevo_aviso|widget_|auto_|cambiar_idioma$)")


def swift(s: str) -> str:
    """Formato de Android → formato de Swift/Foundation, y escapado para .strings"""
    s = re.sub(r"%(\d+)\$s", r"%\1$@", s)
    s = s.replace("%s", "%@")
    s = s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n")
    return s


def main():
    base = os.path.join(AQUI, "..", "Gasolineras", "Resources")
    for i, idioma in enumerate(IDIOMAS):
        filas = ["/* Generado con ios/tools/textos_ios.py a partir de tools/textos.py: no se edita a mano */"]
        claves = dict(textos.T)
        claves.update(IOS)
        for k, v in claves.items():
            if FUERA.match(k) and k not in IOS:
                continue
            filas.append(f'"{k}" = "{swift(v[i] if k not in textos.NO_TRADUCIR else v[0])}";')
        for k, q in textos.P.items():
            for cant, v in q.items():
                filas.append(f'"{k}.{cant}" = "{swift(v[i])}";')
        for k, lista in textos.A.items():
            for n, v in enumerate(lista):
                filas.append(f'"{k}.{n}" = "{swift(v[i])}";')
        d = os.path.join(base, f"{idioma}.lproj")
        os.makedirs(d, exist_ok=True)
        with open(os.path.join(d, "Localizable.strings"), "w", encoding="utf-8") as f:
            f.write("\n".join(filas) + "\n")
        ubic = UBICACION[i]
        with open(os.path.join(d, "InfoPlist.strings"), "w", encoding="utf-8") as f:
            f.write(f'"CFBundleDisplayName" = "{swift(textos.T["titulo_1"][i])}";\n')
            f.write(f'"NSLocationWhenInUseUsageDescription" = "{swift(ubic)}";\n')


UBICACION = (
    "Para buscar las gasolineras más baratas cerca de ti. Tu ubicación no se guarda ni se envía al Ministerio.",
    "Per cercar les benzineres més barates a prop teu. La teva ubicació no es desa ni s'envia al Ministeri.",
    "Zure inguruko gasolindegi merkeenak bilatzeko. Zure kokapena ez da gordetzen eta ez zaio Ministerioari bidaltzen.",
    "Para buscar as gasolineiras máis baratas preto de ti. A túa localización non se garda nin se envía ao Ministerio.",
)

if __name__ == "__main__":
    main()
