#!/usr/bin/env bash
# Prueba de humo de la versión optimizada (R8, igual que la de Google Play): recorre las pantallas con
# datos reales de la red y comprueba que la app no se cierra. Resultado en capturas/humo.txt.
set -x
P=es.dashcams.gasolineras
mkdir -p capturas
adb uninstall $P >/dev/null 2>&1
adb install app/build/outputs/apk/comprobacion/app-comprobacion.apk
adb logcat -c
abrir() { adb shell am start -W -a android.intent.action.VIEW -d "'$1'" $P >/dev/null; sleep "${2:-15}"; }
foto() { sleep "${2:-2}"; adb exec-out screencap -p > "capturas/humo-$1.png"; }
adb shell am start -W -n $P/.ui.MainActivity; sleep 8; foto 1-inicio
abrir 'https://dashcams.es/gasolineras-baratas?lat=40.4168&lng=-3.7038&c=g95&km=5' 40; foto 2-cerca
abrir 'https://dashcams.es/gasolineras-baratas?modo=viaje&c=gA&o=40.4168,-3.7038&d=39.4699,-0.3763&on=Madrid&dn=Valencia' 50; foto 3-viaje
abrir 'https://dashcams.es/gasolineras-baratas?modo=calculadora&iv=1&personas=2&evitar=autopistas&o=40.4168,-3.7038&d=39.4699,-0.3763&on=Madrid&dn=Valencia' 40; foto 4-calculadora
abrir 'https://dashcams.es/gasolineras-baratas?modo=ajustes' 5; foto 5-ajustes
abrir 'https://dashcams.es/gasolineras-baratas?modo=repostajes' 5; foto 6-repostajes
abrir 'https://dashcams.es/gasolineras-baratas?lat=40.4168&lng=-3.7038&c=elec&km=5' 40; foto 7-recarga
# Widget y avisos en segundo plano: que el trabajo periódico arranque sin fallar
adb shell cmd jobscheduler run -f $P 0 >/dev/null 2>&1; sleep 10
adb shell input keyevent KEYCODE_HOME; sleep 3
adb shell am start -W -n $P/.ui.MainActivity; sleep 5; foto 8-vuelta
adb logcat -d > capturas/humo-logcat.txt
{
  echo "Versión optimizada (R8): $(adb shell dumpsys package $P | grep -m1 versionName)"
  if grep -q "FATAL EXCEPTION" capturas/humo-logcat.txt && grep -A3 "FATAL EXCEPTION" capturas/humo-logcat.txt | grep -q "Process: $P"; then
    echo "RESULTADO: LA APP SE HA CERRADO"
    grep -A40 "FATAL EXCEPTION" capturas/humo-logcat.txt | grep -A40 "Process: $P" | head -60
  else
    echo "RESULTADO: sin cierres"
  fi
  echo "--- avisos de la app ---"
  grep -E "W Gasolineras|E AndroidRuntime" capturas/humo-logcat.txt | head -30
} > capturas/humo.txt
cat capturas/humo.txt
