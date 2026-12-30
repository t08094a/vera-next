# Research: Prüfcode als QR-Code auf dem Versicherungsschein

## R1 Verfahren der Signatur

**Entscheidung**: HMAC-SHA-256 mit einem eigenen Schlüssel von mindestens 256 Bit, gekürzt auf 128 Bit. Signiert wird eine eindeutige
Zeichenkette: Zweck und Fassung, Mandatsnummer, Version, Gesamtsumme mit zwei Nachkommastellen, Anzahl der Positionen, „gültig ab“ und
Abschluss in Millisekunden, durch `|` getrennt. Verglichen wird in gleichbleibender Zeit.

**Begründung**: Nur VERA erzeugt und prüft; ein symmetrisches Verfahren genügt und hält den QR-Code klein. 128 Bit lassen sich online nicht
raten (NIST SP 800-107 erlaubt das Kürzen). Alle Felder sind Zahlen und Daten, das Trennzeichen kann darin nicht vorkommen. Zweck und
Fassung verhindern, dass ein Wert aus einem anderen Zusammenhang gilt, und lassen eine spätere Änderung zu.

**Verworfen**: Ed25519 (Signatur mit 512 Bit macht den Code deutlich dichter; niemand außer VERA prüft); den Schlüssel der Organisation
oder `VERA_INVITATION_KEY` mitbenutzen (ein Schlüssel je Zweck, unabhängiger Wechsel); Signatur speichern und vergleichen (wer die
Datenbank ändert, könnte Codes unterschieben).

## R2 Nichts wird gespeichert

**Entscheidung**: Der Code entsteht beim Erzeugen des Dokuments und wird beim Prüfen aus der gespeicherten Version neu berechnet. Keine neue
Sammlung, keine neuen Rechte der Datenbankrolle.

**Begründung**: Alle signierten Werte bleiben unverändert erhalten, auch nach der Kürzung (004: Positionen, Summen, `closedAt`,
`validFrom` bleiben). `closedAt` liegt in MongoDB in Millisekunden vor, deshalb zählt nur diese Genauigkeit.

**Folge**: Für die Anzahl der Positionen muss der Inhalt der Version entschlüsselt werden. Gelingt das nicht, ist keine Aussage möglich
(409 `CHECK_NOT_POSSIBLE`).

## R3 Aufbau der Prüfdaten

**Entscheidung**: `<Adresse der Instanz>/pruefung#<Mandatsnummer>.<Version>.<32 Zeichen Hex, groß>`, zum Beispiel
`https://vera.example.org/pruefung#10001.2.00112233445566778899AABBCCDDEEFF`.

**Begründung**: Ziffern, Punkt und A bis F liegen auf deutscher und englischer Tastaturbelegung gleich; Handscanner sind oft englisch
eingestellt und machen aus `:/#` andere Zeichen. VERA liest deshalb nur das Ende der Eingabe. Großbuchstaben, Ziffern und Punkt passen in
den alphanumerischen Modus des QR-Codes (5,5 statt 8 Bit je Zeichen).

**Verworfen**: Base64url (`-`, `_`, Y und Z liegen je Belegung anders, Groß- und Kleinschreibung zählt).

## R4 Schlüsselwechsel

**Entscheidung**: `VERA_CHECK_CODE_KEY` signiert und prüft, `VERA_CHECK_CODE_PREVIOUS_KEYS` (durch Komma getrennt) prüft nur. Der Code
nennt keinen Schlüssel; beim Prüfen werden alle durchprobiert.

**Begründung**: Ausdrucke gelten jahrelang, ein Schlüsselwechsel darf sie nicht entwerten. Es gibt höchstens eine Handvoll Schlüssel, das
Probieren kostet Mikrosekunden. Wurde ein Schlüssel bekannt, entfernt ihn der Betreiber; Codes mit ihm gelten dann nicht mehr.

## R5 QR-Code erzeugen

**Entscheidung**: `com.google.zxing:core` 3.5.4 (Apache-2.0, keine Laufzeitabhängigkeiten) berechnet die Module, OpenPDF zeichnet sie als
gefüllte Rechtecke in eine Vorlage, die jede Seite wiederverwendet. Fehlerkorrektur M, Fläche 62 × 62 pt (21,9 mm), Ruhezone aus dem
freien Rand der Seite. Mit einer Adresse von 24 Zeichen entsteht Version 5 (37 × 37) mit 0,59 mm je Modul.

**Begründung**: OpenPDF hat nur Data Matrix und Strichcodes. ZXing ist verbreitet und geprüft und liest in Tests den gerenderten Ausdruck
zurück. Vektoren bleiben bei jeder Auflösung scharf. Alle Rechtecke bilden einen Pfad, damit keine Haarlinien zwischen ihnen entstehen.

**Verworfen**: eigene Umsetzung von ISO/IEC 18004 (fehleranfällig); Bild statt Vektoren (größer, unscharf beim Skalieren); 3.6.0 (seit
zehn Tagen veröffentlicht, noch ohne Bewährung); Stufe Q oder H (dichter, bei gleicher Fläche kleinere Module).

## R6 QR-Code im Browser lesen

**Entscheidung**: `qr` 0.7.2 (MIT oder Apache-2.0, keine Abhängigkeiten, reines JavaScript), nachgeladen erst beim Start der Kamera.

**Begründung**: Läuft unter der bestehenden Content-Security-Policy, liefert Zugriff auf die Kamera und Erkennung.

**Verworfen**: `BarcodeDetector` des Browsers (fehlt in Safari und Firefox); `zxing-wasm` (verlangt `wasm-unsafe-eval` in der
Content-Security-Policy); `jsqr` (seit 2021 ohne Pflege); `@zxing/library` (nur Pflegebetrieb, um ein Vielfaches größer); 0.7.3 (heute erschienen).

## R7 Prüfdaten nach der Anmeldung

**Entscheidung**: Beim Start der Oberfläche und bei jeder Änderung des Fragments übernimmt VERA die Prüfdaten in den Arbeitsspeicher und
entfernt sie aus der Adresse (`history.replaceState`). Solange eine Prüfung wartet, ist `/pruefung` das Ziel nach der Anmeldung. Die
Seite verbraucht sie genau einmal.

**Begründung**: Die Anmeldung läuft ohne Neuladen in derselben Seite, der Arbeitsspeicher genügt. Der Browser-Speicher ist für Mandatsdaten
ausgeschlossen (Konstitution). Das Fragment erreicht den Server nie; geprüft wird per `POST` mit den Daten im Rumpf.

**Folge**: Lädt jemand die Seite während der Anmeldung neu, muss er erneut scannen.

## R8 Wo geprüft wird

**Entscheidung**: `mandate` bildet und prüft den Code und veröffentlicht dafür `CertificateChecks`. `office` prüft Rolle und Grenzen,
protokolliert, rechnet alte Codes nach und bietet die Endpunkte an.

**Begründung**: Format und signierte Felder gehören an eine Stelle. Alte Codes brauchen kein Mandat. `mandate` hängt weiter nicht von
`office` ab.

## R9 Alte Prüfcodes

**Entscheidung**: PBKDF2 mit HMAC-SHA-512 aus der Java-Laufzeit. Passwort: Gesamtsumme in ganzen Euro ohne Trennzeichen. Salz: Geheimnis des
Altsystems (`VERA_LEGACY_CHECK_SECRET`, UTF-8). Durchläufe: Anzahl der Positionen. Ergebnis: 10 Byte als Hex in Großbuchstaben. Die
Anzahl ist technisch auf 10.000 begrenzt.

**Begründung**: Vorgabe aus dem Issue, von Jochen an einem echten Ausdruck nachgerechnet. Die Sollwerte der Tests stammen aus einer zweiten,
unabhängigen Umsetzung (Python `hashlib`) mit erfundenem Geheimnis. Die Obergrenze hält eine Prüfung bei wenigen Hundertstelsekunden.

**Folge**: Der Code beweist wenig (R-37). Die Oberfläche sagt das bei jedem Ergebnis.

## R10 Bremse

**Entscheidung**: Zwei Zähler je Konto und 10 Minuten: 300 Prüfungen, 20 nicht passende. Der zweite wird vor der Prüfung abgefragt und
danach nur bei „nicht echt“ erhöht. Auch gleichzeitige Anfragen erhalten so nie mehr als 20 abschlägige Antworten.

**Begründung**: 20 Fehlversuche erlauben Tippfehler bei alten Codes, aber kein Raten. Beim alten Verfahren gibt es für ein Paar aus Summe und
Anzahl genau einen Code; 80 Bit lassen sich so nicht durchprobieren.

## R11 Kamera freigeben

**Entscheidung**: `Permissions-Policy: camera=(self)` für Seiten, weiter `camera=()` für die Schnittstelle.

**Begründung**: Die Richtlinie gilt für das zuerst geladene Dokument. In einer Einzelseitenanwendung kann das jede Seite sein, deshalb genügt
`/pruefung` nicht. Einbetten ist ohnehin verboten (`frame-ancestors 'none'`), und der Browser fragt zusätzlich nach.
