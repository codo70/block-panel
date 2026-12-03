# Block Panel

Kleine Android-App für Wandpanels (gebaut für das SONOFF NSPanel Pro 120): Fernbedienung für den Block MHF-900 und andere Geräte, die mit der UNDOK-App laufen (Frontier Silicon). Direkt über das lokale Netz, ohne Cloud und ohne Home Assistant.

**Stand 0.3:** Internetradio als Startbildschirm, Sender suchen. Nur gegen ein nachgebautes Gerät getestet (`test/testen.sh`), noch nicht am echten Block.

## Kann
- **Startbildschirm Internetradio:** die am Block gespeicherten Internetradio-Sender als Liste. Ein Tipp schaltet ein, auf Internetradio und auf den Sender. Die Liste merkt sich die App, sobald der Block einmal auf Internetradio läuft.
- **Sender suchen:** das Internetradio-Menü des Block im Vollbild (Länder, Genres, Beliebte …) und Suche nach Namen.
- Ein/Aus, Stumm, Quelle wählen (Internetradio, DAB+, UKW, CD, Bluetooth, AUX …, so wie das Gerät sie meldet), Lautstärke, Zurück / Play-Pause / Weiter, gespeicherte Sender aufrufen, Sender und Titel anzeigen.

## Einrichten
App starten, IP des Block eintragen oder „Gerät suchen“ (im selben Netz, /24). PIN ab Werk 1234 (am Gerät: Menü › Systemeinstellungen › Interneteinstellungen › NetRemote-PIN). Später: lange auf den Sendernamen drücken.

## Hinweise
- „Nachts dunkel“ mit einstellbarer Zeit: Antippen und, wenn eingeschaltet, Annäherung machen 30 Sekunden hell. Gegen Einbrennen verschiebt sich das Bild alle 3 Minuten leicht.
- „Nach Neustart automatisch öffnen“: etwa 25 Sekunden nach dem Hochfahren (bis Android 9).
- Die App fragt alle 2 Sekunden den Zustand ab, solange sie im Vordergrund ist.
- Manche Geräte verlangen eine Sitzung; dann trennt die App eine gleichzeitig offene UNDOK-App.

Inoffiziell, keine Verbindung zu Block, Frontier Silicon oder SONOFF.

## Bauen
`./bauen.sh` (JDK und Android-SDK in `~/android-build`, ohne Gradle), Test: `test/testen.sh`.

## Installieren über F-Droid
Eigene Paketquelle „Block Panel“ hinzufügen: `https://codo70.github.io/block-panel/fdroid/repo`

Fingerabdruck (SHA-256): `8554369CC90FA87665FF3AA9787114465623903443EB17C0FFBA86915ED6656B`
