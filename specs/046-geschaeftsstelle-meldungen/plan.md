# Implementation Plan: Meldungen an die Geschäftsstelle

**Branch**: `b-/project-thread-i907r2` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md) |
**Issues**: [#78](https://github.com/t08094a/vera-next/issues/78), [#62](https://github.com/t08094a/vera-next/issues/62)

**Input**: Feature specification from `/specs/046-geschaeftsstelle-meldungen/spec.md`

## Summary

`mandate` veröffentlicht beim Abschluss einer Version, bei Änderungen der Kündigung und beim Löschen ein Ereignis. Ein neues Modul
`office` legt daraus in derselben Transaktion eine Meldung ohne Mandatsinhalte an (research R1, R2). Die Rollen „Geschäftsführer“
und „Schreibkraft“ lesen Meldungen, nur der Geschäftsführer bearbeitet sie. Namen, Summen und die Seite „Versicherungsschein“ holt
`office` beim Anzeigen über eine schmale Lese-Schnittstelle von `mandate` (R3, R4). Rückfragen und Antworten sind Mandatsdaten:
`mandate` speichert sie verschlüsselt, die Vertrauensperson beantwortet sie am Mandat (R10).

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen; Ereignisse mit `ApplicationEventPublisher`, OpenPDF trennt die Seite ab

**Storage**: neue Sammlungen `office_notices` und `mandate_queries` ([data-model.md](data-model.md)). `veraApp` braucht für beide
Lesen, Einfügen, Ändern und Löschen, `veraRetention` für `mandate_queries` Lesen und Löschen, die Wartungsrolle erbt die Rechte von `veraApp`

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Grenzen), V4 (API), V8 (Rechte), V14 (keine
Mandatsdaten in Adressen und Speicher) und V16 (Ereignisse, Lesezugriffe)

**Testing**:

- **JUnit**: Prüfung der Texte, Zusammenfassung ohne Positionen; Integration für Entstehen der Meldungen (samt Abbruch),
  Liste, Öffnen, Erledigen, gleichzeitige Änderungen, Versicherungsschein, Rückfragen, Löschen, Kürzung, Schlüsselwechsel,
  Rechte, Lesezugriff, Grenzen; Rechtematrix, Modulgrenzen, Datenbankrolle, Markerwerte; Leistung mit 5.000 Meldungen
- **Vitest**: Liste, Meldung, Rückfragen auf beiden Seiten, Menü, Startseite je Rolle, Rollen in „Konten und Rollen“
- **Playwright**: `us66-geschaeftsstelle` mit `e2e.146`, `e2e.147`, `e2eadmin.33` und `e2eadmin.34`; axe, 320 Bildpunkte

**Target Platform**: unverändert

**Project Type**: Webanwendung: Module `office` (neu), `mandate`, `identity`, `shared`, `audit`, `web`; `features/office` (neu),
`features/admin`, `app`

**Performance Goals**: SC-005: eine Seite der Liste bei 5.000 Meldungen in höchstens 2 s

**Constraints**: `MandateVersions` und `MandateTerminations` bleiben unberührt, weil #94 sie ändert; die Ereignisse entstehen in
`MandateService`. OpenAPI 1.48.0, ADR 0041, R-36. Merge nach #60 und #94

**Scale/Scope**: 10 Endpunkte, 2 Sammlungen, 2 Seiten, 2 Rollen; wenige Konten, einige hundert Meldungen im Jahr

Keine offenen NEEDS CLARIFICATION; Jochen hat alle Fragen am 2026-12-29 beantwortet.

## Threat Model

Geschützte Werte sind Name, Anschrift, IBAN und Summen aller Mitglieder, die Zuordnung zur Vertrauensperson und der verlässliche
Bearbeitungsstand. Neu ist: Erstmals sieht ein Konto Versicherungsscheine **aller** Vertrauenspersonen. Vertrauensgrenzen sind
Browser zu Server, Modul `office` zu `mandate` und Anwendung zu Datenbank.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-G1 | Konto ohne Rolle liest Meldungen, oder die Schreibkraft ändert sie | `/api/office/**` nur mit Rolle und beiden Faktoren, Änderungen nur mit „Geschäftsführer“; im Dienst erneut geprüft | `AuthorizationMatrixIT`, `OfficeNoticesIT` |
| T-G2 | Die Rolle öffnet mehr als gedacht (Mandate, Inhalt, Fotos, Schreiben) | eigener Pfad, eigene Lese-Schnittstelle mit festen Feldern; der Server trennt die Seite ab | `AuthorizationMatrixIT`, `OfficeCertificateIT` |
| T-G3 | Ein Administrator verschafft sich allein Mandatsinhalte | niemand vergibt sich die Rollen selbst, geprüft in der Transaktion; Vergabe mit erneuter Anmeldung und Ereignis | `RoleManagementIT`; Restrisiko R-36 |
| T-G4 | Übernommenes Konto der Geschäftsstelle zieht alle Versicherungsscheine ab | beide Faktoren, Grenze je 10 Minuten, jeder Abruf mit Mandat protokolliert | `UsageLimiterIT`, `OfficeNoticesIT`; Restrisiko R-36 |
| T-G5 | Version ohne Meldung oder Meldung ohne Version | Ereignis und Meldung in derselben Transaktion | `OfficeNoticeCreationIT` |
| T-G6 | Meldung verrät Inhalte gelöschter oder eingeschränkter Mandate | Meldung speichert keine Inhalte; Löschen ersetzt sie in derselben Transaktion; eingeschränkte Mandate liefert `mandate` nicht | `OfficeRemovalIT` |
| T-G7 | Kennung einer Meldung oder eines Mandats erraten | 128 Bit Zufall; unbekannt, falsch geformt und nicht verfügbar gleich beantwortet; Mandatskennung wird nie ausgegeben | `OfficeNoticesIT` |
| T-G8 | Gleichzeitiges Erledigen überschreibt Person und Zeit | bedingte Änderung je Stand | `OfficeNoticesIT.simultaneousCompletion` |
| T-G9 | Lesezugriff ohne Nachweis | Ereignis vor der Ausgabe, sonst 503 | `OfficeNoticesIT.noDataWithoutReadEvent` |
| T-G10 | Mandatsinhalte in Logs, Adressen, Ereignissen oder Browser-Speicher | nur zufällige Kennungen in Adressen, `no-store`, `toString` ohne Inhalt | `MarkerValueLeakIT`, `us66` |
| T-G11 | Beschädigtes oder vertauschtes Dokument | Prüfsumme und Bindung an Mandat und Version wie 021 | `OfficeCertificateIT` |
| T-G12 | Andere Vertrauensperson liest oder beantwortet Rückfragen | Zuständigkeit wie bei jedem Mandat; fremd, unbekannt und falsch geformt gleich | `OfficeQueriesIT.foreign` |
| T-G13 | Text einer Rückfrage führt Code oder fälscht die Anzeige | Text als Text ausgegeben, Länge und Zeichen geprüft, Steuer- und Richtungszeichen abgewiesen | `OfficeQueriesIT.textRules`, Vitest |
| T-G14 | Rückfragen überleben ihr Mandat | verschlüsselt mit dem Schlüssel des Mandats; entfernt bei Löschung und Kürzung, neu verschlüsselt beim Schlüsselwechsel | `ReduceIT`, `OfficeQueriesIT.removedWithMandate`, `QueryKeyMaintenanceIT` |
| T-G15 | Antwort geht beim gleichzeitigen Erledigen verloren | beide Änderungen in einer Transaktion mit bedingtem Stand; ungelesene Antwort verhindert das Erledigen | `OfficeQueriesIT.simultaneousAnswer` |

**Restrisiko**: T-G4 bleibt teilweise bestehen: Wer ein Konto der Geschäftsstelle mit beiden Faktoren übernimmt, kann nach und nach
Name, Anschrift, IBAN und Summen aller gemeldeten Mitglieder lesen. Seit Jochens Entscheidung gilt das auch für einen Administrator,
dem ein zweiter die Rolle gibt (T-G3). Neuer Eintrag **R-36** in docs/risk-acceptance.md; am 2026-12-29 mit Auflage akzeptiert (Jochen).

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-G1 bis T-G15, Rolle doppelt geprüft, Protokoll vor Ausgabe, R-36 | ✅ | ✅ |
| II Eingabeprüfung | Stand, Seite und Kennung nach Positivliste, Texte mit Länge und Zeichenvorrat | ✅ | ✅ |
| III Modulith | neues Modul mit eigener Sammlung; `mandate` kennt es nicht; Ereignisse und Lese-Schnittstelle veröffentlicht | ✅ | ✅ |
| IV Lesbarkeit | Entstehen, Lesen und Bearbeiten der Meldungen getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0041, README von `office`, `mandate`, `identity`, Betrieb, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Unit, Modul, Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | keine Abhängigkeit, keine Warteschlange, höchstens eine offene Rückfrage; Stand in drei Werten | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/046-geschaeftsstelle-meldungen/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── office/                          # README.md, package-info.java; veröffentlicht nichts
├── office/internal/                 # Notice, NoticeStore, NoticeIndexes, NoticeRecorder (Ereignisse), OfficeMembers, OfficeNotices,
│                                    #   NoticeViews, NoticeView (Antworten)
├── office/internal/web/             # OfficeNoticeController
├── mandate/                         # VersionClosed, TerminationChanged, MandateRemoved, QueryAnswered, ReportedMandates,
│                                    #   ReportedHead, ReportedVersion, ReportedCertificate, OfficeQueries, OfficeQuery
├── mandate/internal/                # MandateService (Ereignisse), ReportedMandatesService, MandateQueryStore, OfficeQueriesService,
│                                    #   MandateQueries (Vertrauensperson), QueryTexts, MandateRetentionService, KeyMaintenance
├── mandate/internal/web/            # MandateQueryController
├── retention/internal/web/RestoreFilter.java
├── identity/                        # AccountRole; internal: MongoAccountDirectory, SecurityConfiguration
├── shared/Authorities.java, shared/UsageKind.java, audit/SecurityEventType.java
├── web/internal/{MongoUsageLimiter,FrontendRoutes}.java
deploy/mongodb/{app-role,retention-role}.js
frontend/src/
├── features/office/                 # NoticeListPage, NoticePage, NoticeQueries, OfficeMenuLink, officeApi, noticeTexts
├── features/mandates/               # OfficeQueryNotice (über der Liste), OfficeQuerySection (am Mandat), officeQueryApi
├── features/admin/AccountsPage.tsx
└── app/{Layout,Router}.tsx
frontend/e2e/us66-geschaeftsstelle.spec.ts
docs/adr/0041-meldungen-an-die-geschaeftsstelle.md, docs/adr/0007-read-access-log.md, docs/release-notes.md,
docs/data-retention.md, docs/risk-acceptance.md, docs/operations/security-inventory.md,
docs/operations/atlas-rolle-veraapp.md
```

**Structure Decision**: Was gemeldet wird und was gefragt wurde, weiß `mandate`; wer eine Meldung wann bearbeitet hat, weiß `office`.
`mandate` hängt nicht von `office` ab.

## Complexity Tracking

Keine Abweichungen.
