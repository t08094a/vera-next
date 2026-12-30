# ADR 0042: Prüfcode als QR-Code auf dem Versicherungsschein

**Status**: Vorgeschlagen (Grundlage research R1 bis R11 in `specs/047-pruefcode-qr`). Ergänzt ADR 0021 und ADR 0007.

## Kontext

Die Geschäftsstelle bekommt Versicherungsscheine auf Papier und muss erkennen, ob Summe, Datum und Version stimmen. Das Altsystem druckte
dafür einen Prüfcode als Text, der nur Gesamtsumme und Anzahl der Positionen abdeckt und sich mit dem alten Programm für jede Summe bilden
lässt. Issue #73 verlangt einen QR-Code auf jeder Seite, den nur VERA bilden kann, und eine Prüfung mit Smartphone, Kamera in VERA oder
Handscanner. Prüfcodes aus dem Altsystem müssen prüfbar bleiben.

## Entscheidung

- **Signatur**: HMAC-SHA-256 mit eigenem Schlüssel (`VERA_CHECK_CODE_KEY`, mindestens 256 Bit), gekürzt auf 128 Bit, über Mandatsnummer,
  Version, Gesamtsumme, Anzahl der Positionen, „gültig ab“ und Zeitpunkt des Abschlusses. Der QR-Code nennt davon nur Mandatsnummer und
  Version.
- **Nichts wird gespeichert**: VERA berechnet die Signatur beim Prüfen aus der gespeicherten Version neu. Wer nur die Datenbank ändert,
  kann keinen Code unterschieben.
- **Link mit Fragment**: Der QR-Code enthält `<Adresse>/pruefung#<Mandatsnummer>.<Version>.<Signatur>`. Das Fragment erreicht weder Server
  noch Proxy. Die Oberfläche nimmt es sofort aus der Adresse, hält es nur im Arbeitsspeicher und prüft nach der Anmeldung per `POST`.
- **Zeichen, die jede Tastatur gleich schreibt**: Ziffern, Punkt und A bis F, weil Handscanner oft englisch eingestellt sind. VERA wertet nur
  das Ende der Eingabe nach festem Muster aus und öffnet nie eine gescannte Adresse.
- **Aufteilung**: `mandate` bildet und prüft den Code und veröffentlicht `CertificateChecks`. `office` prüft Rolle und Grenzen, protokolliert
  und rechnet alte Codes nach. Prüfen dürfen beide Rollen der Geschäftsstelle.
- **Frühere Schlüssel** (`VERA_CHECK_CODE_PREVIOUS_KEYS`) prüfen weiter, signieren aber nicht. So entwertet ein Wechsel keine Ausdrucke.
- **Alte Prüfcodes**: PBKDF2 wie im Altsystem, mit dem Geheimnis aus `VERA_LEGACY_CHECK_SECRET`. VERA prüft sie nur und bildet keine. Bei
  jedem Ergebnis steht, wie wenig sie beweisen (R-37).
- **Zwei Bibliotheken ohne eigene Abhängigkeiten**: ZXing `core` berechnet den QR-Code, OpenPDF zeichnet ihn als Vektoren. `qr` liest ihn im
  Browser und wird erst beim Start der Kamera geladen. Die Content-Security-Policy bleibt unverändert.
- **Kamera**: `Permissions-Policy: camera=(self)` für Seiten, weiter `camera=()` für die Schnittstelle.

## Verworfen

- Digitale Signatur (Ed25519): macht den QR-Code deutlich dichter, und außer VERA prüft niemand.
- Eckdaten im QR-Code: Summen und Daten wären ohne Anmeldung lesbar. VERA zeigt sie nach der Prüfung selbst an.
- Prüfdaten als Teil des Pfads oder als Parameter: stünden in Logs von Server und Proxy.
- Schlüssel der Mandate oder der Einladungscodes mitbenutzen: ein Schlüssel je Zweck, unabhängig zu wechseln.
- `BarcodeDetector` des Browsers: fehlt in Safari und Firefox. `zxing-wasm` verlangt eine Lockerung der Content-Security-Policy.
- Ältere Versicherungsscheine nachträglich mit QR-Code versehen: Das gespeicherte Dokument bleibt, wie es unterschrieben wurde (ADR 0021).

## Folgen

- Ohne `VERA_CHECK_CODE_KEY` startet VERA nicht, auch Wartungswerkzeug und Löschlauf nicht.
- Geht der Schlüssel verloren, lassen sich gedruckte Codes nicht mehr prüfen. Wird er bekannt, kann jemand gültige Codes bilden; dann muss er
  ganz entfernt werden (docs/operations/maintenance.md).
- „Echt“ heißt: Diese Version gibt es in VERA. Ein echter QR-Code auf einem fremden Blatt fällt nur auf, wenn die Geschäftsstelle die
  angezeigten Angaben mit dem Ausdruck vergleicht.
- Ändert sich die Adresse der Instanz, führen alte Links ins Leere. Kamera in VERA und Handscanner funktionieren weiter.
- Mandate, die gelöscht oder eingeschränkt sind, prüft VERA wie unbekannte.
