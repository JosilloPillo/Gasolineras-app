#!/usr/bin/env python3
"""Solo para las capturas del emulador: el servicio del Ministerio no responde fuera de España, así que se
crea un listado con el mismo formato a partir de gasolineras reales de OpenStreetMap y precios INVENTADOS."""
import json, random, sys, time, urllib.parse, urllib.request, datetime

# Madrid, Barcelona y la A-3 de Madrid a Valencia (a 5 km de la autovía)
A3 = "40.40,-3.68,40.30,-3.44,40.01,-3.00,39.61,-2.28,39.55,-1.92,39.53,-1.60,39.49,-1.10,39.42,-0.79,39.47,-0.38"
Q = f"""[out:json][timeout:90];
(
 nwr["amenity"="fuel"](40.33,-3.80,40.50,-3.60);
 nwr["amenity"="fuel"](41.34,2.10,41.43,2.22);
 nwr["amenity"="fuel"](around:5000,{A3});
);
out center tags;"""
datos = None
for url in ("https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter"):
    for intento in range(2):
        try:
            req = urllib.request.Request(url, data=urllib.parse.urlencode({"data": Q}).encode(),
                                         headers={"User-Agent": "GasolinerasBaratas-capturas (dashcams.es)"})
            datos = json.load(urllib.request.urlopen(req, timeout=120))
            break
        except Exception as e:
            print(url, e)
            time.sleep(10)
    if datos:
        break
if not datos:
    sys.exit("Sin datos de OpenStreetMap")
BARATAS = ("BALLENOIL", "PLENOIL", "PETROPRIX", "LOW COST", "BONAREA", "ALCAMPO", "CARREFOUR")
lista = []
for n in datos["elements"]:
    t = n.get("tags", {})
    if "lat" not in n:
        if "center" not in n:
            continue
        n["lat"], n["lon"] = n["center"]["lat"], n["center"]["lon"]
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
