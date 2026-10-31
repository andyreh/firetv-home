#!/usr/bin/env bash
# Löscht einzelne Hintergrundbilder vom Gerät und aus wallpapers/out/ auf dem Rechner.
#
#   scripts/remove-wallpaper.sh [-s SERIAL] [-a APP_ID] dateiname.jpg [weiterer.jpg ...]
#
# Die Dateinamen zeigt tools/gallery.py (wallpapers/out/index.html) oder die Bilderverwaltung am TV
# (Optionen → Hintergrundbilder ansehen und löschen). Es wird nur in
# /sdcard/Android/media/<APP_ID>/wallpapers/ gelöscht.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

SERIAL=${ADB_SERIAL:-}
APP_ID=${APP_ID:-tv.dumbtv.custom}
while [[ ${1:-} == -* ]]; do
  case $1 in
    -s) SERIAL=${2:?"-s braucht eine Seriennummer"}; shift 2 ;;
    -a) APP_ID=${2:?"-a braucht eine Paket-ID"}; shift 2 ;;
    *) echo "Unbekannte Option: $1"; exit 2 ;;
  esac
done
[[ $# -gt 0 ]] || { echo "Aufruf: $0 [-s SERIAL] dateiname.jpg ..."; exit 2; }

adb_() { adb ${SERIAL:+-s "$SERIAL"} "$@"; }
adb_ get-state >/dev/null 2>&1 || { echo "Kein Gerät erreichbar (adb connect <ip>:5555, ggf. -s SERIAL)"; exit 1; }

dir=/sdcard/Android/media/$APP_ID/wallpapers
for name in "$@"; do
  # nur ein Dateiname, kein Pfad
  [[ $name == */* || $name == .* ]] && { echo "Übersprungen (kein einfacher Dateiname): $name"; continue; }
  if adb_ shell "[ -f '$dir/$name' ] && rm '$dir/$name' && echo ok" </dev/null | tr -d '\r' | grep -qx ok; then
    echo "gelöscht (Gerät): $name"
  else
    echo "nicht auf dem Gerät gefunden: $name"
  fi
  rm -f "wallpapers/out/$name" && echo "gelöscht (Rechner, falls vorhanden): $name"
done
