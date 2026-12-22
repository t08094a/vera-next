# Implementation Plan: Logo der Organisation für Programmoberfläche und Versicherungsschein

**Branch**: `022-organisation-logo` | **Date**: 2026-12-22 | **Spec**: [spec.md](spec.md) |
**Issue**: [#105](https://github.com/t08094a/vera-next/issues/105)

**Input**: Feature specification from `/specs/022-organisation-logo/spec.md`

## Summary

Administratoren wählen unter „Organisation“ je ein PNG- oder SVG-Logo für die Programmoberfläche
und für den Versicherungsschein. Der Server prüft die Datei am Inhalt (PNG neu geschrieben, SVG
gegen eine Positivliste ohne Text, Skripte und externe Verweise, Abmessungen 16 bis 5.000) und,
beim Versicherungsschein, die Passung in den Kopf; erst „Speichern“ übernimmt sie (research R2,
R3, R5). Das Programm-Logo steht in der Kopfzeile und ohne Anmeldung neben dem Namen der
Organisation, geladen als `<img>` von einem Endpunkt mit CSP `sandbox` (R7). Das Logo für den
Versicherungsschein zeichnet `InsuranceDocument` links oben in höchstens 25 × 40 mm, ein SVG als
Vektorzeichnung über JSVG (R1, R9); gespeicherte Dokumente bleiben unverändert. Die Höchstgröße
(0,1 bis 2,0 MB, Vorgabe 1 MB) ist einstellbar. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: neu JSVG 2.2.0 (`com.github.weisj:jsvg`, MIT) mit Prüfsummen in der
Dependency-Verification; OpenPDF (`PdfGraphics2D`) und `javax.imageio` vorhanden

**Storage**: Sammlung `organisation`: neue Dokumente `logo_program`, `logo_certificate`,
`logo_settings` ([data-model.md](data-model.md)); Rollen wie die übrigen Organisationsdokumente

**Security Standard**: OWASP ASVS 5.0 Stufe 2; berührt V5 (Datei-Upload: Größe, Typ am Inhalt,
Abmessungen, Ablage außerhalb ausführbarer Pfade, Auslieferung mit `nosniff` und CSP), V8 (nur
Administratoren ändern), V2 (Eingabeprüfung), V16 (Verlauf und Sicherheitsereignis)

**Testing**: JUnit `SvgLogoCheckTest` (jede Ablehnungsart mit Angriffsdateien: Skript, `onload`,
`foreignObject`, externe `href`, CSS `url()`/`@import`, `DOCTYPE`/Entität, `text`, Animation,
komprimiert, ohne Abmessungen; Inkscape-Datei angenommen), `PngLogoCheckTest` (Signatur, PDF mit
Endung `.png`, Abmessungen vor dem Einlesen, 16/5.000 Grenzen, Zusatzblöcke entfernt),
`InsuranceDocumentTest` (Logo im Kopf jeder Seite, Größe 25 × 40 mm, SVG als Vektor ohne
eingebettete Datei, Kopf ohne Logo unverändert), `LogoIT` (Prüfen ohne Speichern, Speichern,
Entfernen, Version, erneute Anmeldung, Verlauf, Ereignis, Höchstgröße, `TOO_LONG_FOR_DOCUMENT`,
Probedokument mit ausgewählter Datei, Auslieferung mit Kopfzeilen, Dokument einer älteren Version
byte-gleich), `AuthorizationMatrixIT`, `HttpSurfaceIT`, `DatabaseRoleIT`; Vitest (`LogoSection`,
Kopfzeile, `OrganisationIntro`); Playwright `us41-organisation-logo.spec.ts` (Administrator
`e2eadmin.20`)

**Target Platform**: wie 001

**Project Type**: Webanwendung; Module `organisation` (Prüfung, Ablage, Endpunkte), `mandate`
(Logo im Dokument), `web` (Größengrenzen), Frontend `features/admin`, `app`, `shared/ui`

**Performance Goals**: Prüfung einer Datei bis 2 MB höchstens 2 Sekunden; Probedokument wie 021

**Constraints**: Positivliste, keine Bereinigung; SVG nie inline im DOM; Höchstgröße in den
Einstellungen, Abmessungsgrenze fest (Jochen 2026-12-22); gespeicherte Dokumente unveränderlich

**Scale/Scope**: 7 neue Endpunkte, 2 geänderte, OpenAPI 1.25.0, 3 Organisationsdokumente, 1 neue
Abhängigkeit, 1 neue Nutzungsgrenze, ADR 0022

Keine offenen NEEDS CLARIFICATION: Spec am 2026-12-22 geklärt (sechs Antworten von Jochen; beim
Planen korrigiert: VERA nimmt seit 010 Fotos entgegen, SVG ist neu).

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-L1 | Gespeichertes SVG führt Skript bei allen Benutzern aus (Stored XSS) | Positivliste ohne Skripte, Ereignis-Attribute, `foreignObject`, Animation; Anzeige nur per `<img>`; Auslieferung mit CSP `default-src 'none'; sandbox`, `nosniff` | `SvgLogoCheckTest`, `LogoIT`, `HttpSurfaceIT` |
| T-L2 | SVG lädt externe Inhalte (Tracking, SSRF beim Rendern im Server) | keine externen `href`/`url()`/`@import`; JSVG mit `DENY_EXTERNAL`; kein Netzzugriff im Renderer | `SvgLogoCheckTest`, `InsuranceDocumentTest` |
| T-L3 | XXE oder Entitätenexplosion („Billion Laughs“) | StAX ohne DTD und externe Entitäten; `DOCTYPE` abgelehnt, bevor JSVG liest | `SvgLogoCheckTest` |
| T-L4 | Speicherfressende Bilder (Dekompressionsbombe) | Größe vor dem Lesen (2 MB im Filter, dann Höchstgröße), Abmessungen vor dem Einlesen, 16 bis 5.000 fest | `PngLogoCheckTest`, `SvgLogoCheckTest` |
| T-L5 | Datei anderer Art unter Bildtyp (Polyglot, PDF/HTML als `.png`) | Erkennung am Inhalt; PNG neu geschrieben, nur das neue Bild gespeichert | `PngLogoCheckTest` |
| T-L6 | Übernommenes Administratorkonto tauscht Logo (Phishing, Rufschaden) | erneute Anmeldung, Sicherheitsereignis, Verlauf mit Prüfsumme | `LogoIT` |
| T-L7 | Nicht-Administrator ändert oder liest das Logo des Versicherungsscheins | deny-by-default, nur `ADMINISTRATOR`; Programm-Logo bewusst öffentlich (Jochen) | `AuthorizationMatrixIT` |
| T-L8 | Viele Uploads belasten den Server | Nutzungsgrenze `LOGO_UPLOAD`; Größengrenzen | `LogoIT` |
| T-L9 | Dateiname oder Inhalt in Logs | keine Dateinamen angenommen; Fehler und Ereignisse ohne Inhalt | `LogoIT`, `MarkerValueLeakIT` |
| T-L10 | Neue Abhängigkeit mit Schwachstellen | nur JSVG ohne Zusatzmodule; Dependency-Verification, OSV, Dependabot | CI |
| T-L11 | Logo ändert unterschriebene Dokumente | Dokument wird beim Abschluss gespeichert (021 FR-015); kein Nachrendern | `LogoIT` |

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-L1–T-L11; Fehler verweigern, ohne Inhalte zu nennen | ✅ | ✅ |
| II Eingabeprüfung | Upload nach Größe, Typ am Inhalt, Abmessungen; Positivliste; Tests mit Angriffsdateien; außerhalb ausführbarer Pfade (Datenbank) | ✅ | ✅ |
| III Modulith | Prüfung und Ablage in `organisation`; `mandate` liest über den Port `OrganisationLogo`; keine neuen Modulabhängigkeiten | ✅ | ✅ |
| IV Lesbarkeit | getrennte Prüfer `PngLogoCheck`, `SvgLogoCheck`; Dienst `LogoService`; Zeichnen in `LogoDrawing` | ✅ | ✅ |
| V Dokumentation | ADR 0022, OpenAPI 1.25.0, Modul-README, Release-Hinweise, Betriebsdokumentation (feste Grenze) | ✅ | ✅ |
| VI Test-First | Prüfer mit Angriffsdateien zuerst, dann Ablage und Endpunkte, dann Dokument, dann UI | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E | ✅ | ✅ |
| VIII Einfachheit | kein Zwischenspeicher; eine kleine Bibliothek statt Batik; Ablehnen statt Bereinigen | ✅ | ✅ |

**Ergebnis**: bestanden.

## Project Structure

```text
specs/022-organisation-logo/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md

backend/src/main/java/de/vera/next/organisation/
├── OrganisationLogo.java, LogoImage.java, CertificateLayout.java (erweitert)
└── internal/
    ├── LogoService.java, LogoStore (in OrganisationStore), LogoSettingsValidation.java
    ├── logo/PngLogoCheck.java, SvgLogoCheck.java, LogoCheckResult.java
    └── web/LogoController.java, OrganisationController.java (GET /logo, programLogo)
backend/src/main/java/de/vera/next/mandate/internal/
├── document/InsuranceDocument.java, LogoDrawing.java      # Logo im Kopf
└── CertificateLayoutService.java, VersionDocuments.java   # Logo beim Abschluss
backend/src/main/java/de/vera/next/web/internal/RequestSizeLimitFilter.java
backend/src/main/java/de/vera/next/shared/UsageKind.java    # LOGO_UPLOAD
backend/src/test/resources/logos/                           # Angriffs- und Beispieldateien
frontend/src/features/admin/  LogoSection.tsx, OrganisationPage.tsx, organisationApi.ts
frontend/src/app/Layout.tsx, OrganisationContext.tsx
frontend/src/shared/ui/OrganisationText.tsx
frontend/e2e/us41-organisation-logo.spec.ts
docs/adr/0022-logo-upload-und-svg.md
```

## Umsetzungsreihenfolge und Risiken

1. JSVG mit Prüfsummen; `PngLogoCheck` und `SvgLogoCheck` mit Angriffsdateien.
2. Ablage, `LogoService`, Endpunkte, Größengrenzen, Nutzungsgrenze, Verlauf, Höchstgröße.
3. Logo im Kopf des Versicherungsscheins, Probedokument, Passungsprüfung, Abschluss.
4. Öffentliche Auslieferung, Kopfzeile, Anmeldeseite, Abschnitt „Logos“; E2E (Seeds und CI um
   `e2eadmin.20`), Doku.

Risiken:

- **Positivliste zu eng**: echte Logos aus Grafikprogrammen enthalten Editor-Daten; Test mit
  typischen Dateien aus Inkscape und Illustrator, Meldung nennt den Grund.
- **JSVG-Abdeckung**: seltene SVG-Funktionen (Filter) zeichnet JSVG ggf. anders als der Browser;
  Filter stehen nicht auf der Positivliste.
- **E2E und globale Daten**: das Programm-Logo ist für alle Tests sichtbar; der Test entfernt es
  am Ende, andere Tests prüfen die Kopfzeile nicht auf Gleichheit.

## Complexity Tracking

Keine Abweichungen.
