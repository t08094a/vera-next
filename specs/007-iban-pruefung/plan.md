# Implementation Plan: IBAN prüfen und vervollständigen

**Branch**: `007-iban-pruefung` | **Date**: 2026-12-09 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/007-iban-pruefung/spec.md`

## Summary

Das IBAN-Feld im Mandatsformular prüft schon beim Tippen nach den Regeln des jeweiligen
SEPA-Landes (Länge, Aufbau, Prüfziffer) und zeigt für deutsche IBANs Bankname, Ort und BIC aus
dem Bankleitzahlenverzeichnis der Deutschen Bundesbank. Der Server prüft nach denselben Regeln
und bleibt maßgeblich. Nichts davon verlässt VERA.

Umgesetzt wird das als neues Modul `banking` mit einer Ländertabelle (eine Quelle, aus der die
Regeln des Formulars erzeugt werden) und dem Bankleitzahlenverzeichnis. VERA lädt neue Fassungen
täglich selbst von der Bundesbank-Seite, prüft sie streng und übernimmt sie ab ihrer Gültigkeit;
eine mit VERA ausgelieferte Fassung gilt vorher und wenn der Abruf abgeschaltet ist. Das Formular
lädt das Verzeichnis einmal und ermittelt die Bank lokal; die Detailansicht bekommt die Bank mit
der Antwort des Mandats. Gespeichert wird im Mandat weiterhin nur Kontoinhaber und IBAN.
Details: [research.md](research.md).

Umfang am 2026-12-09 von Jochen entschieden: Prüfung und Anzeige von Bank und BIC, keine
Berechnung aus Kontonummer und Bankleitzahl, kein externer IBAN-Dienst; neue Fassungen des
Verzeichnisses lädt VERA selbst (kein PR, kein Upload).

## Technical Context

**Language/Version**: unverändert: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: unverändert (Spring Boot 4.2.0, Spring Modulith 2.2.0, React 19.3,
Vite 8.4); keine neue Abhängigkeit (Abruf mit `java.net.http.HttpClient` des JDK)

**Storage**: MongoDB 8.0: neue Sammlung `bank_directory_versions` (ein Dokument je Fassung,
höchstens zwei), Rechte nach data-model.md. Ressourcen im Programm:
`banking/blz.txt` (Bundesbank-Datei unverändert), `banking/blz.properties`, `iban/sepa-countries.json`

**Security Standard**: OWASP ASVS 5.0 Stufe 2, insbesondere V2 (Validierung), V3
(Web-Frontend), V8 (Autorisierung), V12 (sichere Kommunikation nach außen), V14
(Datenschutz), V15 (sichere Programmierung, Fremdquellen), V16 (Protokollierung) – [asvs-level2.md](asvs-level2.md)

**Testing**: wie 001 bis 006: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test,
Testcontainers, feste Uhr; Vitest, Testing Library, Playwright. Gemeinsame Testfälle für Server
und Formular (research R2).

**Target Platform**: wie 001

**Project Type**: Webanwendung (Backend und Frontend, ein Artefakt)

**Performance Goals**: Prüfung und Anzeige der Bank im Formular unter 200 ms nach dem letzten
Zeichen (SC-002), lokal ohne Anfrage; `GET /api/bank-directory` einmal je Sitzung, rund 60 KB
komprimiert. Verzeichnis beim Start in unter 1 s geladen.

**Constraints**: einzige Verbindung nach außen ist der Abruf von `https://www.bundesbank.de/`
(FR-010, FR-013); IBAN und Bankleitzahl nie in URLs, Fehlerantworten oder Logs; Formular und
Server urteilen gleich (FR-002); Tests gehen nie ins Internet (lokaler Testserver).

**Scale/Scope**: rund 40 Länderregeln, rund 3.500 Bankleitzahlen; ein Abruf der Seite täglich,
ein Download viermal im Jahr.

Umfang:
- 1 neues Modul mit 2 veröffentlichten Schnittstellen, 1 entfernte Klasse in `mandate`
- 1 neuer Endpunkt (`GET /api/bank-directory`), 1 geänderte Antwort (`Mandate.bank`),
  geänderte Fehlercodes für `bankAccount.iban`
- 2 geänderte Seiten (Mandatsformular, Detailansicht), kein neuer Bildschirm
- 1 geplanter Abruf mit Prüfung und Plausibilität, 1 neue Sammlung, 2 neue Ereignistypen
- 1 Werkzeug für die ausgelieferte Fassung, 1 Abschnitt im Betriebshandbuch, 1 Restrisiko (R-20)

## Threat Model

**Schützenswert**:
- Bankverbindung der Mitglieder (Vertraulichkeit; besonders: kein Abfluss an Dritte);
- Richtigkeit der Lastschriftdaten (Integrität der Prüfung);
- Vertrauen in die angezeigte Bank (sie dient zum Abgleich mit dem Mitglied).

**Vertrauensgrenzen**:
- Vertrauensperson (Browser) → `/api/mandates/**`, `/api/bank-directory`
- Internet (Bundesbank-Seite und -Datei) → Abruf in `banking` (neu, ausgehend)
- Webanwendung (Rolle `veraApp`) → Datenbank
- Webanwendung → Betriebsprotokoll

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-B1 | IBAN oder Bankleitzahl gehen zur Prüfung an Dritte | keine externe Abfrage mit Nutzdaten; der Abruf trägt keine Daten aus VERA; CSP `connect-src 'self'` aus 001 | E2E mit Aufzeichnung aller Anfragen (SC-004); Architekturtest (HTTP-Client nur im Abruf); `BankDirectoryDownloadTest` (Anfrage ohne Cookies, Kennung, Parameter) |
| T-B2 | Bankleitzahl landet in URL oder Zugriffsprotokoll | lokale Ermittlung im Formular (R5); kein Endpunkt mit Bankleitzahl als Parameter | `BankDirectoryEndpointIT` (nur ganzes Verzeichnis), E2E (keine Anfrage mit Bankleitzahl) |
| T-B3 | Umgehung der Prüfung durch eigene Anfragen | Server prüft jede Speicherung vollständig mit `IbanRules` (FR-002) | `IbanRulesTest` (gemeinsame Fälle), `MandateIbanIT` |
| T-B4 | Formular und Server weichen voneinander ab (Formular lässt durch, Server weist ab, oder umgekehrt) | eine Ländertabelle, erzeugte Frontend-Regeln mit `check:iban` in CI, gemeinsame Testfälle | `ibanRules.test.ts`, `IbanRulesTest`, CI-Schritt |
| T-B5 | Manipulierte oder fehlerhafte Datei (kompromittierte Seite, TLS-Angriff, Formatänderung) zeigt falsche Banken oder bringt Schadcode | nur HTTPS zur Bundesbank mit JVM-Vertrauensbasis; Feldregeln; Plausibilität (Zahl, Wegfall ≤ 5 %, Gültigkeit); Ablehnung mit Ereignis; Hinweis an alle Administratoren bei geänderten bekannten Einträgen und Ablehnungen (FR-017); Ausgabe nur als Text; Folge auf Anzeige begrenzt (FR-008); Restrisiko R-20 | `BankDirectoryParserTest` (bösartige Sätze), `BankDirectoryPlausibilityTest`, `BankDirectoryDownloadIT` |
| T-B6 | XSS über Bankname oder Ort | Feldregeln ohne `<`, `>` und Steuerzeichen; React-Textausgabe; CSP | `BankDirectoryLoaderTest`, `BankInfo.test.tsx` |
| T-B7 | Unangemeldete oder andere Rollen lesen das Verzeichnis | `/api/bank-directory` fällt unter die bestehende Regel `/api/**` → nur Vertrauensperson (Daten öffentlich, aber Verweigern als Standard) | `AuthorizationMatrixIT` |
| T-B8 | Veraltetes Verzeichnis zeigt eine nicht mehr gültige Bank | täglicher Abruf (FR-013); Warnung bei Ablauf (FR-009); Ereignis bei Ablehnung | `BankDirectoryExpiryTest`, `BankDirectoryActivationTest` (feste Uhr) |
| T-B9 | IBAN in Fehlerantworten oder Logs | unverändert 001 R10/R11; neue Fehlercodes ohne Werte | `IbanValueLeakIT` (bestehender Leck-Test erweitert) |
| T-B10 | Speicher- oder CPU-Last durch das Verzeichnis | feste Größe; Antwort komprimiert und mit `ETag` | – (Messung in `BankDirectoryEndpointIT`: Antwortgröße) |
| T-B11 | SSRF: Seiteninhalt oder Konfiguration lenkt den Abruf auf interne oder fremde Adressen | festes Präfix `https://www.bundesbank.de/` für Konfiguration und Links; keine Weiterleitungen; Netzwerkregel nur zu diesem Host | `BankDirectoryDownloadTest` (fremde Hosts, `http:`, Weiterleitung, `@`-Tricks, IP-Adressen) |
| T-B12 | Ressourcenerschöpfung durch große oder langsame Antworten | Größen- und Zeitgrenzen, Lesen als Strom, keine ZIP-Verarbeitung (R12) | `BankDirectoryDownloadTest` (zu groß, zu langsam) |
| T-B13 | Doppelte oder widersprüchliche Übernahme bei mehreren Instanzen | `_id` = SHA-256, Einfügen mit fester ID; Fassungen unveränderlich (Rolle ohne `update`) | `BankDirectoryDownloadIT` (zwei gleichzeitige Läufe), `DatabaseRoleIT` |
| T-B14 | Abruf schlägt dauerhaft unbemerkt fehl | Ereignis je Ablehnung, Warnung bei Ablauf | `BankDirectoryExpiryTest` |

**Zuordnung Bedrohung → Anforderung**:

| Bedrohung | Anforderungen |
|-----------|---------------|
| T-B1, T-B2 | FR-010, FR-012, SC-004 |
| T-B3, T-B4 | FR-001, FR-002, FR-003, SC-001 |
| T-B5, T-B6 | FR-006, SC-003 |
| T-B7 | FR-012 |
| T-B8, T-B14 | FR-009, FR-013, FR-015 |
| T-B11, T-B12, T-B13 | FR-013, FR-014, FR-016 |
| T-B9 | FR-011 |

**Restrisiken**:
- Eine IBAN mit richtiger Prüfziffer kann zu einem falschen Konto derselben Bank gehören. VERA
  erkennt das nicht (Prüfung der Kontonummer und Existenz des Kontos sind Out of Scope); der
  angezeigte Bankname hilft nur bei Verwechslung der Bank.
- Die Bundesbank signiert die Datei nicht. Eine plausible, aber gefälschte Fassung (über eine
  kompromittierte Bundesbank-Seite oder TLS) zeigt falsche Bankangaben an; gespeicherte Daten,
  Prüfung und Export sind nicht betroffen. R-20 in `docs/risk-acceptance.md`; abgemildert
  (Jochen, 2026-12-10) durch einen Hinweis an alle Administratoren bei geänderten Angaben
  bekannter Bankleitzahlen und bei Ablehnungen (FR-017).
- Ändert die Bundesbank den Aufbau ihrer Seite, findet der Abruf keine neue Fassung mehr
  (`PAGE_CHANGED`); bis zur Anpassung von VERA gilt die alte Fassung, neue Bankleitzahlen sind
  „unbekannt“ (nur Hinweis, FR-007).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model mit Zuordnung inkl. neuer ausgehender Verbindung; ASVS-Abgleich; kein Datenabfluss; strenge Prüfung der Fremddatei; Verweigern als Standard für den neuen Endpunkt; Start schlägt bei fehlerhafter ausgelieferter Fassung fehl; Restrisiko R-20 benannt | ✅ | ✅ |
| II Eingabeprüfung | Positivliste der Länder und Aufbau je Land an der Modulgrenze von `mandate`; Formular nur Hilfe; Tests mit Negativfällen; Datei der Bundesbank wird als nicht vertrauenswürdige Eingabe geprüft (R4, R9) | ✅ | ✅ |
| III Modulith | neues Modul `banking` mit eigener Sammlung, nutzt `shared` und `audit`; `mandate` nutzt veröffentlichte Typen; HTTP-Client nur im Abruf; Architekturtests ([contracts/modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter wie 001 | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `banking/README.md`; ADR 0013; `mandate/README.md`; `docs/operations/maintenance.md` (Erneuerung), `release-notes.md` | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit einem fehlschlagenden Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit (Regeln, Parser, Plausibilität, Aktivierung), Modultest `banking`, Integration (Abruf gegen lokalen Testserver, Sammlung und Rollen, Endpunkt, Mandatsantwort), Sicherheit (Matrix, Lecks, SSRF), E2E je Story; nie Internet in Tests | ✅ | ✅ |
| VIII Einfachheit | keine Bibliothek (JDK-HttpClient); eine Sammlung mit höchstens zwei Dokumenten; keine Verwaltungsoberfläche für das Verzeichnis; keine Speicherung von BIC | ✅ | ✅ |
| Quality Standards | CI um `npm run check:iban` ergänzt | ✅ | ✅ |

**Ergebnis**: bestanden. Vor dem Merge ist eine ausdrückliche Sicherheitsprüfung nötig, weil
sich die Eingabeprüfung ändert, ein Endpunkt und eine ausgehende Verbindung hinzukommen.

### Neue Abhängigkeiten

Keine. Neue Fremddaten: Bankleitzahlendatei der Deutschen Bundesbank, täglich geprüft und
viermal im Jahr abgerufen (Nutzung nach research R10 zu belegen, Task T001).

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
│   │       ├── BankDirectoryParser.java       # Satzaufbau, Feldregeln (R4)
│   │       ├── BundledBankDirectory.java      # ausgelieferte Fassung
│   │       ├── BankDirectoryVersions.java     # Sammlung bank_directory_versions
│   │       ├── ActiveBankDirectory.java       # Fassung in Gebrauch, stündlich neu bestimmt
│   │       ├── BankDirectoryExpiryCheck.java  # Warnung bei Ablauf (R9)
│   │       ├── download/                      # einziger HTTP-Client (R12)
│   │       │   ├── BundesbankPage.java        # Link und Gültigkeit aus der Seite
│   │       │   ├── BoundedDownload.java       # Präfix, Zeit- und Größengrenzen
│   │       │   ├── Plausibility.java
│   │       │   └── BankDirectoryUpdate.java   # geplanter Lauf 05:30 Uhr
│   │       └── web/BankDirectoryController.java
│   ├── mandate/internal/
│   │   ├── validation/MandateInputValidator.java  # nutzt IbanRules; IbanValidator entfällt
│   │   └── web/MandateResponse.java           # bank
│   ├── audit/SecurityEventType.java           # BANK_DIRECTORY_UPDATED, BANK_DIRECTORY_REJECTED
│   └── (identity/internal/SecurityConfiguration.java unverändert: `/api/**` verlangt schon
│        die Rolle Vertrauensperson; der Matrixtest sichert das für den neuen Pfad ab)
├── main/resources/
│   ├── iban/sepa-countries.json
│   └── banking/blz.txt, blz.properties            # Bundesbank-Datei unverändert
└── test/
    ├── java/de/vera/next/banking/  # IbanRulesTest, BankDirectoryParserTest, BankDirectoryPlausibilityTest,
    │                               # BankDirectoryActivationTest, BankDirectoryExpiryTest,
    │                               # BankDirectoryDownloadTest, BankDirectoryDownloadIT,
    │                               # BankDirectoryEndpointIT, BankingModuleTest
    ├── resources/banking/          # Testseiten und -dateien der Bundesbank (gekürzt), bösartige Varianten
    ├── java/de/vera/next/mandate/  # MandateIbanIT
    ├── java/de/vera/next/security/ # AuthorizationMatrixIT erweitert, IbanValueLeakIT
    └── resources/iban/cases.json   # gemeinsame Testfälle

frontend/
├── scripts/generate-iban-rules.mjs
├── src/shared/format/  # iban.ts (checkIban), ibanRules.generated.ts, ibanRules.test.ts
├── src/shared/banking/ # bankDirectoryApi.ts, useBankDirectory.ts, BankInfo.tsx
├── src/features/mandates/  # MandateForm (IbanField), MandateDetailPage, fieldMessages
└── e2e/us27-iban-pruefen.spec.ts, us28-bank-anzeigen.spec.ts

deploy/mongodb/app-role.js (bank_directory_versions)
docs/adr/0013-iban-pruefung-und-bankverzeichnis.md (neu), docs/operations/maintenance.md,
docs/operations/security-inventory.md (ausgehende Verbindung), docs/risk-acceptance.md (R-20),
docs/release-notes.md (Netzwerkfreigabe, Schalter), frontend/package.json (check:iban in check)
```

**Structure Decision**: Struktur aus 001 bis 006 bleibt. Neu ist das Modul `banking`;
`mandate` gibt seine IBAN-Prüfung an `banking` ab.

## Umsetzungsreihenfolge und Risiken

1. Klärung der Nutzungsbedingungen der Bundesbank-Datei (research R10), Modulgerüst `banking`
   mit Architekturtests.
2. US1: Ländertabelle, `IbanRules`, Umstellung von `mandate`, neue Fehlercodes, erzeugte
   Frontend-Regeln, Feldprüfung und Formatierung im Formular, Hinweis in der Detailansicht.
3. US2: Parser und ausgelieferte Fassung, Fassung in Gebrauch, Endpunkt, `Mandate.bank`,
   Anzeige im Formular und in der Detailansicht.
4. US2 (Fortsetzung): täglicher Abruf mit Präfix, Grenzen, Plausibilität, Sammlung, Ereignissen
   und Schalter; Ablaufwarnung.
5. Dokumente (ADR 0013, Handbuch, Sicherheitsinventar, R-20, Release-Notizen), E2E,
   Sicherheitsprüfung.

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Nutzungsbedingungen erlauben Auslieferung nicht | US2 nicht umsetzbar wie geplant | T001 zuerst; bei Nein Jochen fragen, US1 läuft unabhängig |
| Ausländische IBANs bestehender Mandate verletzen neue Länderregeln | Mandat erst nach Korrektur speicherbar | Hinweis in der Detailansicht (R8), Release-Notizen |
| Bundesbank ändert den Aufbau der Seite oder die Adresse | kein Abruf mehr, Ereignis `PAGE_CHANGED`, später Warnung | Anpassung von VERA per Release; bis dahin alte Fassung, nur Hinweise |
| Produktionsumgebung erlaubt keinen Zugang zu `www.bundesbank.de` | täglich `UNREACHABLE` | Freigabe in den Release-Notizen; sonst Abruf abschalten (FR-016) |
| Nutzungsbedingungen erlauben automatischen Abruf nicht | Abruf nicht zulässig | T001 klärt auch das; bei Nein Jochen fragen |
| Aufbau-Regeln einzelner Länder ändern sich im IBAN-Register | Abweisung gültiger IBANs | Tabelle als Datei, Änderung per Release; Register bei jedem Release mitprüfen |

## Complexity Tracking

| Abweichung | Warum nötig | Einfachere Alternative verworfen, weil |
|------------|-------------|----------------------------------------|
| Neues Modul statt Erweiterung von `mandate` | Verzeichnis ist eigene Fachlichkeit mit eigenem Pflegerhythmus | `mandate` würde Bankstammdaten besitzen |
| Erzeugte Regeln im Frontend | Formular und Server müssen gleich urteilen (FR-002) | zwei gepflegte Tabellen driften auseinander |
| Ausgehende Verbindung zur Bundesbank | Entscheidung Jochen: Erneuerung ohne PR und ohne Menschen (FR-013) | Erneuerung per PR oder Upload von Jochen verworfen |
