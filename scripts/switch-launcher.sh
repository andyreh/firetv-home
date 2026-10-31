#!/usr/bin/env bash
# Legt fest, welcher Startbildschirm die Home-Taste bekommt. Ändert nur Einstellungen
# (settings/am/dumpsys), installiert und löscht nichts.
#
#   scripts/switch-launcher.sh [-s SERIAL] custom    dieser Launcher (Paket-ID siehe APP_ID)
#   scripts/switch-launcher.sh [-s SERIAL] amazon    zurück zu Amazons Startseite (alle Guards aus)
#
# SERIAL ist z. B. 192.168.1.50:5555; alternativ die Umgebungsvariable ADB_SERIAL.
# Zustand vor der ersten Aktivierung (Werksstand): enabled_accessibility_services=null,
# accessibility_enabled=0, alarm_manager_constants=null.
set -u

APP_ID=${APP_ID:-tv.dumbtv.custom}
SERIAL=${ADB_SERIAL:-}
if [[ ${1:-} == -s ]]; then SERIAL=${2:?"-s braucht eine Seriennummer"}; shift 2; fi
mode=${1:-}

adb_() { adb ${SERIAL:+-s "$SERIAL"} "$@"; }
sh_() { adb_ shell "$@" </dev/null; }

adb_ get-state >/dev/null 2>&1 || { echo "Kein Gerät erreichbar (adb connect <ip>:5555, ggf. -s SERIAL)"; exit 1; }

# Ersetzt die Liste der Bedienungshilfe-Dienste ($1, oder leer = keiner).
set_guard() {
  sh_ settings put secure enabled_accessibility_services '""' >/dev/null
  sleep 1   # ein kurzes Aus zwingt Android, den Dienst neu zu binden
  if [[ -n ${1:-} ]]; then
    sh_ settings put secure enabled_accessibility_services "$1" >/dev/null
    sh_ settings put secure accessibility_enabled 1 >/dev/null
  else
    sh_ settings put secure accessibility_enabled 0 >/dev/null
  fi
}

case $mode in
  custom)
    sh_ pm path "$APP_ID" | grep -q '^package:' || { echo "$APP_ID ist nicht installiert (scripts/install.sh)"; exit 1; }
    # Ohne min_futurity=0 wartet Android nach HOME 5 s, bevor der Alarm startet, und Amazons Startseite blitzt kurz auf.
    cur=$(sh_ settings get global alarm_manager_constants | tr -d '\r')
    if [[ $cur == null || -z $cur ]]; then
      sh_ settings put global alarm_manager_constants min_futurity=0 >/dev/null
    elif [[ $cur != *min_futurity=0* ]]; then
      echo "Hinweis: alarm_manager_constants ist bereits belegt ($cur); min_futurity=0 bitte selbst ergänzen."
    fi
    sh_ dumpsys deviceidle whitelist +"$APP_ID" >/dev/null
    set_guard "$APP_ID/tv.dumbtv.home.Guard"
    sleep 2
    sh_ input keyevent KEYCODE_WAKEUP >/dev/null
    sh_ am start -n "$APP_ID/tv.dumbtv.home.Home" >/dev/null
    echo "Bedienungshilfe: $(sh_ settings get secure enabled_accessibility_services | tr -d '\r')"
    ;;
  amazon)
    set_guard ""
    sh_ am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
    echo "Die Home-Taste gehört wieder Amazon."
    echo "Falls du auch die Alarm-Einstellung zurücksetzen willst: adb shell settings delete global alarm_manager_constants"
    ;;
  *)
    echo "Aufruf: $0 [-s SERIAL] custom|amazon"
    exit 2
    ;;
esac
