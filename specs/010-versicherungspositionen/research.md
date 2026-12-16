# Research: Versicherungspositionen

**Spec**: [spec.md](spec.md) · **Plan**: [plan.md](plan.md)

## R1 Wo liegen die Positionen?

**Entscheidung**: Im verschlüsselten Inhalt des Mandats (`MandateContent.positions`), nicht in
einer eigenen Sammlung.

**Begründung**: Positionen bestimmen die Summen und damit Gesamtsumme und Beitrag (009). Liegen
sie im selben Dokument, ändern sich Position und Summe in einer einzigen atomaren Schreibung mit
derselben Version; Verschlüsselung mit dem `dataKey` (001 R20), Änderungsprotokoll, Löschung
(Fehlanlage, Widerspruch, 004) und Export (005) laufen über die vorhandenen Wege. Größe:
200 Positionen mit allen Texten voll sind unter 2,5 MB, weit unter der Grenze von 16 MB je
Dokument; üblich sind wenige Positionen.

**Verworfen**: eigene Sammlung `mandate_positions` (zweite Schreibung je Änderung, Transaktion
nötig, jeder Löschweg muss sie kennen); Positionen in der Mandatsänderung mitsenden (sprengt die
Anfragegrenze von 64 KB, R3).

## R2 Wo liegen die Fotos?

**Entscheidung**: Eigene Sammlung `mandate_photos` (Modul `mandate`), ein Dokument je Foto mit
Bild und Vorschaubild, beide mit dem `dataKey` des Mandats verschlüsselt (AES-GCM wie der
Inhalt, Kennung von Mandat und Foto als zusätzliche Daten). Die Position verweist mit
`photoId` darauf.

**Begründung**: Fotos sind bis zu etwa 1 MB groß; im Inhalt würden sie jede Entschlüsselung und
jede Liste verlangsamen. Mit dem `dataKey` werden sie beim Entfernen des Schlüssels (Löschung)
sofort unlesbar; die Dokumente löscht derselbe Vorgang zusätzlich.

**Folge**: Die Atlas-Rolle `veraApp` braucht `find`, `insert`, `update`, `remove` auf
`mandate_photos` (docs/operations/atlas-rolle-veraapp.md, deploy/mongodb/app-role.js); die
Löschrolle (`retention-role.js`) ebenso `find`, `remove`.

## R3 Schnittstelle: einzelne Positionen statt ganzer Liste

**Entscheidung**: Eigene Endpunkte je Position:
`POST /api/mandates/{id}/positions`, `PUT /api/mandates/{id}/positions/{positionId}`,
`DELETE /api/mandates/{id}/positions/{positionId}`, jeweils mit `expectedVersion` des Mandats;
Antwort ist das ganze Mandat mit neuer Version. Foto: `PUT` bzw. `DELETE
/api/mandates/{id}/positions/{positionId}/photo`, `GET …/photo` und `GET …/photo/thumbnail`.

**Begründung**: Jede Anfrage bleibt unter 64 KB (001 FR-044), Konflikte werden wie bisher über
die Version erkannt, und das Protokoll bekommt je Vorgang einen Eintrag.

## R4 Fotoformat, iPhone und Verarbeitung

- iOS Safari liefert seit Version 17 je nach `accept` HEIC oder JPEG; mit `accept="image/jpeg,
  image/png"` wandelt es in JPEG um (WebKit Bug 267277, Apple Developer Forum 743049). Zusätzlich
  verkleinert das Frontend das Bild vor dem Hochladen mit `createImageBitmap` und einem Canvas
  auf höchstens 2.000 Pixel und schickt JPEG; das spart Datenvolumen unterwegs.
- Der Server vertraut dem nicht: er prüft die Signatur (JPEG `FF D8 FF`, PNG
  `89 50 4E 47 0D 0A 1A 0A`), liest vor dem Dekodieren nur die Bildmaße
  (`ImageReader.getWidth/Height`) und weist über 40 Megapixel ab (Dekompressionsbombe), dekodiert
  mit `javax.imageio`, verkleinert, und schreibt neu als JPEG (Qualität 0,85) ohne Metadaten.
  Das Neuschreiben entfernt EXIF/XMP/GPS sicher, weil nur Pixel übernommen werden. Die
  EXIF-Ausrichtung wird vorher angewendet, damit Hochkantfotos nicht quer stehen.
- Keine neue Bibliothek: `javax.imageio` kann JPEG und PNG. HEIC bräuchte eine native
  Bibliothek und wird darum nicht angenommen.

## R5 Größengrenze für den Upload

**Entscheidung**: `RequestSizeLimitFilter` erlaubt für genau den Foto-Upload-Pfad 10 MB, sonst
weiter 64 KB. Eigenes Nutzungslimit `PHOTO_UPLOAD` (z. B. 60 je Stunde und Konto) über den
vorhandenen `UsageLimiter`. Hochgeladen wird als rohe Bilddatei (`Content-Type: image/jpeg`
bzw. `image/png`), nicht als `multipart/form-data`, damit kein Container-Parser beteiligt ist.

## R6 Summenberechnung

Betrag × Anzahl in `BigDecimal` mit zwei Nachkommastellen, Summe je Versicherungssumme; jede
Zwischensumme ≤ 999.999.999,99 €. `TotalSums` (001) rechnet die Gesamtsummen danach unverändert.
Wird eine Summe mit Positionen in der Mandatsänderung abweichend gesendet, antwortet der Server
mit 422 an diesem Feld; die Oberfläche sendet sie gar nicht erst als eigene Eingabe.

## R7 Umrechnung bei „optierend“ (008)

**Entscheidung** (umgesetzt 2026-12-16, Jochen: „Wenn der Anwender zugestimmt hat, werden alle
Positionen, bei denen eine Umsatzsteuer abgezogen werden darf, automatisch umgerechnet.
Häusliches Inventar ist davon nie betroffen.“): Kein eigener Endpunkt. Die Mandatsänderung
(`PUT /api/mandates/{id}`) nimmt optional `positionsVatRate` an. Wird das Mandat damit optierend
und gilt der Satz heute, rechnet der Server in derselben Speicherung alle Positionsbeträge außer
unter Häuslichem Inventar je Stück netto und rundet auf volle 50 € auf (Jochen 2026-12-16;
`positionNetAmount` in `vatConversion.ts` und `PositionVatConversion` mit denselben Fällen
getestet); die Summen ergeben sich daraus. Das
Formular sendet den Satz nur, wenn die Vertrauensperson die Umrechnung übernommen hat; die
Vorschau zeigt Summen mit Positionen schon so, wie der Server sie rechnet (je Stück netto, auf
50 € aufgerundet, dann × Anzahl). So bleibt der Ablauf von 008 (Vorschau → Übernehmen → Speichern) unverändert
und alles geschieht in einer Version.

## R8 Arten erweiterbar

`PositionKind` als geschlossene Aufzählung (`GENERAL`, `VEHICLE`) und je Art ein eigenes
optionales Feld mit einem Datensatz (`vehicle` → `VehicleDetails`). Eine neue Art ist eine neue
Konstante, ein neues Feld mit Datensatz, Prüfregeln und ein Formularteil; bestehende Positionen
bleiben unverändert. Umgesetzt wurde das eigene Feld statt einer versiegelten Schnittstelle
`details` mit Unterscheidungsfeld, weil Protokollpfade (`positions.<id>.vehicle.*`),
Aufbewahrungsklassen und OpenAPI damit ohne Polymorphie auskommen.

## R9 Fahrzeug-Identnummer

ISO 3779: 17 Zeichen, Ziffern und Großbuchstaben ohne I, O, Q. Fahrzeuge vor 1981 und manche
landwirtschaftliche Maschinen haben kürzere Nummern; darum: genau 17 Zeichen nach ISO, wenn die
Erstzulassung ab 1981 liegt, sonst 1 bis 17 Zeichen aus Ziffern und Großbuchstaben. Keine
Prüfziffer (in Europa nicht verpflichtend).

## R10 Kennzeichen

Deutsche Kennzeichen, auch grüne, Saison-, Oldtimer- (H) und E-Kennzeichen sowie ausländische:
darum nur Zeichenklasse und Länge (bis 15 Zeichen: Buchstaben inkl. Umlaute, Ziffern,
Bindestrich, Leerzeichen), gespeichert in Großbuchstaben. Kein Abgleich mit Registern.
