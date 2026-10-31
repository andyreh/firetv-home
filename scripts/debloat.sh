#!/usr/bin/env bash
# Deaktiviert die Pakete aus data/packages-disable.txt mit `pm disable-user --user 0`.
# Nichts wird deinstalliert, und das Gerät wird nicht verändert, ohne dass vorher gesichert ist.
#
#   scripts/debloat.sh [-s SERIAL] [--dry-run] [--round N]
#
# Sicherheitsregeln (wie bei der manuellen Durchführung):
#   * nur `pm disable-user`, nie uninstall/clear/remount
#   * nichts aus data/never-disable.txt (Launcher, Einstellungen, Eingaben, Netzwerk, Konten ...)
#   * nur Pakete, die auf dem Gerät vorhanden sind
#   * bei jeder unerwarteten Antwort sofort stoppen
#   * vorher: Liste aller Pakete und der bereits deaktivierten in backup_<Datum>/
# Zurück: scripts/restore-packages.sh
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

SERIAL=${ADB_SERIAL:-}
dry=0
while [[ $# -gt 0 ]]; do
  case $1 in
    -s) SERIAL=${2:?"-s braucht eine Seriennummer"}; shift ;;
    --dry-run) dry=1 ;;
    *) echo "Unbekannte Option: $1"; exit 2 ;;
  esac
  shift
done
adb_() { adb ${SERIAL:+-s "$SERIAL"} "$@"; }
sh_() { adb_ shell "$@" </dev/null | tr -d '\r'; }

adb_ get-state >/dev/null 2>&1 || { echo "Kein Gerät erreichbar (adb connect <ip>:5555, ggf. -s SERIAL)"; exit 1; }
[[ $(sh_ getprop ro.product.manufacturer) == Amazon ]] || { echo "Das ist kein Amazon-Gerät, Abbruch."; exit 1; }
echo "Gerät: $(sh_ getprop ro.product.model), $(sh_ getprop ro.build.version.name)"

backup=backup_$(date +%Y-%m-%d)
if [[ $dry == 0 ]]; then
  mkdir -p "$backup"
  sh_ pm list packages -f | sort > "$backup/packages_all.txt"
  sh_ pm list packages -d | sort > "$backup/packages_disabled_before.txt"
  echo "Sicherung: $backup/ (nicht ins Repo einchecken: enthält Gerätedaten)"
fi

installed=$(sh_ pm list packages | sed 's/^package://')
never=$(sed 's/#.*//' data/never-disable.txt | awk 'NF {print $1}')
disabled=0
while read -r pkg; do
  grep -qx "$pkg" <<<"$never" && { printf '  %-48s übersprungen (never-disable)\n' "$pkg"; continue; }
  grep -qx "$pkg" <<<"$installed" || { printf '  %-48s nicht vorhanden\n' "$pkg"; continue; }
  if [[ $dry == 1 ]]; then printf '  %-48s würde deaktiviert\n' "$pkg"; continue; fi
  out=$(sh_ pm disable-user --user 0 "$pkg" | head -1)
  if [[ $out == *"new state: disabled-user"* ]]; then
    printf '  %-48s deaktiviert\n' "$pkg"
    printf '%s | disable-user | %s\n' "$(date '+%F %T')" "$pkg" >> "$backup/changes.log"
    disabled=$((disabled + 1))
  else
    echo "  $pkg: unerwartete Antwort: $out"
    echo "Gestoppt. Bitte prüfen, bevor du weitermachst."
    exit 1
  fi
done < <(sed 's/#.*//' data/packages-disable.txt | awk 'NF {print $1}')

echo "Fertig: $disabled Pakete deaktiviert. Danach bitte am TV testen (Home-Taste, eine Streaming-App, Fernbedienung)."
echo "Hinweis: Das Skript arbeitet alle Pakete in einem Lauf ab. Wer vorsichtiger vorgehen will, kopiert data/packages-disable.txt"
echo "und lässt nur 3 bis 5 Zeilen stehen, testet, und macht dann weiter."
