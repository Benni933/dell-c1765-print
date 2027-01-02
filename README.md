# Dell C1765 Druck

Eine schlanke native Android-App für den Dell C1765nfw im Heimnetz. Sie druckt PDFs und Bilder auf A4 im Hoch- oder Querformat, schwarz-weiß oder farbig. Es werden keine Cloud-Dienste und kein zusätzlicher Printserver verwendet.

## Funktionen

- PDF- und Bilddateien
- A4 im Hoch- und Querformat
- Schwarz-weiß und Farbdruck
- direkte Übertragung an den Drucker über TCP Port 9100

## Verwendung

1. IP-Adresse oder Hostname des Druckers eingeben.
2. Eine PDF- oder Bilddatei auswählen.
3. Die Ausrichtung wird pro Seite automatisch als Hoch- oder Querformat erkannt.
4. **Schwarz-weiß** oder **Farbe** wählen und **Drucken** tippen.

Der Inhalt wird auf die erkannte A4-Seitenausrichtung skaliert.

Der Drucker wird über TCP Port 9100 angesprochen. PDF-Seiten werden nacheinander als separate Druckaufträge gesendet. Scanner, Fax, Duplex und weitere Papierformate sind nicht enthalten.

## APK herunterladen

Der GitHub-Actions-Workflow baut die App und stellt die Debug-APK als Artefakt bereit. Nach einem erfolgreichen CI-Lauf unter **Artifacts** die Datei `dell-c1765-print-debug-apk.zip` herunterladen und entpacken. Darin befindet sich `app-debug.apk`.

## Build

Voraussetzungen: JDK 17, Android SDK Platform 35, Build-Tools 35.0.0, CMake 3.22.1 und Android NDK 27.0.12077973.

```sh
export ANDROID_HOME=/pfad/zum/android-sdk
./gradlew :app:assembleDebug
```

Das APK liegt anschließend unter `app/build/outputs/apk/debug/app-debug.apk`.

## Tests

```sh
tests/run_native_tests.sh
tests/run_a4_test.sh
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Die nativen Tests prüfen die HBPL-Struktur einschließlich Hoch- und Querformat und decodieren die erzeugten Testseiten mit dem Upstream-Werkzeug `hbpldecode`. Ein finaler Drucktest mit dem konkreten Drucker und Android-Gerät ist weiterhin erforderlich.

## Technik und Lizenz

Die App rendert Seiten mit 300 dpi auf A4 im Hoch- oder Querformat und kodiert sie für den C1765nfw mit 1200 × 600 dpi als HBPL/JBIG1. Der native Encoder verwendet Quellen aus `foo2zjs`/`jbig-kit`; siehe `THIRD_PARTY_NOTICES.md`. Das Projekt steht unter GPL-3.0.
