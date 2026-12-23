# Sicherheitsprüfung 022: Logo der Organisation

**Stand**: 2026-12-22, nach der Umsetzung (tasks.md T032). Prüfmaßstab: Threat Model in
[plan.md](plan.md) (T-L1 bis T-L11), [checklists/security.md](checklists/security.md), OWASP ASVS
5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-L1 | Gespeichertes SVG führt Skript aus | Positivliste ohne Skripte, Ereignis-Attribute, `foreignObject`, Animation, Verarbeitungsanweisungen; Anzeige nur per `<img>`; Auslieferung mit CSP `default-src 'none'; sandbox`, `nosniff`, `inline` | `SvgLogoCheckTest`, `LogoIT.publicProgramLogo`, `Layout.test.tsx` | erfüllt |
| T-L2 | Externe Inhalte, SSRF beim Zeichnen | keine externen `href`, `url()`, `@import`; JSVG mit `DENY_EXTERNAL` | `SvgLogoCheckTest` (external-image, external-use, css-url, css-import) | erfüllt |
| T-L3 | XXE, Entitätenexplosion | StAX ohne DTD und externe Entitäten; `DOCTYPE` abgelehnt, bevor JSVG liest | `SvgLogoCheckTest` (doctype, billion-laughs) | erfüllt |
| T-L4 | Speicherfressende Bilder | 2.000.000 Byte im Filter, dann Höchstgröße; Abmessungen vor dem Einlesen, 16 bis 5.000 fest; eingebettete PNG ebenso | `PngLogoCheckTest`, `SvgLogoCheckTest`, `RequestSizeLimitFilterTest` | erfüllt |
| T-L5 | Polyglot, falscher Typ | Erkennung am Inhalt; PNG neu geschrieben ohne Zusatzblöcke | `PngLogoCheckTest` (pdf-as.png, Textblock entfernt) | erfüllt |
| T-L6 | Übernommenes Administratorkonto tauscht Logo | erneute Anmeldung, Sicherheitsereignis, Verlauf mit Prüfsumme; Schutzgrenzen nicht änderbar | `LogoIT.storeReplaceRemove` | erfüllt |
| T-L7 | Nicht-Administrator ändert oder liest Logo des Versicherungsscheins | deny-by-default, `Administrator.current()`; Programm-Logo bewusst öffentlich | `AuthorizationMatrixIT`, `LogoIT.onlyAdministrators` | erfüllt |
| T-L8 | Viele Uploads | Nutzungsgrenze 60 je Stunde über Prüfen, Probedokument und Speichern | `LogoIT.usageLimit` | erfüllt |
| T-L9 | Inhalt oder Dateiname in Logs | keine Dateinamen angenommen; Codes ohne Inhalte; Verlauf nur Typ/Größe/Prüfsumme | `LogoIT.noContentInLogs`, `LogoIT.refusals` | erfüllt |
| T-L10 | Neue Abhängigkeit | nur `com.github.weisj:jsvg` 2.2.0 ohne Abhängigkeiten, Prüfsummen, OSV in der CI | `verification-metadata.xml`, CI | erfüllt |
| T-L11 | Logo ändert unterschriebene Dokumente | Dokument wird beim Abschluss gespeichert; nicht zeichenbares Logo wird ausgelassen, Abschluss gelingt | `VersionDocumentIT.certificateLogo` | erfüllt |

## Weitere Punkte

- **Fehlerbehandlung**: Eine fehlende erneute Anmeldung ergab bei den Logo-Endpunkten zunächst 500;
  behoben mit `ReauthenticationAdvice` für beide Verwaltungs-Controller (gefunden von `LogoIT`).
- **Layout**: Mit 40 mm Logo passte ein üblicher Briefkopf nicht in den Kopf; daneben stehen die
  Zeilen enger (Jochen 2026-12-22), ohne Logo bleibt der Kopf unverändert (`InsuranceDocumentTest`).

## Nach dem Code-Review (Jochen 2026-12-22: alle sieben Korrekturen)

| Befund | Korrektur | Nachweis |
|---|---|---|
| Inhalte in `<metadata>` und Editor-Daten ungeprüft (versteckter Text per `<use>`, Skripte) | dort SVG-/HTML-Elemente, `script` und `on*` abgelehnt | `SvgLogoCheckTest` (metadata-hidden, metadata-script) |
| Abschluss scheitert, wenn Logo und Briefkopf gleichzeitig geändert werden und zusammen nicht passen | Rückfall ohne Logo auch bei zu langem Kopf | `VersionDocumentIT.logoLeftOutWhenHeadTooLong` |
| Dokument mit großem PNG über 5 MB | Logo abgelehnt, wenn das Probedokument über 4 MB liegt; Rückfall ohne Logo beim Abschluss | `OrganisationService.requireLogoFits`, `VersionDocuments` |
| Behandlung der erneuten Anmeldung ohne Rangfolge | `@Order(HIGHEST_PRECEDENCE)` | `LogoIT.storeReplaceRemove`, `OrganisationIT` |
| Öffentliche Angaben lasen das ganze Logo je Seitenaufruf | nur Prüfsumme gelesen; 304 vor dem Laden des Bildes | `LogoIT.publicProgramLogo` |
| CSS-Maskierung (`\\75rl(`) | Rückstrich in Stilangaben abgelehnt | `SvgLogoCheckTest` (css-escape) |
| Beliebig viele eingebettete PNG | höchstens eines je SVG | `SvgLogoCheckTest.refusesSecondEmbeddedImage` |
