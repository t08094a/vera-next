# Implementation Plan: Export an die Finanzbehörde

**Branch**: `005-export-finanzbehoerde` | **Date**: 2026-12-08 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/005-export-finanzbehoerde/spec.md`

## Summary

Personen mit der neuen Rolle „Export“ erzeugen in der Oberfläche einen Export der Mandatsdaten:
- **Export für die Finanzbehörde**: aufbewahrungspflichtige Angaben und ihr Verlauf; Umfang alle
  Mandate, die einer Vertrauensperson oder ein Zeitraum.
- **Vollexport** für einen Systemwechsel: alle noch vorhandenen Angaben aller Mandate mit
  Zuständigkeit und Änderungsprotokoll, nach Bestätigung des Zwecks; standardmäßig
  ausgeschaltet, bis der Betreiber ihn freigibt (`vera.export.full-enabled`).

Der Export entsteht als Hintergrundauftrag in der Webanwendung, im neuen Modul `export`. Die Daten
liefert `mandate` über eine veröffentlichte Schnittstelle, bereits nach Feldklassen gefiltert.
Die Datei ist ein mit AES-256 (WinZip-AES) verschlüsseltes ZIP-Archiv mit `export.json`,
`schema.json` und einer Anleitung. VERA zeigt das zufällige Passwort genau einmal an. Die Datei
liegt höchstens 24 Stunden in einem nicht gesicherten Verzeichnis, darf in dieser Zeit beliebig
oft heruntergeladen werden und wird danach gelöscht. Jeder Schritt erzeugt ein Sicherheitsereignis
ohne Inhalte.

Administratoren vergeben die Rolle „Export“ in der bestehenden Rollenverwaltung, auch an sich
selbst; die Kontenübersicht zeigt sie. Mit dem Export gilt die Bedingung von 004 FR-010a als
erfüllt. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: unverändert (Spring Boot 4.2.0, Spring Modulith 2.2.0, Spring Data
MongoDB, Jackson 3, Tink; React 19.3, React Router 8.5, Vite 8.4); **neu** `zip4j` für das
verschlüsselte Archiv (research R4); im Testklassenpfad ein JSON-Schema-Validator für den
Vertragstest des Dateiformats (Auswahl bei T001, nur Test)

**Storage**: MongoDB 8.0 (Replica Set): neue Sammlung `exports`, neuer Rollenwert `EXPORT` in
`accounts.roles`, neue Ereignistypen. Exportdateien im Dateisystem (`vera.export.directory`),
nicht in der Datenbank und nicht in Sicherungen (research R2).

**Security Standard**: OWASP ASVS 5.0 Stufe 2, insbesondere V8 (Autorisierung), V11
(Kryptografie), V14 (Datenschutz), V16 (Protokollierung) – [asvs-level2.md](asvs-level2.md)

**Testing**: wie 001 bis 004: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test,
Testcontainers (mit Rollen), feste Uhr; Vitest, Testing Library, Playwright. Neu: Rücklesen der
Archive mit zip4j und Prüfung gegen `schema.json`.

**Target Platform**: wie 001. Zusätzlich ein Verzeichnis für Exporte, das nicht gesichert wird
und bei mehreren Instanzen gemeinsam ist (P-21 neu).

**Project Type**: Webanwendung (Backend und Frontend, ein Artefakt)

**Performance Goals**: 10.000 Mandate mit je etwa 20 Verlaufseinträgen in unter 10 Minuten;
001 SC-004 währenddessen eingehalten (SC-001, research R10).

**Constraints**: Datenminimierung an der Quelle (`mandate` wählt die Felder); Passwort nie
gespeichert oder protokolliert; Datei nie in der Datenbank; ein Export gleichzeitig; Inhalte nie
in Logs, Ereignissen, Fehlern oder Dateinamen.

**Scale/Scope**: wenige Exporte im Jahr, wenige Personen mit der Rolle. Umfang:
- 1 neues Modul, 3 neue veröffentlichte Schnittstellen
- 5 Export-Endpunkte, 1 geänderter Rollen-Endpunkt, 1 Schalter für den Vollexport
- 1 neue Seite, 1 geänderte Seite (Konten und Rollen)
- 1 neue Abhängigkeit

## Threat Model

**Schützenswert**:
- Vertraulichkeit aller Mandatsdaten, gebündelt in einer Datei (Namen, Anschriften,
  Bankverbindungen; beim Vollexport auch Kontaktdaten und Bemerkungen);
- Vertraulichkeit des Mandatsbestands gegenüber Administratoren (003 FR-003);
- Nachvollziehbarkeit jedes Exports.

**Vertrauensgrenzen**:
- Person mit Rolle „Export“ → `/api/exports/**`
- Administrator → Rollenverwaltung
- Webanwendung → Exportverzeichnis
- Exportdatei → Datenträger → Finanzbehörde bzw. neues System

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-E1 | Rechteausweitung: Vertrauensperson oder Administrator ohne Rolle exportiert | `/api/exports/**` nur `ROLE_EXPORT` mit beiden Faktoren; Rollen je Anfrage neu gelesen (R5) | `AuthorizationMatrixIT` |
| T-E2 | Übernommenes Konto mit Rolle „Export“ zieht alle Daten ab | erneute Anmeldung, 10 je Tag, Ereignisse, Rolle sichtbar in der Kontenübersicht; Restrisiko R-18 | `ExportRequestIT`, `ExportEventsIT` |
| T-E3 | Administrator gibt sich selbst die Rolle und exportiert | Ausnahme von `OWN_ACCOUNT` nur für `EXPORT`; `ROLE_GRANTED` und `EXPORT_CREATED` mit derselben Person; Teil von R-18 | `RoleManagementIT` |
| T-E4 | Datei auf dem Transportweg oder Datenträger abgefangen | AES-256, Passwort 120 Bit, getrennt übergeben (R4) | `EncryptedArchiveTest` |
| T-E5 | Datei bleibt liegen oder gerät in Sicherungen | Verzeichnis außerhalb der Datenbank, 24 h, Aufräumen alle 15 min und beim Start (R2, R11) | `ExportCleanupIT` |
| T-E6 | Passwort in Log, Ereignis, Cache oder Browser-Speicher | nur in der Antwort von `POST`, `no-store`, nur im Zustand der Seite | `ExportMarkerLeakIT`, Frontend-Test |
| T-E7 | Andere Person lädt einen fremden Export | Prüfung der auslösenden Person; fremd, unbekannt, abgelaufen gleich 404 | `ExportAccessIT` |
| T-E8 | Export enthält zu viel (nicht pflichtige Angaben, Zuständigkeit, gelöschte Daten) | Feldwahl in `mandate` nach `RetentionFields`; Grabsteine ausgeschlossen (R6) | `MandateExportIT`, `ExportContentIT` |
| T-E9 | Last oder Missbrauch durch viele Exporte | ein laufender Export, 10 je Tag, Pausen (R9, R10) | `ExportConcurrencyIT`, Leistungstest |
| T-E10 | Pfadmanipulation beim Download | Pfad nur aus UUID; Prüfung des Formats | `ExportAccessIT.pathOnlyFromId` |
| T-E11 | CSRF auf Export oder Rollenänderung | CSRF-Token, `SameSite=Strict` wie 001 | `ExportCsrfIT` |
| T-E12 | Export während einer Wiederherstellung enthält fällige Daten | `RestoreFilter` sperrt `/api/exports/**` (R9) | `RestoreIT` erweitert |
| T-E13 | Teildatei nach Abbruch abrufbar | Schreiben in `.part`, Umbenennen erst nach Abschluss; `FAILED` beim Neustart | `ExportFailureIT` |

**Zuordnung Bedrohung → Anforderung**:

| Bedrohung | Anforderungen |
|-----------|---------------|
| T-E1 | FR-001, FR-002, FR-020 |
| T-E2, T-E3 | FR-011, FR-018, FR-019 |
| T-E4 | FR-012 |
| T-E5 | FR-013 |
| T-E6 | FR-012, FR-014 |
| T-E7 | FR-013 |
| T-E8 | FR-003 bis FR-005, FR-021, FR-022 |
| T-E9 | FR-015, SC-001 |
| T-E10 | FR-014 |
| T-E11 | FR-001, FR-018 |
| T-E12 | FR-015 |
| T-E13 | FR-013, Randfall „Abbruch“ |

**Restrisiken**:
- Ein Konto mit der Rolle „Export“ kann innerhalb seiner Rechte alle Mandatsdaten abziehen; ein
  Administrator kann sich die Rolle selbst geben. Kein Vier-Augen-Prinzip (Klärung 2026-12-08);
  Kontrolle über Ereignisse und die Kontenübersicht. Vorlage als R-18 in
  `docs/risk-acceptance.md`.
- Ob die Finanzbehörde JSON annimmt, ist nicht bestätigt (Spec, Annahmen; P-12).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model mit Zuordnung; ASVS-Abgleich; eigene Rolle, Verweigern als Standard; Verschlüsselung; Ereignisse für alle Vorgänge; Restrisiko R-18 benannt | ✅ | ✅ |
| II Eingabeprüfung | Schema für Art, Umfang, Daten, Zweck und Pfad-IDs an der Modulgrenze; unbekannte Felder → 400 ([data-model.md](data-model.md)) | ✅ | ✅ |
| III Modulith | neues Modul `export`; Daten nur über `MandateExport`, `ChangeLogExport`, `AccountDirectory`; azyklisch; Architekturtests ([contracts/modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter wie 001 | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `export/README.md`; ADR 0011 „Export an die Finanzbehörde“; `data-retention.md`, Sicherheitsinventar, `production-readiness.md` (P-21), Release-Hinweise | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit einem fehlschlagenden Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit (Passwort, Format, Umfang), Integration (Rollen, Verschlüsselung, Ablauf, Nebenläufigkeit), Sicherheit (Matrix, Zugriff, Markerwert, CSRF), Vertrag (Schema), Leistung (10.000 Mandate), E2E je Story | ✅ | ✅ |
| VIII Einfachheit | eine neue Abhängigkeit, begründet (R4); kein neuer Prozess, keine neue Datenbankrolle; Datei statt Objektspeicher | ✅ | ✅ |
| Quality Standards | CI unverändert; Abhängigkeitsprüfung erfasst zip4j | ✅ | ✅ |

**Ergebnis**: bestanden. Laut Constitution braucht es vor dem Merge eine ausdrückliche
Sicherheitsprüfung, weil sich Rollen und Zugriffsregeln ändern und ein Weg entsteht, alle
Mandatsdaten aus dem System zu bringen. Neue ADR 0011.

### Neue Abhängigkeiten

| Abhängigkeit | Zweck | Begründung |
|--------------|-------|------------|
| `net.lingala.zip4j:zip4j` | ZIP-Archiv mit AES-256 (WinZip-AES) als Datenstrom | JDK und vorhandene Bibliotheken schreiben keine verschlüsselten ZIP-Archive; eigene Umsetzung wäre selbstgebaute Kryptografie. Apache-2.0, ohne weitere Abhängigkeiten; Version und Schwachstellen bei T001 geprüft (research R4) |
| JSON-Schema-Validator (nur Test) | Vertragstest von `export.json` gegen `schema.json` | ohne Validator wäre SC-004 nur von Hand prüfbar |

## Project Structure

### Documentation (this feature)

```text
specs/005-export-finanzbehoerde/
├── spec.md
├── plan.md              # diese Datei
├── research.md
├── asvs-level2.md       # Ergänzung zu 001 bis 004
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml     # Ergänzung, wird bei der Umsetzung zusammengeführt
│   ├── export-format.md # Aufbau von export.json und schema.json
│   ├── ui.md
│   └── modules.md
├── checklists/
└── tasks.md             # erst durch /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/
├── main/java/de/vera/next/
│   ├── audit/
│   │   ├── ChangeLogExport.java, ChangeLogEntryValues.java   # neu, veröffentlicht (nur für mandate)
│   │   ├── SecurityEventType.java                            # EXPORT_CREATED, _DOWNLOADED, _FAILED, _REJECTED
│   │   └── internal/ MongoChangeLog (entries mit Werten)
│   ├── identity/
│   │   ├── AccountRole.java                                  # EXPORT
│   │   ├── AccountDirectory.java, DirectoryAccount.java      # neu, veröffentlicht (nur für export)
│   │   └── internal/ SecurityConfiguration (/api/exports/**), registration/RoleManagementService (Ausnahme OWN_ACCOUNT)
│   ├── mandate/
│   │   ├── MandateExport.java, ExportScope.java, ExportKind.java, ExportedMandate.java, ExportedChange.java  # neu
│   │   └── internal/ MandateExportService (Cursor, Entschlüsselung, Feldwahl nach RetentionFields)
│   ├── shared/ UsageKind (EXPORT)
│   ├── retention/internal/web/ RestoreFilter (/api/exports/**)
│   └── export/                                               # neues Modul
│       ├── README.md, package-info.java
│       └── internal/
│           ├── web/   ExportController, Eingabeprüfung
│           ├── ExportService, ExportPasswords, ExportWriter (JSON, Schema, LIESMICH)
│           ├── EncryptedArchive (zip4j), ExportStore (Verzeichnis), ExportCleanup
│           └── ExportIndexes
└── test/java/de/vera/next/
    ├── export/      # ExportRequestIT, ExportContentIT, ExportAccessIT, ExportCleanupIT, ExportConcurrencyIT,
    │                # ExportFailureIT, ExportEventsIT, ExportMarkerLeakIT, ExportCsrfIT, EncryptedArchiveTest,
    │                # ExportPasswordsTest, ExportFormatContractTest, ExportModuleTest
    ├── mandate/     # MandateExportIT
    ├── audit/       # ChangeLogExportIT
    ├── identity/    # RoleManagementIT erweitert (EXPORT, eigenes Konto)
    ├── security/    # AuthorizationMatrixIT, DatabaseRoleIT (exports)
    └── architecture/# Regeln aus contracts/modules.md
backend/src/performanceTest/…/export/ExportPerformanceTest.java

frontend/src/
├── features/export/   # ExportPage, exportApi, PasswordNotice
├── features/admin/    # AccountsPage (Rolle Export, eigenes Konto)
└── app/               # Route /export, Navigation, Startseite für Konten nur mit EXPORT
frontend/e2e/          # us21-export, us22-rolle-export

deploy/mongodb/app-role.js (exports), compose.yaml (tmpfs für Exporte)
docs/adr/0011-export-an-die-finanzbehoerde.md (neu), docs/data-retention.md (Exporte 24 h),
docs/operations/security-inventory.md, docs/operations/production-readiness.md (P-21),
docs/risk-acceptance.md (R-18), docs/release-notes.md
```

**Structure Decision**: Die Struktur aus 001 bis 004 bleibt. Neu ist das Modul `export`, das
Aufträge, Dateien und Verschlüsselung besitzt; es sieht Mandatsdaten nur in der von `mandate`
gefilterten Form. Kein neuer Einstieg und keine neue Datenbankrolle.

## Umsetzungsreihenfolge und Risiken

1. **Zuerst Durchstich**: zip4j schreibt ein AES-256-Archiv als Datenstrom; ein Test liest es
   zurück und prüft das Verfahren je Eintrag; 7-Zip öffnet es (einmal von Hand, quickstart).
   Danach Grundlagen: Rolle `EXPORT`, Zugriffsregel, `UsageKind`, Ereignistypen, Schnittstellen.
2. US5 Rolle vergeben (Voraussetzung für alle anderen Stories).
3. US1 und US3 zusammen: Auftrag, Inhalt, Format, Verschlüsselung, Download, Ablauf, Ereignisse.
4. US2 Verlauf.
5. US4 Einschränkung im Export (Test gegen 004).
6. US6 Vollexport.
7. Leistungstest, Dokumente (ADR 0011, Betrieb, R-18, Release-Hinweise), E2E.

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Behörde nimmt JSON nicht an | Export für die Prüfung unbrauchbar | Annahme in der Spec; Bestätigung über P-12; Format als eigene Klasse `ExportWriter`, ein weiteres Format wäre eine Erweiterung |
| Mehrere Instanzen ohne gemeinsames Verzeichnis | Download landet auf der falschen Instanz | P-21; Betrieb mit einer Instanz oder gemeinsamem Volume |
| zip4j wird nicht mehr gepflegt | Schwachstellen ohne Behebung | Abhängigkeitsprüfung in CI; Archiv-Erzeugung hinter `EncryptedArchive`, austauschbar |
| Restrisiko R-18 nicht akzeptiert | Feature darf nicht produktiv genutzt werden | Vorlage vor Produktivbetrieb |
| Rechtsgrundlage des Vollexports offen | Vollexport darf nicht genutzt werden | Verantwortlicher mit Datenschutz (Spec, Annahmen) |

## Complexity Tracking

| Abweichung von der Einfachheit | Warum nötig | Einfachere Alternative verworfen, weil |
|--------------------------------|-------------|----------------------------------------|
| neues Modul `export` | eigene Sammlung, Dateien, Verschlüsselung und Rolle; übergreift `mandate`, `audit`, `identity` | als Teil von `mandate` müsste `mandate` von `identity` abhängen und Dateien verwalten |
| Hintergrundauftrag statt direkter Antwort | 10.000 Mandate dauern Minuten | synchroner Download scheitert an Zeitgrenzen und erlaubt keinen mehrfachen Download desselben Stands (R1) |
| neue Abhängigkeit zip4j | AES-verschlüsseltes ZIP | eigene Kryptografie ist riskanter (R4) |
