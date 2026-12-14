#!/usr/bin/env bash
# Instala la app en el emulador y saca capturas de las pantallas principales (las usa .github/workflows/capturas.yml)
set -x
P=es.dashcams.gasolineras
mkdir -p capturas
adb install -r app/build/outputs/apk/debug/app-debug.apk
# Precios de ejemplo (el Ministerio no responde fuera de España)
if [ -f demo-ministerio.json ]; then
  adb push demo-ministerio.json /data/local/tmp/demo-ministerio.json
  adb shell run-as $P mkdir -p files
  adb shell run-as $P cp /data/local/tmp/demo-ministerio.json files/demo-ministerio.json
fi
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
# El lanzador del emulador a veces se cuelga y su aviso tapa las capturas: fuera lanzador y fuera avisos
adb shell settings put global hide_error_dialogs 1
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher || true
adb shell am force-stop com.google.android.apps.nexuslauncher || true
adb logcat -c
read W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr 'x' ' ')
echo "Pantalla: $W x $H"
foto() { sleep "$2"; adb exec-out screencap -p > "capturas/$1.png"; }
subir() { adb shell input swipe $((W/2)) $((H*60/100)) $((W/2)) $((H*12/100)) 400; }
bajar() { adb shell input swipe $((W/2)) $((H*20/100)) $((W/2)) $((H*65/100)) 400; }
abrir() { adb shell "am start -W -a android.intent.action.VIEW -d '$1' $P"; }

# 1. Al abrir
adb shell am start -W -n $P/.ui.MainActivity
foto 01-inicio 12

# 2. Cerca de mí (Puerta del Sol, gasolina 95, 5 km)
abrir 'https://dashcams.es/gasolineras-baratas?lat=40.4168&lng=-3.7038&c=g95&km=5'
foto 02-cerca-de-mi 30
subir; foto 03-lista 4
adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 400; foto 04-lista-mas 3
bajar; sleep 2
# Vista satélite (botón arriba a la derecha del mapa)
adb shell input tap $((W*954/1080)) $((H*351/2400)); foto 04b-satelite 15
adb shell input tap $((W*786/1080)) $((H*351/2400)); sleep 2

# 3. Planificar un viaje: Madrid → Valencia, diésel
abrir 'https://dashcams.es/gasolineras-baratas?modo=viaje&c=gA&o=40.4168,-3.7038&d=39.4699,-0.3763&on=Madrid&dn=Valencia'
foto 05-viaje 45
subir; foto 06-plan 4
adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*20/100)) 400; foto 07-plan-paradas 3
for i in 1 2 3 4; do adb shell input swipe $((W/2)) $((H*80/100)) $((W/2)) $((H*15/100)) 300; sleep 1; done; foto 07b-plan-final 3
bajar; bajar; bajar; bajar; bajar; sleep 2

# 3b. Calculadora (con un coche de ejemplo guardado): Madrid → Valencia, ida y vuelta, 2 personas
abrir 'https://dashcams.es/gasolineras-baratas?demo_coche=1&modo=calculadora&iv=1&personas=2&evitar=autopistas&o=40.4168,-3.7038&d=39.4699,-0.3763&on=Madrid&dn=Valencia'
foto 10-calculadora 40
subir; foto 11-calculadora-resultado 4
bajar; sleep 2

# 3c. Ajustes
abrir 'https://dashcams.es/gasolineras-baratas?modo=ajustes'
foto 12-ajustes 6
adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*20/100)) 400; foto 13-ajustes-mas 3

# 3d. Ficha de la gasolinera más barata, repostajes y puntos de recarga
abrir 'https://dashcams.es/gasolineras-baratas?lat=40.4168&lng=-3.7038&c=g95&km=5&ficha=primera'
foto 14-ficha 30
adb shell input keyevent KEYCODE_BACK; sleep 2
abrir 'https://dashcams.es/gasolineras-baratas?demo_rep=1&modo=repostajes'
foto 15-repostajes 6
adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*25/100)) 400; foto 16-repostajes-lista 3
adb shell input keyevent KEYCODE_BACK; sleep 2
abrir 'https://dashcams.es/gasolineras-baratas?lat=40.4168&lng=-3.7038&c=elec&km=3'
foto 17-recarga 35
subir; foto 18-recarga-lista 4
bajar; sleep 2
abrir 'https://dashcams.es/gasolineras-baratas?lat=40.4168&lng=-3.7038&c=g95&km=5'
sleep 25; subir; adb shell input swipe $((W/2)) $((H*55/100)) $((W/2)) $((H*35/100)) 400; foto 19-filtros 3
bajar; sleep 2

# 4. Modo oscuro y satélite no se tocan por botones: modo oscuro del sistema
adb shell cmd uimode night yes
abrir 'https://dashcams.es/gasolineras-baratas?lat=41.3874&lng=2.1686&c=gA&km=3'
foto 08-oscuro 30
subir; foto 08b-oscuro-lista 3
abrir 'https://dashcams.es/gasolineras-baratas?modo=viaje&c=gA&o=40.4168,-3.7038&d=39.4699,-0.3763&on=Madrid&dn=Valencia'
foto 08c-oscuro-viaje 45
subir; foto 08d-oscuro-plan 4
abrir 'https://dashcams.es/gasolineras-baratas?modo=ajustes'
foto 08e-oscuro-ajustes 5
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell cmd uimode night no

# 5. En catalán
adb shell cmd locale set-app-locales $P --locales ca
sleep 3
abrir 'https://dashcams.es/gasolineras-baratas?lat=41.3874&lng=2.1686&c=g95&km=3'
foto 09-catala 30

adb logcat -d > capturas/logcat-completo.txt
adb logcat -d -s AndroidRuntime:E > capturas/errores.txt
grep -iE "gasolineras|osmdroid|FATAL|Exception" capturas/logcat-completo.txt | tail -300 > capturas/logcat-app.txt
ls -la capturas
echo "=== ERRORES ==="; cat capturas/errores.txt
grep -A40 "FATAL EXCEPTION" capturas/logcat-completo.txt | head -120
echo "=== RED ==="; grep "Gasolineras" capturas/logcat-completo.txt | head -30
echo "=== APP ==="; grep -E " (W|E) " capturas/logcat-completo.txt | grep -iE "gasolineras|osmdroid|System.err" | tail -80
exit 0
