#!/usr/bin/env bash
# Aktiviert alle Pakete aus data/packages-disable.txt wieder (`pm enable --user 0`).
#
#   scripts/restore-packages.sh [-s SERIAL]
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

SERIAL=${ADB_SERIAL:-}
if [[ ${1:-} == -s ]]; then SERIAL=${2:?"-s braucht eine Seriennummer"}; shift 2; fi
adb_() { adb ${SERIAL:+-s "$SERIAL"} "$@"; }
sh_() { adb_ shell "$@" </dev/null | tr -d '\r'; }

adb_ get-state >/dev/null 2>&1 || { echo "Kein Gerät erreichbar (adb connect <ip>:5555, ggf. -s SERIAL)"; exit 1; }
installed=$(sh_ pm list packages | sed 's/^package://')
while read -r pkg; do
  grep -qx "$pkg" <<<"$installed" || continue
  printf '  %-48s %s\n' "$pkg" "$(sh_ pm enable --user 0 "$pkg" | head -1)"
done < <(sed 's/#.*//' data/packages-disable.txt | awk 'NF {print $1}')
echo "Fertig. Ein Neustart (adb reboot) wird empfohlen."
