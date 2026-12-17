# Implementation Plan: Erntewert-Berechnung

**Branch**: `claude/feature-014-umsetzung-1797531436` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/014-erntewert-berechnung/spec.md`

## Summary

Unter „1. Erntewerte“ gibt es nur noch die neue Positionsart „Erntewert“ mit Fruchtart. Für
Getreide, Stroh, Futter, Hackfrüchte und Sonderkulturen rechnet der Server Fläche × Ertrag ×
Preis, für Futterzukauf und Silomais Menge × Preis; Vorräte und Aufräumarbeiten bleiben Beträge.
Bei optierenden Mandaten gilt der Preis netto und der Betrag wird auf volle 50 € aufgerundet,
sichtbar mit ungerundetem Wert. Die Spanne der Aufräumarbeiten (Vorgabe 7,5–30 %) pflegen
Administratoren auf der Seite „Prüfgrenzen“ aus 013. Ein neues Modul `reference` holt monatlich
amtliche Hektarerträge von Destatis (GENESIS-Online, Token) und die Getreide- und
Ölsaatenpreise aus dem LfL-Preistelegramm (PDF, ohne KI) und zeigt sie nur als Orientierung.
Wichtigste Befunde der Recherche: Das Telegramm enthält nur sechs Zeilen (B-Weizen, Braugerste,
Futtergerste, Körnermais, Raps, Sojabohnen), netto; die LfL erlaubt Weiterverwendung nur mit
Einwilligung, deshalb ist der Preisabruf bis dahin ausgeschaltet. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript
5.9 (`strict`), Node 26

**Primary Dependencies**: neu `org.apache.pdfbox:pdfbox:3.0.8` (nur Modul `reference`, ADR 0016);
sonst unverändert (HTTP über `java.net.http.HttpClient` wie 007)

**Storage**: Positionen weiter in `MandateContent` (verschlüsselt); `sum_limits` um zwei Felder
erweitert; drei neue Sammlungen `reference_yields`, `reference_price_issues`,
`reference_status` (neue Rechte der Rolle `veraApp`)

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V1/V2 (Eingabeprüfung, Rechnung am
Server), V5 (Verarbeitung fremder Dateien), V8 (Autorisierung), V12 (ausgehende Verbindungen),
V13 (Geheimnis `VERA_GENESIS_TOKEN`), V15 (Abhängigkeiten), V16 (Protokoll) –
[asvs-level2.md](asvs-level2.md)

**Testing**: JUnit `HarvestCalculationTest`, `HarvestValidationTest`,
`PositionVatConversionTest`, `MandateHarvestIT`, `SumLimitsIT`, `LfLOverviewPageTest`,
`PriceTelegramTest` (synthetisches PDF), `GenesisYieldsTest` (Fixture), `ReferenceUpdateIT`
(lokaler HTTP-Server), `AuthorizationMatrixIT`, `ModuleTests`; Vitest `harvest.test.ts`,
`sumLimits.test.ts`, `PositionsSection.test.tsx`, `VatConversionPreview.test.tsx`,
`SumLimitsPage.test.tsx`; Playwright `us33-erntewert.spec.ts`

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `organisation`, neues Modul `reference`,
`export`

**Performance Goals**: Betrag sofort im Formular (< 50 ms, lokal); Abruf höchstens einmal am
Tag, PDF-Auswertung < 5 s

**Constraints**: keine Gleitkommarechnung; Fremddaten nie in Mandaten; PDF nie gespeichert;
Abruf nur zu festen Origins über HTTPS ohne Weiterleitungen; CSP unverändert

**Scale/Scope**: 1 neue Positionsart mit 9 Fruchtarten, 2 neue Endpunkte, 3 geänderte, 1 neues
Modul, OpenAPI 1.17.0, Export-Format ergänzt

## Threat Model

**Schützenswert**: Richtigkeit der Erntewerte und Summe 1 (Unter-/Überversicherung);
Vertraulichkeit der Mandatsdaten; Verfügbarkeit und Integrität des Servers beim Verarbeiten
fremder Dateien; Geheimnis `VERA_GENESIS_TOKEN`; Rechtssicherheit bei Fremddaten.

**Vertrauensgrenzen**: Browser ↔ Server (wie bisher); Server → `genesis.destatis.de` und
`www.lfl.bayern.de` (neu, Antworten nicht vertrauenswürdig).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-E1 | Manipulierter Betrag im Browser | Server rechnet, ignoriert `amount` bei berechneten Fruchtarten (FR-005) | `MandateHarvestIT` |
| T-E2 | Falsche Beträge durch Rundung | `BigDecimal`/`BigInt`, eine Rundung auf Cent, 50-€-Aufrundung nur bei optierend; gemeinsame Testfälle Front/Back, Altsystem-Vergleich (SC-001) | `HarvestCalculationTest`, `harvest.test.ts` |
| T-E3 | Ungültige Eingaben (negativ, Exponent, Markup, falsche Felder je Fruchtart) | Positivliste je Fruchtart, Format, Bereich; Schema `additionalProperties: false` | `HarvestValidationTest` |
| T-E4 | Position falscher Art unter Summe 1 bzw. Erntewert unter anderer Summe | 422 `KIND_NOT_ALLOWED` | `MandateHarvestIT` |
| T-E5 | Bösartiges PDF (Speicher, Rechenzeit, Parserfehler) | ≤ 5 MB, `%PDF-`, ≤ 10 Seiten, Speicher 32 MB, Zeitlimit, nur Text; PDFBox aktuell, Abhängigkeitsprüfung in CI; Fehler → Ablehnung, kein Absturz | `PriceTelegramTest`, ADR 0016 |
| T-E6 | Gefälschte oder veränderte Quelle (Übersichtsseite zeigt auf Fremd-URL, falsche Zahlen) | nur HTTPS, feste Origins, keine Weiterleitungen, Pfad-Positivliste; Plausibilität je Zeile, ganze Ausgabe ablehnen; Werte nur Anzeige, nie eingesetzt; Sicherheitsereignis bei Ablehnung | `LfLOverviewPageTest`, `ReferenceUpdateIT` |
| T-E7 | Abfluss des GENESIS-Tokens | Umgebungsvariable, nur im Header, nie im Log/Fehlertext; `toString` ohne Token | `GenesisYieldsTest` |
| T-E8 | Unbefugte Änderung der Spanne | wie 013: Administrator, erneute Anmeldung, Version, Verlauf, Ereignis | `SumLimitsIT`, `AuthorizationMatrixIT` |
| T-E9 | Ausspähen des Abrufstands | Status nur für Administratoren; Vertrauenspersonen sehen nur aktuelle Werte | `AuthorizationMatrixIT` |
| T-E10 | Rechtsverstoß (Nutzung der LfL-Daten ohne Einwilligung) | Abruf standardmäßig aus, Einschalten erst nach Einwilligung (R8), Quellenangabe | R-21, `docs/operations` |
| T-E11 | XSS über Fremdtexte | keine Fremdtexte übernommen, nur Zahlen und feste Schlüssel; React-Escaping | `PriceTelegramTest` |

Restrisiken: plausible, aber falsche Referenzwerte (nur Orientierung, Quelle sichtbar);
Layoutänderung des Telegramms stoppt die Preise bis zur Anpassung (Hinweis FR-021).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; Fremddaten nur Anzeige; Token als Geheimnis; Abruf abschaltbar | ✅ | ✅ |
| II Eingabeprüfung | Positivliste je Fruchtart am Server; PDF/CSV als nicht vertrauenswürdig geprüft (Größe, Typ nach Inhalt, Plausibilität) | ✅ | ✅ |
| III Modulith | neues Modul `reference` ohne Abhängigkeit von `mandate`; `mandate` unabhängig von `reference`; Spanne in `organisation`; `ModuleTests` | ✅ | ✅ |
| IV Lesbarkeit | Fruchtart als Aufzählung mit Regel je Wert; Rechnung in einer Klasse | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc, Modul-README `reference`, ADR 0016 (PDFBox, Fremdquellen), `contracts/`, Betrieb (Hosts, Schalter, Token, Atlas), `release-notes.md` | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | Positionen statt fester Zeilen; Erträge ohne Historie; kein eigener Hinweisdienst (Status auf „Prüfgrenzen“) | ✅ | ✅ |

**Ergebnis**: bestanden. Neue Abhängigkeit begründet in ADR 0016 (siehe Complexity Tracking).

## Project Structure

### Documentation (this feature)

```text
specs/014-erntewert-berechnung/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/api.md        # Delta zu openapi.yaml 1.17.0
├── contracts/ui.md         # Formular, Liste, Hinweise, Verwaltung
├── asvs-level2.md
├── security-review.md      # bei der Umsetzung
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/mandate/internal/
├── PositionKind.java                 # + HARVEST
├── HarvestDetails.java, CropType.java, HarvestYieldUnit.java   # neu
├── HarvestCalculation.java           # neu: Betrag, netto, 50-€-Aufrundung (R2)
├── Position.java, PositionDraft.java, MandatePositions.java    # Regeln R1, R3, R4
├── PositionVatConversion.java        # berechnete Erntewerte (FR-010)
├── validation/                       # Prüfung HarvestInput je Fruchtart
├── MandateExportService.java, RetentionFields.java             # Export, Aufbewahrung
└── web/ (Views, Inputs)
backend/src/main/java/de/vera/next/organisation/internal/       # Spanne in sum_limits (FR-012)
backend/src/main/java/de/vera/next/reference/                   # neues Modul
├── README.md, package-info.java
└── internal/
    ├── ReferenceUpdate.java          # Zeitplan, Ablauf, Status (R9)
    ├── genesis/GenesisClient.java, GenesisYields.java          # R6
    ├── lfl/LfLOverviewPage.java, PriceTelegram.java            # R7
    ├── ReferenceStore.java           # drei Sammlungen
    └── web/ReferenceController.java, AdminReferenceController.java
frontend/src/features/mandates/
├── harvest.ts (+ .test.ts)           # neu: Rechnung, Texte, „darunter“
├── referenceApi.ts                   # neu
├── PositionForm.tsx, PositionsSection.tsx (+ tests)            # Erntewert-Felder, Referenzhinweise
├── MandateDetailPage.tsx, sumLimits.ts (+ tests)               # „darunter“, Hinweis Spanne
└── VatConversionPreview.tsx, vatConversion.ts (+ tests)        # FR-010/011
frontend/src/features/admin/SumLimitsPage.tsx (+ test)          # Spanne, Referenzwerte, Historie
specs/001-mandatsverwaltung/contracts/openapi.yaml              # 1.17.0
specs/005-export-finanzbehoerde/contracts/export-format.md      # Gruppe erntewert
frontend/e2e/us33-erntewert.spec.ts                             # neu
docs/adr/0016-referenzwerte-und-pdf-auswertung.md
docs/risk-acceptance.md (R-21), docs/operations/maintenance.md, atlas-rolle-veraapp.md, release-notes.md
backend/gradle/libs.versions.toml, gradle/verification-metadata.xml
```

**Structure Decision**: bestehende Webanwendung; Erntewert im Modul `mandate` nach dem Muster
`MACHINE` (011), Spanne im Modul `organisation` (013), externe Referenzwerte im neuen Modul
`reference` nach dem Muster des Bankverzeichnisses (007).

## Umsetzungsreihenfolge und Risiken

1. Rechnung und Prüfung (`HarvestCalculation`, `HarvestValidation`) mit gemeinsamen Testfällen.
2. Positionsart `HARVEST` im Backend, OpenAPI, Export, Aufbewahrung (US1).
3. Formular, Liste, Umrechnung optierend (US1, FR-010/011).
4. Spanne und Hinweis, „darunter“ (US2, FR-012).
5. Modul `reference`: GENESIS, LfL, Zeitplan, Status, Endpunkte (FR-013 bis FR-021).
6. Anzeige der Referenzwerte, Verwaltungsseite.
7. E2E, Doku, ADR, Sicherheitsprüfung; Prüfung gegen echte Quellen (Hosts freigeben).

Risiken: Tabellenkennung und Spalten der GENESIS-Tabelle sowie das Layout der Telegramm-PDFs
sind nur über Dritte geprüft (Hosts in der Entwicklungsumgebung gesperrt); eigene Aufgabe zur
Prüfung mit echten Antworten. Einwilligung der LfL steht aus (R-21). Die zehn Altsystem-Erntewerte
(SC-001) lassen sich nur auf „buero“ vergleichen.

## Complexity Tracking

| Abweichung | Warum nötig | Einfachere Alternative verworfen, weil |
|-----------|-------------|-----------------------------------------|
| Neue Abhängigkeit PDFBox | Preistelegramm gibt es nur als PDF (FR-017) | eigener Parser unsicherer; `pdftotext` braucht Fremdprozess im Container |
| Neues Modul `reference` | externe Daten mit eigenem Lebenszyklus | in `banking`/`organisation` fachfremd (Konstitution III) |
