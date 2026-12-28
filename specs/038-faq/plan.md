# Implementation Plan: Häufige Fragen (FAQ) in VERA

**Branch**: `b-/project-thread-6oklt7` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md) |
**Issue**: [#67](https://github.com/t08094a/vera-next/issues/67)

**Input**: Feature specification from `/specs/038-faq/spec.md`

## Summary

Die Liste der Fragen ist eine weitere Einstellung der Organisation: ein Dokument `faq` in der Sammlung `organisation`,
geändert als Ganzes mit erneuter Anmeldung, Version, Verlauf und Sicherheitsereignis (research R1, R2). Ohne Dokument gelten
die mitgelieferten Fragen aus einer Ressource (R3). Vertrauenspersonen lesen die Liste auf der Seite `/haeufige-fragen`,
Administratoren pflegen sie unter `/verwaltung/haeufige-fragen`. Antworten sind reiner Text (R4).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: MongoDB; Dokument `faq` in der vorhandenen Sammlung `organisation`, keine Migration, keine neuen Rechte
([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V1 (Ausgabe als Text), V2 (Eingabeprüfung), V8 (Autorisierung der
neuen Endpunkte), V14 (kein Text im Browser-Speicher), V15 (Nebenläufigkeit: Version), V16 (Protokoll)

**Testing**: JUnit (Unit, Integration mit Testcontainers), Vitest, Playwright

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Modul `organisation`, Frontend `features/faq` und `features/admin`

**Performance Goals**: unverändert; ein Lesezugriff per ID je Öffnen der Seite

**Constraints**: Anfragen höchstens 64 KB (bestehende Grenze); deshalb zusammen höchstens 20.000 Zeichen (R5)

**Scale/Scope**: 3 neue Endpunkte, 2 neue Seiten, höchstens 50 Einträge, OpenAPI 1.39.0 (1.37.0 und 1.38.0 sind für #71 und
#89 reserviert)

Keine offenen NEEDS CLARIFICATION.

## Threat Model

**Schützenswert**: Richtigkeit der Erklärungen (danach setzen Vertrauenspersonen Beträge an), Browser der Vertrauenspersonen,
Angaben zu Personen, die jemand versehentlich in einen Text schreibt.

**Vertrauensgrenzen**: Browser ↔ Server; Administrator (schreibt) ↔ Vertrauensperson (liest).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-F1 | Ein Text führt im Browser der Vertrauenspersonen Code aus oder lockt auf eine fremde Seite | Ausgabe nur als Text durch React, keine Auszeichnung, keine Links; Content-Security-Policy unverändert | `FaqPage.test.tsx`, E2E us58 |
| T-F2 | Unbefugte ändern oder lesen die Fragen | `/api/admin/**` nur Administratoren, Lesen nur Vertrauenspersonen, beides mit zwei Faktoren; standardmäßig verweigert | `AuthorizationMatrixIT`, `FaqIT` |
| T-F3 | Ein übernommenes Administratorkonto verbreitet falsche Anweisungen | erneute Anmeldung vor jeder Änderung, Verlauf mit altem und neuem Text, Sicherheitsereignis | `FaqIT` |
| T-F4 | Übergroße oder präparierte Eingaben (Steuerzeichen, Schreibrichtung, unbekannte Felder) | Positivliste je Feld, Längen, Anzahl, Gesamtlänge, 64 KB je Anfrage, unbekannte Felder 400 | `FaqValidationTest`, `FaqIT` |
| T-F5 | Zwei Administratoren überschreiben sich | gelesene Version, sonst 409 | `FaqIT` |
| T-F6 | Texte stehen in Logs, Ereignissen, Adressen oder im Browser-Speicher | Fehler nennen Feld und Code; Ereignis nur mit der Art `FAQ`; Antworten `no-store`; kein Entwurf | `FaqIT` |
| T-F7 | Namen oder Mandatsdaten geraten in einen Text, den alle Vertrauenspersonen sehen | Hinweis auf der Verwaltungsseite | `FaqAdminPage.test.tsx` |

**Restrisiko**: Ein Administrator kann bewusst oder versehentlich Falsches oder Angaben zu einer Person eintragen. Das lässt
sich technisch nicht erkennen. Der Eintrag lässt sich sofort ändern; im Verlauf bleibt der alte Text bis zum Ablauf der 731
Tage, sichtbar nur für Administratoren, wie bei allen Einstellungen (006 FR-016). Kein neuer Eintrag in
`docs/risk-acceptance.md`, weil dasselbe für Name und feste Texte der Organisation schon gilt.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; Rollen, erneute Anmeldung, Protokoll | ✅ | ✅ |
| II Eingabeprüfung | alle Angaben am Server geprüft, mit Negativtests; Ausgabe als Text | ✅ | ✅ |
| III Modulith | nur Modul `organisation`, eigene Daten, keine neue veröffentlichte Schnittstelle | ✅ | ✅ |
| IV Lesbarkeit | eigene Klassen `Faq…` statt Erweiterung von `AdminOrganisationController` | ✅ | ✅ |
| V Dokumentation | Doku-Kommentare, README, OpenAPI, Release-Hinweis, Aufbewahrung; keine ADR nötig (research) | ✅ | ✅ |
| VI Test-First | je Schritt zuerst der fehlschlagende Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Sammlung, kein Editor, keine Suche; vorhandene Bausteine `replaceSetting` und `useRuleSetting` | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

### Documentation (this feature)

```text
specs/038-faq/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/organisation/internal/
├── FaqEntry.java, FaqInput.java, FaqValidation.java, FaqDefaults.java, FaqService.java
├── OrganisationCollections.java, OrganisationService.java   # ID, replaceSetting
└── web/FaqController.java, web/ReauthenticationAdvice.java
backend/src/main/resources/organisation/faq.json          # mitgelieferte Fragen
backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java
backend/src/main/java/de/vera/next/identity/internal/SecurityConfiguration.java   # Seite beim direkten Aufruf
frontend/src/features/faq/FaqPage.tsx, faqApi.ts          # Seite der Vertrauenspersonen
frontend/src/features/admin/FaqAdminPage.tsx, AdminNav.tsx, OrganisationPage.tsx, RuleField.tsx, useRuleSetting.ts
frontend/src/shared/UnsavedChanges.tsx                    # Schaltflächen melden eine Änderung
frontend/src/app/Layout.tsx, Router.tsx, frontend/src/styles/components.css   # Menüpunkt, engere Kopfzeile
frontend/e2e/us58-haeufige-fragen.spec.ts, us49-erscheinungsbild-grundlage.spec.ts, us51-erscheinungsbild-verwaltung.spec.ts
specs/001-mandatsverwaltung/contracts/openapi.yaml, frontend/src/shared/api/schema.d.ts (erzeugt)
```

**Structure Decision**: bestehende Webanwendung, kein neues Modul (research R1).

## Umsetzungsreihenfolge und Risiken

1. OpenAPI und erzeugte Typen.
2. Modul `organisation`: Prüfung, mitgelieferte Fragen, Lesen, Ändern, Endpunkte.
3. Seite der Vertrauenspersonen, danach Verwaltungsseite.
4. E2E, Doku, Sicherheitsprüfung.

Risiken: Der Branch baut auf PR #175 (033) auf und kommt erst nach ihm. #71 und #89 ändern gleichzeitig `openapi.yaml`,
`AdminNav`, Router und Release-Hinweise; wer später mergt, führt zusammen.

## Complexity Tracking

Keine Abweichungen.
