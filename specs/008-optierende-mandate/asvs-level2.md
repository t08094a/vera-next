# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 008

**Stand**: 2026-12-10 · **Grundlage**: die asvs-level2.md aus 001 bis 007 · **Maßstab**:
001-FR-048

**Umfang**: 008 ändert nur das Frontend (Erklärung, Vorschau, Druck). Kein Endpunkt, keine
Eingabe am Server, keine Datenhaltung kommt hinzu; die Kapitel V2 (Validierung), V8
(Autorisierung), V16 (Protokollierung) gelten unverändert über die bestehende Änderung des
Mandats.

| ASVS-Bereich | Befund | Lösung | Nachweis |
|--------------|--------|--------|----------|
| V2 Validierung: Server maßgeblich | Browser rechnet Beträge um | Übernahme setzt nur Formularwerte; Server prüft und protokolliert jede Speicherung wie bisher (FR-007) | `VatConversionPreview.test.tsx` (gesendete Werte), bestehende `UpdateMandateIT` |
| V3 Web-Frontend: Ausgabe kodieren | Name des Versicherungsnehmers im Druckblatt | React-Textausgabe, kein `dangerouslySetInnerHTML` | Test mit `<script>` im Namen |
| V3 Web-Frontend: CSP | neues Stylesheet | gebündelte Datei, `style-src 'self'` unverändert, keine Inline-Styles | E2E `us30` (Druckbild greift unter echter CSP) |
| V14 Datenschutz: Datenminimierung | Papier/PDF verlässt VERA | Blatt nur mit Nummer, Name, Summen; keine IBAN, Anschrift, Kontaktdaten, Bemerkungen (FR-009) | Komponententest, E2E `us30` |
| V14 Datenschutz: keine Weitergabe an Dritte | PDF-Dienste wären üblich | Druckdialog des Browsers, keine Datei auf dem Server, keine externen Ressourcen (FR-010) | E2E `us30` (alle Anfragen aufgezeichnet) |
