# Implementation Plan: Kündigung und Rücknahme mit Termin und Schreiben

**Branch**: `030-kuendigung-ruecknahme-schreiben` | **Date**: 2026-12-26 | **Spec**: [spec.md](spec.md) |
**Issue**: [#95](https://github.com/t08094a/vera-next/issues/95)

**Input**: Feature specification from `/specs/030-kuendigung-ruecknahme-schreiben/spec.md`

## Summary

Die Rücknahme einer Kündigung verlangt ihren Termin; frühere Kündigungen bleiben als Verlauf am Mandat (research R1). Falsch
erfasste Kündigungen und Rücknahmen lassen sich berichtigen. Zu beiden lässt sich ein Schreiben ablegen: PDF oder Bild,
verschlüsselt in der neuen Sammlung `mandate_letters` (R3), an archivierten Mandaten nur nachreichen (R8). PDFs werden in zwei
Stufen geprüft, weil PDFBox allein nicht vor präparierten Dateien schützt (Versuch in R4).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9, React 19

**Primary Dependencies**: keine neuen; PDFBox 3.0.8 ist vorhanden (014) und wird nun auch im Modul `mandate` benutzt

**Storage**: MongoDB; `mandates` erweitert, `mandate_letters` neu ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind:

- V2: Datum und Reihenfolge der Vorgänge nur auf dem Server; feste Grenzen gegen Massennutzung.
- V5: Größe, Inhalt, Seiten, entpackte Größe und aktive Inhalte; Auslieferung nur als Anhang.
- V8: nur eigene Mandate; fremd = nicht vorhanden.
- V14: verschlüsselt mit dem Mandatsschlüssel, `no-store`, kein Dateiname, Löschung mit dem Mandat.
- V16: Protokoll vor Ausgabe und zusammen mit jeder Änderung.

**Testing**:

- **JUnit:** `TerminationRulesTest` (Termin der Rücknahme), `TerminationHistoryTest` (jede Zeile der Regeltabelle),
  `PdfLetterCheckTest` (jede Ablehnung, Entpackungsgrenze, `#xx`-Schreibweise, Scanner-PDF mit Startansicht),
  `PhotoProcessingTest` (3.500 Bildpunkte, Fotos unverändert), `RetentionFieldsTest`, `ExportFormatTest`,
  `RequestSizeLimitFilterTest`.
- **Integration:** `TerminationIT` (Rücknahme, Berichtigungen, sofortige Archivierung), `MandateLettersIT` (Ablegen, Ersetzen,
  Entfernen, Nachreichen, 24-Stunden-Grenze, Fristende X+3, veraltete Version, Waisen), `LetterRetentionIT` (Kürzung, Einschränkung, Löschung,
  Fehlanlage, Widerspruch). Erweitert: `KeyChangeRaceIT`, `DatabaseRoleIT`, `AuthorizationMatrixIT`,
  `ForeignMandateAccessIT`, `MarkerValueLeakIT`, Export-Tests.
- **Leistung:** `LetterPerformanceTest` im Source-Set `performanceTest` (SC-005 und Prüfdauer).
- **Vitest:** Bereich „Kündigung“, alle Dialoge, Teilerfolg, Meldungen, archivierte Mandate.
- **Playwright:** `us5-kuendigen` angepasst; neu `us48-kuendigungsschreiben` (Konten `e2e.105` bis `e2e.107`).

**Target Platform**: wie 001

**Project Type**: Webanwendung. Betroffen: `mandate`, `audit` (Vorgangsarten), `export` (Felder), `shared` und `web`
(Nutzungs- und Größengrenze), Datenbankrollen; im Frontend `features/mandates`.

**Performance Goals**: SC-005: Schreiben von 10 MB in höchstens 3 s ohne Übertragung. Prüfung eines PDFs mit 20 Seiten unter 2 s.

**Constraints**: technische Grenzen aus [data-model.md](data-model.md); kein Dateiname in Anfrage, Protokoll oder Datenbank.

**Scale/Scope**: 5 neue Endpunkte, 1 geänderter, OpenAPI 1.31.0, 1 Sammlung, 5 Vorgangsarten, 1 Nutzungsart, 0
Abhängigkeiten, ADR 0028.

Keine offenen NEEDS CLARIFICATION.

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-K1 | Fremde Schreiben lesen, ablegen, ersetzen oder erraten | Zuständigkeit vor jedem Zugriff; Datei nur über Mandat, Nummer und Art, nie über ihre Kennung; fremd = 404 | `ForeignMandateAccessIT`, `AuthorizationMatrixIT` |
| T-K2 | Präpariertes PDF erschöpft den Speicher (belegt in R4) | Obergrenze für jeden Strom, bevor PDFBox ihn entpackt (`BoundedPdfParser`), 20 Seiten, 50.000 Objekte, zwei Prüfungen gleichzeitig, 100 je Tag | `PdfLetterCheckTest` mit der Datei aus R4 |
| T-K3 | PDF mit Skript, Anhang oder Aktion greift das Gerät an | Durchlauf aller Objekte mit Sperrliste und erlaubten Aktionen; Ausgabe nur als Anhang, `nosniff` | `PdfLetterCheckTest`, `MandateLettersIT` |
| T-K4 | Bild mit falscher Größe oder Ortsdaten | Maße vor dem Dekodieren, neu geschrieben ohne Metadaten (010) | `PhotoProcessingTest` |
| T-K5 | Datei gibt sich als anderer Typ aus | Erkennung am Inhalt; gespeicherter statt angegebener Typ bei der Ausgabe | `MandateLettersIT` |
| T-K6 | Archivierte Mandate über die Ausnahme verändern | nur leere Stelle, nur bis X+3, Bestätigung, gezieltes Setzen eines Verweises; Entfernen nur Nachgereichtes und 24 Stunden lang, protokolliert; sonst 409 und Ereignis | `MandateLettersIT` |
| T-K7 | Berichtigung verschleiert eine echte Rücknahme oder Kündigung | eigene Vorgangsarten mit alten Werten im Protokoll; eigene Nachfrage | `TerminationIT` |
| T-K8 | Schreiben überleben die Löschung oder den Schlüsselwechsel | Löschung an jeder Stelle, die Fotos löscht, außer der Kürzung; Schlüsselwechsel in derselben Transaktion | `LetterRetentionIT`, `KeyChangeRaceIT` |
| T-K9 | Personennamen in Dateinamen, Protokoll oder Fehlertext | Dateiname wird nicht gesendet; Fehler nennen nur Feld und Code | `MarkerValueLeakIT`, `us48` |
| T-K10 | Ausgabe oder Änderung ohne Nachweis | Ereignis vor der Ausgabe, sonst 503; Protokoll in der Transaktion der Änderung | `MandateLettersIT` |
| T-K11 | Unterlagen, die nicht zum Schreiben gehören (z. B. Sterbeurkunde) werden gespeichert | Hinweis an jeder Dateiauswahl; Entfernen bis zur Archivierung, danach 24 Stunden für Nachgereichtes | Vitest, `MandateLettersIT` |

**Restrisiken**: (1) Ohne Virenscanner könnte ein PDF eine unbekannte Lücke im Anzeigeprogramm ausnutzen. Die Datei bekommt nur zu
sehen, wer sie selbst hochgeladen hat. Mit #75 (Übergabe) und #78 (Geschäftsstelle) ändert sich das; beide müssen es neu
bewerten. Als R-25 am 2026-12-26 von Jochen angenommen (`docs/risk-acceptance.md`).
(2) Ein falsches Schreiben an einem archivierten Mandat, das erst nach 24 Stunden auffällt, bleibt bis zur Löschung des
Mandats gespeichert. Als R-26 am 2026-12-26 von Jochen angenommen.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-K1 bis T-K11; Zugriff über das eigene Mandat; Protokoll vor Ausgabe | ✅ | ✅ |
| II Eingabeprüfung | Datei am Inhalt geprüft, Datum und Nummer am Rand des Moduls, bösartige Dateien als Tests | ✅ | ✅ |
| III Modulith | alles in `mandate`; `audit`, `export` und `shared` nur über ihre Schnittstellen | ✅ | ✅ |
| IV Lesbarkeit | Regeln, PDF-Prüfung, Speicher und Ablauf getrennt; `MandateService` wächst nicht (eigene Klasse für Kündigungen) | ✅ | ✅ |
| V Dokumentation | ADR 0028, OpenAPI, README `mandate`, 001, 004, Aufbewahrung, Sicherheitsinventar, Atlas-Rolle, Release-Hinweise | ✅ | ✅ |
| VI Test-First | Regeln und PDF-Prüfung zuerst als Unit-Tests | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Sicherheit, Komponenten, E2E | ✅ | ✅ |
| VIII Einfachheit | Muster der Fotos, keine Abhängigkeit, keine Umstellung bestehender Daten | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/030-kuendigung-ruecknahme-schreiben/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/mandate/internal/
├── Termination.java, PastTermination.java, LetterReference.java
├── TerminationRules.java             # Termin der Rücknahme
├── TerminationHistory.java           # Übergänge aus der Regeltabelle, ohne Datenbank
├── MandateTerminations.java          # Kündigung, Rücknahme, Berichtigungen; aus MandateService herausgelöst
├── MandateLetters.java               # Ablauf der Schreiben
├── MandateLetterStore.java           # Sammlung mandate_letters
├── LetterRules.java                  # was an archivierten Mandaten möglich ist
├── PdfLetterCheck.java, BoundedPdfParser.java   # Prüfung in zwei Stufen
├── PhotoProcessing.java, UploadSlots.java
├── MandateDocument.java, MandateRepository.java, MandateRetentionService.java, KeyMaintenance.java, RetentionFields.java
└── web/{MandateController,LetterController,TerminationRequests,TerminationResponse,MandateResponse}.java
backend/src/main/java/de/vera/next/{audit/ChangeAction,shared/UsageKind}.java
backend/src/main/java/de/vera/next/web/internal/{MongoUsageLimiter,RequestSizeLimitFilter}.java
backend/src/main/java/de/vera/next/export/internal/ExportFormat.java
deploy/mongodb/{app-role,retention-role}.js
frontend/src/features/mandates/
├── TerminationSection.tsx, LetterField.tsx, LetterActions.tsx, RevocationDialog.tsx
├── TerminationDialog.tsx, terminationApi.ts, lettersApi.ts, photoResize.ts, MandateDetailPage.tsx
frontend/e2e/{us5-kuendigen,us48-kuendigungsschreiben}.spec.ts
docs/adr/0028-schreiben-zu-kuendigung-und-ruecknahme.md
```

**Structure Decision**: Schreiben gehören ins Modul `mandate`, weil Zugriffsrecht, Status, Schlüssel und Löschung dort liegen.
Eine allgemeine Dokumentablage (#60) kann `MandateLetterStore` und `PdfLetterCheck` später übernehmen.

## Umsetzungsreihenfolge und Risiken

1. **Datenmodell:** Verlauf in `MandateDocument`, an allen Stellen, die ein Mandat kopieren; Kündigungen aus `MandateService`
   herauslösen, ohne Verhalten zu ändern.
2. **Rücknahme** (US1): Regeln, Endpunkt, Protokoll, Export, Oberfläche.
3. **Schreiben** (US2): Prüfung, Speicher, Endpunkte, Löschung, Schlüsselwechsel, Rollen, Oberfläche.
4. **Berichtigungen** (US3): nach den Schreiben, weil sie Schreiben mit löschen.
5. **Nachreichen** (US4).
6. **Abschluss:** E2E, ADR, Doku.

Risiken:

- **Verlauf geht beim Kopieren des Mandats verloren:** Zehn Stellen im Hauptcode erzeugen ein `MandateDocument`.
  Gegenmaßnahme: Pflichtangabe im Record, damit der Compiler jede Stelle meldet; ein Test je Vorgang.
- **Datenbankrechte im Betrieb:** Ohne Rechte auf `mandate_letters` startet VERA nicht. Gegenmaßnahme: Anleitung und
  Release-Hinweis, Rollen zuerst ausrollen.
- **Scanner-PDFs zu Unrecht abgewiesen:** Gegenmaßnahme: Tests mit Startansicht und mehreren Erzeugern, klare Meldung mit Ausweg.
- **Konflikt mit 027 (#136):** siehe research R12.

## Complexity Tracking

Keine Abweichungen von der Constitution.
