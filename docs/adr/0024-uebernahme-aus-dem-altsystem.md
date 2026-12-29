# ADR 0024: Übernahme aus dem Altsystem – zustandslos, nur im Speicher, eigener SQLite-Leser

**Status**: Angenommen (2026-12-23, mit der Umsetzung von Feature 024-altsystem-import;
Grundlage research R1 bis R10, Issue #76).

## Kontext

Die Vertrauenspersonen pflegen ihre Mandate bisher im Altsystem VERA (Xojo). Jede Datei `*.vera`
ist eine verschlüsselte SQLite-Datenbank mit genau einem Mandat; eine Sicherung ist ein ZIP-Paket
mit einer Datei je Mandat. Die Dateien enthalten Mitgliederdaten, der Schlüssel des Altsystems ist
ein Betriebsgeheimnis. Jede Vertrauensperson soll ihre Mandate selbst übernehmen, mit Vorschau,
Entscheidung je Datei und ohne Doppelanlage. Nach der Umstellung wird der Import nicht mehr
gebraucht.

## Entscheidung

- **Schalter und Schlüssel**: Ein Administrator schaltet den Import in den Einstellungen ein und
  aus (Voreinstellung aus, erneute Anmeldung, Verlauf `LEGACY_IMPORT`, Ereignis
  `ORGANISATION_CHANGED`). Ohne `VERA_LEGACY_IMPORT_KEY` (genau 16 Zeichen) lässt er sich nicht
  einschalten; ein falsch langer Schlüssel verhindert den Start. `organisation` erfährt vom
  Schlüssel nur, ob er gesetzt ist.
- **Zustandslos in zwei Schritten**: `POST /api/legacy-import/preview` und `POST
  /api/legacy-import` erhalten dieselbe Datei; nichts wird zwischen den Schritten gespeichert. Die
  Einträge werden über die SHA-256 der verschlüsselten Datei bezeichnet, damit eine geänderte Datei
  nicht zu einer alten Entscheidung passt. Die Übernahme wiederholt alle Prüfungen und übernimmt
  jede Datei in einer eigenen Transaktion.
- **Multipart nur hier**: Nur diese beiden Pfade nehmen `multipart/form-data` an (bis 25 MB,
  Teile im Speicher, `RestrictedMultipartResolver`); alle anderen Anfragen bleiben bei JSON und 64 KB
  (001 FR-044).
- **Nur im Speicher**: Paketleser (ZIP-Signatur am Inhalt, nur `.vera`, keine Pfade außerhalb,
  500 Einträge, 2 MB je Datei, 200 MB entpackt, Verhältnis 100, erst eine Prüfung des ganzen
  Pakets, dann Datei für Datei), Entschlüsselung wie `vera-decrypt` (AES-128 im OFB-Modus je
  Seite mit der Seitennummer als IV; nur gelesen) und ein eigener, nur lesender **SQLite-Leser** in Java mit
  Grenzen für Seiten, Tiefe, Zeilen und Längen. Klartext wird nach der Abbildung überschrieben.
- **Abbildung über eine Tabelle** `legacy-articles.csv` aus dem Artikelkatalog des Altsystems;
  Stammdaten und Positionen laufen durch die Validatoren des Anlegens. Ungültige freiwillige
  Angaben werden weggelassen und genannt, ungültige Pflichtangaben lehnen die Datei ab. Unbekannte
  Artikel, Einzelstücke und nicht berechenbare Erntewerte werden „zur Prüfung“ gekennzeichnet; die
  Kennzeichnung verschwindet beim ersten Speichern der Position.
- **Mandate wie angelegt**: Eigentümer ist die importierende Vertrauensperson, Version 1 bleibt
  offen, „gültig ab“ und Gesamtsumme alt kommen aus dem letzten Ausdruck, das Protokoll erhält
  `IMPORTED`. Ersetzen nur bei eigenen Mandaten ohne abgeschlossene Version (Protokoll
  `UPDATED`). Mandatsnummern bleiben; der Zähler neuer Nummern steigt über jede übernommene.
- **Ereignisse nur mit Zahlen**: `LEGACY_IMPORT_PERFORMED` (Dateien, übernommen, ersetzt,
  übersprungen, abgelehnt), `LEGACY_IMPORT_REJECTED` (Grund). Nutzungsgrenze `LEGACY_IMPORT` 30 je
  Stunde und Konto; die Tagesgrenze der Einzelanlage gilt nicht.

## Alternativen

- `sqlite-jdbc`: braucht eine Datei oder eine native Bibliothek, die in ein temporäres
  Verzeichnis entpackt wird; widerspricht der Verarbeitung nur im Speicher und bringt eine neue
  Abhängigkeit.
- Paket zwischen Vorschau und Übernahme verschlüsselt zwischenspeichern: zusätzliche Ablage und
  Aufräumen.
- Datei als Base64 in JSON: verdoppelt den Speicherbedarf beim Lesen.
- Abgleich des Namens der Vertrauensperson in der Datei: von Jochen verworfen (FR-011, Restrisiko
  R-22).

## Folgen

- Der Import ist Übergangsfunktion: nach der Umstellung Schalter aus und Schlüssel entfernen
  (docs/operations/maintenance.md).
- Die feste Grenze von 200 Positionen (010 FR-007) reichte für 3 von 50 Dateien einer Sicherung
  nicht. Die Höchstzahl der Positionen ist jetzt eine Prüfgrenze der Administratoren
  (Voreinstellung 5.000; Jochen 2026-12-23); darüber nennt die Vorschau `TOO_MANY_POSITIONS`.
- Weil ein Mandat als ein Dokument gespeichert wird (MongoDB: höchstens 16 MB) und eine Version
  Inhalt und Zusammenfassung zusammen speichert, gilt eine feste technische Grenze von 7 MB je
  Inhalt vor dem Verschlüsseln (`CONTENT_TOO_LARGE`, Jochen 2026-12-23).
- Neue Mandatsnummern beginnen ab einer Prüfgrenze (Voreinstellung 30.000), damit sie nicht mit
  den Nummern des Altsystems (bisher unter 15.000) zusammenfallen. Wer die Grenze senkt und vor der
  Übernahme Mandate anlegt, kann trotzdem eine Nummer bekommen, die eine noch nicht übernommene
  Datei trägt; diese Datei fragt dann nach einer anderen Nummer.
