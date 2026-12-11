#!/usr/bin/env python3
"""Genera app/src/main/res/values*/strings.xml a partir de esta tabla (castellano, catalán, euskera, gallego).
Para cambiar un texto, edítalo aquí y ejecuta: python3 tools/textos.py"""
import os

# clave: (es, ca, eu, gl)
T = {
    "app_name": ("Gasolineras baratas", "Benzineres barates", "Gasolindegi merkeak", "Gasolineiras baratas"),
    "titulo_1": ("Gasolineras", "Benzineres", "Gasolindegi", "Gasolineiras"),
    "titulo_2": ("baratas", "barates", "merkeak", "baratas"),
    "combustible": ("Combustible", "Combustible", "Erregaia", "Combustible"),
    "distancia": ("Distancia", "Distància", "Distantzia", "Distancia"),
    "hasta_km": ("Hasta %1$d km", "Fins a %1$d km", "%1$d km arte", "Ata %1$d km"),
    "buscar_cerca": ("Buscar cerca de mí", "Cercar a prop meu", "Bilatu nire inguruan", "Buscar preto de min"),
    "busca_lugar": ("O busca un pueblo, ciudad o dirección", "O cerca un poble, ciutat o adreça",
                    "Edo bilatu herri, hiri edo helbide bat", "Ou busca unha vila, cidade ou enderezo"),
    "ejemplo_lugar": ("Por ejemplo: Aranda de Duero", "Per exemple: Aranda de Duero", "Adibidez: Aranda de Duero",
                      "Por exemplo: Aranda de Duero"),
    "borrar": ("Borrar", "Esborrar", "Ezabatu", "Borrar"),
    "nota_cerca": (
        "También puedes tocar el mapa. El Ministerio no recibe tu ubicación: solo le pedimos los precios de tu provincia y las distancias se calculan en el móvil.",
        "També pots tocar el mapa. El Ministeri no rep la teva ubicació: només li demanem els preus de la teva província i les distàncies es calculen al mòbil.",
        "Mapa ere uki dezakezu. Ministerioak ez du zure kokapena jasotzen: zure probintziako prezioak bakarrik eskatzen dizkiogu, eta distantziak mugikorrean kalkulatzen dira.",
        "Tamén podes tocar o mapa. O Ministerio non recibe a túa localización: só lle pedimos os prezos da túa provincia e as distancias calcúlanse no móbil."),
    "inicio_cerca": (
        "Pulsa «Buscar cerca de mí», busca un lugar o toca el mapa para ver las gasolineras más baratas de la zona.",
        "Prem «Cercar a prop meu», cerca un lloc o toca el mapa per veure les benzineres més barates de la zona.",
        "Sakatu «Bilatu nire inguruan», bilatu leku bat edo ukitu mapa inguruko gasolindegi merkeenak ikusteko.",
        "Preme «Buscar preto de min», busca un lugar ou toca o mapa para ver as gasolineiras máis baratas da zona."),

    "c_g95": ("Gasolina 95", "Gasolina 95", "Gasolina 95", "Gasolina 95"),
    "c_ga": ("Diésel", "Dièsel", "Diesela", "Diésel"),
    "c_g98": ("Gasolina 98", "Gasolina 98", "Gasolina 98", "Gasolina 98"),
    "c_gap": ("Diésel Premium", "Dièsel Premium", "Diesel Premium", "Diésel Premium"),
    "c_g95p": ("Gasolina 95 Premium", "Gasolina 95 Premium", "Gasolina 95 Premium", "Gasolina 95 Premium"),
    "c_glp": ("GLP (autogás)", "GLP (autogàs)", "GLP (autogasa)", "GLP (autogás)"),
    "c_gnc": ("Gas natural (GNC)", "Gas natural (GNC)", "Gas naturala (GNC)", "Gas natural (GNC)"),
    "c_ad": ("AdBlue", "AdBlue", "AdBlue", "AdBlue"),
    "c_elec": ("Eléctrico (puntos de recarga)", "Elèctric (punts de recàrrega)", "Elektrikoa (karga-puntuak)", "Eléctrico (puntos de recarga)"),
    "cf_elec": ("puntos de recarga", "punts de recàrrega", "karga-puntu", "puntos de recarga"),
    "cf_g95": ("gasolina 95", "gasolina 95", "gasolina 95", "gasolina 95"),
    "cf_ga": ("diésel", "dièsel", "diesel", "diésel"),
    "cf_g98": ("gasolina 98", "gasolina 98", "gasolina 98", "gasolina 98"),
    "cf_gap": ("diésel premium", "dièsel premium", "diesel premium", "diésel premium"),
    "cf_g95p": ("gasolina 95 premium", "gasolina 95 premium", "gasolina 95 premium", "gasolina 95 premium"),
    "cf_glp": ("GLP", "GLP", "GLP", "GLP"),
    "cf_gnc": ("gas natural", "gas natural", "gas natural", "gas natural"),
    "cf_ad": ("AdBlue", "AdBlue", "AdBlue", "AdBlue"),

    "buscando": ("Buscando gasolineras…", "Cercant benzineres…", "Gasolindegiak bilatzen…", "Buscando gasolineiras…"),
    "pidiendo_ubicacion": ("Buscando tu ubicación…", "Cercant la teva ubicació…", "Zure kokapena bilatzen…", "Buscando a túa localización…"),
    "buscando_tu_ubicacion": ("Buscando tu ubicación…", "Cercant la teva ubicació…", "Zure kokapena bilatzen…", "Buscando a túa localización…"),
    "mi_ubicacion": ("Mi ubicación", "La meva ubicació", "Nire kokapena", "A miña localización"),
    "err_provincia": (
        "No encontramos en qué provincia está ese punto. Prueba a tocar el mapa un poco más cerca de una población.",
        "No trobem en quina província és aquest punt. Prova de tocar el mapa una mica més a prop d'una població.",
        "Ez dugu aurkitzen puntu hori zein probintziatan dagoen. Saiatu mapa herri batetik gertuago ukitzen.",
        "Non atopamos en que provincia está ese punto. Proba a tocar o mapa un pouco máis preto dunha poboación."),
    "err_ministerio": (
        "Ahora mismo no podemos leer los precios del Ministerio. Vuelve a intentarlo en un momento.",
        "Ara mateix no podem llegir els preus del Ministeri. Torna-ho a provar d'aquí a un moment.",
        "Une honetan ezin ditugu Ministerioaren prezioak irakurri. Saiatu berriro pixka bat barru.",
        "Agora mesmo non podemos ler os prezos do Ministerio. Volve tentalo nun momento."),
    "sin_resultados": (
        "No hay gasolineras con %1$s a menos de %2$d km. Prueba con más distancia u otro combustible.",
        "No hi ha benzineres amb %1$s a menys de %2$d km. Prova amb més distància o un altre combustible.",
        "Ez dago %1$s duen gasolindegirik %2$d km baino gutxiagora. Saiatu distantzia handiagoarekin edo beste erregai batekin.",
        "Non hai gasolineiras con %1$s a menos de %2$d km. Proba con máis distancia ou outro combustible."),
    "sin_resultados_lugar": (
        "No hay gasolineras con %1$s a menos de %2$d km de %3$s. Prueba con más distancia u otro combustible.",
        "No hi ha benzineres amb %1$s a menys de %2$d km de %3$s. Prova amb més distància o un altre combustible.",
        "Ez dago %1$s duen gasolindegirik %2$d km baino gutxiagora (%3$s). Saiatu distantzia handiagoarekin edo beste erregai batekin.",
        "Non hai gasolineiras con %1$s a menos de %2$d km de %3$s. Proba con máis distancia ou outro combustible."),
    "fuera_espana": (
        "Parece que no estás en España, y aquí solo tenemos gasolineras españolas.",
        "Sembla que no ets a Espanya, i aquí només tenim benzineres espanyoles.",
        "Badirudi ez zaudela Espainian, eta hemen Espainiako gasolindegiak bakarrik ditugu.",
        "Parece que non estás en España, e aquí só temos gasolineiras españolas."),
    "fuera_espana_corto": ("Parece que no estás en España.", "Sembla que no ets a Espanya.", "Badirudi ez zaudela Espainian.",
                           "Parece que non estás en España."),
    "ubic_denegada": (
        "No has dado permiso para usar la ubicación. Puedes buscar un lugar o tocar el mapa. Para activarlo, ve a Ajustes › Aplicaciones › Gasolineras baratas › Permisos.",
        "No has donat permís per fer servir la ubicació. Pots cercar un lloc o tocar el mapa. Per activar-lo, ves a Configuració › Aplicacions › Benzineres barates › Permisos.",
        "Ez duzu kokapena erabiltzeko baimenik eman. Leku bat bilatu edo mapa uki dezakezu. Aktibatzeko, joan Ezarpenak › Aplikazioak › Gasolindegi merkeak › Baimenak atalera.",
        "Non deches permiso para usar a localización. Podes buscar un lugar ou tocar o mapa. Para activalo, vai a Axustes › Aplicacións › Gasolineiras baratas › Permisos."),
    "ubic_apagada": (
        "La ubicación del móvil está apagada. Enciéndela y vuelve a pulsar el botón, o busca un lugar o toca el mapa.",
        "La ubicació del mòbil està apagada. Encén-la i torna a prémer el botó, o cerca un lloc o toca el mapa.",
        "Mugikorraren kokapena itzalita dago. Piztu eta sakatu berriro botoia, edo bilatu leku bat edo ukitu mapa.",
        "A localización do móbil está apagada. Acéndea e volve premer o botón, ou busca un lugar ou toca o mapa."),
    "ubic_fallo": (
        "No hemos podido leer tu ubicación. Comprueba que tienes la ubicación del móvil encendida, o busca un lugar o toca el mapa.",
        "No hem pogut llegir la teva ubicació. Comprova que tens la ubicació del mòbil encesa, o cerca un lloc o toca el mapa.",
        "Ezin izan dugu zure kokapena irakurri. Egiaztatu mugikorraren kokapena piztuta duzula, edo bilatu leku bat edo ukitu mapa.",
        "Non puidemos ler a túa localización. Comproba que tes a localización do móbil acendida, ou busca un lugar ou toca o mapa."),
    "no_situar": (
        "No hemos podido situar ese lugar. Prueba con otro nombre o toca el mapa.",
        "No hem pogut situar aquest lloc. Prova amb un altre nom o toca el mapa.",
        "Ezin izan dugu leku hori kokatu. Saiatu beste izen batekin edo ukitu mapa.",
        "Non puidemos situar ese lugar. Proba con outro nome ou toca o mapa."),

    "resumen_media": ("%1$s: media %2$s %3$s", "%1$s: mitjana %2$s %3$s", "%1$s: batez beste %2$s %3$s", "%1$s: media %2$s %3$s"),
    "resumen_barata": (" · la más barata %1$s %2$s", " · la més barata %1$s %2$s", " · merkeena %1$s %2$s", " · a máis barata %1$s %2$s"),
    "resumen_ahorro": (
        " · ahorras unos %1$s € en un depósito de 50 litros frente a la media",
        " · estalvies uns %1$s € en un dipòsit de 50 litres respecte a la mitjana",
        " · %1$s € inguru aurrezten dituzu 50 litroko depositu batean batez bestekoarekin alderatuta",
        " · aforras uns %1$s € nun depósito de 50 litros fronte á media"),
    "precios_oficiales_hora": ("Precios oficiales de las %1$s", "Preus oficials de les %1$s", "Prezio ofizialak (%1$s)", "Prezos oficiais das %1$s"),
    "precios_oficiales": ("Precios oficiales", "Preus oficials", "Prezio ofizialak", "Prezos oficiais"),
    "cerca_de": (" · cerca de %1$s", " · a prop de %1$s", " · %1$s inguruan", " · preto de %1$s"),
    "ordenar_por": ("Ordenar por:", "Ordenar per:", "Ordenatu honen arabera:", "Ordenar por:"),
    "precio": ("Precio", "Preu", "Prezioa", "Prezo"),
    "compartir": ("Compartir", "Compartir", "Partekatu", "Compartir"),
    "ver_mas": ("Ver más gasolineras (%1$d)", "Veure més benzineres (%1$d)", "Ikusi gasolindegi gehiago (%1$d)", "Ver máis gasolineiras (%1$d)"),
    "solo_clientes": ("Solo para clientes o socios", "Només per a clients o socis", "Bezero edo bazkideentzat bakarrik", "Só para clientes ou socios"),
    "en_la_media": ("en la media", "a la mitjana", "batez bestekoan", "na media"),
    "dif_menos": ("−%1$s cts que la media", "−%1$s cts respecte a la mitjana", "−%1$s zt batez bestekoarekiko", "−%1$s cts que a media"),
    "dif_mas": ("+%1$s cts que la media", "+%1$s cts respecte a la mitjana", "+%1$s zt batez bestekoarekiko", "+%1$s cts que a media"),
    "abierta_24": ("Abierta 24 h", "Oberta 24 h", "24 orduz irekita", "Aberta 24 h"),
    "como_llegar": ("Cómo llegar", "Com arribar-hi", "Nola iritsi", "Como chegar"),
    "gasolinera": ("Gasolinera", "Benzinera", "Gasolindegia", "Gasolineira"),
    "waze": ("Waze", "Waze", "Waze", "Waze"),
    "apple_maps": ("Apple Maps", "Apple Maps", "Apple Maps", "Apple Maps"),
    "apple_primera": ("Apple Maps (1.ª parada)", "Apple Maps (1a parada)", "Apple Maps (1. geldialdia)", "Apple Maps (1.ª parada)"),
    "waze_primera": ("Waze (1.ª parada)", "Waze (1a parada)", "Waze (1. geldialdia)", "Waze (1.ª parada)"),
    "mapa": ("Mapa", "Mapa", "Mapa", "Mapa"),
    "satelite": ("Satélite", "Satèl·lit", "Satelitea", "Satélite"),

    "salida": ("Salida", "Sortida", "Irteera", "Saída"),
    "destino": ("Destino", "Destinació", "Helmuga", "Destino"),
    "placeholder_lugar": ("Pueblo, ciudad o dirección", "Poble, ciutat o adreça", "Herria, hiria edo helbidea", "Vila, cidade ou enderezo"),
    "salir_mi_ubicacion": ("Salir desde mi ubicación", "Sortir des de la meva ubicació", "Irten nire kokapenetik", "Saír desde a miña localización"),
    "consumo_medio": ("Consumo medio", "Consum mitjà", "Batez besteko kontsumoa", "Consumo medio"),
    "litros_100": ("Litros cada 100 km", "Litres cada 100 km", "Litro 100 km-ko", "Litros cada 100 km"),
    "deposito": ("Depósito", "Dipòsit", "Depositua", "Depósito"),
    "litros_caben": ("Litros que caben", "Litres que hi caben", "Sartzen diren litroak", "Litros que caben"),
    "llevas_ahora": ("Llevas ahora", "Portes ara", "Orain daramazu", "Levas agora"),
    "casi_reserva": ("Casi en reserva", "Gairebé en reserva", "Ia erreserban", "Case en reserva"),
    "un_cuarto": ("Un cuarto", "Un quart", "Laurden bat", "Un cuarto"),
    "medio_deposito": ("Medio depósito", "Mig dipòsit", "Depositu erdia", "Medio depósito"),
    "tres_cuartos": ("Tres cuartos", "Tres quarts", "Hiru laurden", "Tres cuartos"),
    "lleno": ("Lleno", "Ple", "Beteta", "Cheo"),
    "llegar_con": ("Llegar con al menos", "Arribar amb almenys", "Gutxienez honekin iritsi", "Chegar con polo menos"),
    "la_reserva": ("La reserva", "La reserva", "Erreserba", "A reserva"),
    "desviarse": ("Desviarse como mucho", "Desviar-se com a màxim", "Gehienez desbideratu", "Desviarse como moito"),
    "n_km": ("%1$d km", "%1$d km", "%1$d km", "%1$d km"),
    "planificar_paradas": ("Planificar paradas", "Planificar parades", "Geldialdiak planifikatu", "Planificar paradas"),
    "nota_viaje": (
        "Calculamos la ruta más rápida y elegimos dónde repostar para gastar lo menos posible, sin quedarte nunca por debajo de lo que pides para llegar. Los datos de tu vehículo se guardan solo en este móvil.",
        "Calculem la ruta més ràpida i triem on repostar per gastar el mínim possible, sense quedar-te mai per sota del que demanes per arribar. Les dades del teu vehicle només es desen en aquest mòbil.",
        "Ibilbide azkarrena kalkulatzen dugu eta non erregaia hartu aukeratzen dugu ahalik eta gutxien gastatzeko, iristeko eskatzen duzunetik behera inoiz geratu gabe. Zure ibilgailuaren datuak mugikor honetan bakarrik gordetzen dira.",
        "Calculamos a ruta máis rápida e escollemos onde repostar para gastar o menos posible, sen quedares nunca por debaixo do que pides para chegar. Os datos do teu vehículo gárdanse só neste móbil."),
    "err_consumo": (
        "Pon el consumo medio de tu vehículo en litros cada 100 km, por ejemplo 6,5.",
        "Posa el consum mitjà del teu vehicle en litres cada 100 km, per exemple 6,5.",
        "Jarri zure ibilgailuaren batez besteko kontsumoa 100 km-ko litrotan, adibidez 6,5.",
        "Pon o consumo medio do teu vehículo en litros cada 100 km, por exemplo 6,5."),
    "err_deposito": (
        "Pon cuántos litros caben en el depósito, por ejemplo 50.",
        "Posa quants litres caben al dipòsit, per exemple 50.",
        "Jarri zenbat litro sartzen diren deposituan, adibidez 50.",
        "Pon cantos litros caben no depósito, por exemplo 50."),
    "err_salida": (
        "No encontramos la salida. Escribe un pueblo, ciudad o dirección y elígelo de la lista.",
        "No trobem la sortida. Escriu un poble, ciutat o adreça i tria'l de la llista.",
        "Ez dugu irteera aurkitzen. Idatzi herri, hiri edo helbide bat eta aukeratu zerrendatik.",
        "Non atopamos a saída. Escribe unha vila, cidade ou enderezo e escóllea da lista."),
    "err_destino": (
        "No encontramos el destino. Escribe un pueblo, ciudad o dirección y elígelo de la lista.",
        "No trobem la destinació. Escriu un poble, ciutat o adreça i tria-la de la llista.",
        "Ez dugu helmuga aurkitzen. Idatzi herri, hiri edo helbide bat eta aukeratu zerrendatik.",
        "Non atopamos o destino. Escribe unha vila, cidade ou enderezo e escóllea da lista."),
    "cargando_lugares": ("Buscando la salida y el destino…", "Cercant la sortida i la destinació…", "Irteera eta helmuga bilatzen…", "Buscando a saída e o destino…"),
    "calculando_ruta": ("Calculando la ruta…", "Calculant la ruta…", "Ibilbidea kalkulatzen…", "Calculando a ruta…"),
    "buscando_provincias": ("Buscando las provincias por las que pasas…", "Cercant les províncies per on passes…",
                            "Igarotzen zaren probintziak bilatzen…", "Buscando as provincias polas que pasas…"),
    "leyendo_precios": ("Leyendo los precios del Ministerio…", "Llegint els preus del Ministeri…", "Ministerioaren prezioak irakurtzen…",
                        "Lendo os prezos do Ministerio…"),
    "err_ruta": (
        "No hemos podido calcular la ruta ahora mismo. Vuelve a intentarlo en un momento.",
        "No hem pogut calcular la ruta ara mateix. Torna-ho a provar d'aquí a un moment.",
        "Ezin izan dugu ibilbidea kalkulatu une honetan. Saiatu berriro pixka bat barru.",
        "Non puidemos calcular a ruta agora mesmo. Volve tentalo nun momento."),
    "ruta_fuera": (
        "Esa ruta no pasa por España, y aquí solo tenemos gasolineras españolas.",
        "Aquesta ruta no passa per Espanya, i aquí només tenim benzineres espanyoles.",
        "Ibilbide hori ez da Espainiatik igarotzen, eta hemen Espainiako gasolindegiak bakarrik ditugu.",
        "Esa ruta non pasa por España, e aquí só temos gasolineiras españolas."),
    "sin_gasolineras_ruta": (
        "No hay gasolineras con %1$s a menos de %2$d km de la ruta. Prueba a permitir más desvío.",
        "No hi ha benzineres amb %1$s a menys de %2$d km de la ruta. Prova de permetre més desviament.",
        "Ez dago %1$s duen gasolindegirik ibilbidetik %2$d km baino gutxiagora. Saiatu desbideratze handiagoa onartzen.",
        "Non hai gasolineiras con %1$s a menos de %2$d km da ruta. Proba a permitir máis desvío."),
    "ruta_imposible": (
        "Con ese depósito y ese consumo no hay forma de llegar sin quedarte por debajo de lo que pides. Permite más desvío o revisa los datos.",
        "Amb aquest dipòsit i aquest consum no hi ha manera d'arribar sense quedar-te per sota del que demanes. Permet més desviament o revisa les dades.",
        "Depositu eta kontsumo horrekin ezin da iritsi eskatzen duzunetik behera geratu gabe. Onartu desbideratze handiagoa edo berrikusi datuak.",
        "Con ese depósito e ese consumo non hai forma de chegar sen quedares por debaixo do que pides. Permite máis desvío ou revisa os datos."),
    "flecha": ("%1$s → %2$s", "%1$s → %2$s", "%1$s → %2$s", "%1$s → %2$s"),
    "plan_linea1": (
        "%1$s · unas %2$s sin paradas · gastarás unos %3$s litros de %4$s.",
        "%1$s · unes %2$s sense parades · gastaràs uns %3$s litres de %4$s.",
        "%1$s · %2$s inguru geldialdirik gabe · %3$s litro %4$s inguru gastatuko dituzu.",
        "%1$s · unhas %2$s sen paradas · gastarás uns %3$s litros de %4$s."),
    "plan_sin_paradas": (
        "Con lo que llevas te llega sin repostar. Si quieres echar igualmente, la más barata de la ruta es %1$s en %2$s (km %3$d), a %4$s %5$s.",
        "Amb el que portes n'hi ha prou sense repostar. Si vols posar-ne igualment, la més barata de la ruta és %1$s a %2$s (km %3$d), a %4$s %5$s.",
        "Daramazunarekin nahikoa duzu erregaia hartu gabe. Hala ere bota nahi baduzu, ibilbideko merkeena %1$s da, %2$s udalerrian (%3$d. km), %4$s %5$s.",
        "Co que levas chégache sen repostar. Se queres botar igualmente, a máis barata da ruta é %1$s en %2$s (km %3$d), a %4$s %5$s."),
    "plan_ahorro": (
        " · ahorras unos %1$s frente al precio medio de la ruta (%2$s %3$s)",
        " · estalvies uns %1$s respecte al preu mitjà de la ruta (%2$s %3$s)",
        " · %1$s inguru aurrezten dituzu ibilbideko batez besteko prezioarekin alderatuta (%2$s %3$s)",
        " · aforras uns %1$s fronte ao prezo medio da ruta (%2$s %3$s)"),
    "plan_llegas": ("Llegas con unos %1$s litros.", "Arribes amb uns %1$s litres.", "%1$s litro inguru izango dituzu iristean.", "Chegas con uns %1$s litros."),
    "plan_entre_hora": (
        "Precios oficiales de las %1$s, entre %2$d gasolineras a menos de %3$d km de la ruta.",
        "Preus oficials de les %1$s, entre %2$d benzineres a menys de %3$d km de la ruta.",
        "Prezio ofizialak (%1$s), ibilbidetik %3$d km baino gutxiagora dauden %2$d gasolindegiren artean.",
        "Prezos oficiais das %1$s, entre %2$d gasolineiras a menos de %3$d km da ruta."),
    "plan_entre": (
        "Precios oficiales, entre %1$d gasolineras a menos de %2$d km de la ruta.",
        "Preus oficials, entre %1$d benzineres a menys de %2$d km de la ruta.",
        "Prezio ofizialak, ibilbidetik %2$d km baino gutxiagora dauden %1$d gasolindegiren artean.",
        "Prezos oficiais, entre %1$d gasolineiras a menos de %2$d km da ruta."),
    "abrir_google": ("Abrir en Google Maps", "Obrir a Google Maps", "Ireki Google Mapsen", "Abrir en Google Maps"),
    "compartir_gpx": ("Compartir GPX", "Compartir GPX", "Partekatu GPXa", "Compartir GPX"),
    "compartir_plan": ("Compartir plan", "Compartir el pla", "Partekatu plana", "Compartir o plan"),
    "nota_export": (
        "Google Maps abre la ruta entera con las paradas. Apple Maps y Waze solo aceptan un destino por enlace: abre cada parada desde su tarjeta. El GPX sirve para OsmAnd, Garmin y otros navegadores.",
        "Google Maps obre la ruta sencera amb les parades. Apple Maps i Waze només accepten una destinació per enllaç: obre cada parada des de la seva targeta. El GPX serveix per a OsmAnd, Garmin i altres navegadors.",
        "Google Mapsek ibilbide osoa irekitzen du geldialdiekin. Apple Mapsek eta Wazek helmuga bakarra onartzen dute esteka bakoitzeko: ireki geldialdi bakoitza bere txarteletik. GPXa OsmAnd, Garmin eta beste nabigatzaile batzuetarako da.",
        "Google Maps abre a ruta enteira coas paradas. Apple Maps e Waze só aceptan un destino por ligazón: abre cada parada desde a súa tarxeta. O GPX serve para OsmAnd, Garmin e outros navegadores."),
    "parada_litros": ("%1$d l · %2$s", "%1$d l · %2$s", "%1$d l · %2$s", "%1$d l · %2$s"),
    "km_ruta": ("Km %1$d de la ruta", "Km %1$d de la ruta", "Ibilbideko %1$d. km", "Km %1$d da ruta"),
    "te_desvias": (" · te desvías %1$s", " · et desvies %1$s", " · %1$s desbideratzen zara", " · desvíaste %1$s"),
    "h_min": ("%1$d h %2$s min", "%1$d h %2$s min", "%1$d h %2$s min", "%1$d h %2$s min"),
    "min": ("%1$d min", "%1$d min", "%1$d min", "%1$d min"),
    "sin_paradas": ("Sin paradas", "Sense parades", "Geldialdirik gabe", "Sen paradas"),
    "total": ("Total: %1$s", "Total: %1$s", "Guztira: %1$s", "Total: %1$s"),
    "planificado_con": ("Planificado con dashcams.es/gasolineras-baratas", "Planificat amb dashcams.es/gasolineras-baratas",
                        "dashcams.es/gasolineras-baratas-ekin planifikatua", "Planificado con dashcams.es/gasolineras-baratas"),
    "gpx_salida": ("Salida: %1$s", "Sortida: %1$s", "Irteera: %1$s", "Saída: %1$s"),
    "gpx_destino": ("Destino: %1$s", "Destinació: %1$s", "Helmuga: %1$s", "Destino: %1$s"),

    "tipo_municipio": ("Municipio", "Municipi", "Udalerria", "Concello"),
    "tipo_poblacion": ("Población", "Població", "Herria", "Poboación"),
    "tipo_calle": ("Calle", "Carrer", "Kalea", "Rúa"),
    "tipo_direccion": ("Dirección", "Adreça", "Helbidea", "Enderezo"),
    "tipo_cp": ("Código postal", "Codi postal", "Posta-kodea", "Código postal"),
    "tipo_lugar": ("Lugar", "Lloc", "Lekua", "Lugar"),
    "tipo_carretera": ("Carretera", "Carretera", "Errepidea", "Estrada"),


    # ---------- botonera ----------
    "nav_gasolineras": ("Gasolineras", "Benzineres", "Gasolindegiak", "Gasolineiras"),
    "nav_viaje": ("Viaje", "Viatge", "Bidaia", "Viaxe"),
    "nav_calculadora": ("Calculadora", "Calculadora", "Kalkulagailua", "Calculadora"),
    "nav_ajustes": ("Ajustes", "Configuració", "Ezarpenak", "Axustes"),

    # ---------- coches ----------
    "coche": ('Vehículo', 'Vehicle', 'Ibilgailua', 'Vehículo'),
    "otro_coche": ('Otro (sin guardar)', 'Un altre (sense desar)', 'Beste bat (gorde gabe)', 'Outro (sen gardar)'),
    "nuevo": ("Nuevo", "Nou", "Berria", "Novo"),
    "guardar_mi_coche": ('Guardar mi vehículo', 'Desar el meu vehicle', 'Gorde nire ibilgailua', 'Gardar o meu vehículo'),
    "mis_coches": ('Mis vehículos', 'Els meus vehicles', 'Nire ibilgailuak', 'Os meus vehículos'),
    "mis_coches_vacio": ('Guarda tu coche, moto o furgoneta con su consumo y su depósito para no tener que escribirlos cada vez. Puedes tener varios y elegir con cuál calcular.', "Desa el teu cotxe, moto o furgoneta amb el consum i el dipòsit per no haver d'escriure'ls cada vegada. Pots tenir-ne diversos i triar amb quin calcular.", 'Gorde zure autoa, motoa edo furgoneta bere kontsumoarekin eta depositoarekin, aldi bakoitzean idatzi behar ez izateko. Hainbat izan ditzakezu eta zeinekin kalkulatu aukeratu.', 'Garda o teu coche, moto ou furgoneta co seu consumo e o seu depósito para non ter que escribilos cada vez. Podes ter varios e escoller con cal calcular.'),
    "anadir_coche": ('Añadir vehículo', 'Afegir vehicle', 'Gehitu ibilgailua', 'Engadir vehículo'),
    "coche_nuevo": ('Vehículo nuevo', 'Vehicle nou', 'Ibilgailu berria', 'Vehículo novo'),
    "coche_editar": ('Editar vehículo', 'Editar el vehicle', 'Editatu ibilgailua', 'Editar vehículo'),
    "coche_marca": ("Marca", "Marca", "Marka", "Marca"),
    "coche_modelo": ("Modelo", "Model", "Modeloa", "Modelo"),
    "coche_anio": ("Año", "Any", "Urtea", "Ano"),
    "coche_nombre": ("Nombre (opcional)", "Nom (opcional)", "Izena (aukerakoa)", "Nome (opcional)"),
    "coche_nombre_ayuda": ('Por ejemplo: El de diario, La furgo, La moto', 'Per exemple: El de cada dia, La furgo, La moto', 'Adibidez: Egunerokoa, Furgoneta, Motoa', 'Por exemplo: O de diario, A furgo, A moto'),
    "coche_consumo_ayuda": (
        "El consumo medio lo ves en el ordenador de a bordo o en la ficha técnica. El real suele ser algo más alto que el oficial.",
        "El consum mitjà el veus a l'ordinador de bord o a la fitxa tècnica. El real sol ser una mica més alt que l'oficial.",
        "Batez besteko kontsumoa bidaia-ordenagailuan edo fitxa teknikoan ikusten da. Benetakoa ofiziala baino handixeagoa izan ohi da.",
        "O consumo medio velo no ordenador de a bordo ou na ficha técnica. O real adoita ser algo máis alto ca o oficial."),
    "coche_consumo": ("%1$s l/100 km", "%1$s l/100 km", "%1$s l/100 km", "%1$s l/100 km"),
    "coche_deposito": ("%1$s l", "%1$s l", "%1$s l", "%1$s l"),
    "err_coche_nombre": ("Pon al menos la marca y el modelo, o un nombre.", "Posa almenys la marca i el model, o un nom.",
                         "Jarri gutxienez marka eta modeloa, edo izen bat.", "Pon polo menos a marca e o modelo, ou un nome."),
    "borrar_coche_titulo": ("¿Borrar %1$s?", "Vols esborrar %1$s?", "%1$s ezabatu?", "Borrar %1$s?"),
    "borrar_coche_texto": ("Se borra solo de este móvil.", "Només s'esborra d'aquest mòbil.", "Mugikor honetatik bakarrik ezabatzen da.",
                           "Bórrase só deste móbil."),
    "coche_tipo": ('Tipo', 'Tipus', 'Mota', 'Tipo'),
    "tipo_coche": ('Coche', 'Cotxe', 'Autoa', 'Coche'),
    "tipo_moto": ('Moto', 'Moto', 'Motoa', 'Moto'),
    "tipo_furgoneta": ('Furgoneta', 'Furgoneta', 'Furgoneta', 'Furgoneta'),
    "tipo_camion": ('Camión', 'Camió', 'Kamioia', 'Camión'),
    "editar": ("Editar", "Editar", "Editatu", "Editar"),
    "guardar": ("Guardar", "Desar", "Gorde", "Gardar"),
    "cancelar": ("Cancelar", "Cancel·lar", "Utzi", "Cancelar"),

    # ---------- ajustes ----------
    "por_defecto": ("Al abrir la app", "En obrir l'app", "Aplikazioa irekitzean", "Ao abrir a app"),
    "ajustes_mapa": ("Mapa", "Mapa", "Mapa", "Mapa"),
    "ajustes_aspecto": ("Aspecto", "Aspecte", "Itxura", "Aspecto"),
    "tema_sistema": ("Como el móvil", "Com el mòbil", "Mugikorra bezala", "Coma o móbil"),
    "tema_claro": ("Claro", "Clar", "Argia", "Claro"),
    "tema_oscuro": ("Oscuro", "Fosc", "Iluna", "Escuro"),
    "ajustes_idioma": ("Idioma", "Idioma", "Hizkuntza", "Idioma"),
    "ajustes_idioma_texto": (
        "La app está en castellano, catalán, euskera y gallego, y usa el idioma del móvil.",
        "L'app està en castellà, català, basc i gallec, i fa servir l'idioma del mòbil.",
        "Aplikazioa gaztelaniaz, katalanez, euskaraz eta galegoz dago, eta mugikorraren hizkuntza erabiltzen du.",
        "A app está en castelán, catalán, éuscaro e galego, e usa o idioma do móbil."),
    "cambiar_idioma": ("Cambiar el idioma de la app", "Canviar l'idioma de l'app", "Aldatu aplikazioaren hizkuntza", "Cambiar o idioma da app"),
    "ajustes_privacidad": ("Privacidad y datos", "Privadesa i dades", "Pribatutasuna eta datuak", "Privacidade e datos"),
    "borrar_datos": ("Borrar mis datos", "Esborrar les meves dades", "Ezabatu nire datuak", "Borrar os meus datos"),
    "borrar_datos_texto": (
        "Se borran tus vehículos y tus preferencias de este móvil. No se puede deshacer.",
        "S'esborren els teus vehicles i les teves preferències d'aquest mòbil. No es pot desfer.",
        "Zure ibilgailuak eta hobespenak mugikor honetatik ezabatzen dira. Ezin da desegin.",
        "Bórranse os teus vehículos e as túas preferencias deste móbil. Non se pode desfacer."),

    # ---------- calculadora ----------
    "calc_titulo": ("¿Cuánto cuesta el trayecto?", "Quant costa el trajecte?", "Zenbat balio du bidaiak?", "Canto custa o traxecto?"),
    "calc_por_ruta": ("De un sitio a otro", "D'un lloc a un altre", "Leku batetik bestera", "Dun sitio a outro"),
    "calc_por_km": ("Por kilómetros", "Per quilòmetres", "Kilometroka", "Por quilómetros"),
    "calc_km": ("Kilómetros", "Quilòmetres", "Kilometroak", "Quilómetros"),
    "calc_km_ayuda": ("Solo la ida", "Només l'anada", "Joana bakarrik", "Só a ida"),
    "calc_precio": ("Precio", "Preu", "Prezioa", "Prezo"),
    "calc_precio_auto": ("Automático", "Automàtic", "Automatikoa", "Automático"),
    "calc_precio_ayuda_ruta": ("€ por litro · si lo dejas vacío, la media de la ruta", "€ per litre · si el deixes buit, la mitjana de la ruta",
                               "€ litroko · hutsik uzten baduzu, ibilbideko batez bestekoa", "€ por litro · se o deixas baleiro, a media da ruta"),
    "calc_precio_ayuda_km": ("€ por litro · vacío: el último precio medio visto", "€ per litre · buit: l'últim preu mitjà vist",
                             "€ litroko · hutsik: ikusitako azken batez besteko prezioa", "€ por litro · baleiro: o último prezo medio visto"),
    "calc_personas": ("Personas", "Persones", "Pertsonak", "Persoas"),
    "calc_ida_vuelta": ("Ida y vuelta", "Anada i tornada", "Joan-etorria", "Ida e volta"),
    "calc_boton": ("Calcular", "Calcular", "Kalkulatu", "Calcular"),
    "calc_nota": (
        "Calculamos la distancia por carretera y el gasto con el consumo de tu vehículo y el precio medio del combustible en la ruta, o con el precio que pongas.",
        "Calculem la distància per carretera i la despesa amb el consum del teu vehicle i el preu mitjà del combustible a la ruta, o amb el preu que posis.",
        "Errepideko distantzia eta gastua kalkulatzen ditugu zure ibilgailuaren kontsumoarekin eta ibilbideko erregaiaren batez besteko prezioarekin, edo zuk jarritako prezioarekin.",
        "Calculamos a distancia por estrada e o gasto co consumo do teu vehículo e o prezo medio do combustible na ruta, ou co prezo que poñas."),
    "calc_tu_trayecto": ("Tu trayecto", "El teu trajecte", "Zure bidaia", "O teu traxecto"),
    "calc_ida_vuelta_km": ("ida y vuelta: %1$s", "anada i tornada: %1$s", "joan-etorria: %1$s", "ida e volta: %1$s"),
    "calc_litros": ("Unos %1$s litros de %2$s a %3$s %4$s", "Uns %1$s litres de %2$s a %3$s %4$s", "%1$s litro %2$s inguru, %3$s %4$s",
                    "Uns %1$s litros de %2$s a %3$s %4$s"),
    "calc_por_persona": ("Por persona (%1$d)", "Per persona (%1$d)", "Pertsonako (%1$d)", "Por persoa (%1$d)"),
    "calc_por_km_dato": ("Por km", "Per km", "Km-ko", "Por km"),
    "calc_cada_100": ("Cada 100 km", "Cada 100 km", "100 km-ko", "Cada 100 km"),
    "calc_barata": (
        "Repostando en la más barata de la ruta (%1$s %2$s): %3$s, ahorras %4$s.",
        "Repostant a la més barata de la ruta (%1$s %2$s): %3$s, estalvies %4$s.",
        "Ibilbideko merkeenean erregaia hartuta (%1$s %2$s): %3$s, %4$s aurrezten dituzu.",
        "Repostando na máis barata da ruta (%1$s %2$s): %3$s, aforras %4$s."),
    "calc_fuente_ruta_hora": ("Precio medio de %1$d gasolineras a menos de 2 km de la ruta, a las %2$s.",
                              "Preu mitjà de %1$d benzineres a menys de 2 km de la ruta, a les %2$s.",
                              "Ibilbidetik 2 km baino gutxiagora dauden %1$d gasolindegiren batez besteko prezioa (%2$s).",
                              "Prezo medio de %1$d gasolineiras a menos de 2 km da ruta, ás %2$s."),
    "calc_fuente_ruta": ("Precio medio de %1$d gasolineras a menos de 2 km de la ruta.", "Preu mitjà de %1$d benzineres a menys de 2 km de la ruta.",
                         "Ibilbidetik 2 km baino gutxiagora dauden %1$d gasolindegiren batez besteko prezioa.",
                         "Prezo medio de %1$d gasolineiras a menos de 2 km da ruta."),
    "calc_fuente_manual": ("Con el precio que has puesto.", "Amb el preu que has posat.", "Zuk jarritako prezioarekin.", "Co prezo que puxeches."),
    "calc_fuente_ultimo": ("Con el último precio medio que has visto en la app.", "Amb l'últim preu mitjà que has vist a l'app.",
                           "Aplikazioan ikusi duzun azken batez besteko prezioarekin.", "Co último prezo medio que viches na app."),
    "err_km": ("Pon los kilómetros del trayecto, por ejemplo 120.", "Posa els quilòmetres del trajecte, per exemple 120.",
               "Jarri bidaiaren kilometroak, adibidez 120.", "Pon os quilómetros do traxecto, por exemplo 120."),
    "err_precio": ("Pon el precio en euros por litro, por ejemplo 1,49.", "Posa el preu en euros per litre, per exemple 1,49.",
                   "Jarri prezioa euroko litroko, adibidez 1,49.", "Pon o prezo en euros por litro, por exemplo 1,49."),
    "err_precio_km": ("Pon el precio del combustible, por ejemplo 1,49.", "Posa el preu del combustible, per exemple 1,49.",
                      "Jarri erregaiaren prezioa, adibidez 1,49.", "Pon o prezo do combustible, por exemplo 1,49."),
    "err_ministerio_precio": (
        "Ahora mismo no podemos leer los precios del Ministerio. Pon el precio a mano o vuelve a intentarlo en un momento.",
        "Ara mateix no podem llegir els preus del Ministeri. Posa el preu a mà o torna-ho a provar d'aquí a un moment.",
        "Une honetan ezin ditugu Ministerioaren prezioak irakurri. Jarri prezioa eskuz edo saiatu berriro pixka bat barru.",
        "Agora mesmo non podemos ler os prezos do Ministerio. Pon o prezo a man ou volve tentalo nun momento."),

    # ---------- formulario plegado y rutas ----------
    "plegado_cambiar": ("Cambiar", "Canviar", "Aldatu", "Cambiar"),
    "plegado_cerca_titulo": ("%1$s · hasta %2$d km", "%1$s · fins a %2$d km", "%1$s · %2$d km arte", "%1$s · ata %2$d km"),
    "plegado_cerca_lugar": ("Cerca de %1$s · toca el mapa para buscar en otro sitio", "A prop de %1$s · toca el mapa per cercar en un altre lloc",
                            "%1$s inguruan · ukitu mapa beste leku batean bilatzeko", "Preto de %1$s · toca o mapa para buscar noutro sitio"),
    "plegado_cerca_mapa": ("Toca el mapa para buscar en otro sitio", "Toca el mapa per cercar en un altre lloc",
                           "Ukitu mapa beste leku batean bilatzeko", "Toca o mapa para buscar noutro sitio"),
    "plegado_llevas": ("llevas %1$s", "portes %1$s", "orain: %1$s", "levas %1$s"),
    "evitar": ("Evitar en la ruta", "Evitar a la ruta", "Ibilbidean saihestu", "Evitar na ruta"),
    "evitar_peajes": ("Peajes", "Peatges", "Bidesariak", "Peaxes"),
    "evitar_autopistas": ("Autopistas y autovías", "Autopistes i autovies", "Autobideak eta autobiak", "Autoestradas e autovías"),
    "evitar_ferris": ("Ferris", "Ferris", "Ferryak", "Ferris"),
    "sin_peajes": ("sin peajes", "sense peatges", "bidesaririk gabe", "sen peaxes"),
    "sin_autopistas": ("sin autopistas ni autovías", "sense autopistes ni autovies", "autobiderik eta autobiarik gabe", "sen autoestradas nin autovías"),
    "sin_ferris": ("sin ferris", "sense ferris", "ferryrik gabe", "sen ferris"),
    "ruta_evitando": ("Ruta %1$s.", "Ruta %1$s.", "Ibilbidea %1$s.", "Ruta %1$s."),
    "evitar_fallo": ("No hemos podido calcular la ruta %1$s: te enseñamos la normal.", "No hem pogut calcular la ruta %1$s: et mostrem la normal.",
                     "Ezin izan dugu ibilbidea %1$s kalkulatu: ohikoa erakusten dizugu.", "Non puidemos calcular a ruta %1$s: amosámosche a normal."),
    "acerca": ("Acerca de", "Quant a", "Honi buruz", "Acerca de"),
    "acerca_texto": (
        "Las gasolineras más baratas cerca de ti y dónde repostar en un viaje, con los precios oficiales del Ministerio para la Transición Ecológica, que se actualizan cada media hora. Mapas del IGN, buscador de CartoCiudad y rutas de OSRM (OpenStreetMap). Gratis y sin anuncios. Hecha por Dashcams España.",
        "Les benzineres més barates a prop teu i on repostar en un viatge, amb els preus oficials del Ministeri per a la Transició Ecològica, que s'actualitzen cada mitja hora. Mapes de l'IGN, cercador de CartoCiudad i rutes d'OSRM (OpenStreetMap). Gratis i sense anuncis. Feta per Dashcams España.",
        "Zure inguruko gasolindegi merkeenak eta bidaia batean non erregaia hartu, Trantsizio Ekologikorako Ministerioaren prezio ofizialekin, ordu erdiro eguneratzen direnak. IGNren mapak, CartoCiudad bilatzailea eta OSRMren ibilbideak (OpenStreetMap). Doan eta iragarkirik gabe. Dashcams Españak egina.",
        "As gasolineiras máis baratas preto de ti e onde repostar nunha viaxe, cos prezos oficiais do Ministerio para a Transición Ecolóxica, que se actualizan cada media hora. Mapas do IGN, buscador de CartoCiudad e rutas de OSRM (OpenStreetMap). Gratis e sen anuncios. Feita por Dashcams España."),
    "acerca_privacidad": (
        "Sin cuentas ni servidor propio. Para saber la provincia, CartoCiudad (IGN) recibe el punto de búsqueda y algunos puntos alrededor; el Ministerio solo recibe la provincia y el combustible; OSRM recibe la salida y el destino al planificar un viaje. Solo se guardan en el móvil tus vehículos y tus preferencias.",
        "Sense comptes ni servidor propi. Per saber la província, CartoCiudad (IGN) rep el punt de cerca i alguns punts al voltant; el Ministeri només rep la província i el combustible; OSRM rep la sortida i la destinació quan planifiques un viatge. Només es desen al mòbil els teus vehicles i les teves preferències.",
        "Konturik eta zerbitzari propiorik gabe. Probintzia jakiteko, CartoCiudad-ek (IGN) bilaketa-puntua eta inguruko puntu batzuk jasotzen ditu; Ministerioak probintzia eta erregaia bakarrik jasotzen ditu; OSRMk irteera eta helmuga jasotzen ditu bidaia bat planifikatzean. Zure ibilgailuak eta hobespenak bakarrik gordetzen dira mugikorrean.",
        "Sen contas nin servidor propio. Para saber a provincia, CartoCiudad (IGN) recibe o punto de busca e algúns puntos arredor; o Ministerio só recibe a provincia e o combustible; OSRM recibe a saída e o destino ao planificar unha viaxe. Só se gardan no móbil os teus vehículos e as túas preferencias."),
    "version": ("Versión %1$s", "Versió %1$s", "%1$s bertsioa", "Versión %1$s"),
    "politica_privacidad": ("Privacidad", "Privadesa", "Pribatutasuna", "Privacidade"),
    "error_abrir": ("No hay ninguna app para abrir esto.", "No hi ha cap app per obrir això.", "Ez dago hau irekitzeko aplikaziorik.",
                    "Non hai ningunha app para abrir isto."),
}

# plurales: clave: {cantidad: (es, ca, eu, gl)}
P = {
    "n_personas": {
        "one": ("%1$d persona", "%1$d persona", "pertsona %1$d", "%1$d persoa"),
        "other": ("%1$d personas", "%1$d persones", "%1$d pertsona", "%1$d persoas"),
    },
    "resumen_n": {
        "one": ("%1$d gasolinera a menos de %2$d km", "%1$d benzinera a menys de %2$d km", "%1$d gasolindegi %2$d km baino gutxiagora",
                "%1$d gasolineira a menos de %2$d km"),
        "other": ("%1$d gasolineras a menos de %2$d km", "%1$d benzineres a menys de %2$d km", "%1$d gasolindegi %2$d km baino gutxiagora",
                  "%1$d gasolineiras a menos de %2$d km"),
    },
    "plan_paradas": {
        "one": ("%1$d parada · %2$s litros · %3$s", "%1$d parada · %2$s litres · %3$s", "%1$d geldialdi · %2$s litro · %3$s",
                "%1$d parada · %2$s litros · %3$s"),
        "other": ("%1$d paradas · %2$s litros · %3$s", "%1$d parades · %2$s litres · %3$s", "%1$d geldialdi · %2$s litro · %3$s",
                  "%1$d paradas · %2$s litros · %3$s"),
    },
}

# Textos que no se traducen
NO_TRADUCIR = {"coche_consumo", "coche_deposito", "waze", "apple_maps", "mapa", "n_km", "parada_litros", "h_min", "min", "flecha", "c_ad", "cf_ad", "c_g95", "c_g98", "c_g95p"}


def esc(s):
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    if s.startswith(" "):
        s = "\\u0020" + s[1:]
    if s[:1] in ("@", "?"):
        s = "\\" + s
    return s


def main():
    base = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
    for i, carpeta in enumerate(["values", "values-ca", "values-eu", "values-gl"]):
        os.makedirs(os.path.join(base, carpeta), exist_ok=True)
        out = ['<?xml version="1.0" encoding="utf-8"?>',
               "<!-- Generado con tools/textos.py: edita allí y vuelve a ejecutarlo -->", "<resources>"]
        for k, v in T.items():
            if i > 0 and k in NO_TRADUCIR:
                continue
            extra = ' translatable="false"' if i == 0 and k in NO_TRADUCIR else ""
            out.append(f'    <string name="{k}"{extra}>{esc(v[i])}</string>')
        for k, q in P.items():
            out.append(f'    <plurals name="{k}">')
            for cant, v in q.items():
                out.append(f'        <item quantity="{cant}">{esc(v[i])}</item>')
            out.append("    </plurals>")
        out.append("</resources>")
        with open(os.path.join(base, carpeta, "strings.xml"), "w", encoding="utf-8") as f:
            f.write("\n".join(out) + "\n")


if __name__ == "__main__":
    main()
