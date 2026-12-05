# Implementation Plan: Kontoverwaltung durch Administrator

**Branch**: `003-kontoverwaltung` | **Date**: 2026-12-05 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/003-kontoverwaltung/spec.md`

## Summary

Ein Administrator kann freigeschaltete Konten sperren, entsperren und zurücksetzen. Die Sperre
ist ein eigenes Merkmal neben dem Kontostatus; sie beendet alle Sitzungen und lässt Faktoren und
Mandate unverändert. Zurücksetzen erzeugt einen einmaligen, 24 Stunden gültigen Rücksetzcode
(Format und HMAC-Speicherung wie der Einladungscode) und setzt das Konto auf „Zurücksetzen
ausstehend“: die alten Faktoren bleiben gespeichert, führen aber zu keiner Sitzung. Mit
Benutzerkennung und Code richtet die Person Passwort, Passkey und Ersatzcodes neu ein; erst der
Abschluss ersetzt die alten Faktoren, ein Widerruf stellt sie wieder her. Wer beide richtigen
Faktoren eines gesperrten oder zurückgesetzten Kontos eingibt, erfährt den Grund; alle anderen
erhalten die neutrale Antwort. Der letzte Administrator bleibt über einen Zähler in derselben
Transaktion geschützt. Der Betreiber erhält dieselben Funktionen im Wartungswerkzeug. Umsetzung
im Modul `identity` mit Wiederverwendung von Codes, Wartezeiten, Obergrenze und Kontoanlage aus
002. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert aus 001: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: unverändert aus 001/002 (Spring Boot 4.2.0, Spring Modulith 2.2.0,
spring-security-webauthn 7.2.0, mongodb-spring-session 4.0.0; React 19.3, React Router 8.5,
Vite 8.4); keine neue Abhängigkeit

**Storage**: MongoDB 8.0 (Replica Set); keine neue Sammlung; neue Felder in `accounts`, neue
Werte in `invitations`; Migration `DISABLED` → Sperre

**Security Standard**: OWASP ASVS 5.0 Stufe 2, insbesondere V6 (Wiederherstellung), V7
(Sitzungen), V8 (Autorisierung) – [asvs-level2.md](asvs-level2.md)

**Testing**: wie 001/002: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test,
Testcontainers; Vitest, Testing Library, Playwright

**Target Platform**: wie 001

**Project Type**: Webanwendung (Backend und Frontend, ein Deployable)

**Performance Goals**: jede Verwaltungsaktion unter 1 s Serverzeit; Neueinrichtung durch die
Person unter 10 Minuten (SC-002)

**Constraints**: wie 001/002; Codewert nur einmal in einer Antwort; Vermerk nur bis zum
Entsperren gespeichert; alte Faktoren bis zum Abschluss unverändert (Klärung 1)

**Scale/Scope**: wenige Administratoren, je 10 Rücksetzcodes und Sperren je Administrator und
Tag, höchstens 20 offene Rücksetzcodes je Instanz; 1 neuer
API-Bereich (3 Operationen), 4 neue Admin-Operationen, 1 erweiterte Admin-Operation
(Kontenübersicht), 1 Quittung, 1 Zugangsverlauf; 3 neue Seiten, 2 erweiterte Seiten
(Kontenübersicht, Kontoseite); 3 neue Wartungsbefehle

## Threat Model

**Schützenswert**: Zugang der Vertrauenspersonen (öffnet Mandate mit Bank- und Personendaten);
Rücksetzcodes; Handlungsfähigkeit der Verwaltung (mindestens ein Administrator); Vermerk
(personenbezogen); Integrität der Sicherheitsereignisse.

**Vertrauensgrenzen**: anonymer Browser → Zurücksetzen; Administrator → Verwaltungsendpunkte;
gesperrtes bzw. zurückgesetztes Konto → Anmeldung; Betreiber → Wartungswerkzeug; Übergabeweg
Administrator → Person (außerhalb der Anwendung).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-K1 | Gesperrtes Konto arbeitet über offene Sitzung oder bekanntes Gerät weiter | Status und Sperre je Anfrage aus der Datenbank; aktive Beendigung der Sitzungen, Geräte vergessen (R3) | `AccountLockIT`, Matrixtest |
| T-K2 | Übernommener oder böswilliger Administrator setzt ein Konto zurück und löst den Code selbst ein → Zugriff auf Mandate | erneute Anmeldung, Tagesgrenze, lückenlose Ereignisse, Lesezugriffe protokolliert (001-FR-045), betroffene Person merkt den Verlust; kein Vier-Augen-Prinzip (R16) | Restrisiko R-16 |
| T-K3 | Abgefangener Rücksetzcode | Benutzerkennung zusätzlich, 24 h, einmalig, widerrufbar, neuer Code ersetzt alten; gesperrtes Konto kann nicht einlösen | `ResetIT`, `ResetCodeIT` |
| T-K4 | Raten von Rücksetzcodes | 59 Bit; Wartezeit je Browser; gemeinsame Obergrenze 100 Fehlversuche je Stunde mit Einladungscodes; Plattform-Ratenbegrenzung (R5) | `ResetThrottleIT`, Rechnung SC-003 |
| T-K5 | Aufzählen von Konten über das Zurücksetzen oder die Anmeldung | eine neutrale Antwort; HMAC und Kontosuche immer; Grund der Sperre erst nach beiden Faktoren (R5, R8) | Sicherheitstest |
| T-K6 | Gegenseitiges Sperren oder Zurücksetzen lässt keinen Administrator übrig | Zähler `admins` in derselben Transaktion, Prüfung des Handelnden (R7) | `MutualLockIT` (Nebenläufigkeit) |
| T-K7 | Alte Faktoren nach Zurücksetzen weiter nutzbar | `RESET_PENDING` verweigert jede Sitzung; Abschluss löscht alte Passkeys, ersetzt Hash und Ersatzcodes in einer Transaktion (R3) | `ResetIT.oldFactorsRefused` |
| T-K8 | Vorläufiger Passkey oder vorläufiges Passwort vor Abschluss nutzbar | eigener Faktor `FACTOR_RESET_CODE`; `pendingUntil`-Passkeys nie für Anmeldung; vorläufiger Hash getrennt gespeichert (R6) | `ResetIT.pendingFactorsUnusable` |
| T-K9 | Doppeltes Einlösen desselben Codes | bedingter Übergang `OPEN → USED` in der Abschlusstransaktion (wie 002 T-A6) | Nebenläufigkeitstest |
| T-K10 | Codewert oder Vermerk abgeflossen | HMAC mit getrenntem Schlüssel; nie in Logs, Ereignissen, URLs; Vermerk nur Administratoren, gelöscht beim Entsperren (R10) | Markerwert-Test |
| T-K11 | Rechteausweitung: Verwaltungsendpunkte als Vertrauensperson, Sperre/Status per Eingabe | `/api/admin/**` nur `ADMINISTRATOR`; eigene Eingabetypen ohne `status`/`lock` | Matrixtest, Negativtests |
| T-K12 | Administrator sieht Mandatsangaben über die Kontenübersicht | Antworttyp ohne Mandats- und Faktorfelder; Architekturregel (contracts/modules.md) | Architekturtest |
| T-K13 | Missbrauch durch den Betreiber | nur über protokolliertes Wartungswerkzeug mit eigener Datenbankrolle; Sperre des letzten Administrators nur mit Bestätigung | `MaintenanceIT`, Betriebsbuch |
| T-K14 | CSRF auf Sperre oder Rücksetzcode | CSRF-Token, `SameSite=Strict` wie 001-T8 | Sicherheitstest |
| T-K15 | Ereignis fehlt, Vorgang findet trotzdem statt | `requireInTransaction` für alle ändernden Vorgänge (R13) | `SecurityEventLogIT` mit Fehlerinjektion |

**Zuordnung Bedrohung → Anforderung**:

| Bedrohung | Anforderungen |
|-----------|---------------|
| T-K1 | FR-006, SC-001 |
| T-K2 | FR-001, FR-003, FR-015, FR-016, FR-019, FR-020 |
| T-K3 | FR-010, FR-012 |
| T-K4 | FR-010, FR-012, SC-003 |
| T-K5 | FR-007, FR-011, FR-012 |
| T-K6 | FR-008, SC-005 |
| T-K7 | FR-011, FR-013 |
| T-K8 | FR-013 |
| T-K9 | FR-013 |
| T-K10 | FR-005, FR-010, FR-016, FR-017, FR-021 |
| T-K11 | FR-001, FR-002, FR-015 |
| T-K12 | FR-003, FR-004 |
| T-K13 | FR-014 |
| T-K14 | FR-018 (CSRF-Regeln aus 001) |
| T-K15 | FR-016, SC-006 |

FR-009 und FR-020 sind Bedienanforderungen mit Sicherheitsbezug über T-K1 und T-K2; FR-021
(Datenschutzhinweise) und FR-017 (Aufbewahrung) gehören zu T-K10.

**Restrisiken**: T-K2 (Kontoübernahme durch einen Administrator, Spec FR-019) braucht die
Akzeptanz des Geschäftsführers als R-16 in [docs/risk-acceptance.md](../../docs/risk-acceptance.md), bevor
das Feature produktiv genutzt wird. Die Maßnahmen gegen T-K3 und T-K4 entsprechen R-13 und R-14
aus 002 und werden dort für Rücksetzcodes ergänzt.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model mit Zuordnung; ASVS-Abgleich; Verweigern als Standard; neue Schritte explizit; Ereignisse mit `require`; Restrisiko T-K2 benannt und zur Akzeptanz vorgelegt | ✅ | ✅ |
| II Eingabeprüfung | Schemas für Vermerk, Benutzerkennung, Code, Passwort, Pfad-IDs an der Modulgrenze; Allowlists; unbekannte Felder → 400 ([data-model.md](data-model.md)) | ✅ | ✅ |
| III Modulith | kein neues Modul, keine neue Modulabhängigkeit; `maintenance` nur über veröffentlichte Schnittstelle `AccountAdministration` ([contracts/modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter wie 001 | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `identity/README.md`, Wartungsdoku; ADR 0009; ADR 0003 ergänzt | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit (Zustände, Validierung), Integration (Transaktion, Nebenläufigkeit, Uhr), Sicherheit (Matrix, Drosselung, Aufzählung), E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Sammlung, keine neue Abhängigkeit; Wiederverwendung von Codes, Drosselung, Kontoanlage, Zähler `admins` | ✅ | ✅ |
| Quality Standards | CI unverändert | ✅ | ✅ |

**Ergebnis**: bestanden. Die Änderungen an Authentifizierung (Anmeldung gesperrter Konten,
neuer Faktor `FACTOR_RESET_CODE`) brauchen laut Constitution eine ausdrückliche
Sicherheitsprüfung vor dem Merge. Neue ADR 0009 „Sperren und Zurücksetzen von Konten“; ADR 0003
wird um den Rücksetzweg ergänzt (Startpasswort nur noch für Testdaten).

### Neue Abhängigkeiten

Keine.

## Project Structure

### Documentation (this feature)

```text
specs/003-kontoverwaltung/
├── spec.md
├── plan.md              # diese Datei
├── research.md
├── asvs-level2.md       # Ergänzung zu 001/002
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml     # Ergänzung zu 001/002, wird bei der Umsetzung zusammengeführt
│   ├── ui.md
│   └── modules.md
├── checklists/
└── tasks.md             # erst durch /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/
├── main/java/de/vera/next/
│   ├── shared/              # UsageKind.RESET_CODE_CREATE, UsageKind.ACCOUNT_LOCK
│   ├── audit/               # neue SecurityEventType-Werte
│   ├── identity/
│   │   ├── AccountAdministration.java          # neu: Schnittstelle für das Wartungswerkzeug
│   │   └── internal/
│   │       ├── Account, AccountStatus, LoginStep, LoginSteps, AuthFlow, LoginService,
│   │       │   AccountUserDetails, RoleChanges, AccountRepository, IdentityIndexes   # erweitert
│   │       ├── LockMigration.java              # DISABLED → Sperre
│   │       ├── administration/ # neu: Sperre, Rücksetzcode, Kontenübersicht, Controller
│   │       ├── reset/          # neu: Einlösen, Passwort, Abschluss, Abbruch, Controller
│   │       ├── invitation/     # InvitationKind.RESET, InvitationStatus.REPLACED
│   │       ├── registration/   # Abschluss und Ablaufjob für beide Abläufe
│   │       └── webauthn/       # pendingUntil auch bei RESET_PENDING
│   ├── maintenance/         # Befehle lock, unlock, reset-code
│   └── web/                 # Grenzen RESET_CODE_CREATE, ACCOUNT_LOCK
├── localDev/java/…/identity/localdev/   # feste Rücksetzcodes für E2E
└── test/java/de/vera/next/
    ├── identity/            # AccountLockIT, ResetCodeIT, ResetIT, LockedLoginIT, MutualLockIT, LockMigrationIT
    ├── security/            # AuthorizationMatrixIT erweitert, ResetThrottleIT
    └── architecture/        # Regeln aus contracts/modules.md

frontend/src/
├── app/                     # Routen RESET_*, Hinweis nach Entsperrung
├── features/reset/          # neu: Benutzerkennung + Code, Passwort, Passkey (Wiederverwendung)
├── features/auth/           # Meldungen ACCOUNT_LOCKED, RESET_PENDING
└── features/admin/          # Kontenübersicht mit Sperren, Entsperren, Zurücksetzen
frontend/e2e/                # us14 … us17

docs/adr/0009-…md, docs/adr/0003-…md, docs/risk-acceptance.md (R-16),
docs/operations/maintenance.md, docs/operations/production-readiness.md (P-13 teilweise erfüllt)
```

**Structure Decision**: Struktur aus 001/002 unverändert; neue Fachlogik als interne Pakete in
`identity`, neue Oberfläche als Feature-Ordner `reset` im Frontend.

## Umsetzungsreihenfolge und Risiken

1. **Zuerst Integrationstest** zur Neueinrichtung: Passkey-Registrierung mit Spring Security
   für ein Konto im Status `RESET_PENDING` mit eigenem Faktor `FACTOR_RESET_CODE`, während alte
   Passkeys desselben `webAuthnUserHandle` bestehen; Abschluss ersetzt sie (R6). Ausweichweg:
   neuer `webAuthnUserHandle` beim Abschluss.
2. Grundlagen: Sperre als Merkmal und Migration, Status `RESET_PENDING`, Schritte, Faktor,
   Zugriffsmatrix (Matrixtest zuerst), Ereignistypen, Zählung der Administratoren.
3. US4 Kontenübersicht → US1 Sperren (inkl. Anmeldung gesperrter Konten, gegenseitiges
   Sperren) → US2 Zurücksetzen (Code, Einlösen, Neueinrichtung, Widerruf, Ablauf) → US3
   Entsperren mit Hinweis → Wartungsbefehle.
4. Frontend und E2E je Story; Dokumente (README, ADR 0009, ADR 0003, Wartungsdoku, R-16).

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Spring Security registriert einen zweiten Satz Passkeys für denselben Benutzer anders als angenommen | Abschluss und Aufräumen ändern sich | Integrationstest zuerst (Schritt 1) |
| Anmeldung gesperrter Konten bis zum zweiten Faktor verändert den Anmeldeablauf aus 001 | Regressionen in Anmeldung und Wartezeiten | Bestehende Tests aus 001/002 unverändert grün; neue Tests für beide Pfade (R8) |
| Restrisiko T-K2 nicht akzeptiert | Feature darf nicht produktiv genutzt werden | Vorlage R-16 an den Geschäftsführer vor dem Merge; Alternative Vier-Augen-Prinzip ist in R16 beschrieben |
| Ungenutzter Status `DISABLED` in Daten | Konto würde nach Migration entsperrt | Migration setzt Sperre statt Freischaltung (R2) |
| Text der Datenschutzhinweise für das Zurücksetzen fehlt (FR-021) | Build für Produktion bricht ab | Ergänzung zum Text aus 002 beim Verantwortlichen anfragen (P-16 erweitern) |
| Startpasswort wird nicht mehr für Produktion genutzt | Dokumente aus 001/002 widersprechen | ADR 0003, 002 data-model.md und production-readiness.md im selben Änderungssatz anpassen |

## Complexity Tracking

Keine Abweichungen von der Constitution, die zu begründen wären.
