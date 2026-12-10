# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 008

**Stand**: 2026-12-10 · **Grundlage**: die asvs-level2.md aus 001 bis 007 · **Maßstab**:
001-FR-048

**Umfang**: Erklärung, Vorschau und Druck im Frontend; dazu die Pflege der Sätze durch
Administratoren mit drei Endpunkten (`GET /api/organisation/vat-rates`,
`GET`/`PUT /api/admin/organisation/vat-rates`) und einem Dokument in der Sammlung
`organisation`. Die Änderung des Mandats selbst bleibt unverändert.

| ASVS-Bereich | Befund | Lösung | Nachweis |
|--------------|--------|--------|----------|
| V2 Validierung: Server maßgeblich | Browser rechnet Beträge um | Übernahme setzt nur Formularwerte; Server prüft und protokolliert jede Speicherung wie bisher (FR-007) | `VatConversionPreview.test.tsx` (gesendete Werte), bestehende `UpdateMandateIT` |
| V3 Web-Frontend: Ausgabe kodieren | Name des Versicherungsnehmers im Druckblatt | React-Textausgabe, kein `dangerouslySetInnerHTML` | Test mit `<script>` im Namen |
| V3 Web-Frontend: CSP | neues Stylesheet | gebündelte Datei, `style-src 'self'` unverändert, keine Inline-Styles | E2E `us30` (Druckbild greift unter echter CSP) |
| V14 Datenschutz: Datenminimierung | Papier/PDF verlässt VERA | Blatt nur mit Nummer, Name, Summen; keine IBAN, Anschrift, Kontaktdaten, Bemerkungen (FR-009) | Komponententest, E2E `us30` |
| V14 Datenschutz: keine Weitergabe an Dritte | PDF-Dienste wären üblich | Druckdialog des Browsers, keine Datei auf dem Server, keine externen Ressourcen (FR-010) | E2E `us30` (alle Anfragen aufgezeichnet) |
| V2 Validierung: Positivliste | Sätze, Zeiträume und Texte der Administratoren | Satz als Text nach Muster, 0,1 bis 99,9; Tage streng `yyyy-MM-dd` im Bereich 1968–2199, Ende nicht vor Beginn, keine Überschneidung je Satzart; Texte NFC, Zeichen-Positivliste, Länge, Bezeichnung eindeutig; genau eine vorausgewählt; Anzahl begrenzt (6 × 20); unbekannte Felder 400 | `VatRateValidationTest`, `VatRatesIT` |
| V8 Autorisierung | wer darf Sätze ändern | Lesen: Vertrauenspersonen und Administratoren; Ändern: nur Administratoren | `AuthorizationMatrixIT`, `VatRatesIT` |
| V6/V7 Authentisierung: erneute Anmeldung | sicherheitsrelevante Änderung | erneute Anmeldung ≤ 5 min vor `PUT` (wie 006) | `VatRatesIT` (403 `REAUTHENTICATION_REQUIRED`) |
| V16 Protokollierung | Änderung der Sätze | Verlauf mit altem und neuem Stand, Sicherheitsereignis `ORGANISATION_CHANGED` (Art `VAT_RATES`) | `VatRatesIT` |
| V8 Nebenläufigkeit | gleichzeitige Änderungen | Version, `STALE_VERSION` 409 | `VatRatesIT` |
