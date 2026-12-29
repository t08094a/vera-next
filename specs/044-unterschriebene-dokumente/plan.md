# Implementation Plan: Unterschriebene Dokumente am Mandat ablegen

**Branch**: `b-/project-thread-rhfsqu` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md) |
**Issue**: [#60](https://github.com/t08094a/vera-next/issues/60)

**Input**: Feature specification from `/specs/044-unterschriebene-dokumente/spec.md`

## Summary

`mandate` bekommt eine eigene Ablage für unterschriebene Dokumente: Sammlung `signed_documents`, ein verschlüsselter Eintrag je Datei
(research R1). Das Mandat selbst bleibt unverändert, damit gleichzeitiges Bearbeiten möglich bleibt; ein technischer Zähler am Mandat
sorgt dafür, dass Ablegen, Löschen, Kürzen und Schlüsselwechsel sich nie überholen (R2). Die Prüfung der Dateien wird aus den
Schreiben (030) herausgelöst und gemeinsam benutzt (R4). Die Mandatsseite zeigt einen neuen Bereich (R7).

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen

**Storage**: neue Sammlung `signed_documents` ([data-model.md](data-model.md)); die Datenbankrollen `veraApp` und `veraRetention`
brauchen dafür Rechte

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Grenzen), V4 (API), V5 (Dateien), V8 (Rechte), V11
(Verschlüsselung), V14 (keine Mandatsdaten in Adressen und Speicher) und V16 (Ereignisse, Lesezugriffe)

**Testing**:

- **JUnit**: Arten, Bezeichnung, Regeln für archivierte Mandate, Dateiprüfung; Integration für Ablegen, Liste, Abruf, Entfernen,
  Rechte, Nebenläufigkeit, Aufbewahrung, Schlüsselwechsel, veröffentlichte Schnittstelle; Rechtematrix, Datenbankrollen, Leckprüfung
- **Vitest**: Bereich, Dialoge, Meldungen
- **Playwright**: `us64-unterschriebene-dokumente` mit `e2e.141` und `e2e.142`: ablegen, ansehen, entfernen, archiviertes Mandat;
  axe, 320 Bildpunkte

**Target Platform**: wie 030

**Project Type**: Webanwendung: Module `mandate`, `web`, `audit`, `shared`; `features/mandates`

**Performance Goals**: SC-004: 10 MB in höchstens 3 s am Server

**Constraints**: `MandateVersions`, Kündigung und Beitrag bleiben unberührt, weil #94 sie ändert. OpenAPI 1.47.0, ADR 0039, Risiko
R-34. Zugänge für E2E gemeinsam mit #94 und #78 bis 147 und 34

**Scale/Scope**: 5 Arten, höchstens 200 Dokumente und 200 MB je Mandat; 4 Endpunkte, 1 Sammlung, 1 Bereich, 2 Dialoge

Keine offenen NEEDS CLARIFICATION. Arten und Fristen hat Jochen entschieden; drei Antworten sind vorläufig (spec.md, Clarifications)
und werden im Review bestätigt.

## Threat Model

Geschützte Werte sind die unterschriebenen Dokumente mit Name, Anschrift, IBAN und Unterschrift, die Nachweiskraft der Ablage und die
Verfügbarkeit des Servers. Vertrauensgrenzen sind Browser zu Server, fremde Datei zu Server und Browser und Anwendung zu Datenbank.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-U1 | Fremdes Dokument über Mandat oder geratene Kennung lesen, ablegen oder entfernen | Recht am Mandat zuerst; Suche immer mit Mandat und Kennung (128 Zufallsbits); fremd und unbekannt gleich | `SignedDocumentsIT`, `ForeignMandateAccessIT` |
| T-U2 | Administrator oder Konto mit nur einem Faktor greift zu | Filterkette und erneute Prüfung im Dienst | `AuthorizationMatrixIT` |
| T-U3 | Präparierte Datei greift Server oder Betrachter an | Prüfung wie 030 (Inhalt, Skripte, Anhänge, Umfang beim Entpacken), höchstens zwei Prüfungen zugleich, Bilder neu geschrieben | `UploadedFileCheckTest`, `SignedDocumentsIT`; R-26 |
| T-U4 | Datei wird im Browser als Seite von VERA ausgeführt | nur als Anhang, erkanntes Format, `nosniff`; Vorschau nur als Bild | `SignedDocumentsIT`, `us64`; R-28 |
| T-U5 | Große oder viele Dateien überlasten Speicher und Datenbank | 10 MB vor dem Lesen am Pfad begrenzt, 100 Vorgänge je Tag, 200 Dokumente und 200 MB je Mandat | `RequestSizeLimitFilterTest`, `UsageLimiterIT`, `SignedDocumentsIT` |
| T-U6 | Multipart öffnet einen Weg an JSON-Prüfung oder Größe vorbei | nur `POST` auf diesem Pfad und beim Import; Teile bleiben im Speicher; unbekannte Felder abgewiesen | `RequestSizeLimitFilterTest`, `SignedDocumentsIT` |
| T-U7 | Datei ohne Mandat oder mit altem Schlüssel bleibt zurück, weil Löschung oder Schlüsselwechsel gleichzeitig läuft | jede Änderung schreibt in derselben Transaktion am Mandat; der Verlierer wiederholt mit neuem Stand | `SignedDocumentsIT.concurrentDeletion`, `.concurrentStorage`, `.concurrentChange`, `SignedDocumentKeyMaintenanceIT` |
| T-U8 | Abruf ohne Eintrag im Zugriffsprotokoll | Eintrag vor der Ausgabe, sonst keine Ausgabe | `SignedDocumentsIT` |
| T-U9 | Nachweis wird nachträglich entfernt | nach der Archivierung nur Nachgereichtes 24 Stunden lang; Entfernen im Änderungsprotokoll | `SignedDocumentsIT`; R-34 |
| T-U10 | Bezeichnung oder Dateiname gelangt in Logs, Adressen, Protokolle oder Export | Bezeichnung nur im Körper und verschlüsselt; Dateiname wird nicht gelesen; Protokoll nennt Art, Version, Kennung | `MarkerValueLeakIT`, `SignedDocumentsIT`, `ExportContentIT` |
| T-U11 | Dokumente bleiben länger als erlaubt | Frist je Art im Löschlauf; Löschung mit dem Mandat | `SignedDocumentRetentionIT` |
| T-U12 | Schnittstelle für #78 umgeht Rechte oder Protokoll | gibt nur Versicherungsscheine und nur zu nicht eingeschränkten Mandaten heraus; Verantwortung steht in Doku und Vertrag; bis #78 ohne Aufrufer | `SignedDocumentsIT.publishedCertificates` |

**Restrisiken**: VERA erkennt nicht, ob ein Blatt unterschrieben ist oder zum Mandat gehört, und die Vertrauensperson kann bis zur
Archivierung ein echtes Dokument entfernen; Einträge im Protokoll bleiben (neu: R-34). Schadcode in fremden Dateien (R-26, R-28)
und ein spät bemerktes falsches Blatt am archivierten Mandat (R-27) gelten auch hier; die Einträge werden erweitert. In diesem Feature
bleibt der Leserkreis die hochladende Vertrauensperson, daher ändert sich ihre Bewertung nicht. #78 erweitert ihn und muss neu bewerten.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-U1 bis T-U12, Rechte im Dienst, Verschlüsselung je Mandat, geringste Datenbankrechte | ✅ | ✅ |
| II Eingabeprüfung | Art, Version und Bezeichnung mit Positivliste, Datei am Inhalt geprüft; Ablehnen statt Ändern | ✅ | ✅ |
| III Modulith | alles in `mandate`; nach außen nur eine kleine Schnittstelle | ✅ | ✅ |
| IV Lesbarkeit | Regeln, Ablage, Dienst und Web getrennt; gemeinsame Dateiprüfung statt Kopie | ✅ | ✅ |
| V Dokumentation | ADR 0039, README, Betrieb, Aufbewahrung, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Unit, Modul, Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | keine Abhängigkeit, kein Ersetzen, vorhandene Prüfung und Vorschau | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/044-unterschriebene-dokumente/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── mandate/SignedCertificates.java                # Schnittstelle für #78
├── mandate/internal/                              # SignedDocument, SignedDocumentKind, SignedDocumentRules,
│                                                  # SignedDocumentStore, SignedDocuments, SignedCertificateReader,
│                                                  # UploadedFileCheck (aus MandateLetters), MandateRepository.claimForDocuments
├── mandate/internal/{MandateService,MandateRetentionService,KeyMaintenance,MandateIndexes,RetentionFields}.java
├── mandate/internal/web/                          # SignedDocumentController, SignedDocumentResponse
├── audit/ChangeAction.java, shared/UsageKind.java
└── web/internal/{MongoUsageLimiter,ProblemResponses,RequestSizeLimitFilter,RestrictedMultipartResolver}.java
deploy/mongodb/{app-role,retention-role}.js
frontend/src/features/mandates/                    # SignedDocumentsSection, SignedDocumentDialog, signedDocumentsApi
frontend/e2e/us64-unterschriebene-dokumente.spec.ts
docs/adr/0039-unterschriebene-dokumente.md, docs/adr/0031, docs/release-notes.md, docs/data-retention.md,
docs/risk-acceptance.md, docs/operations/{security-inventory,atlas-rolle-veraapp}.md
```

**Structure Decision**: Die Ablage gehört zu `mandate`, weil Schlüssel, Rechte und Aufbewahrung am Mandat hängen.

## Complexity Tracking

Keine Abweichungen.
