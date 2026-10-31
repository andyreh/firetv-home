# Herkunft und Nachweise

## Launcher-Basis

Der Launcher geht auf **dumbtv home** zurück (MIT-Lizenz,
[humblemuzzu/dumbtv](https://github.com/humblemuzzu/dumbtv)): reines Java, keine Bibliotheken,
keine Internetberechtigung, Home-Taste per Bedienungshilfe-Dienst („Guard“). Davon stammen
`Guard`, `Keeper`, `Catalog`, `Config`, `Tile`, `Input`, `Meter` und der Rahmen von `Home` und `Options`.

## Was hier dazugekommen ist oder geändert wurde

- Startseite mit genau 12 selbst gewählten Apps in zwei Reihen à 6 (`home.apps`), „Alle Apps“-Seite
- Hintergrund: Bildthemen, Tageszeit, Motivbeschreibung, Wechsel-Knopf, langsamer Zoom
- Ruhebildschirm mit Überblendung und Uhr (`Ambient`)
- Schnellmenü mit Netzwerk-, Speicher- und Laufzeitanzeige und „Speicher freigeben“ (`Quick`)
- VPN-Anzeige, Einstellungen sichern und wiederherstellen
- Fixierte Kopfzeile, große Namenszeile, weicher Fokus mit Schatten
- Komplett deutsche Oberfläche
- `build.sh` mit `APP_ID`, damit der Launcher neben anderen Launchern installiert werden kann
- Skripte zum Installieren, Umschalten und Deaktivieren von Amazon-Paketen

## Hintergrundbilder

Die Bilder sind nicht im Repository. `tools/wallpapers.py` lädt sie von Wikimedia Commons
(überwiegend CC BY-SA, einzelne CC BY oder gemeinfrei). Urheber und Lizenz stehen je Bild auf der
verlinkten Commons-Seite; das Skript schreibt außerdem `wallpapers/out/CREDITS.md`. Wer die Bilder
weitergibt, muss die Namensnennung und bei CC BY-SA die gleiche Lizenz beachten.
