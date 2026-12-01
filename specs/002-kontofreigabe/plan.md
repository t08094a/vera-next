# Implementation Plan: Kontofreigabe durch Administrator

**Branch**: `002-kontofreigabe` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/002-kontofreigabe/spec.md`

## Summary

Ein Administrator erzeugt einmal anzeigbare, 7 Tage gültige Einladungscodes. Mit einem Code
legt eine künftige Vertrauensperson ihr Konto selbst an (eigenes Passwort, Passkey,
Ersatzcodes, vom System vergebene Benutzerkennung). Das Konto wartet im Zustand „Freigabe
ausstehend“, bis ein Administrator es freischaltet oder ablehnt; bis dahin sind alle
Mandatsfunktionen gesperrt, die eigene Zugangsverwaltung bleibt möglich. Ein Konto kann
zugleich Administrator und Vertrauensperson sein. Der Erste, der sich mit einem
Einrichtungscode des Betreibers anmeldet, wird Administrator; weitere Administratoren
ernennen Administratoren. Die Rolle Administrator öffnet keine Mandatsinhalte. Nicht zugeordnete Versuche der Kontoanlage und
abgelehnte Konten werden nach einem Monat gelöscht. Umsetzung im
bestehenden Modul `identity` von 001: neue Kontostatus und Anmeldeschritte, Rolle
`ADMINISTRATOR`, Codes nur als HMAC gespeichert, Wartezeiten je Browser plus Obergrenze je
Instanz. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert aus 001: Java 25 (LTS); TypeScript 5.9.3 (`strict`); Node 26 LTS

**Primary Dependencies**: unverändert aus 001 (Spring Boot 4.2.0, Spring Modulith 2.2.0,
spring-security-webauthn 7.2.0, mongodb-spring-session 4.0.0; React 19.3, React Router 8.5,
Vite 8.4); keine neue Abhängigkeit (HMAC über `javax.crypto`)

**Storage**: MongoDB 8.0 (Replica Set); neue Sammlungen `invitations`, `invitation_counter`,
`invitation_attempts`; TTL-Indizes für vorläufige Datensätze

**Security Standard**: OWASP ASVS 5.0 Stufe 2 (wie 001), insbesondere V6 (Authentifizierung,
Registrierung), V8 (Autorisierung), V2 (Geschäftslogik, Missbrauchsgrenzen)

**Testing**: wie 001: JUnit 6, AssertJ, Spring Security Test, Spring Modulith Test,
Testcontainers; Vitest, Testing Library, Playwright

**Target Platform**: wie 001 (Linux-Container; aktuelle Desktop- und Mobilbrowser)

**Project Type**: Webanwendung (Backend und Frontend, ein Deployable)

**Performance Goals**: Code-Erzeugung und Freigabe-Aktion je unter 1 s Serverzeit; Kontoanlage
durch die Person in unter 10 Minuten (SC-002)

**Constraints**: wie 001 (sichere Voreinstellungen, keine sensiblen Daten in Logs und URLs,
mehrere Instanzen ohne lokalen Zustand, Anfragen ≤ 64 KB); Codewert nur einmal in einer
Antwort; Vermerk nur bis zur Entscheidung gespeichert

**Scale/Scope**: höchstens 20 offene Codes, 10 Codes je Administrator und Tag; wenige
Administratoren; 3 neue API-Bereiche (11 Operationen), 7 neue Seiten

## Threat Model

**Schützenswert**: Einladungscodes (Zugang zur Kontoanlage); Freigabeentscheidung (macht ein
Konto arbeitsfähig); Administratorzugang; Integrität der Rollen; Vermerk (personenbezogen);
Verfügbarkeit der Kontoanlage.

**Vertrauensgrenzen**: anonymer Browser → Kontoanlage; angemeldete, nicht freigeschaltete
Vertrauensperson → Anwendung; Administrator → Verwaltungsendpunkte; Betreiber →
Wartungswerkzeug; Übergabeweg Administrator → Person (außerhalb der Anwendung).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-A1 | Massenanlage durch Bots / Raten von Codes | Code Pflicht vor jeder Angabe; 59 Bit; Wartezeit je Browser; ≤ 100 Fehlversuche je Stunde je Instanz; Plattform-Ratenbegrenzung (R5, R6) | Sicherheitstests, SC-001 |
| T-A2 | Abgefangener oder weitergegebener Code | einmalig, 7 Tage, widerrufbar; Freigabe als zweite Schranke mit Rückfrage nach Benutzerkennung; Ablehnung entfernt Zugangsdaten | US1-2, US3-3 |
| T-A3 | Nicht freigeschaltetes Konto greift auf Mandate zu | eigener Anmeldeschritt `AWAITING_APPROVAL`; Status je Anfrage aus der Datenbank; Verweigern als Standard | Matrixtest Schritt × Rolle × Endpunkt, SC-003 |
| T-A4 | Rechteausweitung: Rolle/Status per Eingabe setzen, Admin-Endpunkte als Vertrauensperson | eigene Eingabetypen ohne `roles`/`status`; `/api/admin/**` nur `ADMINISTRATOR`; Rollen je Anfrage aus der Datenbank | Negativtests, Matrixtest |
| T-A5 | Administrator liest Mandatsinhalte oder Zugangsdaten | Admin-Rolle erhält keinen Mandatszugriff (001-FR-015); bei beiden Rollen nur Zuständigkeitsfilter (FR-023); Antworttypen ohne Zugangsdaten; ArchUnit-Regel | Matrixtest mit Konto beider Rollen, Architekturtest |
| T-A15 | Unbefugte Vergabe oder Entzug der Rolle Administrator (offene Sitzung, übernommenes Konto, Aussperren der Verwaltung) | nur Administratoren mit erneuter Anmeldung (5 min), nicht das eigene Konto, letzter Administrator geschützt, Notweg nur über Wartungswerkzeug; Ereignisse `ROLE_GRANTED/REVOKED` (R17) | Sicherheitstest, Matrixtest, Nebenläufigkeitstest |
| T-A6 | Doppelte Verwendung eines Codes durch Wettlauf | bedingter Übergang `OPEN → USED` in einer Transaktion mit Kontoaktivierung | Nebenläufigkeitstest |
| T-A7 | Codewert abgeflossen (Datenbank, Logs, Ereignisse) | nur HMAC mit getrenntem Schlüssel; Wert nie in Logs/Ereignissen; Antwort `no-store` | Markerwert-Test (wie 001-SC-008) |
| T-A8 | Aufzählen von Codes oder Konten über unterschiedliche Fehler | eine neutrale Antwort für alle Gründe; `429` unabhängig von der Gültigkeit | Sicherheitstest |
| T-A9 | Aussperren berechtigter Personen über die Obergrenze | Bremse nur bis Fensterende, betrifft nur die Code-Eingabe, nicht Anmeldungen; Meldung als Sicherheitsereignis | Integrationstest |
| T-A10 | Liegengebliebene vorläufige oder ausstehende Konten | TTL für `REGISTERING` (60 min), automatische Ablehnung nach 30 Tagen | Integrationstest mit Uhr |
| T-A11 | Übernommener Administratorzugang erzeugt und genehmigt eigene Konten | Passkey-Pflicht, Tages- und Bestandsgrenze, lückenlose Ereignisse (SC-005), Auswertung durch den Verantwortlichen; Vier-Augen-Prinzip bewusst nicht (Klärung F3) | Restrisiko, siehe unten |
| T-A12 | Übernahme einer frisch bereitgestellten Instanz („der Erste wird Administrator“) | Ersteinrichtung nur mit Einrichtungscode des Betreibers (24 h, einmal, nicht im Anwendungslog), nur solange kein Administrator existiert, höchstens eine Ersteinrichtung per Transaktion (R3) | Integrationstest, Nebenläufigkeitstest |
| T-A13 | CSRF auf Freigabe/Erzeugung | CSRF-Token, `SameSite=Strict` wie 001-T8 | Sicherheitstest |
| T-A14 | Personenbezogene Daten im Vermerk, in Ereignissen anonymer Versuche und in abgelehnten Konten | Vermerk: Allowlist, 60 Zeichen, nur Administratoren, Löschung nach Entscheidung (R9); anonyme Ereignisse und Reste abgelehnter Konten nach 1 Monat gelöscht (R8, R15); Hinweise nach Art. 13 (R16) | Integrationstest mit Uhr bzw. TTL |

**Zuordnung Bedrohung → Anforderung** (Rückrichtung: jede sicherheitsrelevante FR erscheint
mindestens einmal):

| Bedrohung | Anforderungen |
|-----------|---------------|
| T-A1 | FR-002, FR-008, FR-010, FR-022, SC-001 |
| T-A2 | FR-004, FR-005, FR-015, FR-016, FR-017 |
| T-A3 | FR-014, FR-028, SC-003 |
| T-A4 | FR-001, FR-013, FR-019, FR-023 |
| T-A5 | FR-020, FR-023 |
| T-A6 | FR-012, FR-027 |
| T-A7 | FR-003, FR-021 |
| T-A8 | FR-009 |
| T-A9 | FR-022 |
| T-A10 | FR-012, FR-018 |
| T-A11 | FR-001, FR-007, FR-016, FR-021, SC-005 |
| T-A12 | FR-026, FR-027 |
| T-A13 | FR-028 (CSRF-Regeln aus 001) |
| T-A14 | FR-004, FR-017, FR-024, FR-025 |
| T-A15 | FR-023 |

FR-006, FR-011 und FR-015 sind Bedienanforderungen mit Sicherheitsbezug über T-A2 und T-A5;
der Abgleich mit ASVS steht in [asvs-level2.md](asvs-level2.md).

**Restrisiken**: T-A2, T-A9 und T-A11 hat der Geschäftsführer am 2026-12-01 akzeptiert; sie
stehen als R-13 bis R-15 in [docs/risk-acceptance.md](../../docs/risk-acceptance.md)
(Unterschrift mit Name und Datum dort noch einzutragen).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model oben mit Zuordnung zu den Anforderungen; ASVS-Abgleich ([asvs-level2.md](asvs-level2.md)); Verweigern als Standard; neue Schritte und Rolle explizit; Ereignisse mit `require` (Vorgang unterbleibt ohne Protokoll); Restrisiken benannt | ✅ | ✅ |
| II Eingabeprüfung | Schemas für Code, Vermerk, Passwort, Pfad-IDs an der Modulgrenze; Allowlists; unbekannte Felder → 400; Negativ- und Missbrauchstests ([data-model.md](data-model.md)) | ✅ | ✅ |
| III Modulith | keine neue Modulabhängigkeit; neue Daten gehören `identity`; zusätzliche ArchUnit-Regel ([contracts/modules.md](contracts/modules.md)) | ✅ | ✅ |
| IV Lesbarkeit | Formatter und Linter wie 001 | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `identity/README.md` und 001-modules.md ergänzen; ADR 0008 | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test (Vorgabe für tasks.md) | ✅ | ✅ |
| VII Testschichten | Unit (Codes, Normalisierung, Zustände), Modul, Integration (Transaktion, TTL, Job), Sicherheit (Matrix, Drosselung), E2E je Story | ✅ | ✅ |
| VIII Einfachheit | kein neues Modul, keine neue Abhängigkeit, Wiederverwendung von Erstanmeldung, Drosselung, Passkey- und Ersatzcode-Endpunkten | ✅ | ✅ |
| Quality Standards | CI aus 001 unverändert; Startabbruch ohne `VERA_INVITATION_KEY` | ✅ | ✅ |

**Ergebnis**: bestanden. Änderungen an Authentifizierung und Autorisierung brauchen laut
Constitution eine ausdrückliche Sicherheitsprüfung. 001-T14 („keine Admin-Rolle“) wird durch
T-A4/T-A5 ersetzt; [ADR 0003](../../docs/adr/0003-authentication-and-security-level.md) wird
ergänzt, neue ADR 0008 „Kontoanlage mit Einladungscode und Freigabe“.

### Neue Abhängigkeiten

Keine.

## Project Structure

### Documentation (this feature)

```text
specs/002-kontofreigabe/
├── spec.md
├── plan.md              # diese Datei
├── research.md
├── asvs-level2.md       # Abgleich mit ASVS Stufe 2 (Ergänzung zu 001)
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── openapi.yaml     # Ergänzung zu 001, wird bei der Umsetzung zusammengeführt
│   ├── ui.md
│   └── modules.md
├── checklists/
└── tasks.md             # erst durch /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/
├── main/java/de/vera/next/
│   ├── shared/              # Authorities.ADMINISTRATOR, UsageKind.INVITATION_CREATE
│   ├── audit/               # neue SecurityEventType-Werte
│   ├── identity/
│   │   ├── AccountProvisioning.java, AccountRole.java
│   │   └── internal/
│   │       ├── AccountStatus, LoginStep, LoginSteps, SecurityConfiguration,
│   │       │   LoginStepGuardFilter, AuthFlow           # erweitert
│   │       ├── invitation/   # neu: Codes, Obergrenze, Admin-Controller
│   │       └── registration/ # neu: Kontoanlage, Freigabe, Ablaufjob, Controller
│   ├── maintenance/         # Befehle setup-code, admin grant|revoke
│   └── web/                 # Grenze INVITATION_CREATE
├── localDev/java/…/identity/localdev/   # Admin-Testkonto, feste Codes
└── test/java/de/vera/next/
    ├── identity/            # InvitationIT, RegistrationIT, ApprovalIT, RegistrationExpiryJobIT, …
    ├── security/            # AuthorizationMatrixIT erweitert, InvitationThrottleIT
    └── architecture/        # Admin-Controller ohne Mandatstypen

frontend/src/
├── app/                     # Routing nach Schritt und Rolle
├── features/registration/   # neu: Code, Passwort, Passkey (Wiederverwendung), Wartehinweis
└── features/admin/          # neu: Einladungen, Freigaben
frontend/e2e/                # us8 … us11

docs/adr/0008-…md, docs/risk-acceptance.md, docs/operations/maintenance.md
```

**Structure Decision**: Struktur aus 001 unverändert; neue Fachlogik als interne Pakete in
`identity`, neue Oberflächen als eigene Feature-Ordner im Frontend.

## Umsetzungsreihenfolge und Risiken

1. **Zuerst Integrationstest** zum vorläufigen Datensatz: Passkey-Registrierung mit
   Spring Security für ein Konto im Status `REGISTERING` und TTL-Entfernung samt Passkey (R4);
   Ausweichweg: Zustand nur in der Sitzung mit eigenem Repository.
2. Grundlagen: Status, Schritte, Rolle, Zugriffsmatrix (Matrixtest zuerst), Ereignistypen,
   Startprüfung des HMAC-Schlüssels, Befehl `admin` im Wartungswerkzeug.
3. US1 Codes erzeugen/widerrufen → US2 Kontoanlage inkl. Drosselung → US5 Ersteinrichtung
   (Einrichtungscode, Wartungsbefehl `setup-code`; nutzt den Ablauf aus US2, bis dahin legen
   Tests und Profil `local` Administratoren über `AccountProvisioning` an) → US3
   Freigabe/Ablehnung und Ablaufjob → US4 Wartehinweis → US6 Rollenverwaltung.
4. Frontend und E2E je Story; Dokumente (README, ADR 0008, Wartungsdoku, Restrisiken).

| Risiko / offener Punkt | Folge | Umgang |
|------------------------|-------|--------|
| Passkey-Registrierung vor Kontoabschluss mit Spring Security nicht wie angenommen | Endpunkte und Datenhaltung ändern sich | Integrationstest zuerst (Schritt 1) |
| Sperren, Zurücksetzen und Löschen freigeschalteter Konten fehlen weiterhin | Produktivbetrieb nur eingeschränkt (kein Weg bei Verlust aller Faktoren) | eigenes Feature; bis dahin Wartungsverfahren dokumentieren |
| Nur ein Administrator | Verlust blockiert Kontoanlage | zweiten Administrator über die Verwaltung ernennen (empfohlen); Notweg `admin grant` des Betreibers |
| Instanz wird bereitgestellt, aber nicht zeitnah eingerichtet | Einrichtungscode läuft ab | `setup-code` erneut ausführen; alter Code wird dabei ungültig |
| E2E-Testkonten aus 001 nutzen Startpasswort | Tests bleiben gültig (Startpasswort weiter für Zurücksetzen) | keine Änderung nötig; neue E2E-Tests nutzen feste Codes |
| Restrisiken T-A2, T-A9, T-A11 | erledigt: am 2026-12-01 akzeptiert (R-13 bis R-15) | Unterschrift in docs/risk-acceptance.md (P-05) |
| Freigegebener Text der Datenschutzhinweise (Art. 13) noch nicht im Repository | Build für Produktion bricht ab (R16) | Text am 2026-12-01 freigegeben; in `privacyNotice.md` übernehmen (T040, P-16) |
| Umstellung `role` → `roles` in bestehenden Daten | Konten aus 001 ohne Rollenmenge | Migration beim Start, idempotent, mit Test |

## Complexity Tracking

Keine Abweichungen von der Constitution, die zu begründen wären.
