# Implementation Plan: Mandate an eine andere Vertrauensperson übergeben

**Branch**: `b-/project-thread-a7gma0` | **Date**: 2026-12-30 | **Spec**: [spec.md](spec.md) |
**Issue**: [#75](https://github.com/t08094a/vera-next/issues/75)

**Input**: Feature specification from `/specs/049-mandate-uebergeben/spec.md`

## Summary

Eine Übergabe ist ein Angebot, das die neue Vertrauensperson annimmt oder ablehnt. Erst die Annahme setzt in einer Transaktion `ownerId`
der Mandate um, löscht Entwürfe, schreibt je Mandat einen Eintrag ins Änderungsprotokoll und meldet die Übergabe an die Geschäftsstelle
(research R1, R4). Weil jeder Zugriff schon nach `ownerId` filtert, wechseln damit alle Rechte zugleich. Bei gesperrtem Konto bieten
Geschäftsführer oder Administrator an (R6).

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen

**Storage**: neue Sammlung `mandate_transfers` ([data-model.md](data-model.md)). `veraApp` braucht Lesen, Einfügen und Ändern, kein
Löschen: Das erledigt der TTL-Index. `veraRetention` braucht nichts

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Grenzen), V4 (API), V7 (erneute Anmeldung), V8 (Rechte), V14
(keine Mandatsdaten in Adressen und Speicher) und V16 (Ereignisse)

**Testing**:

- **JUnit**: Integration für Anbieten, Annehmen, Ablehnen, Zurückziehen, Hinderungsgründe, gleichzeitige Entscheidungen, Zugriff nach der
  Übergabe, Ausfall, Protokoll, Meldung, Grenzen; 1.000 Mandate; Rechtematrix, Modulgrenzen, Datenbankrolle, Markerwerte
- **Vitest**: Hinweis, Übergaben, Formular, Ausfall je Rolle, Meldung, Menü
- **Playwright**: `us69-mandate-uebergeben` mit `e2e.152` bis `e2e.155` und `e2eadmin.37`; axe, 320 Bildpunkte

**Target Platform**: unverändert

**Project Type**: Webanwendung: Module `mandate`, `identity`, `office`, `audit`, `shared`, `web`, `export`, `retention`; `features/transfers` (neu),
`features/mandates`, `features/office`, `features/admin`, `app`

**Performance Goals**: SC-005: Annahme von 1.000 Mandaten in höchstens 10 s

**Constraints**: Dokumente und Positionen bleiben unberührt (#73, #90). OpenAPI 1.51.0, ADR 0044, R-39. Merge nach #73 und #90

**Scale/Scope**: 11 Endpunkte, 1 Sammlung, 3 Seiten; wenige Übergaben im Jahr, bis zu 1.000 Mandate je Übergabe

Keine offenen NEEDS CLARIFICATION; Jochen hat die Fragen am 2026-12-29 beantwortet.

## Threat Model

Geschützte Werte sind die Mandate mit allen Angaben und die verlässliche Zuständigkeit. Neu ist: Erstmals wechselt der Zugriff auf ein Mandat, und
Geschäftsführer und Administrator können das anstoßen. Vertrauensgrenzen sind Browser zu Server, `mandate` zu `identity` und `office` sowie
Anwendung zu Datenbank.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-H1 | Jemand gibt fremde Mandate weg oder holt sie sich | Angebot nur für eigene Mandate, Annahme nur durch die genannte Person; Prüfung im Dienst und im Filter der Änderung; fremd, unbekannt und falsch geformt gleich beantwortet | `TransferIT.foreignMandates`, `.wrongPerson`, `.sameForm`, `AuthorizationMatrixIT` |
| T-H2 | Übernommene Sitzung gibt alle Mandate weg | erneute Anmeldung mit beiden Faktoren, 50 Änderungen je Tag, Zurückziehen bis zur Annahme, Meldung an die Geschäftsstelle | `TransferIT.needsRenewedLogin`, `UsageLimiterIT` |
| T-H3 | Falsche Person ausgewählt, sie liest Mitgliedsdaten | Annahme nötig, davor nur Nummern; Name und Telefon in der Auswahl | `TransferIT.offers`, `TransferAccessIT.offerOpensNothing` |
| T-H4 | Bisherige Person liest oder ändert nach der Annahme weiter | alle Zugriffe filtern nach `ownerId`; offene Formulare scheitern beim Speichern; Entwürfe gelöscht | `TransferAccessIT.readingMoves`, `.changingMoves` |
| T-H5 | Halb übergegangene Mandate, zwei oder keine Zuständigen | eine Transaktion, bedingte Änderung, Wiederholung bei Konflikt | `TransferIT.decidedOnce`, `.allOrNothing` |
| T-H6 | Mandat in zwei Angeboten | eindeutiger Teilindex | `TransferIT.onceOnly` |
| T-H7 | Geschäftsführer oder Administrator nimmt einer aktiven Person Mandate weg | nur bei gesperrtem Konto, geprüft beim Anbieten und bei der Annahme; Drosselung nach Fehlversuchen zählt nicht | `AbsenceTransferIT.lockedOnly`, `.unlockedBefore` |
| T-H8 | Geschäftsführer oder Administrator verschafft sich selbst Mandate | sich selbst wählen geht nicht; die neue Person nimmt mit eigenem Konto an; Protokoll, Meldung | `AbsenceTransferIT.validates`; Restrisiko R-39 |
| T-H9 | Administrator liest Namen von Mitgliedern | für ihn wird nichts entschlüsselt | `AbsenceTransferIT.handsOver` |
| T-H10 | Übergabe ohne Nachweis | Eintrag je Mandat, Meldung und Ereignis in derselben Transaktion; Lesen erst nach dem Ereignis, sonst 503 | `TransferIT.accepts`, `.allOrNothing`, `.recordedFirst` |
| T-H11 | Auswahl verrät Konten oder ihren Zustand | nur wählbare Personen mit Name und Telefon; jede nicht wählbare gleich abgewiesen | `TransferIT.candidates`, `.validates` |
| T-H12 | Mandatsinhalte in Übergabe, Logs, Adressen oder Browser-Speicher | nur Kennung und Nummer gespeichert; Vorwahl im Zustand der Navigation; `toString` ohne Inhalt | `MarkerValueLeakIT.transferMarkersNowhere`, `us69` |
| T-H13 | Überlastung mit großen Angeboten | höchstens 1.000 Mandate, 64 KB je Anfrage, Grenzen je Tag und je 10 Minuten | `TransferIT.limited`, `TransferLoadIT` |
| T-H14 | Rücksicherung stellt eine alte Zuständigkeit her | gilt wie für jede andere Änderung: Während des Abgleichs sperrt `RestoreFilter` auch die Übergaben; die Rücksicherung holt den Stand der Sicherung zurück | `RestoreIT` |

**Restrisiko R-39** (neu in docs/risk-acceptance.md): Ein Administrator kann allein ein Konto sperren und dessen Mandate einer Person anbieten,
mit der er sich abgesprochen hat oder deren Konto er kontrolliert. Diese liest danach alle Angaben der Mandate. Dagegen stehen die Annahme
mit eigenen Faktoren, der unveränderliche Eintrag je Mandat, die Meldung an die Geschäftsstelle und die Sicherheitsereignisse; verhindert wird es
nicht. Dazu gehört, dass die neue Person auch frühere interne Bemerkungen und Dokumente sieht. **R-26 und R-28** sind neu zu bewerten
(research R13). Alle drei hat Jochen am 2026-12-30 akzeptiert.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-H1 bis T-H14, Rechte doppelt geprüft, erneute Anmeldung, R-39 | ✅ | ✅ |
| II Eingabeprüfung | Kennungen, Gründe, Anzahl nach Positivliste | ✅ | ✅ |
| III Modulith | `mandate` besitzt Zuständigkeit und Übergabe; `office` erfährt sie als Ereignis; `identity` nennt Konten nur über `AccountDirectory` | ✅ | ✅ |
| IV Lesbarkeit | eigenes Paket `internal.transfer`; Anbieten, Entscheiden und Lesen getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0044, README von `mandate`, `identity`, `office`, Betrieb, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | keine Abhängigkeit, kein Ablauf, kein eigenes Modul, ein Pfad für beide Rollen | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/049-mandate-uebergeben/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── mandate/MandatesTransferred.java, mandate/TransferReason.java, mandate/README.md
├── mandate/internal/                # TransferableMandates (Zugang des Pakets transfer zu Mandaten), MandateRepository, MandateIndexes,
│                                    #   MandateDocument, RetentionFields, draft/DraftStore
├── mandate/internal/transfer/       # Transfer, TransferStatus, Obstacle, TransferStore, TransferIndexes, TransferPeople, TransferStaff,
│                                    #   MandateTransfers (Vertrauensperson), AbsenceTransfers, TransferAcceptance, TransferViews
├── mandate/internal/transfer/web/   # MandateTransferController, AbsenceTransferController
├── identity/                        # AccountDirectory; internal: MongoAccountDirectory, SecurityConfiguration
├── office/internal/                 # Notice, NoticeKind, NoticeRecorder, NoticeViews, NoticeView, OfficeNotices
├── audit/{ChangeAction,SecurityEventType}.java, shared/UsageKind.java
├── export/internal/ExportFormat.java, retention/internal/web/RestoreFilter.java
└── web/internal/{MongoUsageLimiter,FrontendRoutes}.java
deploy/mongodb/app-role.js
frontend/src/
├── features/transfers/              # TransfersPage, TransferFormPage, AbsenceTransfersPage, TransferForm, TransferNotice, transferApi,
│                                    #   transferTexts
├── features/mandates/{MandateListPage,MandateDetailPage}.tsx
├── features/office/{NoticeListPage,NoticePage,noticeTexts}
├── features/admin/AdminNav.tsx
└── app/{Layout,Router}.tsx
frontend/e2e/us69-mandate-uebergeben.spec.ts
docs/adr/0044-mandate-uebergeben.md und Betriebsdokumente
```

**Structure Decision**: Die Zuständigkeit gehört `mandate`. Kein anderes Modul bekommt eine Schnittstelle, um sie zu ändern.

## Complexity Tracking

Keine Abweichungen.
