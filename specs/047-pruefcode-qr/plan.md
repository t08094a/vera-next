# Implementation Plan: Prüfcode als QR-Code auf dem Versicherungsschein

**Branch**: `b-/project-thread-rtklxj` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md) |
**Issue**: [#73](https://github.com/t08094a/vera-next/issues/73)

**Input**: Feature specification from `/specs/047-pruefcode-qr/spec.md`

## Summary

Beim Erzeugen eines Versicherungsscheins signiert `mandate` die Eckdaten der Version mit einem Schlüssel aus dem Betrieb und zeichnet den
Verweis auf die Prüfseite als QR-Code auf jede Seite (research R1 bis R5). Die Geschäftsstelle prüft unter `/pruefung`: `mandate`
berechnet die Signatur aus der gespeicherten Version neu, `office` prüft Rolle und Grenzen und protokolliert (R8, R10). Alte Prüfcodes
rechnet `office` mit dem Geheimnis des Altsystems nach (R9). Gespeichert wird nichts.

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: neu `com.google.zxing:core` 3.5.4 (Backend, R5) und `qr` 0.7.2 (Oberfläche, R6)

**Storage**: unverändert ([data-model.md](data-model.md)); neue Einstellungen `VERA_CHECK_CODE_KEY` (Pflicht),
`VERA_CHECK_CODE_PREVIOUS_KEYS` und `VERA_LEGACY_CHECK_SECRET`

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Bremse), V3 (Kamera, Richtlinien des Browsers), V8 (Rechte),
V11 (HMAC, Schlüssel), V13 (Geheimnisse in der Konfiguration), V14 (keine Mandatsdaten in Adressen und Speicher), V16 (Ereignisse)

**Testing**:

- **JUnit**: Bilden und Prüfen des Codes mit festen Sollwerten, jede Veränderung, frühere Schlüssel, Konfiguration; QR-Code jeder Seite
  aus dem gerenderten PDF gelesen, auch schlecht gedruckt; altes Verfahren gegen Werte aus Python; Integration für Endpunkte, Rechte,
  Bremse, Protokoll, gekürzte, eingeschränkte, gelöschte, aufgehobene und gekündigte Mandate; Markerwerte; Kopfzeilen
- **Vitest**: Übernahme aus der Adresse, Erkennen der Prüfdaten, Seite mit allen Texten, Kamera mit Ersatz, Ziel nach der Anmeldung
- **Playwright**: `us67-pruefcode` mit `e2e.148`, `e2e.149` und `e2eadmin.35`: QR-Code aus der Vorschau, Link ohne Anmeldung,
  Handscanner, Kamera mit einem Bild des Ausdrucks, alter Prüfcode; axe, 320 Bildpunkte

**Target Platform**: unverändert; Kamera über HTTPS oder `localhost`

**Project Type**: Webanwendung: Module `mandate`, `office`, `identity`, `shared`, `audit`, `web`; `features/check` (neu), `app`

**Performance Goals**: SC-003: Ergebnis höchstens 2 s nach dem Scannen; Abschluss einer Version bleibt unter den Grenzen aus 021

**Constraints**: Content-Security-Policy unverändert. `NoticeRecorder`, Positionen und Zuständigkeit bleiben unberührt (#90, #75).
OpenAPI 1.49.0, ADR 0042, R-37. Merge vor #90 und #75

**Scale/Scope**: 2 Endpunkte, 1 Seite, 0 Sammlungen; einige Prüfungen am Tag

Keine offenen NEEDS CLARIFICATION.

## Threat Model

Geschützte Werte sind die Verlässlichkeit des Ergebnisses „echt“, die Eckdaten aller Mandate und die beiden Geheimnisse. Angreifer sind,
wer einen Versicherungsschein fälscht oder verändert, wer einen fremden QR-Code unterschiebt und wer ein Konto übernimmt.
Vertrauensgrenzen sind Papier zu Kamera, Browser zu Server und Betrieb zu Anwendung.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-P1 | Gefälschter oder veränderter Schein gilt als echt | HMAC-SHA-256 mit 128 Bit über alle Eckdaten; Neuberechnung aus der gespeicherten Version | `CheckCodesTest`, `CertificateCheckIT.tampered` |
| T-P2 | Schlüssel gelangt in Repository, Log oder Fehlermeldung | nur aus der Umgebung; Mindestlänge; `toString` und Fehler ohne Wert; ohne Schlüssel kein Start | `CheckCodesTest.keys`, `StartupSafetyTest`, gitleaks |
| T-P3 | Echter QR-Code auf einem anderen Schein | Eckdaten mit Aufforderung zum Vergleich | `CheckPage.test.tsx`; Restrisiko, spec.md Assumptions |
| T-P4 | Unbefugter prüft oder liest Eckdaten über den Link | Rolle der Geschäftsstelle und beide Faktoren, in Filterkette und Dienst; ohne Rolle kein Abruf | `AuthorizationMatrixIT`, `CertificateCheckIT.roles`, `us67` |
| T-P5 | Antwort verrät, welche Mandate es gibt | gleiche Antwort für unbekannt, falsch, gelöscht, eingeschränkt | `CertificateCheckIT.sameAnswer` |
| T-P6 | Raten von Codes | 128 Bit, 20 Fehlversuche je 10 Minuten, auch gleichzeitig | `CertificateCheckIT.failuresAreLimited` |
| T-P7 | Prüfdaten in Logs, Adressen, Verlauf oder Browser-Speicher | Fragment, `POST`, sofort aus der Adresse entfernt, nur im Arbeitsspeicher | `checkLink.test.ts`, `MarkerValueLeakIT`, `us67` |
| T-P8 | Fremder QR-Code führt auf eine andere Seite oder schleust Code ein | nur das Ende nach festem Muster zählt, nichts wird geöffnet oder angezeigt | `checkCode.test.ts`, `CameraScanner.test.tsx` |
| T-P9 | Kamera läuft unbemerkt, fremde Seite nutzt sie | Start nur auf Klick, Ende bei Treffer, Abbruch, Verlassen; `camera=(self)`, kein Einbetten; Bilder bleiben im Browser | `CameraScanner.test.tsx`, `WebHardeningIT` |
| T-P10 | Prüfung ohne Nachweis | Ereignis vor der Antwort, sonst 503 | `CertificateCheckIT.noResultWithoutEvent` |
| T-P11 | Alter Prüfcode wird gefälscht | Bremse, Hinweis bei jedem Ergebnis, altes Verfahren genannt | `LegacyCheckIT`, `CheckPage.test.tsx`; Restrisiko R-37 |
| T-P12 | Hohe Anzahl von Positionen lähmt den Server (PBKDF2) | höchstens 10.000 Durchläufe, 300 Prüfungen je 10 Minuten | `LegacyCheckIT.ranges` |
| T-P13 | Schwachstelle in einer neuen Abhängigkeit | ohne eigene Abhängigkeiten, feste Version mit Prüfsumme, OSV-Scan; ZXing kodiert im Betrieb nur eigene Texte | verification-metadata, package-lock, OSV-Scan |
| T-P14 | Schlüsselwechsel entwertet echte Ausdrucke | frühere Schlüssel prüfen weiter; Sicherung getrennt | `CheckCodesTest.previousKeys`, docs/operations |

**Restrisiko**: T-P11 bleibt: Der alte Prüfcode deckt weder Mandatsnummer noch Name und Datum ab, und wer das Altprogramm hat, kann zu jeder
Summe einen gültigen bilden. Neuer Eintrag **R-37** in docs/risk-acceptance.md. T-P3 mindert nur der Vergleich mit dem Ausdruck.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-P1 bis T-P14, bewährte Verfahren, Geheimnisse nur im Betrieb, R-37 | ✅ | ✅ |
| II Eingabeprüfung | Codes nach festem Muster, Zahlen mit Bereich, beides auf dem Server | ✅ | ✅ |
| III Modulith | `mandate` veröffentlicht `CertificateChecks`; keine neue Abhängigkeit zwischen Modulen | ✅ | ✅ |
| IV Lesbarkeit | Bilden, Zeichnen, Prüfen und altes Verfahren in eigenen Klassen | ✅ | ✅ |
| V Dokumentation | ADR 0042, README, Betrieb, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | zwei kleine Abhängigkeiten, begründet in R5 und R6; keine Speicherung | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/047-pruefcode-qr/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── StartupSafetyChecks.java
├── mandate/                         # CertificateChecks, CheckedCertificate
├── mandate/internal/                # CheckCodes (Schlüssel, Bilden, Prüfen), CertificateCheckService, VersionDocuments
├── mandate/internal/document/       # CheckCodeDrawing, InsuranceDocument, DocumentInput, SampleInput
├── office/internal/                 # OfficeChecks, LegacyCheckCodes
├── office/internal/web/             # OfficeCheckController
├── identity/internal/SecurityConfiguration.java
├── shared/UsageKind.java, audit/{SecurityEventType,SecurityEvent}.java
└── web/internal/{MongoUsageLimiter,FrontendRoutes,SecurityHeadersConfiguration}.java
frontend/src/
├── features/check/                  # CheckPage, CheckResult, LegacyCheckForm, CameraScanner, PendingCheckNotice, checkApi, checkCode, checkLink
├── features/auth/LoginPage.tsx
├── main.tsx
└── app/{Layout,Router}.tsx
frontend/e2e/us67-pruefcode.spec.ts
docs/adr/0042-pruefcode-als-qr-code.md, docs/adr/0007-read-access-log.md, docs/release-notes.md, docs/risk-acceptance.md,
docs/operations/{security-inventory,maintenance,backup-restore}.md
```

**Structure Decision**: Was signiert ist, weiß `mandate`; wer prüfen darf und wie oft, weiß `office`.

## Complexity Tracking

Keine Abweichungen.
