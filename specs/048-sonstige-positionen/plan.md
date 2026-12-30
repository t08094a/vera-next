# Implementation Plan: „Sonstige“ Positionen vorschlagen und auswerten

**Branch**: `b-/project-thread-8b4dhu` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md) |
**Issue**: [#90](https://github.com/t08094a/vera-next/issues/90)

**Input**: Feature specification from `/specs/048-sonstige-positionen/spec.md`

## Summary

Beim Speichern einer freien Position kann die Vertrauensperson sie vorschlagen; `mandate` veröffentlicht dafür ein Ereignis, `catalog` legt
in derselben Transaktion den Vorschlag an (research R2). Geschäftsführer oder Administrator nimmt an, führt zusammen oder lehnt ab. Für die Auswertung liest
`mandate` alle laufenden Mandate und gibt über eine schmale Schnittstelle nur Titel, Gruppe und Betrag der freien Positionen heraus (R3);
`catalog` fasst gleiche zusammen und kennzeichnet ähnliche (R4). Eine Zuordnung steht neben dem Mandat, das unverändert bleibt (R1).

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen

**Storage**: neue Sammlungen `position_template_proposals` und `position_assignments` ([data-model.md](data-model.md)); `veraApp` braucht für
beide Lesen, Einfügen, Ändern und Löschen, `veraRetention` nichts

**Security Standard**: OWASP ASVS 5.0 Stufe 2: V2 (Eingaben, Grenzen), V4 (API), V8 (Rechte), V14 (keine Mandatsdaten in Adressen und
Speicher), V16 (Ereignisse, Lesezugriffe)

**Testing**: JUnit (Zusammenfassen und Ähnlichkeit, Lesedienst, Vorschlag samt Abbruch, Entscheidungen, Gleichzeitigkeit, Zuordnung, Rechte,
Datenbankrolle, Markerwerte, Leistung), Vitest (Formular, Seiten, Hinweis, Menü), Playwright `us68-sonstige-positionen` mit `e2e.150`,
`e2e.151`, `e2eadmin.36`; axe, 320 Bildpunkte

**Target Platform**: unverändert

**Project Type**: Webanwendung: Module `catalog`, `mandate`, `identity` (Regel), `shared`, `audit`, `web`; `features/office`, `features/mandates`,
`features/admin` (Verlauf), `app`

**Performance Goals**: SC-004: 1.000 Mandate mit je 50 Positionen in höchstens 5 s

**Constraints**: `MandateRepository`, Meldungen (`office`) und Dokumente bleiben unberührt; in Menü, Router, `FrontendRoutes`,
`SecurityConfiguration` und `app-role.js` nur Ergänzungen (parallel #73 und #75). OpenAPI 1.50.0, ADR 0043, R-38. Merge nach #73, vor #75

**Scale/Scope**: 14 neue Endpunkte, 2 Sammlungen, 3 Seiten

Alle Fragen sind beantwortet; FR-018 (Zuordnung ändert keinen Versicherungsschein) hat Jochen am 2026-12-29 bestätigt.

## Threat Model

Geschützte Werte sind die Inhalte aller Mandate, die Unversehrtheit des Katalogs und der Versicherungsscheine. Neu ist: Ein Konto liest Angaben
aus den Positionen **aller** Mandate. Vertrauensgrenzen sind Browser zu Server, `catalog` zu `mandate` und Anwendung zu Datenbank.

| #     | Bedrohung                                                                         | Maßnahme                                                                                                | Nachweis                                                                                     |
| ----- | --------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------- |
| T-S1  | Konto ohne Recht liest Vorschläge oder die Auswertung oder entscheidet            | Filterkette und Dienst verlangen `OFFICE_MANAGER` oder `ADMINISTRATOR` mit beiden Faktoren, auch lesend | `AuthorizationMatrixIT`, `PositionProposalsIT.onlyDeciders`, `OtherPositionsIT.onlyDeciders` |
| T-S2  | Auswertung verrät Mandat, Person oder Bemerkungen                                 | Lese-Schnittstelle mit festen Feldern; Kennungen bleiben im Server                                      | `OtherPositionsIT.withoutReferences`, `MarkerValueLeakIT`                                    |
| T-S3  | Name eines Mitglieds steht im freien Titel                                        | Hinweis am Haken; Auswertung nur für zwei Rollen, protokolliert                                         | Restrisiko R-38                                                                              |
| T-S4  | Übernommenes Konto liest die Auswertung immer wieder ab                           | 60 je 10 Minuten, jeder Abruf protokolliert                                                             | `OtherPositionsIT.limitsEvaluations`                                                         |
| T-S5  | Zuordnung verändert ein Mandat                                                    | Zuordnung liegt neben dem Mandat; `catalog` hat keinen Schreibweg in `mandate`                          | `OtherPositionsIT.mandatesUnchanged`                                                         |
| T-S6  | Vertrauensperson liest oder zieht fremde Vorschläge zurück                        | Filter auf das eigene Konto; fremd, unbekannt und falsch geformt gleich                                 | `PositionProposalsIT.withdraws`                                                              |
| T-S7  | Vorschlag ohne Position oder umgekehrt                                            | Ereignis in derselben Transaktion                                                                       | `PositionProposalsIT.togetherOrNotAtAll`                                                     |
| T-S8  | Zwei entscheiden gleichzeitig, doppelte Vorlage                                   | bedingte Änderung auf `OPEN`, eindeutiger Index                                                         | `PositionProposalsIT.simultaneousDecisions`                                                  |
| T-S9  | Vorschläge fluten den Katalog oder die Liste                                      | 50 je Tag und Konto, ein offener je Position, 2.000 Vorlagen                                            | `PositionProposalsIT.limitsProposals`                                                        |
| T-S10 | Titel oder Begründung führen Code oder fälschen die Anzeige                       | Ausgabe als Text; Länge, Steuer- und Richtungszeichen geprüft                                           | `PositionProposalsIT.reasonRules`, Vitest                                                    |
| T-S11 | Titel, Beträge oder Begründungen in Logs, Adressen, Ereignissen, Browser-Speicher | Zeilen nur im Rumpf, `toString` ohne Inhalt                                                             | `MarkerValueLeakIT`, `us68`                                                                  |
| T-S12 | Zuordnungen überleben ihr Mandat                                                  | täglicher Lauf                                                                                          | `AssignmentCleanupIT`                                                                        |
| T-S13 | Tausende verschiedene Titel legen die Auswertung lahm                             | Vergleich auf 2.000 Zeilen je Summe begrenzt, 1.000 Zeilen Ausgabe, Mengengrenze                        | `TitleGroupsTest`, `OtherPositionsLoadIT`                                                    |

**Restrisiko**: T-S3. Freie Titel können Namen enthalten; Geschäftsführer und Administratoren lesen sie dann ohne Bezug zum Mandat. Neuer Eintrag **R-38** in
docs/risk-acceptance.md, Annahme durch Jochen offen.

## Constitution Check

| Prinzip           | Umsetzung                                                                                                                                             | Vor P0 | Nach P1 |
| ----------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| I Security-First  | Bedrohungsmodell T-S1 bis T-S13, Rolle doppelt geprüft, Protokoll vor Ausgabe                                                                         | ✅     | ✅      |
| II Eingabeprüfung | Angaben mit `TemplateRules`, Zeilen, Kennungen und Begründung nach Positivliste                                                                       | ✅     | ✅      |
| III Modulith      | `mandate` kennt `catalog` nicht; Ereignis und Lese-Schnittstelle veröffentlicht                                                                       | ✅     | ✅      |
| IV Lesbarkeit     | Vorschläge, Auswertung und Zusammenfassen getrennt                                                                                                    | ✅     | ✅      |
| V Dokumentation   | ADR 0043, Nachtrag ADR 0007 und 001 FR-015 (Administratoren sehen jetzt Titel und Beträge), README `catalog` und `mandate`, Betrieb, Release-Hinweise | ✅     | ✅      |
| VI Test-First     | je Schritt zuerst Tests                                                                                                                               | ✅     | ✅      |
| VII Testschichten | Unit, Integration, Sicherheit, Komponente, E2E je User Story                                                                                          | ✅     | ✅      |
| VIII Einfachheit  | keine Abhängigkeit, kein Zwischenspeicher, keine Phonetik                                                                                             | ✅     | ✅      |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/048-sonstige-positionen/  spec, plan, research, data-model, quickstart, tasks, contracts/, checklists/, security-review

backend/src/main/java/de/vera/next/
├── mandate/                       # PositionProposed, FreePositions, PositionTemplates (assigned, state)
├── mandate/internal/              # FreePositionsService, MandatePositions, MandateService (Schritt in der Transaktion),
│                                  #   PositionProposals (Angaben aus der Position), MandateExportService
├── mandate/internal/web/          # PositionInput, PositionController
├── catalog/internal/              # Proposal, ProposalStore, ProposalRecorder, ProposalDecisions, OwnProposals,
│                                  #   OtherPositions, TitleGroups, AssignmentStore, AssignmentCleanup, Author, TemplateHistory
├── catalog/internal/web/          # ProposalController, OfficeProposalController, OtherPositionsController
├── shared/UsageKind.java, audit/SecurityEventType.java
├── identity/internal/SecurityConfiguration.java, web/internal/{MongoUsageLimiter,FrontendRoutes}.java
deploy/mongodb/app-role.js
frontend/src/
├── features/office/               # ProposalListPage, ProposalDecision, ProposalsMenuLink, OtherPositionsPage, AssignmentDialog
├── features/mandates/             # PositionForm, ProposalNotice, OwnProposalsPage, proposalsApi
├── features/admin/PositionTemplateHistory.tsx
└── app/{Layout,Router}.tsx
frontend/e2e/us68-sonstige-positionen.spec.ts
docs/adr/0043-sonstige-positionen.md
```

**Structure Decision**: Vorschläge und Zuordnungen gehören zum Katalog; was in Mandaten steht, weiß nur `mandate`. `office` (Meldungen) bleibt
unberührt; der Pfad `/api/office` bezeichnet die Nutzer, nicht das Modul.

## Complexity Tracking

Keine Abweichungen.
