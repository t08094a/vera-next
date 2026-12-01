# Implementation Plan: Mandatsverwaltung für Vertrauenspersonen

**Branch**: `001-mandatsverwaltung` | **Date**: 2026-11-28 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-mandatsverwaltung/spec.md`

## Summary

Vertrauenspersonen melden sich mit Passwort und Passkey an, verwalten ihren Zugang und legen eigene
Versicherungsmandate an, listen, öffnen, bearbeiten und kündigen sie; gekündigte Mandate archiviert das System zum Jahreswechsel, ausgeschlossene sofort; Fehlanlagen sind 20 Tage lang löschbar, widersprochene Mandate innerhalb der Widerspruchsfrist. Umsetzung als Modulith: Spring Boot liefert die API und
die React-Oberfläche aus einem Container-Image; MongoDB speichert die Daten. Fachliche Inhalte
werden in der Anwendung verschlüsselt, jede Änderung wird in derselben Transaktion
protokolliert, und jeder Zugriff ist auf die zuständige Vertrauensperson beschränkt. Details:
[research.md](research.md).

## Technical Context

**Language/Version**: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: Spring Boot 4.2.0 (Web, Security, Data MongoDB, Validation, Actuator),
Spring Modulith 2.2.0, spring-security-webauthn 7.2.0, mongodb-spring-session 4.0.0,
Tink 1.24.0, BouncyCastle 1.87; React 19.3, React Router 8.5, Vite 8.4

**Storage**: MongoDB 8.0 als Replica Set (lokal ein Knoten, online Atlas)

**Security Standard**: OWASP ASVS 5.0 Stufe 2 (FR-048); Abgleich in
[asvs-level2.md](asvs-level2.md)

**Testing**: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test, Testcontainers 2.0.5;
Vitest 5.1, Testing Library, Playwright 1.65

**Target Platform**: Linux-Container (lokal Docker Compose; AWS, Google Cloud oder Azure);
aktuelle Desktop- und Mobilbrowser

**Project Type**: Webanwendung (Backend und Frontend, ein Deployable)

**Performance Goals**: Liste und Mandat in 95 % der Aufrufe unter 2 s bei 1.000 Mandaten je
Vertrauensperson (SC-004)

**Constraints**: sichere Voreinstellungen; keine sensiblen Daten in Logs, URLs, Fehlern;
mehrere Instanzen ohne lokalen Zustand; offline testbar; Anfragen ≤ 64 KB

**Scale/Scope**: eine Organisation je Instanz; höchstens 90.000 Mandate; Annahme bis 200
Vertrauenspersonen und 100 gleichzeitige Nutzer; 9 Seiten, 28 API-Operationen

## Threat Model

**Schützenswert**: Mandatsinhalte inkl. Bankverbindung; Änderungsprotokoll; Zugangsdaten,
Passkey-Registrierungen, Sitzungen; Schlüsselsatz; Zuständigkeit und Mandatsnummern.

**Vertrauensgrenzen**: Browser → Load Balancer → Anwendung → MongoDB; Anwendung →
Passwortprüfdienst; CI → Image → Laufzeit; Betreiber/Administrator → Datenbank und Secrets.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T1 | Erraten, Wiederverwenden oder Abfischen von Zugangsdaten | Passwort (15 Zeichen, Prüfung, Argon2id) plus Passkey, ansteigende Wartezeiten, Ersatzcodes nur einmal | Sicherheitstests |
| T2 | Auskunft über Konten oder böswilliges Aussperren | neutrale Antworten, gleiches Verhalten für unbekannte Kennungen, keine feste Sperre, eigene Wartezeit für bekannte Geräte (R6) | Sicherheitstests |
| T3 | Sitzungsdiebstahl oder -fixierung | `HttpOnly`/`Secure`/`SameSite`-Cookie, neue ID je Schritt, 15 min / 8 h, Statusprüfung je Anfrage, Sitzungsübersicht, 256-Bit-IDs | Sicherheitstests |
| T4 | Zugriff auf fremde Mandate (IDOR) | jede Abfrage filtert nach Zuständigem, Zufalls-ID, identisches 404 | Test je Endpunkt (SC-005) |
| T5 | Umgehen des zweiten Faktors oder der Erstanmeldung | Verweigern als Standard, Faktoren als Berechtigungen | Matrixtest Schritt × Endpunkt |
| T6 | Massenzuweisung (Zuständiger, Nummer, Summen, Status) | eigene Eingabetypen, unbekannte Felder → 400 | Negativtests |
| T7 | Injection, XSS | Schemavalidierung, typisierte Abfragen, React-Escaping, strikte CSP | Negativtests, SAST |
| T8 | CSRF, Clickjacking | CSRF-Token, `SameSite=Strict`, `frame-ancestors 'none'` | Sicherheitstests |
| T9 | Datenabfluss über Logs, Fehler, URLs, Browsercache | R11, `no-store`, kein Browser-Speicher | Markerwert-Test (SC-008), E2E |
| T10 | Zugriff auf Datenbank oder Backups | Feldverschlüsselung, Schlüssel getrennt, TLS, minimale Rechte | Integrationstest |
| T11 | Manipulation oder Löschen von Mandaten und Protokoll | Datenbankrolle ohne `remove`/`update`, Transaktion | Rechtetest |
| T12 | Vertauschen von Chiffretexten | AAD an Typ und Dokument gebunden | Unit-Test |
| T13 | Überlastung (Hashing, große Anfragen, Aussperren) | Größenlimit, begrenzte Parallelität, Seitenlimit, verbindliche Ratenbegrenzung der Plattform (FR-047) | Tests, Betriebsvorgabe |
| T14 | Administrator liest Inhalte | keine Admin-Rolle, keine Admin-Endpunkte (seit 002: Admin-Rolle ohne Mandatszugriff, siehe 002 Plan T-A5) | Matrixtest |
| T15 | Kompromittierte Abhängigkeit oder Pipeline, Geheimnis im Repository | fixierte Versionen mit Prüfsummen, OSV-Scanner, gitleaks, Semgrep | CI |
| T16 | Unsichere Konfiguration in Produktion | sichere Standardwerte, Startabbruch, Testdaten nur im Profil `local` | Starttests |
| T17 | Unbemerktes Auslesen von Mandaten (z. B. übernommenes Konto) | Lesezugriffe protokollieren, ohne Eintrag keine Daten (R15) | Integrationstest (SC-013) |
| T18 | Kompromittierter Schlüssel | Wartungsverfahren zur Neuverschlüsselung (R7, FR-046) | Übung mit Testdaten |
| T19 | Datenverlust | tägliche verschlüsselte Sicherung, erprobte Wiederherstellung (R16) | Wiederherstellungsprobe (SC-014) |
| T20 | Weiterarbeit mit gesperrtem Konto | Statusprüfung je Anfrage (FR-038) | Sicherheitstest |
| T21 | Übernahme des Zugangs über eine offene Sitzung (neuer Passkey, neues Passwort) | erneute Anmeldung mit beiden Faktoren (FR-051), Protokoll | Sicherheitstest |
| T22 | Fremder oder alleiniger Passkey verschafft Zugriff | Passkey nur nach Passwort und nur zum selben Konto (R5) | Integrationstest zuerst |
| T23 | Massenanlage oder Massenabruf durch ein Konto | Mengenbegrenzung (FR-056), Ereignis | Integrationstest |
| T24 | Testfunktionen in Produktion | eigener Quellsatz, Prüfung des Artefakts (FR-059) | Build-Test |
| T25 | Falsches oder manipuliertes Eingangs- oder Wirksamkeitsdatum führt zu verfrühter Archivierung und später Löschung | Grenzen für das Datum, Vertragsende einer Kündigung nur vom Server, Bestätigung, Protokoll (FR-027, FR-063, FR-069) | Stichtagstests (SC-016) |
| T26 | Löschen echter Mandate als „Fehlanlage“ oder durch angeblichen Widerspruch (Umgehen der Aufbewahrung, übernommenes Konto) | nur eigene, nicht gekündigte Mandate, 20 Tage, Aushändigung nur bis 20 Tage nach Anlage und einmal setzbar, Tagesgrenze, Nachfrage mit Folgen (FR-072), Protokoll mit Vorgang, Benutzer, Zeitpunkt und Feldnamen (FR-066 bis FR-068, FR-071); Werte sind danach nicht wiederherstellbar (R-11) | Tests (SC-017, SC-019) |

**Restrisiken**: geführt in [docs/risk-acceptance.md](../../docs/risk-acceptance.md). Noch ist
keines akzeptiert; verantwortlich ist der Geschäftsführer, fällig vor dem Produktivbetrieb.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model oben; Verweigern als Standard; OWASP Top 10 und ASVS 5.0 Stufe 2; Verschlüsselung; sicheres Scheitern; Sicherheitsereignisse | ✅ | ✅ |
| II Eingabeprüfung | serverseitige Schemas an der Modulgrenze, Allowlists, Negativtests (R10) | ✅ | ✅ |
| III Modulith | 6 Module, azyklisch, eigene Daten, automatisierte Prüfung ([modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter erzwungen | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc per CI-Lint; README je Modul; ADRs | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit, Modul, Architektur, Integration, Sicherheit, E2E je Szenario (R13) | ✅ | ✅ |
| VIII Einfachheit | ein Deployable; keine Bibliotheken für Zustand, Formulare oder UI; Abhängigkeiten unten begründet | ✅ | ✅ |
| Quality Standards | CI mit Format, Lint, Typen, Doku, Architektur, Tests, SAST, Abhängigkeits- und Secret-Scan; Leistungstest | ✅ | ✅ |

**Ergebnis**: bestanden für den Entwurf. Die ASVS-Nachweise selbst entstehen mit der Umsetzung
(SC-015); Restrisiken sind noch nicht akzeptiert. Die vollständigen Werte im
Änderungsprotokoll sind in
[ADR 0001](../../docs/adr/0001-change-log-is-a-protected-record.md) als Fachdatenbestand
eingeordnet; Anmeldung und Sicherheitsstufe in
[ADR 0003](../../docs/adr/0003-authentication-and-security-level.md). Anmeldung,
Autorisierung, Kryptografie und Eingabeprüfung brauchen laut Constitution eine ausdrückliche
Sicherheitsprüfung.

Während der Umsetzung entstehen weitere ADRs: Verschlüsselung und Schlüsselwartung (R7),
Konsistenz und Datenbankrechte (R8, R9), Lesezugriffsprotokoll (R15).

### Neue Abhängigkeiten (über Spring Boot, React und Standardwerkzeuge hinaus)

Lizenzen, Pflegestand und bekannte Schwachstellen werden beim Einbinden per Scan bestätigt.

| Abhängigkeit | Zweck | Ohne sie |
|--------------|-------|----------|
| Spring Modulith | Modulgrenzen prüfen | eigene ArchUnit-Regeln |
| mongodb-spring-session | verteilte Sitzungen | eigener Sitzungsspeicher |
| spring-security-webauthn (mit webauthn4j) | Passkeys | eigene WebAuthn-Prüfung |
| Tink | geprüfte Verschlüsselung mit Rotation | eigene Kryptografie |
| BouncyCastle | Argon2id | schwächeres Verfahren |
| openapi-typescript (nur Build) | Typen aus dem Vertrag | doppelte Pflege |

## Project Structure

### Documentation (this feature)

```text
specs/001-mandatsverwaltung/
├── spec.md
├── plan.md              # diese Datei
├── research.md
├── asvs-level2.md       # Abgleich mit ASVS Stufe 2
├── security-review.md   # Bewertung der Sicherheits-Checkliste
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml
│   ├── ui.md
│   └── modules.md
├── checklists/
└── tasks.md             # erst durch /speckit-tasks
```

### Source Code (repository root)

```text
backend/
├── build.gradle.kts
├── settings.gradle.kts
└── src/
    ├── main/java/de/vera/next/
    │   ├── VeraApplication.java
    │   ├── shared/
    │   ├── protection/      # Wurzelpaket = öffentliche API, Rest in internal/
    │   ├── audit/
    │   ├── identity/
    │   ├── mandate/
    │   └── web/
    ├── main/resources/
    ├── localDev/            # Testkonten, lokale Sperrliste; nicht im Produktivartefakt
    └── test/java/de/vera/next/   # je Modul, plus architecture/ und security/

frontend/
├── src/
│   ├── app/                 # Routing, Sitzungszustand
│   ├── features/auth/
│   ├── features/mandates/
│   └── shared/              # API-Client, Formatierung, Feldkomponenten
├── tests/
└── e2e/                     # Playwright, ein Test je Akzeptanzszenario

deploy/mongodb/              # Replica Set, Rollen
docs/adr/
compose.yaml
Dockerfile
.github/workflows/
```

**Structure Decision**: Getrennte Verzeichnisse `backend/` und `frontend/` mit eigenen
Werkzeugketten; das `Dockerfile` fügt beide zu einem Image zusammen. Fachliche Module liegen
als Pakete im Backend.

## Umsetzungsreihenfolge und Risiken

1. Gerüst, CI und lokale Umgebung; `.gitignore` um `node_modules/` und `.gradle/` ergänzen
   (`.env` ist bereits ausgeschlossen).
2. **Zuerst zwei Integrationstests**: mongodb-spring-session mit Spring Boot 4.2 (R3) und
   Passkey als zweiter Faktor mit Spring Security (R5), jeweils mit Ausweichweg.
3. `shared`, `protection`, `audit`, `web`.
4. User Stories US1 bis US6; US6 nutzt die Bausteine aus US1.
5. Härtung, Leistungstest, Wartungswerkzeug (Schlüssel, Sitzungen), Dokumente nach FR-060,
   ASVS-Nachweis.

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Kein Feature legt produktive Konten an, setzt zurück oder entsperrt | **nicht produktiv nutzbar** | eigenes Feature spezifizieren |
| Organisationsanlage ist eigenes Feature | in 001 ohne Datenbezug | keine Vorarbeit in 001 |
| Feature zur Aufbewahrung und Löschung fehlt; Fristen rechtlich unbestätigt | Anwendung kann fällige Daten nicht löschen | Geschäftsführer: Übergangsverfahren vor Produktivbetrieb |
| Fristen für Protokolle und Sicherungen nicht rechtlich bestätigt; Export für die Finanzbehörde fehlt | mögliche Verstöße gegen DSGVO und AO | Geschäftsführer: K1–K4 in [data-retention.md](../../docs/data-retention.md) bestätigen lassen; Export-Feature vor Produktivbetrieb |
| Auswertung der Protokolle und Vorgehen bei Vorfällen fehlen | Angriffe bleiben unbemerkt | Geschäftsführer, vor Produktivbetrieb |
| Passkey-Ablauf mit Spring Security noch nicht erprobt | eigene Endpunkte nötig, API ändert sich | Integrationstest zuerst (R5) |
| Verlust des Schlüsselsatzes | Daten unlesbar | Sicherung im Secret-Dienst dokumentieren |
| Abhängigkeit vom Passwortprüfdienst | Passwortwechsel bei Ausfall nicht möglich | bewusst, sicheres Scheitern |

## Complexity Tracking

Keine Abweichungen von der Constitution, die zu begründen wären.
