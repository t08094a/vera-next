# Implementation Plan: Fragen an die Geschäftsstelle

**Branch**: `b-/project-thread-fuq9c8` | **Date**: 2026-12-30 | **Spec**: [spec.md](spec.md) |
**Issue**: [#68](https://github.com/t08094a/vera-next/issues/68)

**Input**: Feature specification from `/specs/050-fragen-geschaeftsstelle/spec.md`

## Summary

Ein neues Modul `question` besitzt die Fragen. Eine Frage ist ein Dokument mit eigenem Datenschlüssel, verschlüsseltem Betreff und bis zu 50
verschlüsselten Beiträgen (research R1, R2). Die Vertrauensperson nutzt `/api/questions`, die Geschäftsstelle `/api/office/questions`. Jede
Änderung nennt, wie viele Beiträge die Person gesehen hat; so geht bei gleichzeitigem Schreiben nichts verloren (R4). Benachrichtigt wird
nur in VERA: Zahl im Menü der Geschäftsstelle, Hinweis über der Mandatsliste (R6).

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen

**Storage**: neue Sammlung `office_questions` ([data-model.md](data-model.md)). `veraApp` braucht Lesen, Einfügen, Ändern und Löschen (Mandat
gelöscht); `veraMaintenance` erbt das für den Schlüsselwechsel. `veraRetention` braucht nichts

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Grenzen), V4 (API), V8 (Rechte), V11 (Verschlüsselung), V14
(keine Inhalte in Adressen und Speicher) und V16 (Ereignisse)

**Testing**:

- **JUnit**: Integration für Fragen, Antworten, Nachfragen, Abschließen, Bezug, gleichzeitige Beiträge, Protokoll, Grenzen, Löschung,
  Schlüsselwechsel; 5.000 Fragen; Rechtematrix, Modulgrenzen, Datenbankrolle, Markerwerte, Wiederherstellung
- **Vitest**: Formular, Listen, Verlauf je Rolle, Hinweis, Menü, Häufige Fragen
- **Playwright**: `us70-fragen` mit `e2e.156`, `e2e.157` und `e2eadmin.38`; axe, 320 Bildpunkte

**Target Platform**: unverändert

**Project Type**: Webanwendung: Module `question` (neu), `maintenance`, `retention`, `identity`, `web`, `audit`, `shared`; `features/questions`
(neu), `features/faq`, `features/mandates`, `features/office`, `app`

**Performance Goals**: SC-005: Liste mit 5.000 Fragen in höchstens 2 s

**Constraints**: Mandat, Beitrag und Meldungen bleiben unberührt (#81). OpenAPI 1.52.0, ADR 0045, R-40. Merge vor #81

**Scale/Scope**: 10 Endpunkte, 1 Sammlung, 5 Seiten; einige hundert Fragen im Jahr

Keine offenen NEEDS CLARIFICATION. Jochen hat alle Fragen am 2026-12-30 entschieden (spec, „Clarifications“).

## Threat Model

Geschützte Werte sind die Texte der Fragen, die Angaben zu Mitgliedern enthalten können, und die Mandate, auf die sie sich beziehen.
Vertrauensgrenzen sind Browser zu Server, `question` zu `mandate` sowie Anwendung zu Datenbank.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-Q1 | Jemand liest oder ändert fremde Fragen | Filter nach `askedBy`; Rollen und beide Faktoren in Filterkette und Dienst; fremd, unbekannt und falsch geformt gleich beantwortet | `QuestionIT.hidesForeignQuestions`, `OfficeQuestionIT.checksRoles`, `.unknownQuestion`, `AuthorizationMatrixIT` |
| T-Q2 | Jemand außerhalb der Geschäftsstelle antwortet in ihrem Namen, oder es ist nicht erkennbar, wer geantwortet hat | nur `OFFICE_MANAGER` und `OFFICE_CLERK`, geprüft in Filterkette und Dienst; Verfasser an jedem Beitrag und im Ereignis | `OfficeQuestionIT.checksRoles`, `.opens`, `AuthorizationMatrixIT` |
| T-Q3 | Fremdes Mandat als Bezug, oder die Antwort verrät, ob es eines gibt | nur eigene Mandate mit abgeschlossener Version; jede Abweisung gleich | `QuestionIT.refersToMandate`, `.refusesOtherMandates` |
| T-Q4 | Eine Frage öffnet der Geschäftsstelle Angaben aus dem Mandat | gespeichert ist nur Kennung und Nummer, ausgegeben nur die Nummer; keine Entschlüsselung des Mandats beim Anzeigen | `OfficeQuestionIT.opens` |
| T-Q5 | Eingeschleustes Skript oder Steuerzeichen im Text | Positivliste der Zeichen, Länge, Ausgabe als Text | `QuestionIT.refusesInvalidTexts`, `QuestionPage.test` |
| T-Q6 | Texte in Datenbank, Logs, Adressen, Ereignissen oder Browser-Speicher | Verschlüsselung mit eigenem Schlüssel, an Frage und Stelle gebunden; `toString` ohne Inhalt; Ereignisse nur mit Kennungen | `MarkerValueLeakIT.questionMarkersNowhere`, `us70` |
| T-Q7 | Beiträge gehen bei gleichzeitigem Schreiben verloren oder zählen doppelt | Zahl der gesehenen Beiträge als Bedingung der Änderung; Transaktion mit Wiederholung | `QuestionIT.refusesUnseen`, `.survivesConcurrentChange` |
| T-Q8 | Zugriff der Geschäftsstelle ohne Nachweis | Ereignis vor der Ausgabe, sonst 503; Änderung und Ereignis in einer Transaktion | `OfficeQuestionIT.recordsReads`, `.nothingWithoutEvent` |
| T-Q9 | Überlastung mit vielen oder großen Fragen | 20 Fragen und 100 Beiträge je Tag, 300 Abrufe je 10 Minuten, 50 Beiträge je Frage, 64 KB je Anfrage | `UsageLimiterIT`, `QuestionIT.limits`, `.limitsEntries`, `QuestionLoadIT` |
| T-Q10 | Texte überleben das gelöschte Mandat oder ihre Frist | Löschung in der Transaktion von `MandateRemoved`; TTL; nach Rücksicherung gesperrt | `QuestionRemovalIT`, `RestoreIT` |
| T-Q11 | Nach einem kompromittierten Schlüssel bleiben Texte lesbar | Wartungslauf verschlüsselt Fragen neu | `QuestionKeyMaintenanceIT` |

**Restrisiko R-40** (neu in docs/risk-acceptance.md): Eine Vertrauensperson kann trotz Hinweis Namen und Angaben zu Mitgliedern in den Freitext
schreiben. Die Geschäftsstelle liest sie, und sie bleiben bis zu zwei Jahre nach dem Ende der Frage erhalten, auch wenn der Löschlauf das Mandat
vorher gekürzt oder gelöscht hat. Dagegen stehen der Hinweis an beiden Formularen, Verschlüsselung, der enge Leserkreis, das Protokoll und die Frist.
Von Jochen am 2026-12-30 angenommen.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-Q1 bis T-Q11, Rechte doppelt geprüft, Verschlüsselung, R-40 | ✅ | ✅ |
| II Eingabeprüfung | Texte, Kennungen, Zahlen nach Positivliste | ✅ | ✅ |
| III Modulith | eigenes Modul und eigene Sammlung; `mandate` nur über `ReportedMandates` und `MandateRemoved` | ✅ | ✅ |
| IV Lesbarkeit | Vertrauensperson, Geschäftsstelle, Speicher und Verschlüsselung getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0045, README des Moduls und der berührten, Betrieb, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | keine Abhängigkeit, kein Lauf, kein Mailversand; vorhandenes Textformular wiederverwendet | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/050-fragen-geschaeftsstelle/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── question/{package-info,QuestionKeyMaintenance}.java, question/README.md
├── question/internal/               # Question, QuestionStatus, QuestionStore, QuestionIndexes, QuestionTexts (Verschlüsselung), QuestionInput
│                                    #   (Prüfung), Participants (Rollen), OwnQuestions, OfficeQuestions, QuestionChanges, QuestionEvents,
│                                    #   QuestionView, QuestionViews, MandateReferences, QuestionRemoval, ReencryptQuestions
├── question/internal/web/           # OwnQuestionController, OfficeQuestionController, QuestionBodies
├── shared/{RandomIds,TextCharacters,RequestOrigin,LoggedIn,UsageKind}.java, audit/SecurityEventType.java
├── maintenance/{MaintenanceOperations,package-info}.java, retention/internal/web/RestoreFilter.java
├── identity/internal/SecurityConfiguration.java, web/internal/{MongoUsageLimiter,FrontendRoutes}.java
└── mandate/ReportedMandates.java    # nur Dokumentation
deploy/mongodb/app-role.js
frontend/src/
├── features/questions/              # QuestionListPage, QuestionFormPage, QuestionPage, OfficeQuestionListPage, OfficeQuestionPage, MandatePicker,
│                                    #   QuestionThread, QuestionNotice, QuestionsMenuLink, questionApi, questionTexts
├── features/faq/FaqPage.tsx, features/mandates/MandateListPage.tsx, features/office/OfficeMenuLink.tsx
├── shared/ui/{useLoaded.ts,LoadState.tsx,MessageField.tsx}  # aus vorhandenen Seiten herausgelöst
└── app/{Layout,Router}.tsx, app/useMenuCount.ts
frontend/e2e/us70-fragen.spec.ts
docs/adr/0045-fragen-an-die-geschaeftsstelle.md und Betriebsdokumente
```

**Structure Decision**: Fragen gehören weder zu `office` (Meldungen zu Änderungen an Mandaten, ohne Inhalte) noch zu `mandate` (Fragen
brauchen keines).

## Complexity Tracking

Keine Abweichungen.
