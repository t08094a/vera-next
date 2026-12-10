# Implementation Plan: Optierende Mandate

**Branch**: `008-optierende-mandate` | **Date**: 2026-12-10 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/008-optierende-mandate/spec.md`

## Summary

Das bestehende Feld „Optierend“ (`vatDeductible`) bekommt eine aufklappbare Erklärung mit
Schwerpunkt Landwirte (§ 24 UStG) und einen Hinweis bei den Versicherungssummen. Stellt die
Vertrauensperson ein gespeichertes Mandat bei der Bearbeitung auf „Ja“, zeigt das Formular eine
Vorschau der Summen ohne Umsatzsteuer mit wählbarem Satz (19 % vorausgewählt, 7 % mit
Erläuterung; Häusliches Inventar ausgenommen), übernimmt sie auf
Wunsch in die Felder und lässt sie als Blatt drucken oder über den Druckdialog als PDF sichern.
Gespeichert wird wie bisher über die Änderung des Mandats. Die angebotenen Sätze pflegen
Administratoren auf einer neuen Verwaltungsseite (FR-012, FR-013; research R9); der Server
speichert sie in der Sammlung `organisation` mit Verlauf und Protokoll.
Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: TypeScript 5.9.3 (`strict`), Node 26; Java 25 unberührt

**Primary Dependencies**: unverändert (React 19.3, React Router 8.5, Vite); keine neue
Abhängigkeit

**Storage**: neues Dokument `vat_rates` in der bestehenden Sammlung `organisation`, Verlauf in
`organisation_history`; keine neue Sammlung, keine neuen Rechte der Rolle `veraApp`

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V3 (Web-Frontend), V14 (Datenschutz,
Datenminimierung im Druck) – [asvs-level2.md](asvs-level2.md)

**Testing**: Vitest und Testing Library (Umrechnung, Vorschau, Erklärung, Druck), Playwright
(E2E US1 bis US3); JUnit `VatRateValidationTest`, `VatRatesIT`, `AuthorizationMatrixIT`.

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Frontend und Modul `organisation` im Backend

**Performance Goals**: Vorschau ohne merkliche Verzögerung (< 50 ms, rein lokal)

**Constraints**: keine Gleitkommarechnung (contracts/ui.md 001); keine Anfrage an Dritte, keine
zusätzliche Anfrage an den Server außer dem Laden der Sätze (SC-004); CSP `style-src 'self'` (gebündeltes Stylesheet,
keine Inline-Styles)

**Scale/Scope**: 1 neues Rechenmodul, 2 neue Komponenten (Erklärung, Vorschau mit Druckblatt),
1 Stylesheet für den Druck, 2 geänderte Seiten (Formular, Bearbeiten), 1 neue
Verwaltungsseite `/verwaltung/steuersaetze`; 3 neue Endpunkte (OpenAPI 1.10.0)

## Threat Model

**Schützenswert**: Name des Versicherungsnehmers, Mandatsnummer und Summen im Druckblatt;
Richtigkeit der Summen (falsche Umrechnung = Unter- oder Überversicherung); Richtigkeit der
gepflegten Sätze.

**Vertrauensgrenzen**: Browser der Vertrauensperson ↔ Server (unverändert); Druckdialog bzw.
PDF-Datei verlässt VERA in die Hand der Vertrauensperson.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-O1 | Umgehung oder Manipulation der Umrechnung im Browser | Umrechnung ist nur Vorschlag; der Server prüft jede Speicherung wie bisher (001 FR-022), berechnet Gesamtsummen selbst und protokolliert alte und neue Werte | bestehende `UpdateMandateIT`, `MandateInputValidationTest` |
| T-O2 | Falsche Beträge durch Rundung | Ganzzahlrechnung in Cent mit `BigInt`, Grenzfälle getestet | `vatConversion.test.ts` (SC-001) |
| T-O3 | Mehr Personendaten auf Papier als nötig | Blatt enthält nur Mandatsnummer, Name, Summen (FR-009) | `VatConversionPreview.test.tsx`, E2E `us30` |
| T-O4 | Daten an Dritte (PDF-Dienste, Schriftarten, Bilder) | Druck nur über den Browser, keine externen Ressourcen, CSP unverändert | E2E `us30` zeichnet alle Anfragen auf |
| T-O5 | Ausgabe von Eingaben ins Blatt (XSS) | React gibt Text aus, kein `dangerouslySetInnerHTML`; Name kommt aus dem gespeicherten, geprüften Mandat | Lint-Regel, Komponententest mit `<script>` im Namen |
| T-O6 | Veraltetes Blatt wird für gültig gehalten | Kennzeichnung „Vorschau – noch nicht gespeichert“ und Datum | Komponententest |
| T-O7 | Irreführende Rechtsauskunft | Erklärung mit Quellen, Hinweis „keine Steuerberatung“ und Vorrang der Bedingungen der Brandversicherung | Review durch Jochen (Abnahme) |
| T-O8 | Schadcode oder Täuschung über Texte der Sätze (Markup, Steuerzeichen, Bidi) | Positivliste am Server, NFC, Länge; Ausgabe als Text | `VatRateValidationTest`, `VatRatesIT` (Markup 422) |
| T-O9 | Unbefugte oder heimliche Änderung der Sätze (z. B. übernommenes Admin-Konto setzt 50 %) | nur Rolle Administrator, erneute Anmeldung ≤ 5 min, Version, Verlauf mit altem und neuem Stand auf der Seite „Organisation“, Sicherheitsereignis; Vorschau ist nur Vorschlag, gespeichert wird jede Summe einzeln geprüft und protokolliert | `VatRatesIT`, `AuthorizationMatrixIT` |
| T-O10 | Sätze nicht ladbar | Vorschau meldet es und rechnet nicht; nichts wird mit einem geratenen Satz umgerechnet | `VatConversionPreview.test.tsx` |

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; neue Endpunkte nur mit Rollenprüfung und erneuter Anmeldung; kein Datenabfluss; Datenminimierung im Druck | ✅ | ✅ |
| II Eingabeprüfung | Sätze nach Positivliste am Server (R9); Server prüft übernommene Beträge wie jede Änderung | ✅ | ✅ |
| III Modulith | Sätze im Modul `organisation` (intern), keine neue Abhängigkeit zwischen Modulen; Frontend in `mandates` und `admin` | ✅ | ✅ |
| IV Lesbarkeit | Sätze als benannte Tabelle; Formatter und Linter wie bisher | ✅ | ✅ |
| V Dokumentation | TSDoc; `contracts/ui.md`; `release-notes.md`; ADR nicht nötig (keine Architekturentscheidung über R7 hinaus, in research festgehalten) | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test | ✅ | ✅ |
| VII Testschichten | Unit (Rechnung), Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine Bibliothek, kein Server-PDF; Sätze in bestehender Sammlung statt neuer | ✅ | ✅ |

**Ergebnis**: bestanden. Sicherheitsprüfung als kurze Ergänzung ([security-review.md](security-review.md)).

## Project Structure

### Documentation (this feature)

```text
specs/008-optierende-mandate/
├── spec.md
├── research.md
├── plan.md
├── contracts/ui.md
├── asvs-level2.md
├── security-review.md
├── tasks.md
└── checklists/requirements.md
```

### Source Code (repository root)

```text
frontend/src/
├── main.tsx                                  # importiert print.css
├── print.css                                 # neu: Druckbild nur Blatt
└── features/mandates/
    ├── vatConversion.ts (+ .test.ts)         # neu: Sätze, Umrechnung in Cent
    ├── VatExplanation.tsx (+ .test.tsx)      # neu: Erklärung „Optierend“
    ├── VatConversionPreview.tsx (+ .test.tsx)# neu: Vorschau, Übernahme, Druckblatt
    ├── MandateForm.tsx (+ .test.tsx)         # Erklärung, Hinweise, Vorschau einbinden
    ├── MandateEditPage.tsx                   # gibt Mandatsnummer, Name, gespeicherten Wert weiter
    └── vatRatesApi.ts                        # neu: Sätze laden
frontend/src/features/admin/
    ├── VatRatesPage.tsx (+ .test.tsx)        # neu: Verwaltungsseite Umsatzsteuersätze
    ├── organisationApi.ts, AdminNav.tsx      # Endpunkte, Link
    └── OrganisationPage.tsx                  # Verlauf zeigt VAT_RATES
backend/src/main/java/de/vera/next/organisation/internal/
    ├── VatRateKind/Period/VatRate, …Input    # neu: Satzarten mit Zeiträumen, ausgelieferte Sätze
    ├── VatRateValidation.java                # neu: Positivliste (R9)
    ├── OrganisationService/Store/Collections # Speichern, Version, Verlauf, Ereignis
    └── web/…Controller, OrganisationViews    # GET/PUT
specs/001-mandatsverwaltung/contracts/openapi.yaml # 1.10.0
frontend/e2e/us29-optierend-anlegen.spec.ts   # neu
frontend/e2e/support/mandates.ts              # createFarmMandate
frontend/e2e/us30-optierend-umstellen.spec.ts # neu (inkl. Druck)
docs/release-notes.md
```

## Umsetzungsreihenfolge und Risiken

1. Rechnung (`vatConversion.ts`) mit Tests, Sätze als Liste.
2. Erklärung und Hinweise (US1).
3. Vorschau und Übernahme (US2).
4. Druckblatt und Stylesheet (US3).
5. E2E, Doku, Sicherheitsprüfung.

Satz (R4) von Jochen am 2026-12-10 entschieden: Auswahl nach geltendem Recht, 19 %
vorausgewählt. Pflege durch Administratoren (R9) ebenfalls am 2026-12-10 entschieden.

## Complexity Tracking

Keine Abweichungen.
