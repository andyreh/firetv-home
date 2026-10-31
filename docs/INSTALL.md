# Installation

## 1. Fire TV vorbereiten

1. **Entwickleroptionen freischalten:** Einstellungen → Mein Fire TV → Info → mehrmals (7×) auf den
   Gerätenamen drücken, bis „Du bist jetzt Entwickler“ erscheint.
2. **ADB-Debugging einschalten:** Einstellungen → Mein Fire TV → Entwickleroptionen → ADB-Debugging: An.
   Die genauen Menünamen unterscheiden sich je nach Version.
3. **IP-Adresse** des TV: Einstellungen → Mein Fire TV → Info → Netzwerk.

## 2. Werkzeuge auf dem Rechner (macOS)

```sh
brew install --cask android-platform-tools         # adb
brew install openjdk@17
brew install --cask android-commandlinetools
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
yes | /opt/homebrew/share/android-commandlinetools/cmdline-tools/latest/bin/sdkmanager --licenses
/opt/homebrew/share/android-commandlinetools/cmdline-tools/latest/bin/sdkmanager "platforms;android-25" "build-tools;34.0.0"
```

`launcher/build.sh` sucht das SDK in `$ANDROID_HOME`, in `/opt/homebrew/share/android-commandlinetools`
und in `~/Library/Android/sdk`. Es braucht ein JDK **17** (mit JDK 27 stürzte der Dexer ab).
Unter Linux entsprechend mit dem Paketmanager; die `sdkmanager`-Pakete sind dieselben.

## 3. Verbinden

```sh
adb connect <tv-ip>:5555
adb devices          # die Zeile muss auf „device“ enden
```

Steht dort `unauthorized`, bestätige am TV „USB-Debugging zulassen?“ (mit Haken bei „Immer“).

## 4. Hintergrundbilder und Konfiguration

```sh
pip install pillow
python3 tools/wallpapers.py                    # optional: 156 freie Bilder nach wallpapers/out/
cp config/home.conf.example config/home.conf   # dann home.apps und Optionen anpassen
```

Eigene Bilder gehören nach `wallpapers/out/`. Der Dateiname steuert, wann und unter welchem Thema ein
Bild erscheint, siehe [FEATURES.md](FEATURES.md). Die Beschreibung steht in `config/captions.txt`.

## 5. Bauen, installieren, aktivieren

```sh
scripts/install.sh -s <tv-ip>:5555
```

Das Skript baut `launcher/build/tv.dumbtv.custom.apk` (beim ersten Mal entsteht ein lokaler
Signierschlüssel `launcher/release.keystore`, der **nicht** ins Repository gehört), installiert die App,
legt Konfiguration und Bilder in `/sdcard/Android/media/tv.dumbtv.custom/` und übernimmt die Home-Taste.

Optionen: `--no-build`, `--no-config`, `--no-wallpapers`, `--no-switch`.

## 6. Zeitzone prüfen

Manche Fire-TV-Geräte haben keine Zeitzone gesetzt und zeigen Weltzeit (GMT). Dann geht die Uhr falsch:

```sh
adb shell getprop persist.sys.timezone
adb shell cmd alarm set-timezone Europe/Berlin
```

## Optional: Amazon-Pakete deaktivieren

```sh
scripts/debloat.sh -s <tv-ip>:5555 --dry-run   # nur anzeigen
scripts/debloat.sh -s <tv-ip>:5555
scripts/restore-packages.sh -s <tv-ip>:5555    # alles zurück
```

Die Liste und die Gründe stehen in [FIRE-OS.md](FIRE-OS.md). Sie wurde nur auf einem Fire TV Stick 4K Max
mit Fire OS 8.1.8.5 geprüft.

## Rückweg und Deinstallation

- Amazons Startseite zurückholen: `scripts/switch-launcher.sh -s <tv-ip>:5555 amazon`
  (oder am TV die Home-Taste lange halten).
- Den Launcher entfernen: am TV unter Einstellungen → Anwendungen → „dumbtv“ deinstallieren.
- Alles andere stellt `scripts/restore-packages.sh` wieder her.
