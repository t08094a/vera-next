# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 010

**Stand**: 2026-12-13 · **Grundlage**: die asvs-level2.md aus 001 bis 009 · **Maßstab**:
001-FR-048

**Umfang**: Positionen im verschlüsselten Mandatsinhalt, sechs Endpunkte unter
`/api/mandates/{id}/positions` (anlegen, ändern, entfernen; Foto hochladen, abrufen, entfernen),
Sammlung `mandate_photos`, Bereich „Positionen“ auf der Mandatsseite.

| ASVS-Bereich | Befund | Lösung | Nachweis |
|--------------|--------|--------|----------|
| V8 Autorisierung: Objektebene | Positionen und Fotos fremder Mandate über geratene Kennungen | jede Anfrage lädt das Mandat über die Zuständigkeit (001 FR-013); Foto nur über Mandat + Position; 404 wie nicht vorhanden | `MandatePositionsIT` „Fremde Vertrauensperson …“, `AuthorizationMatrixIT` (sechs neue Operationen) |
| V5 Dateien: Typ und Inhalt | schadhafte Bilddatei, SVG/HTML, Polyglot | nur JPEG/PNG nach Signatur, Content-Type der Anfrage nur `image/jpeg`/`image/png` (sonst 415); dekodiert und neu als JPEG geschrieben; Antwort `image/jpeg`, `nosniff`, `inline` | `PhotoProcessingTest` „Kein Bild, SVG, HTML und Polyglot …“, `MandatePositionsIT` |
| V5 Dateien: Größe | Speicher erschöpfen, Dekompressionsbombe | 10 MB nur auf dem Foto-Pfad, sonst 64 KB; Maße vor dem Dekodieren, ≤ 40 MP; höchstens zwei Verarbeitungen gleichzeitig; Limit `PHOTO_UPLOAD` 200/Tag | `PhotoProcessingTest` „Zu viele Pixel …“, `RequestSizeLimitFilter` |
| V14 Datenschutz: Metadaten | Standort und Gerät im Foto | Neuschreiben nur der Pixel; EXIF/GPS entfallen; Ausrichtung vorher angewendet | `PhotoProcessingTest` „EXIF wird entfernt …“ |
| V14 Datenschutz: Speicherung | Fotos im Klartext in Datenbank und Sicherung | Bild und Vorschau mit dem `dataKey` des Mandats verschlüsselt (Kennung des Fotos als zusätzliche Daten); Schlüsselwechsel verschlüsselt um | `MandatePositionsIT`, `KeyMaintenance` |
| V14 Datenschutz: Löschung | Foto bleibt nach Löschung | Ersetzen/Entfernen löscht das Dokument; Fehlanlage, Widerspruch, X+4 und Tombstone entfernen alle Fotos des Mandats; täglicher Lauf entfernt Waisen | `MandatePositionsIT` „Löschung als Fehlanlage …“, `RetentionFieldsTest` |
| V14 Datenschutz: Zwischenspeicher | Fotos im Browser- oder Proxy-Cache | `Cache-Control: no-store` wie alle API-Antworten | `MandatePositionsIT` |
| V2 Validierung: Positivliste | Titel, Texte, Kennzeichen, FIN, Beträge | Textregeln wie 001, Kennzeichen nur Buchstaben/Ziffern/`-`/Leerzeichen, FIN nach ISO 3779 ab 1981, Ganzzahlen streng, Beträge ohne Rundung; unbekannte Felder 400 | `PositionValidationTest`, `PositionSumsTest` |
| V8 Geschäftslogik: Summen | zu niedrige Summe (Beitrag) | Server rechnet Summen mit Positionen; abweichende Eingabe 422 `COMPUTED_FROM_POSITIONS` mit Ereignis `INPUT_REJECTED`; Höchstbetrag je Summe | `MandatePositionsIT` |
| V8 Nebenläufigkeit | gleichzeitige Änderungen | Version des Mandats, `STALE_VERSION` 409 | `MandatePositionsIT` |
| V16 Protokollierung | Nachvollziehbarkeit | Änderungsprotokoll je Feld `positions.<id>.…`; Foto nur als Kennung, nie Inhalt | `MandatePositionsIT` |
| V13 Konfiguration: Datenbankrechte | neue Sammlung | `veraApp` mit `remove` nur auf `mandate_photos`; Löschrolle `find`, `remove` | `DatabaseRoleIT` (010) |
| V1 Kodierung: Ausgabe | XSS über Titel/Kennzeichen | React gibt Text aus; kein HTML | `PositionsSection.test.tsx` |
| V3 Web-Frontend: CSRF | Upload per `PUT` mit Binärkörper | CSRF-Token auch beim Upload (`apiUpload`) | `AuthorizationMatrixIT` (CSRF über alle Operationen) |
