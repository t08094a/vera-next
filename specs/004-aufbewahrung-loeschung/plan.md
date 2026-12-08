# Implementation Plan: Aufbewahrung und Löschung

**Branch**: `004-aufbewahrung-loeschung` | **Date**: 2026-12-07 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/004-aufbewahrung-loeschung/spec.md`

## Summary

VERA löscht archivierte Mandate nach festen Fristen selbst:
- Ab dem 1.1. X+4 entfallen die nicht pflichtigen Angaben aus Mandat und Protokollwerten.
- Ab dem 1.1. X+11 wird das Mandat mitsamt Änderungsprotokoll vollständig gelöscht. Übrig
  bleiben ein Grabstein mit der Mandatsnummer und ein Löschnachweis.
- Reste von Fehlanlagen und Widersprüchen werden nach 3 vollen Jahren gelöscht.

Die Löschung läuft als eigener, täglich gestarteter Prozess `RetentionApplication run` mit
eigener Datenbankrolle `veraRetention`. Die Webanwendung bekommt weiterhin kein Recht zum
Entfernen (ADR 0006).

Administratoren setzen Löschsperren per Mandatsnummer oder für die ganze Instanz, ohne Prüfung
auf Existenz. Aufhebungen wirken erst nach 7 Tagen, die der Löschlauf selbst beobachtet. Den
ersten Lauf und Läufe mit mehr als 100 Mandaten geben Administratoren frei. Ein Wächterdokument
macht Sperre und Löschung gegeneinander sicher.

Sicherheitsereignisse und Lesezugriffe entfernt ein TTL-Index nach 731 Tagen.

Nach einer Wiederherstellung sperrt die Webanwendung die Mandatsendpunkte. Sie gibt sie erst
frei, wenn ein Administrator die Löschsperren bestätigt hat und der Lauf die fälligen Löschungen
nachgeholt hat.

Die Einschränkung ist umgesetzt, bleibt aber ausgeschaltet, bis der Export in Betrieb ist
(FR-010a). Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: unverändert (Spring Boot 4.2.0, Spring Modulith 2.2.0, Spring Data
MongoDB, Tink; React 19.3, React Router 8.5, Vite 8.4); keine neue Abhängigkeit

**Storage**: MongoDB 8.0 (Replica Set). Neue Sammlungen sind `deletion_holds`,
`retention_approvals`, `retention_state`, `retention_observations`, `retention_runs` und
`deletion_records`. Dazu kommen
neue Felder in `mandates` sowie ein TTL-Index auf `security_events.occurredAt`. Neue
Datenbankrolle `veraRetention`.

**Security Standard**: OWASP ASVS 5.0 Stufe 2, insbesondere V14 (Datenschutz), V8
(Autorisierung, geringste Rechte), V2 (Geschäftslogik), V16 (Protokollierung) –
[asvs-level2.md](asvs-level2.md)

**Testing**: wie 001 bis 003: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test,
Testcontainers (mit Rollen), feste Uhr für Grenztage; Vitest, Testing Library, Playwright

**Target Platform**: wie 001. Zusätzlich braucht der Löschlauf einen täglichen Zeitplaner der
Plattform, etwa einen CronJob oder Timer (P-19 neu).

**Project Type**: Webanwendung (Backend und Frontend, ein Artefakt mit drei Einstiegen:
Anwendung, Wartungswerkzeug, Löschlauf)

**Performance Goals**: 10.000 fällige Mandate in einem Lauf unter 24 Stunden, geschätzt unter
15 Minuten. Die Antwortzeiten für Vertrauenspersonen bleiben nach 001 SC-004 unverändert
(SC-005, R16). Ziel: jede Verwaltungsaktion unter 1 s Serverzeit (Schätzung, ohne eigenen Test).

**Constraints**: Fristen werden aus den Daten berechnet, nie gespeichert (R3). Jede Löschung je
Mandat erfolgt in genau einer Transaktion. Der Webteil liest beim Setzen von Sperren keine
Mandate. Vermerke stehen nur in der Liste für Administratoren. Löschnachweise enthalten weder
Inhalt noch Vertrauensperson.

**Scale/Scope**: wenige Administratoren und Sperren. Betroffen sind bis zu einige tausend
Mandate je Jahr, alle am 1.1. fällig.

Umfang:
- 1 neues Modul und 3 neue veröffentlichte Schnittstellen
- 5 Admin-Operationen und 1 Übersicht
- 1 neue Seite und 2 kleine Änderungen an Mandatsseiten
- 3 Befehle des Löschlaufs
- 1 neues Rollenskript

## Threat Model

**Schützenswert**:
- aufbewahrungspflichtige Unterlagen, solange eine Pflicht oder ein Hinderungsgrund besteht, mit
  dem Risiko des unzulässigen Löschens;
- personenbezogene Daten nach Fristablauf, mit dem Risiko des unzulässigen Aufbewahrens;
- Integrität von Änderungsprotokoll und Sicherheitsereignissen;
- Vertraulichkeit des Mandatsbestands gegenüber Administratoren (003 FR-003).

**Vertrauensgrenzen**:
- Administrator → `/api/admin/retention/**`
- Webanwendung (Rolle `veraApp`) → Datenbank
- Löschlauf (Rolle `veraRetention`) → Datenbank
- Zeitplaner der Plattform → Löschlauf
- Betreiber → `RetentionApplication status/restored`
- Sicherung → wiederhergestellte Datenbank

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-L1 | Programmfehler oder übernommene Webanwendung entfernt Mandate oder Protokolle | Webanwendung ohne `remove` auf diesen Sammlungen; Entfernen nur im getrennten Prozess mit eigenem Zertifikat (R1, R2) | `DatabaseRoleIT` |
| T-L2 | Löschung trotz Löschsperre, auch bei gleichzeitigem Setzen | Prüfung der Sperre in der Transaktion, Wächterdokument (R5a) | `HoldRaceIT`, `RetentionRunIT` |
| T-L3 | Übernommenes Administratorkonto oder Fehlgriff hebt Sperren auf und löst Massenlöschung aus | erneute Anmeldung; 7 Tage Wartezeit, vom Lauf selbst beobachtet; Rücknahme durch jeden Administrator; Ereignisse (R10) | `HoldLiftIT` |
| T-L4 | Übernommene Webanwendung fälscht Zeitpunkt der Aufhebung | Beobachtung in `retention_observations`, auf das `veraApp` keinen Zugriff hat (R2, R10) | `HoldLiftIT.forgedEffectiveDateIgnored` |
| T-L5 | Fehler in Fristberechnung, Übernahme eines Altbestands oder Uhr löscht viele Mandate auf einmal | Freigabe beim ersten Lauf und ab 100 Mandaten (R11); Grenztage-Tests in Europe/Berlin | `RetentionApprovalIT`, `DueDatesTest` |
| T-L6 | Administrator erkundet den Mandatsbestand über Löschsperren oder Freigabe | jede Nummer wird ohne Lesen angenommen; Freigabe zeigt nur Zahlen (R10, R11) | `DeletionHoldIT.sameAnswerForUnknownNumber`, Architekturtest |
| T-L7 | Löschung unvollständig, z. B. Mandat weg und Protokoll noch da | eine Transaktion je Mandat; Datenschlüssel entfernt (R6) | `EraseIT` mit Fehlerinjektion |
| T-L8 | Wiederhergestellte Sicherung gibt gelöschte Daten wieder aus | Wiederherstellungszustand sperrt Mandatsendpunkte bis zum Nachholen (R12); Sicherungen höchstens 35 Tage (R17) | `RestoreIT`, P-19/P-20 |
| T-L9 | Löschlauf fällt unbemerkt aus, Daten bleiben über die Frist | Überwachung durch die Webanwendung nach 36 Stunden, Ereignis und ERROR-Log (R13) | `RunMonitorIT` |
| T-L10 | Vermerk oder Mandatsinhalt gelangt in Ereignisse, Logs, Status oder Nachweise | Ereignisdetails nur nach Muster; Status und Nachweise ohne Inhalt (R8, R19) | `MarkerValueLeakIT` |
| T-L11 | Rechteausweitung: Vertrauensperson oder Betreiber setzt Sperren oder gibt frei | `/api/admin/**` nur `ADMINISTRATOR`; kein Wartungsbefehl für Sperren (FR-011a) | `AuthorizationMatrixIT` |
| T-L12 | CSRF auf Sperre, Freigabe oder Bestätigung | CSRF-Token, `SameSite=Strict` wie 001-T8 | Sicherheitstest |
| T-L13 | Neues Mandatsfeld wird keiner Klasse zugeordnet und bleibt nach X+4 erhalten | Vollständigkeitstest der Feldklassen (R4) | `RetentionFieldsTest` |

**Zuordnung Bedrohung → Anforderung**:

| Bedrohung | Anforderungen |
|-----------|---------------|
| T-L1 | FR-006, FR-014 |
| T-L2 | FR-011, SC-002 |
| T-L3, T-L4 | FR-011, FR-011a |
| T-L5 | FR-001, FR-005a, SC-001, SC-002 |
| T-L6 | FR-011a, FR-005a |
| T-L7 | FR-006, SC-003 |
| T-L8 | FR-015, FR-016, SC-006 |
| T-L9 | FR-005, FR-009 |
| T-L10 | FR-008, FR-011, SC-004 |
| T-L11 | FR-011a |
| T-L12 | FR-011a (CSRF-Regeln aus 001) |
| T-L13 | FR-002, FR-003 |

**Restrisiken**:
- Eine übernommene Webanwendung kann eine Freigabe oder die Bestätigung nach einer
  Wiederherstellung vortäuschen und so die Löschung **fälliger** Daten beschleunigen (FR-020). Löschen kann sie dadurch nur Daten, deren Frist abgelaufen ist und die
  keine Sperre haben. Eine Sperre aufheben kann sie wegen T-L4 nicht schneller als in 7 Tagen.
  Das Risiko ist als R-17 in `docs/risk-acceptance.md` vorzulegen.
- Fehlanlagen, Widersprüche und neue Mandate, die nach dem Sicherungszeitpunkt erfasst wurden,
  gehen bei einer Wiederherstellung verloren wie jede andere Änderung; Nummern neuer Mandate
  können erneut vergeben werden (Spec, Annahmen). Das wird in `backup-restore.md`
  dokumentiert.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model mit Zuordnung; ASVS-Abgleich; geringste Rechte (eigene Rolle, eigener Prozess); Verweigern als Standard; Ereignisse für alle Vorgänge; Restrisiko R-17 benannt | ✅ | ✅ |
| II Eingabeprüfung | Schemas für Umfang, Mandatsnummer, Grund, Vermerk und Pfad-IDs an der Modulgrenze; Allowlist; unbekannte Felder → 400 ([data-model.md](data-model.md)) | ✅ | ✅ |
| III Modulith | neues Modul `retention` mit eigenen Sammlungen; Zugriff auf Mandate und Protokoll nur über veröffentlichte Schnittstellen; azyklisch; Architekturtests ([contracts/modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter wie 001 | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `retention/README.md`; ADR 0010 „Aufbewahrung und Löschung“; ADR 0006 ergänzt; `data-retention.md`, `backup-restore.md`, `maintenance.md`, `production-readiness.md` | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit einem fehlschlagenden Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit (Fristen, Feldklassen, Validierung), Integration (Transaktion, Rollen, Nebenläufigkeit, Uhr, TTL), Sicherheit (Matrix, Aufzählung, Markerwert), Leistung (10.000 Mandate), E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Abhängigkeit; Fristen berechnet statt gespeichert; TTL statt eigener Löschung für Ereignisse; ein Grabstein statt Nummernregister. Neues Modul und eigener Prozess sind begründet (siehe Complexity Tracking) | ✅ | ✅ |
| Quality Standards | CI unverändert; `DatabaseRoleIT` prüft die neue Rolle | ✅ | ✅ |

**Ergebnis**: bestanden. Laut Constitution braucht es vor dem Merge eine ausdrückliche
Sicherheitsprüfung, weil sich Datenbankrollen, eine neue Prozessart mit Entfernrechten und die
Zugriffsregeln für `/api/mandates/**` ändern. Neue ADR 0010; ADR 0006 bekommt einen Verweis auf
die Rolle `veraRetention`.

### Neue Abhängigkeiten

Keine.

## Project Structure

### Documentation (this feature)

```text
specs/004-aufbewahrung-loeschung/
├── spec.md
├── plan.md              # diese Datei
├── research.md
├── asvs-level2.md       # Ergänzung zu 001 bis 003
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml     # Ergänzung, wird bei der Umsetzung zusammengeführt
│   ├── ui.md
│   └── modules.md
├── drafts/              # Ergänzung der Datenschutzhinweise (Speicherdauer), R18
├── checklists/
└── tasks.md             # erst durch /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/
├── main/java/de/vera/next/
│   ├── audit/
│   │   ├── ChangeLogRetention.java            # neu, veröffentlicht
│   │   ├── SecurityEventType.java             # neue Typen (R19)
│   │   └── internal/ MongoChangeLog (stripValues, removeAll), AuditIndexes (TTL occurredAt)
│   ├── identity/
│   │   ├── RecentReauthentication.java        # neu, veröffentlicht
│   │   └── internal/ Reauthentication (Adapter)
│   ├── mandate/
│   │   ├── MandateRetention.java, DueMandate.java, DueRule.java   # neu, veröffentlicht
│   │   └── internal/
│   │       ├── RetentionFields.java, DueDates.java, MandateRetentionService.java   # neu
│   │       ├── MandateRepository, MandateDocument, EffectiveStatus, MandateIndexes  # erweitert
│   │       └── web/ MandateResponse (retentionReduced)
│   └── retention/                             # neues Modul
│       ├── RetentionApplication.java          # Einstieg run | status | restored
│       ├── README.md, package-info.java
│       └── internal/
│           ├── run/        # RetentionRun, HoldGuard, RetentionApprovals, RunRecorder, DeletionRecords
│           ├── web/        # RetentionController, DeletionHolds, RestoreFilter, Eingabeprüfung
│           ├── monitor/    # RunMonitor (Webanwendung, stündlich)
│           └── RetentionIndexes, RetentionState, RetentionCommand
├── localDev/java/…/        # Testdaten: archivierte Mandate mit Vertragsende J−12, J−5, J−1; Fehlanlage J−5
└── test/java/de/vera/next/
    ├── retention/          # RetentionRunIT, ReduceIT, EraseIT, ResidueIT, DeletionHoldIT, HoldLiftIT,
    │                       # HoldRaceIT, RetentionApprovalIT, RestoreIT, RunMonitorIT, DeletionRecordIT,
    │                       # RetentionPerformanceTest, RetentionModuleTest
    ├── mandate/            # DueDatesTest, RetentionFieldsTest, RestrictedMandateIT
    ├── audit/              # SecurityEventTtlIT, ChangeLogRetentionIT
    ├── security/           # AuthorizationMatrixIT, DatabaseRoleIT, MarkerValueLeakIT erweitert
    └── architecture/       # Regeln aus contracts/modules.md

frontend/src/
├── features/admin/         # RetentionPage, retentionApi, AdminNav (Hinweispunkt)
└── features/mandates/      # Hinweis retentionReduced, Meldung RESTORE_IN_PROGRESS
frontend/e2e/               # us18-loeschsperre, us19-freigabe, us20-reduzierte-angaben

deploy/mongodb/retention-role.js (neu), app-role.js (neue Sammlungen), README.md
docs/adr/0010-aufbewahrung-und-loeschung.md (neu), docs/adr/0006-…md (Verweis),
docs/data-retention.md (Feldklassen, Löschnachweise), docs/operations/backup-restore.md
(höchstens 35 Tage, Schritt `restored`), docs/operations/maintenance.md (Befehle des Löschlaufs),
docs/operations/production-readiness.md (P-13 erfüllt, P-19 Zeitplaner, P-20 Backup-Policy),
docs/risk-acceptance.md (R-17)
```

**Structure Decision**: Die Struktur aus 001 bis 003 bleibt. Neu ist das Modul `retention`, das
Löschsperren, Freigaben, Läufe und Nachweise besitzt. Die Fachregeln zu Mandatsfeldern bleiben
in `mandate`, die zum Protokoll in `audit`. Der Löschlauf ist ein dritter Einstieg in dasselbe
Artefakt, aufgebaut wie das Wartungswerkzeug.

## Umsetzungsreihenfolge und Risiken

1. **Zuerst Integrationstest der Rollen und Transaktion**: Testcontainers mit `app-role.js`
   und `retention-role.js`. Eine Transaktion als `veraRetention` macht aus dem Mandat einen
   Grabstein, entfernt dessen `change_log`-Einträge, schreibt einen Löschnachweis und erhöht den
   Wächter. Ein gleichzeitiges Setzen einer Sperre als `veraApp` führt zum Schreibkonflikt und
   zur Wiederholung (R5a). Danach: Grundlagen wie Fristen (`DueDates`), Feldklassen,
   Schnittstellen und Ereignistypen.
2. US4 TTL der Sicherheitsereignisse (klein, unabhängig).
3. US1 und US2 zusammen, weil US1 nicht ohne US2 in Betrieb gehen darf:
   - Löschlauf mit `ERASE` und `ERASE_RESIDUE`, Löschnachweisen und Überwachung;
   - Löschsperren mit Aufhebung und Beobachtung;
   - Freigabe;
   - Oberfläche.
4. US3: `REDUCE`, Hinweis für Vertrauenspersonen, Einschränkung hinter dem Schalter.
5. US5: Wiederherstellung (`restored`, Filter, Bestätigung).
6. Leistungstest, Dokumente (ADR 0010, Betrieb, Datenschutzhinweise, R-17), E2E.

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Plattform ohne Zeitplaner | kein täglicher Lauf | P-19; die Überwachung meldet den Ausfall nach 36 Stunden (R13) |
| Auslegung der Feldklassen (`directDebit`, `validFrom`, `termination`) bestätigt P-12 nicht | Einteilung ändert sich | Einteilung als eine Konstante (R4); Änderung als Spec-Änderung |
| Frist von 2 Jahren für Sicherheitsereignisse wird anders bestätigt | TTL-Index muss geändert werden | Konstante in `AuditIndexes`; eine andere Frist ist eine Spec-Änderung mit einmaligem `collMod` durch den Betreiber (die Rollen der Anwendung haben dieses Recht bewusst nicht; Entscheidung bei der Umsetzung, T021) |
| Restrisiko R-17 nicht akzeptiert | Feature darf nicht produktiv genutzt werden | Vorlage beim Verantwortlichen vor Produktivbetrieb |
| TTL-Index löscht beim ersten Anlegen sofort alle Ereignisse, die älter als 2 Jahre sind | gewollt, aber einmalig sichtbar | in ADR 0010 und den Release-Hinweisen nennen |
| Datenschutzhinweise nennen die neuen Fristen nicht | Information nach Art. 13 unvollständig | Ergänzung als Entwurf (R18), Freigabe wie P-16 |

## Complexity Tracking

| Abweichung von der Einfachheit | Warum nötig | Einfachere Alternative verworfen, weil |
|--------------------------------|-------------|----------------------------------------|
| neues Modul `retention` | eigene Sammlungen (Sperren, Freigaben, Läufe, Nachweise) und eine Verantwortung, die `mandate`, `audit` und `identity` übergreift | als Teil von `mandate` bräuchte `mandate` Zugriff auf `identity` (erneute Anmeldung) und Entfernrechte im selben Modul wie der Webteil |
| eigener Prozess mit eigener Rolle | ADR 0006 sichert zu, dass die Webanwendung nie entfernt | `@Scheduled` in der Webanwendung hebt diese Zusicherung auf (R1) |
| Wächterdokument | Snapshot-Isolation lässt sonst Sperre und Löschung aneinander vorbeilaufen | eine Prüfung ohne gemeinsamen Schreibpunkt ist nicht sicher (R5a) |
