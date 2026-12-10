#!/usr/bin/env python3
"""Solo para las capturas del emulador: el servicio del Ministerio no responde fuera de España, así que se
crea un listado con el mismo formato a partir de gasolineras reales de OpenStreetMap y precios INVENTADOS."""
import json, random, sys, urllib.parse, urllib.request, datetime

Q = """[out:json][timeout:120];
(
 node["amenity"="fuel"](40.30,-3.85,40.52,-3.55);
 node["amenity"="fuel"](39.40,-3.75,40.40,-0.30);
 node["amenity"="fuel"](41.33,2.08,41.45,2.23);
);
out body;"""
req = urllib.request.Request("https://overpass-api.de/api/interpreter", data=urllib.parse.urlencode({"data": Q}).encode(),
                             headers={"User-Agent": "GasolinerasBaratas-capturas"})
datos = json.load(urllib.request.urlopen(req, timeout=180))
BARATAS = ("BALLENOIL", "PLENOIL", "PETROPRIX", "LOW COST", "BONAREA", "ALCAMPO", "CARREFOUR")
lista = []
for n in datos["elements"]:
    t = n.get("tags", {})
    rot = (t.get("brand") or t.get("name") or "Gasolinera").upper()
    r = random.Random(n["id"])
    base = 1.43 + r.random() * 0.20
    if any(b in rot for b in BARATAS):
        base -= 0.10
    def p(x): return f"{x:.3f}".replace(".", ",")
    calle = (t.get("addr:street", "") + (" " + t["addr:housenumber"] if t.get("addr:housenumber") else "")).strip()
    lista.append({
        "IDEESS": str(n["id"]),
        "Latitud": f"{n['lat']:.6f}".replace(".", ","),
        "Longitud (WGS84)": f"{n['lon']:.6f}".replace(".", ","),
        "Rótulo": rot,
        "Dirección": (calle or t.get("addr:place", "") or "CARRETERA").upper(),
        "Municipio": t.get("addr:city", "") or t.get("addr:municipality", "") or "",
        "Horario": "L-D: 24H" if t.get("opening_hours") == "24/7" or r.random() < 0.3 else "L-D: 06:00-22:00",
        "Tipo Venta": "R" if r.random() < 0.04 else "P",
        "PrecioProducto": p(base),
    })
ahora = datetime.datetime.now()
json.dump({"Fecha": ahora.strftime("%d/%m/%Y %H:%M:%S"), "ListaEESSPrecio": lista}, open(sys.argv[1], "w"), ensure_ascii=False)
print(len(lista), "gasolineras de ejemplo")
