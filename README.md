# firetv-home

Ein eigener Startbildschirm für den **Amazon Fire TV** im Apple-TV-Stil: zwei Reihen mit zwölf selbst
gewählten Apps und große Hintergrundbilder. Ohne Werbung, ohne Empfehlungen,
ohne Internetzugang.

![Startbildschirm](docs/assets/home.jpg)

> **In short (English):** A custom, ad-free home screen for Fire TV (Fire OS 6/7/8, tested on a Fire TV
> Stick 4K Max, Fire OS 8.1.8.5): 12 pinned apps in two rows, wallpaper themes with captions, a slow
> zoom, a quick menu and a backup of all settings. About 70 KB, plain Java, no
> libraries, no internet permission. Amazon's launcher stays installed as a fallback. The UI is in
> German. Based on [dumbtv home](https://github.com/humblemuzzu/dumbtv) (MIT).

## Was es kann

| | |
|---|---|
| **12 Apps in zwei Reihen** | Du wählst sie selbst (Langdruck auf eine App, „Alle Apps“ oder Optionen). Alle anderen Apps sind unter „Alle Apps“ erreichbar. |
| **Hintergrundbilder** | Nach Tageszeit oder Thema (Natur, Weltall, Tiere, Motorsport & Autos, Städte & Architektur, Kunst), mit kurzer Motivbeschreibung unten rechts, einem Wechsel-Knopf (Kreispfeil) und langsamem Zoom. |
| **Schnellmenü** | Netzwerk, freier Arbeitsspeicher und Speicherplatz, Laufzeit und „Speicher freigeben“ (beendet Hintergrund-Apps). |
| **VPN-Anzeige** | „● VPN aktiv“ neben dem Datum, solange ein VPN verbunden ist. |
| **Bilder verwalten** | Am TV unter Optionen alle Bilder ansehen und einzelne löschen; am Rechner `tools/gallery.py` als Übersichtsseite. |
| **Einstellungen sichern** | Layout, App-Liste und Look in eine Datei und zurück. |
| **Datenschutz** | Keine Internetberechtigung, kein Tracking, keine Konten. Die Berechtigungen stehen in [docs/FEATURES.md](docs/FEATURES.md). |
| **Rückweg** | Amazons Startseite bleibt installiert: lange auf die Home-Taste drücken oder `scripts/switch-launcher.sh amazon`. |

## Schnellstart

Voraussetzungen: Mac oder Linux, `adb`, JDK 17 und das Android-SDK (Plattform 25, Build-Tools 34),
auf dem TV aktiviertes ADB-Debugging. Ausführlich in [docs/INSTALL.md](docs/INSTALL.md).

```sh
adb connect <tv-ip>:5555                       # am TV „Zulassen“ bestätigen
pip install pillow                             # nur für die Bilder
python3 tools/wallpapers.py                    # 156 freie Hintergrundbilder laden (optional)
cp config/home.conf.example config/home.conf   # Apps und Optionen anpassen
scripts/install.sh -s <tv-ip>:5555             # bauen, installieren, Bilder und Konfiguration auflegen, Home-Taste übernehmen
```

Zurück zu Amazons Startseite:

```sh
scripts/switch-launcher.sh -s <tv-ip>:5555 amazon
```

## Aufbau

```
launcher/    Android-Projekt ohne Gradle (Manifest, Ressourcen, Java), build.sh
scripts/     install.sh, switch-launcher.sh, remove-wallpaper.sh, debloat.sh, restore-packages.sh
config/      home.conf.example, captions.txt (Motivbeschreibungen)
tools/       wallpapers.py + wallpapers.json (freie Bilder), gallery.py (Übersichtsseite)
data/        packages-disable.txt (Amazon-Pakete, die ich deaktiviert habe), never-disable.txt
docs/        INSTALL, FEATURES, FIRE-OS (Besonderheiten und Grenzen), DEVELOPMENT
```

## Wichtig zu wissen

- **Getestet** nur auf einem Fire TV Stick 4K Max (2. Gen., AFTKRT) mit Fire OS 8.1.8.5.
  Auf anderen Geräten und Versionen kann sich die Home-Taste anders verhalten.
- **Kein „Weiterschauen“ und kein Wechsel der TV-Eingänge:** Amazon gibt die Daten für „Weiterschauen“
  nicht frei, und ein Stick hat keine HDMI-Eingänge. Details in [docs/FIRE-OS.md](docs/FIRE-OS.md).
- **Eigene Verantwortung:** Die Skripte ändern Einstellungen und deaktivieren Pakete auf dem Gerät.
  Sie löschen nichts, ändern kein `/system` und nutzen weder Root noch `remount`. Alles ist
  umkehrbar, ein Werksreset wäre nur der letzte Notausgang.
- **Keine Gerätedaten einchecken:** IP-Adresse, Seriennummer und Sicherungen gehören nicht ins
  Repository (`backup_*/` und `config/home.conf` sind in `.gitignore`).

## Lizenz und Herkunft

MIT, siehe [LICENSE](LICENSE). Die Basis ist [dumbtv home](https://github.com/humblemuzzu/dumbtv);
was hier dazugekommen ist, steht in [NOTICE.md](NOTICE.md). Die Hintergrundbilder sind nicht im
Repository, sie werden von Wikimedia Commons geladen (überwiegend CC BY-SA, Nachweise werden mitgeschrieben).
