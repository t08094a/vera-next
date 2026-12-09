# Implementation Plan: IBAN prüfen und vervollständigen

**Branch**: `007-iban-pruefung` | **Date**: 2026-12-09 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/007-iban-pruefung/spec.md`

## Summary

Das IBAN-Feld im Mandatsformular prüft schon beim Tippen nach den Regeln des jeweiligen
SEPA-Landes (Länge, Aufbau, Prüfziffer) und zeigt für deutsche IBANs Bankname, Ort und BIC aus
dem Bankleitzahlenverzeichnis der Deutschen Bundesbank. Der Server prüft nach denselben Regeln
und bleibt maßgeblich. Nichts davon verlässt VERA.

Umgesetzt wird das als neues Modul `banking` mit einer Ländertabelle (eine Quelle, aus der die
Regeln des Formulars erzeugt werden) und einem Auszug der Bankleitzahlendatei im Programm. Das
Formular lädt den Auszug einmal und ermittelt die Bank lokal; die Detailansicht bekommt die Bank
mit der Antwort des Mandats. Gespeichert wird weiterhin nur Kontoinhaber und IBAN. Details:
[research.md](research.md).

Umfang am 2026-12-09 von Jochen entschieden: Prüfung und Anzeige von Bank und BIC, keine
Berechnung aus Kontonummer und Bankleitzahl, kein externer Dienst.

## Technical Context

**Language/Version**: unverändert: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: unverändert (Spring Boot 4.2.0, Spring Modulith 2.2.0, React 19.3,
Vite 8.4); keine neue Abhängigkeit

**Storage**: keine Änderung an MongoDB. Neue Ressourcen im Programm:
`banking/bank-directory.csv`, `banking/bank-directory.properties`, `iban/sepa-countries.json`

**Security Standard**: OWASP ASVS 5.0 Stufe 2, insbesondere V2 (Validierung), V3
(Web-Frontend), V8 (Autorisierung), V14 (Datenschutz), V15 (sichere Programmierung,
Abhängigkeiten) – [asvs-level2.md](asvs-level2.md)

**Testing**: wie 001 bis 006: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test,
Testcontainers, feste Uhr; Vitest, Testing Library, Playwright. Gemeinsame Testfälle für Server
und Formular (research R2).

**Target Platform**: wie 001

**Project Type**: Webanwendung (Backend und Frontend, ein Artefakt)

**Performance Goals**: Prüfung und Anzeige der Bank im Formular unter 200 ms nach dem letzten
Zeichen (SC-002), lokal ohne Anfrage; `GET /api/bank-directory` einmal je Sitzung, rund 60 KB
komprimiert. Verzeichnis beim Start in unter 1 s geladen.

**Constraints**: keine Verbindung nach außen (FR-010); IBAN und Bankleitzahl nie in URLs,
Fehlerantworten oder Logs; Formular und Server urteilen gleich (FR-002).

**Scale/Scope**: rund 40 Länderregeln, rund 3.500 Bankleitzahlen; Erneuerung viermal im Jahr.

Umfang:
- 1 neues Modul mit 2 veröffentlichten Schnittstellen, 1 entfernte Klasse in `mandate`
- 1 neuer Endpunkt (`GET /api/bank-directory`), 1 geänderte Antwort (`Mandate.bankAccount.bank`),
  geänderte Fehlercodes für `bankAccount.iban`
- 2 geänderte Seiten (Mandatsformular, Detailansicht), kein neuer Bildschirm
- 1 Werkzeug zur Erneuerung des Verzeichnisses, 1 Abschnitt im Betriebshandbuch

## Threat Model

**Schützenswert**:
- Bankverbindung der Mitglieder (Vertraulichkeit; besonders: kein Abfluss an Dritte);
- Richtigkeit der Lastschriftdaten (Integrität der Prüfung);
- Vertrauen in die angezeigte Bank (sie dient zum Abgleich mit dem Mitglied).

**Vertrauensgrenzen**:
- Vertrauensperson (Browser) → `/api/mandates/**`, `/api/bank-directory`
- Bundesbank-Datei → Repository (über das Werkzeug und einen Review)
- Webanwendung → Betriebsprotokoll

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-B1 | IBAN oder Bankleitzahl gehen zur Prüfung an Dritte | keine externe Abfrage; Verzeichnis im Programm; CSP `connect-src 'self'` aus 001 | E2E mit Aufzeichnung aller Anfragen (SC-004); `ArchitectureTest`: `banking` ohne HTTP-Client |
| T-B2 | Bankleitzahl landet in URL oder Zugriffsprotokoll | lokale Ermittlung im Formular (R5); kein Endpunkt mit Bankleitzahl als Parameter | `BankDirectoryEndpointIT` (nur ganzes Verzeichnis), E2E (keine Anfrage mit Bankleitzahl) |
| T-B3 | Umgehung der Prüfung durch eigene Anfragen | Server prüft jede Speicherung vollständig mit `IbanRules` (FR-002) | `IbanRulesTest` (gemeinsame Fälle), `MandateIbanIT` |
| T-B4 | Formular und Server weichen voneinander ab (Formular lässt durch, Server weist ab, oder umgekehrt) | eine Ländertabelle, erzeugte Frontend-Regeln mit `check:iban` in CI, gemeinsame Testfälle | `ibanRules.test.ts`, `IbanRulesTest`, CI-Schritt |
| T-B5 | Manipulierte oder fehlerhafte Verzeichnisdatei (Lieferkette) zeigt falsche Bank oder bringt Schadcode | Werkzeug prüft Feldregeln und schreibt SHA-256 der Quelle; Aufnahme nur per PR mit Review; Start schlägt bei Regelverstoß fehl; Ausgabe nur als Text | `BankDirectoryLoaderTest` (bösartige Sätze), `BankDirectoryExtractTest` |
| T-B6 | XSS über Bankname oder Ort | Feldregeln ohne `<`, `>` und Steuerzeichen; React-Textausgabe; CSP | `BankDirectoryLoaderTest`, `BankInfo.test.tsx` |
| T-B7 | Unangemeldete oder andere Rollen lesen das Verzeichnis | `/api/bank-directory` fällt unter die bestehende Regel `/api/**` → nur Vertrauensperson (Daten öffentlich, aber Verweigern als Standard) | `AuthorizationMatrixIT` |
| T-B8 | Veraltetes Verzeichnis zeigt eine nicht mehr gültige Bank | Gültigkeit im Programm, Warnung im Betriebsprotokoll (FR-009), Pflegeablauf im Handbuch | `BankDirectoryExpiryTest` (feste Uhr) |
| T-B9 | IBAN in Fehlerantworten oder Logs | unverändert 001 R10/R11; neue Fehlercodes ohne Werte | `IbanValueLeakIT` (bestehender Leck-Test erweitert) |
| T-B10 | Speicher- oder CPU-Last durch das Verzeichnis | feste Größe, beim Start geladen; Antwort komprimiert und mit `ETag` | – (Messung in `BankDirectoryEndpointIT`: Antwortgröße) |

**Zuordnung Bedrohung → Anforderung**:

| Bedrohung | Anforderungen |
|-----------|---------------|
| T-B1, T-B2 | FR-010, FR-012, SC-004 |
| T-B3, T-B4 | FR-001, FR-002, FR-003, SC-001 |
| T-B5, T-B6 | FR-006, SC-003 |
| T-B7 | FR-012 |
| T-B8 | FR-009 |
| T-B9 | FR-011 |

**Restrisiken**:
- Eine IBAN mit richtiger Prüfziffer kann zu einem falschen Konto derselben Bank gehören. VERA
  erkennt das nicht (Prüfung der Kontonummer und Existenz des Kontos sind Out of Scope); der
  angezeigte Bankname hilft nur bei Verwechslung der Bank.
- Zwischen Gültigkeitsbeginn einer neuen Fassung und dem nächsten Update von VERA kann eine neue
  Bankleitzahl als „unbekannt“ erscheinen. Folge ist nur ein Hinweis, keine Abweisung (FR-007).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model mit Zuordnung; ASVS-Abgleich; kein Datenabfluss; Verweigern als Standard für den neuen Endpunkt; Start schlägt bei fehlerhaftem Verzeichnis fehl | ✅ | ✅ |
| II Eingabeprüfung | Positivliste der Länder und Aufbau je Land an der Modulgrenze von `mandate`; Formular nur Hilfe; Tests mit Negativfällen; Datei der Bundesbank wird als nicht vertrauenswürdige Eingabe geprüft (R4, R9) | ✅ | ✅ |
| III Modulith | neues Modul `banking` ohne eigene Datenbank, nur `shared`; `mandate` nutzt veröffentlichte Typen; Architekturtests ([contracts/modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter wie 001 | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `banking/README.md`; ADR 0013; `mandate/README.md`; `docs/operations/maintenance.md` (Erneuerung), `release-notes.md` | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit einem fehlschlagenden Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit (Regeln, Lader, Werkzeug), Modultest `banking`, Integration (Endpunkt, Mandatsantwort), Sicherheit (Matrix, Lecks), E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine Bibliothek; keine Datenbank; kein Bot für Updates; keine Speicherung von BIC | ✅ | ✅ |
| Quality Standards | CI um `npm run check:iban` ergänzt | ✅ | ✅ |

**Ergebnis**: bestanden. Vor dem Merge ist eine ausdrückliche Sicherheitsprüfung nötig, weil
sich die Eingabeprüfung ändert und ein Endpunkt hinzukommt.

### Neue Abhängigkeiten

Keine. Neue Fremddaten: Auszug der Bankleitzahlendatei der Deutschen Bundesbank (Nutzung nach
research R10 zu belegen, Task T001).

## Project Structure

### Documentation (this feature)

```text
specs/007-iban-pruefung/
├── spec.md
├── plan.md              # diese Datei
├── research.md
├── asvs-level2.md       # Ergänzung zu 001 bis 006
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml     # Ergänzung, wird bei der Umsetzung zusammengeführt
│   ├── ui.md
│   └── modules.md
├── checklists/requirements.md
└── tasks.md
```

### Source Code (repository root)

```text
backend/src/
├── main/java/de/vera/next/
│   ├── banking/                               # neues Modul
│   │   ├── IbanRules.java, IbanViolation.java # veröffentlicht: Prüfung
│   │   ├── BankDirectory.java, Bank.java      # veröffentlicht: Ermittlung
│   │   ├── README.md, package-info.java
│   │   └── internal/
│   │       ├── CountryRule.java, CountryRuleTable.java      # lädt iban/sepa-countries.json
│   │       ├── BankDirectoryLoader.java, LoadedBankDirectory.java
│   │       ├── BankDirectoryExpiryCheck.java  # Warnung bei Ablauf (R9)
│   │       └── web/BankDirectoryController.java
│   ├── mandate/internal/
│   │   ├── validation/MandateInputValidator.java  # nutzt IbanRules; IbanValidator entfällt
│   │   └── web/MandateResponse.java           # bankAccount.bank
│   └── (identity/internal/SecurityConfiguration.java unverändert: `/api/**` verlangt schon
│        die Rolle Vertrauensperson; der Matrixtest sichert das für den neuen Pfad ab)
├── main/resources/
│   ├── iban/sepa-countries.json
│   └── banking/bank-directory.csv, bank-directory.properties
└── test/
    ├── java/de/vera/next/banking/  # IbanRulesTest, BankDirectoryLoaderTest, BankDirectoryExpiryTest,
    │                               # BankDirectoryEndpointIT, BankingModuleTest
    ├── java/de/vera/next/mandate/  # MandateIbanIT
    ├── java/de/vera/next/security/ # AuthorizationMatrixIT erweitert, IbanValueLeakIT
    └── resources/iban/cases.json   # gemeinsame Testfälle

frontend/
├── scripts/generate-iban-rules.mjs
├── src/shared/format/  # iban.ts (checkIban), ibanRules.generated.ts, ibanRules.test.ts
├── src/shared/banking/ # bankDirectoryApi.ts, useBankDirectory.ts, BankInfo.tsx
├── src/features/mandates/  # MandateForm (IbanField), MandateDetailPage, fieldMessages
└── e2e/us27-iban-pruefen.spec.ts, us28-bank-anzeigen.spec.ts

tools/bank-directory/BankDirectoryExtract.java (+ Test)
docs/adr/0013-iban-pruefung-und-bankverzeichnis.md (neu), docs/operations/maintenance.md,
docs/release-notes.md, .github/workflows (Schritt check:iban)
```

**Structure Decision**: Struktur aus 001 bis 006 bleibt. Neu ist das Modul `banking`;
`mandate` gibt seine IBAN-Prüfung an `banking` ab.

## Umsetzungsreihenfolge und Risiken

1. Klärung der Nutzungsbedingungen der Bundesbank-Datei (research R10), Modulgerüst `banking`
   mit Architekturtests.
2. US1: Ländertabelle, `IbanRules`, Umstellung von `mandate`, neue Fehlercodes, erzeugte
   Frontend-Regeln, Feldprüfung und Formatierung im Formular, Hinweis in der Detailansicht.
3. US2: Werkzeug und erster Auszug, Lader mit Ablaufwarnung, Endpunkt, `bankAccount.bank`,
   Anzeige im Formular und in der Detailansicht.
4. Dokumente (ADR 0013, Handbuch, Release-Notizen), E2E, Sicherheitsprüfung.

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Nutzungsbedingungen erlauben Auslieferung nicht | US2 nicht umsetzbar wie geplant | T001 zuerst; bei Nein Jochen fragen, US1 läuft unabhängig |
| Ausländische IBANs bestehender Mandate verletzen neue Länderregeln | Mandat erst nach Korrektur speicherbar | Hinweis in der Detailansicht (R8), Release-Notizen |
| Verzeichnis wird nicht rechtzeitig erneuert | neue Bankleitzahlen „unbekannt“, Warnung im Protokoll | Termine im Handbuch; nur Hinweis, keine Abweisung |
| Aufbau-Regeln einzelner Länder ändern sich im IBAN-Register | Abweisung gültiger IBANs | Tabelle als Datei, Änderung per PR; Register bei jeder Verzeichnis-Erneuerung mitprüfen |

## Complexity Tracking

| Abweichung | Warum nötig | Einfachere Alternative verworfen, weil |
|------------|-------------|----------------------------------------|
| Neues Modul statt Erweiterung von `mandate` | Verzeichnis ist eigene Fachlichkeit mit eigenem Pflegerhythmus | `mandate` würde Bankstammdaten besitzen |
| Erzeugte Regeln im Frontend | Formular und Server müssen gleich urteilen (FR-002) | zwei gepflegte Tabellen driften auseinander |
