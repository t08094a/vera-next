# Implementation Plan: Organisation

**Branch**: `006-organisation` | **Date**: 2026-12-09 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/006-organisation/spec.md`

## Summary

Ein Administrator legt die eine Organisation der Instanz über die Oberfläche an und pflegt sie.
Bis dahin sind Einladungscodes gesperrt; die Ersteinrichtung bleibt möglich. Name und Kontakt für
Zugangsfragen erscheinen auf den Seiten ohne Anmeldung, der Kurzname in Kopfzeile und
Fenstertitel. Änderungen verlangen eine erneute Anmeldung, sind gegen gleichzeitige Bearbeitung
geschützt und stehen mit alten und neuen Werten in einem eigenen Verlauf; das Sicherheitsereignis
nennt nur die Felder. Name und Kurzname werden automatisch Kontextwörter für Passwörter.

Umgesetzt wird das als neues Modul `organisation` mit einem Dokument fester ID. `identity`
veröffentlicht zwei Ports (`InvitationPrerequisite`, `ContextWordSource`), die `organisation`
umsetzt; so bleibt der Modulgraph azyklisch. Details: [research.md](research.md).

**Vorbehalt**: Der Umfang der Angaben (Spec FR-005) ist noch nicht entschieden. Der Plan geht
von Name, Kurzname und Kontakt für Zugangsfragen aus (Vorschlag). Ohne Kontakt entfallen nur das
Feld `accessContact` und seine Prüfung.

## Technical Context

**Language/Version**: unverändert: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: unverändert (Spring Boot 4.2.0, Spring Modulith 2.2.0, Spring Data
MongoDB, Tink; React 19.3, React Router 8.5, Vite 8.4); keine neue Abhängigkeit

**Storage**: MongoDB 8.0 (Replica Set). Neue Sammlungen `organisation` (ein Dokument) und
`organisation_history` (TTL 731 Tage). `deploy/mongodb/app-role.js` bekommt die Rechte nach
research R11; keine neue Datenbankrolle.

**Security Standard**: OWASP ASVS 5.0 Stufe 2, insbesondere V1/V2 (Eingabe, Kodierung,
Geschäftslogik), V3 (Web-Frontend), V8 (Autorisierung), V16 (Protokollierung) –
[asvs-level2.md](asvs-level2.md)

**Testing**: wie 001 bis 005: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test,
Testcontainers (mit Rollen), feste Uhr; Vitest, Testing Library, Playwright

**Target Platform**: wie 001

**Project Type**: Webanwendung (Backend und Frontend, ein Artefakt)

**Performance Goals**: `GET /api/organisation` unter 50 ms Serverzeit (ein Dokument per ID,
Ergebnis im Speicher gehalten); Verwaltungsaktionen unter 1 s. Schätzung, ohne eigenen
Leistungstest (Spec nennt keine Leistungsgrenze).

**Constraints**: höchstens eine Organisation, erzwungen durch die feste `_id`; Werte nie in
Sicherheitsereignissen oder Logs; Anlage, Verlauf und Ereignis in einer Transaktion.

**Scale/Scope**: ein Dokument, wenige Änderungen im Jahr.

Umfang:
- 1 neues Modul, 1 veröffentlichte Schnittstelle, 2 neue Ports in `identity`
- 1 öffentlicher und 4 Verwaltungs-Endpunkte, 1 geänderter Endpunkt (Einladungscodes)
- 1 neue Seite, 5 kleine Änderungen an bestehenden Seiten

## Threat Model

**Schützenswert**:
- Vertrauen der Benutzer in Name und Kontakt (Phishing über geänderte Angaben);
- Integrität und Nachvollziehbarkeit der Angaben;
- Verfügbarkeit des Zugangs für neue Vertrauenspersonen (Sperre der Einladungscodes);
- personenbezogene Angaben im Kontakt.

**Vertrauensgrenzen**:
- Internet (ohne Anmeldung) → `GET /api/organisation`
- Administrator → `/api/admin/organisation/**`, `/api/admin/invitations`
- Webanwendung (Rolle `veraApp`) → Datenbank
- Betreiber → Konfiguration (darf die Organisation nicht setzen, FR-017)

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-O1 | Übernommenes Administratorkonto ändert den Kontakt auf eine Adresse des Angreifers (Phishing gesperrter Vertrauenspersonen) | erneute Anmeldung (FR-011); Ereignis und Verlauf (FR-013); „zuletzt geändert“ für alle Administratoren sichtbar; Restrisiko benannt | `OrganisationChangeIT`, `ReauthenticationRequiredIT` |
| T-O2 | Gespeichertes XSS über Name, Kurzname oder Kontakt | Positivliste ohne `<`, `>`; Ausgabe nur als Text in React; `mailto:`/`tel:` nach erneuter Prüfung; CSP aus 001 | `OrganisationInputTest` (bösartige Eingaben), `OrganisationText.test.tsx` |
| T-O3 | Vortäuschen eines anderen Namens mit Richtungssteuer- oder unsichtbaren Zeichen | Ausschluss der Kategorien `Cc`, `Cf`, `Co`, `Cs`; NFC (R5) | `OrganisationInputTest` |
| T-O4 | Vertrauensperson, Rolle Export oder Unangemeldeter ändert die Organisation | `/api/admin/**` nur `ADMINISTRATOR`, Prüfung im Dienst zusätzlich | `AuthorizationMatrixIT` |
| T-O5 | CSRF auf Anlage oder Änderung | CSRF-Token, `SameSite=Strict` wie 001-T8 | Sicherheitstest |
| T-O6 | Öffentlicher Endpunkt verrät mehr als nötig (Benutzerkennungen, Version) | eigene Antwortklasse nur mit Name, Kurzname, Kontakt (R6) | `PublicOrganisationIT` |
| T-O7 | Verlorene Änderung oder zweite Organisation bei gleichzeitiger Bearbeitung | feste `_id`, Versionsbedingung (R3) | `OrganisationConcurrencyIT` |
| T-O8 | Werte gelangen in Sicherheitsereignisse oder Logs | `SecurityEvent` lässt keinen freien Text zu; keine Werte in Log-Ausgaben | `OrganisationValueLeakIT` |
| T-O9 | Einladungscodes trotz fehlender Organisation über die Schnittstelle | Prüfung in `InvitationService` (R8) | `InvitationPrerequisiteIT` |
| T-O10 | Betreiber oder Konfiguration setzt in Produktion eine Organisation | kein Konfigurationsweg; Testorganisation nur im Quellsatz `localDev` (R9) | `StartupSafetyTest`; `bootJar` ohne `localDev` (bestehend) |
| T-O11 | Fehlerhafte oder fehlende Port-Umsetzung hebt die Sperre auf (Rückfall auf Testvorgabe) | Architekturtest prüft die Herkunft der Beans (contracts/modules.md) | `OrganisationModuleTest` |
| T-O12 | Viele Aufrufe des öffentlichen Endpunkts | Ergebnis im Speicher, kein Datenbankzugriff je Aufruf; bestehende Begrenzung am Rand der Plattform | – (Betrieb) |

**Zuordnung Bedrohung → Anforderung**:

| Bedrohung | Anforderungen |
|-----------|---------------|
| T-O1 | FR-011, FR-013 |
| T-O2, T-O3 | FR-006, FR-007, FR-010, SC-004 |
| T-O4, T-O5 | FR-002 |
| T-O6 | FR-009 |
| T-O7 | FR-001, FR-012 |
| T-O8 | FR-013 |
| T-O9 | FR-004, SC-002 |
| T-O10 | FR-017 |
| T-O11 | FR-004, FR-015 |

**Restrisiken**:
- Ein übernommenes Administratorkonto mit beiden Faktoren kann den Kontakt ändern. Die Änderung
  ist sofort öffentlich; andere Administratoren sehen sie nur, wenn sie die Seite öffnen. Eine
  Benachrichtigung gibt es in VERA nicht (kein Mailversand). Vorschlag: als R-19 in
  `docs/risk-acceptance.md` vorlegen, Auflage „Administratoren prüfen die Angaben bei der
  jährlichen Prüfung des Löschbedarfs mit“.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model mit Zuordnung; ASVS-Abgleich; Verweigern als Standard; erneute Anmeldung; Ereignisse für alle Vorgänge; Restrisiko benannt | ✅ | ✅ |
| II Eingabeprüfung | Positivliste je Feld an der Modulgrenze, NFC, unbekannte Felder → 400, Tests mit bösartigen Eingaben ([research R5](research.md)) | ✅ | ✅ |
| III Modulith | neues Modul mit eigenen Sammlungen; Ports in `identity` statt Zyklus; Architekturtests ([contracts/modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter wie 001 | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `organisation/README.md`; ADR 0012 „Organisation als eigenes Modul“; `identity/README.md` (Ports), `production-readiness.md` (P-13 erfüllt), `release-notes.md` | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit einem fehlschlagenden Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit (Prüfung, Kontextwörter), Modultest `organisation` mit gemocktem `identity`, Integration (Transaktion, Version, TTL, Rollen), Sicherheit (Matrix, XSS, Lecks, Sperre), E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Abhängigkeit; ein Dokument statt Tabelle; kein Logo, keine Mehrmandantenfähigkeit; Kontakt nur nach Klärung | ✅ | ✅ |
| Quality Standards | CI unverändert; `DatabaseRoleIT` prüft die neuen Rechte | ✅ | ✅ |

**Ergebnis**: bestanden. Vor dem Merge ist eine ausdrückliche Sicherheitsprüfung nötig, weil
sich Zugriffsregeln (`SecurityConfiguration`), Eingabeprüfung und die Passwortregel ändern.

### Neue Abhängigkeiten

Keine.

## Project Structure

### Documentation (this feature)

```text
specs/006-organisation/
├── spec.md
├── plan.md              # diese Datei
├── research.md
├── asvs-level2.md       # Ergänzung zu 001 bis 005
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml     # Ergänzung, wird bei der Umsetzung zusammengeführt
│   ├── ui.md
│   └── modules.md
├── checklists/
└── tasks.md             # erst durch /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/
├── main/java/de/vera/next/
│   ├── organisation/                          # neues Modul
│   │   ├── OrganisationDirectory.java, PublicOrganisation.java, AccessContact.java   # veröffentlicht
│   │   ├── README.md, package-info.java
│   │   └── internal/
│   │       ├── OrganisationService.java       # Anlage, Änderung, Transaktion mit Verlauf und Ereignis
│   │       ├── OrganisationInput.java, OrganisationValidation.java   # R5
│   │       ├── OrganisationRepository.java, OrganisationDocument.java, HistoryEntry.java
│   │       ├── OrganisationIndexes.java       # TTL organisation_history
│   │       ├── ContextWords.java              # R7, setzt identity.ContextWordSource um
│   │       ├── OrganisationPresence.java      # setzt identity.InvitationPrerequisite um
│   │       └── web/ OrganisationController, AdminOrganisationController
│   ├── identity/
│   │   ├── InvitationPrerequisite.java, ContextWordSource.java   # neu, veröffentlicht
│   │   └── internal/ PasswordPolicy (zusätzliche Wörter), invitation/InvitationService (Sperre),
│   │                 SecurityConfiguration (Pfade)
│   └── audit/SecurityEventType.java           # ORGANISATION_CREATED, ORGANISATION_CHANGED
├── main/resources/organisation/filler-words.txt
├── localDev/java/…/                           # Testorganisation (R9)
└── test/java/de/vera/next/
    ├── organisation/   # OrganisationInputTest, ContextWordsTest, OrganisationServiceIT,
    │                   # OrganisationChangeIT, OrganisationConcurrencyIT, PublicOrganisationIT,
    │                   # OrganisationValueLeakIT, OrganisationModuleTest
    ├── identity/       # InvitationPrerequisiteIT, PasswordPolicyTest erweitert
    ├── security/       # AuthorizationMatrixIT, DatabaseRoleIT erweitert
    └── architecture/   # Regeln aus contracts/modules.md

frontend/src/
├── app/                # Layout: Kopfzeile, Fenstertitel; organisationApi
├── features/admin/     # OrganisationPage (neu), AdminNav, InvitationsPage
├── features/auth/, features/registration/, features/reset/   # Name und Kontakt
└── shared/             # OrganisationText (Ausgabe, mailto/tel)
frontend/e2e/           # us24-organisation-anlegen, us25-organisation-anzeigen, us26-organisation-aendern

deploy/mongodb/app-role.js (neue Sammlungen)
docs/adr/0012-organisation.md (neu), docs/operations/production-readiness.md (P-13 erfüllt),
docs/release-notes.md (Schritt „Organisation anlegen“), docs/risk-acceptance.md (R-19, Vorschlag),
identity/context-words.txt (organisationsbezogene Einträge nach Umsetzung entfernen)
```

**Structure Decision**: Die Struktur aus 001 bis 005 bleibt. Neu ist das Modul `organisation`.
`identity` bekommt nur die zwei Ports und die Anpassung von Einladung und Passwortregel.

## Umsetzungsreihenfolge und Risiken

1. Grundlagen: Ports in `identity` mit Testvorgabe, Ereignistypen, Rechte in `app-role.js`,
   Modulgerüst mit Architekturtests.
2. US1: Prüfung (R5), Anlage mit Transaktion, Sperre der Einladungscodes, Verwaltungsseite,
   Testorganisation in `localDev`.
3. US2: öffentlicher Endpunkt, Layout und Seiten ohne Anmeldung.
4. US3: Änderung mit Version und Verlauf, erneute Anmeldung, Verlaufsansicht.
5. US4: Kontextwörter; danach organisationsbezogene Einträge aus `context-words.txt` entfernen.
6. Dokumente (ADR 0012, Betrieb, Release-Notizen, R-19), E2E, Sicherheitsprüfung.

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Umfang der Angaben (FR-005) noch offen | Feld `accessContact` entfällt oder kommt hinzu | vom Rest unabhängig geschnitten; Entscheidung vor `/speckit-tasks` |
| Bestehende Testumgebungen ohne `local` haben keine Organisation | Einladungen dort gesperrt | Release-Notizen; Anlage dauert unter 3 Minuten (SC-001) |
| Füllwortliste zu kurz oder zu lang | zu viele oder zu wenige abgewiesene Passwörter | Liste als Datei, Änderung ohne Code (R7) |
| Spec FR-013 präzisiert (Werte im Verlauf statt im Ereignis) | Abweichung vom ersten Entwurf | in spec.md eingearbeitet, research R4 |

## Complexity Tracking

| Abweichung | Warum nötig | Einfachere Alternative verworfen, weil |
|------------|-------------|----------------------------------------|
| Neues Modul statt Felder in `identity` | eigene Fachlichkeit mit eigenen Daten (Verfassung III) | `identity` würde Stammdaten besitzen, die mit Konten nichts zu tun haben |
| Zwei Ports in `identity` | azyklischer Modulgraph | Ereignisse mit Datenkopie in `identity` sind aufwendiger und haben Startreihenfolgeprobleme |
