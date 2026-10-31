#!/usr/bin/env bash
# Baut den Launcher (falls nötig), installiert ihn, legt Konfiguration und Hintergrundbilder auf
# das Gerät und gibt ihm die Home-Taste.
#
#   scripts/install.sh [-s SERIAL] [--no-build] [--no-config] [--no-wallpapers] [--no-switch]
#
#   --no-build        vorhandene launcher/build/$APP_ID.apk verwenden
#   --no-config       config/home.conf und config/captions.txt nicht auf das Gerät legen
#   --no-wallpapers   wallpapers/out/*.jpg nicht auf das Gerät legen
#   --no-switch       Home-Taste nicht übernehmen (danach: scripts/switch-launcher.sh custom)
#
# Es wird nichts deinstalliert. Der Rückweg: scripts/switch-launcher.sh amazon
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

APP_ID=${APP_ID:-tv.dumbtv.custom}
SERIAL=${ADB_SERIAL:-}
build=1 config=1 wallpapers=1 switch=1
while [[ $# -gt 0 ]]; do
  case $1 in
    -s) SERIAL=${2:?"-s braucht eine Seriennummer"}; shift ;;
    --no-build) build=0 ;;
    --no-config) config=0 ;;
    --no-wallpapers) wallpapers=0 ;;
    --no-switch) switch=0 ;;
    *) echo "Unbekannte Option: $1"; exit 2 ;;
  esac
  shift
done
export ADB_SERIAL=$SERIAL APP_ID

adb_() { adb ${SERIAL:+-s "$SERIAL"} "$@"; }
adb_ get-state >/dev/null 2>&1 || { echo "Kein Gerät erreichbar (adb connect <ip>:5555, ggf. -s SERIAL)"; exit 1; }

apk=launcher/build/$APP_ID.apk
if [[ $build == 1 ]]; then ./launcher/build.sh; fi
[[ -f $apk ]] || { echo "$apk fehlt (ohne --no-build bauen)"; exit 1; }

echo "== Installation (-r ersetzt eine frühere Version, Einstellungen bleiben)"
adb_ install -r "$apk"

# Auf Fire OS 8 sperrt Android den eigenen Ordner der App für adb; der Medienordner ist beschreibbar.
media=/sdcard/Android/media/$APP_ID
adb_ shell mkdir -p "$media/wallpapers" </dev/null

if [[ $config == 1 ]]; then
  echo "== Konfiguration"
  if [[ -f config/home.conf ]]; then conf=config/home.conf; else conf=config/home.conf.example; fi
  adb_ push "$conf" "$media/home.conf" >/dev/null
  adb_ push config/captions.txt "$media/captions.txt" >/dev/null
  echo "   $conf und captions.txt liegen in $media"
fi

if [[ $wallpapers == 1 && -d wallpapers/out ]]; then
  echo "== Hintergrundbilder"
  for f in wallpapers/out/*.jpg; do [[ -f $f ]] && adb_ push "$f" "$media/wallpapers/" >/dev/null; done
  echo "   $(adb_ shell "ls $media/wallpapers | wc -l" </dev/null | tr -d '\r') Bilder auf dem Gerät"
fi

if [[ $switch == 1 ]]; then
  echo "== Home-Taste"
  ./scripts/switch-launcher.sh custom
fi
echo "Fertig. Rückweg: scripts/switch-launcher.sh amazon"
