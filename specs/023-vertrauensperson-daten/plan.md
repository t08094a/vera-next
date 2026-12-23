# Implementation Plan: Angaben der Vertrauensperson in ihren Einstellungen

**Branch**: `023-vertrauensperson-daten` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md) |
**Issue**: [#74](https://github.com/t08094a/vera-next/issues/74)

**Input**: Feature specification from `/specs/023-vertrauensperson-daten/spec.md`

## Summary

Vertrauenspersonen pflegen unter „Einstellungen“ ihre Angaben: Name und Telefon (Pflicht), dazu
freiwillig Anschrift, Mobil, E-Mail und die Bankverbindung für die Einhebegebühr. Die Angaben
gehören dem neuen Modul `trustedperson`. Sie liegen verschlüsselt mit einem eigenen
Datenschlüssel je Konto (research R1, R2). Jede Änderung steht verschlüsselt im
Änderungsprotokoll, die IBAN nur gekürzt (R3).

Beim Abschluss einer Version zeichnet der Versicherungsschein Name und Telefon und, wenn gefüllt,
eine Zeile mit Mobil und E-Mail. Das gespeicherte PDF hält die Angaben fest (R4). Ohne Name oder
Telefon lehnt der Server das Anlegen von Mandaten und das Abschließen von Versionen für diese
Vertrauensperson mit `TRUSTED_PERSON_INCOMPLETE` ab; nachträgliche Dokumente warten auf die
Angaben (R5). Ein Hinweis steht oben auf jeder Seite (R8).

Administratoren sehen Name und Telefon in der Kontenübersicht (R6). Eine Änderung der
Bankverbindung verlangt eine erneute Anmeldung und erzeugt ein Sicherheitsereignis (R7).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: keine neuen; `DataProtector` (Tink), `IbanRules`, `ChangeLog`,
`RecentReauthentication` vorhanden

**Storage**: neue Sammlung `trusted_person_details` ([data-model.md](data-model.md)) mit
Datenbankrolle der Anwendung ohne Löschen; `change_log` mit neuem `subjectType`
`TRUSTED_PERSON`

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind:

- V8: Zugriff nur auf die eigenen Angaben; der Administrator sieht nur lesend.
- V2: Eingabeprüfung.
- V14: Verschlüsselung gespeicherter Daten.
- V16: Protokoll und Sicherheitsereignis.
- V6/V7: erneute Anmeldung vor Änderungen am Zahlungsziel.

**Testing**:

- **JUnit:**
  - `TrustedPersonDetailsValidationTest`: Grenzwerte, Sonderzeichen, Einschleusung,
    unvollständige Anschrift und Bankverbindung, IBAN.
  - `InsuranceDocumentTest`: Zeile mit Mobil und E-Mail, nur eine Angabe, keine; längste
    Eingaben auf einer Seite.
- **Integration:**
  - `TrustedPersonDetailsIT`: Speichern, Verlauf, `STALE_VERSION`, erneute Anmeldung nur bei der
    Bankverbindung, Ereignis, Verschlüsselung in der Datenbank, keine Werte in Logs.
  - `CreateMandateIT`, `MandateVersionsIT` und `VersionDocumentIT`: Sperre je Vertrauensperson,
    PDF mit Angaben, altes PDF unverändert.
  - `VersionBootstrapIT` (mandate/internal): Warten und Auslösen nach
    `TrustedPersonDetailsCompleted`.
  - `AuthorizationMatrixIT`: drei neue Operationen.
  - `AccountOverviewIT`: Name und Telefon, nichts sonst.
  - Weitere: `DetailsKeyMaintenanceIT`, `DatabaseRoleIT`, `HttpSurfaceIT`, `StoredDataEncryptionIT`,
    `MarkerValueLeakIT`, `TrustedPersonModuleTest`.
- **Vitest:** `SettingsPage`, `Layout` (Hinweis), `MandateCreatePage`, `AccountsPage`.
- **Playwright:** `us42-vertrauensperson-angaben.spec.ts` mit Konto `e2e.95` ohne Angaben.

**Target Platform**: wie 001

**Project Type**: Webanwendung. Betroffen sind:

- das neue Modul `trustedperson`;
- `mandate` (Sperre, Dokument, nachträgliche Dokumente);
- `identity` (Port, Kontenübersicht);
- `audit` (neue Typen);
- `maintenance` (Schlüsselpflege);
- im Frontend `features/settings` (neu), `app`, `features/mandates`, `features/admin`.

**Performance Goals**: Seite „Einstellungen“ und Speichern wie übrige Formulare. Die
Sperrprüfung beim Anlegen und Abschließen entschlüsselt ein kleines Dokument (research R5).

**Constraints**:

- Pflege nur durch die Person selbst.
- Der Administrator sieht nur Name und Telefon.
- Gespeicherte Dokumente bleiben unveränderlich.
- Keine Angaben in Logs.

**Scale/Scope**:

- Endpunkte: 3 neue, 3 geänderte.
- OpenAPI 1.26.0.
- 1 neues Modul, 1 neue Sammlung.
- 2 neue Sicherheitsereignistypen, 2 neue Konfliktcodes, 1 neue Nutzungsgrenze.
- ADR 0023.

Es sind keine NEEDS CLARIFICATION offen. Die Spec ist geklärt (sieben Antworten von Jochen).
Nach `/speckit-analyze`: Sperre auch bei nicht lesbaren Angaben (R5), Verlauf seitenweise und
vollständig (contracts/api.md). Beim Planen wurden FR-005 (Freigaben), FR-008 (nachträgliche Dokumente) und FR-011 (Auskunft)
korrigiert; die Gründe stehen in research R5, R6 und R11 sowie in den Clarifications der Spec.

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-V1 | Vertrauensperson liest oder ändert Angaben einer anderen (IDOR) | keine Konto-ID in der Schnittstelle; Konto immer aus der Sitzung | `TrustedPersonDetailsIT`, `AuthorizationMatrixIT` |
| T-V2 | Administrator oder andere Rolle liest Bankverbindung, Anschrift oder E-Mail | deny-by-default nur `TRUSTED_PERSON`; Port an `identity` liefert nur Name und Telefon | `AccountOverviewIT`, `AuthorizationMatrixIT` |
| T-V3 | Übernommene Sitzung leitet die Einhebegebühr auf eine fremde IBAN um | erneute Anmeldung beim Hinzufügen, Ändern und Entfernen; Sicherheitsereignis; Verlauf für die Person sichtbar | `TrustedPersonDetailsIT` |
| T-V10 | Übernommene Sitzung flutet den Verlauf mit Änderungen | Nutzungsgrenze 60 Speichervorgänge je Stunde, fest | `TrustedPersonDetailsIT` |
| T-V11 | Beschädigte oder falsch verschlüsselte Angaben führen zu falschen Dokumenten | Entschlüsselungsfehler sperren Anzeige, Anlegen und Abschließen (`complete` nur mit lesbarem Inhalt); Sicherheitsereignis | `TrustedPersonDetailsIT`, `CreateMandateIT` |
| T-V4 | Datenbankabzug zeigt Kontaktdaten und IBAN | Verschlüsselung mit eigenem Datenschlüssel; Protokollwerte verschlüsselt, IBAN dort gekürzt | `StoredDataEncryptionIT` (erweitert) |
| T-V5 | Einschleusung über Name oder Anschrift (XSS in Oberfläche, Steuerzeichen im PDF) | Positivliste der Zeichen, keine Zeilenumbrüche; React kodiert Ausgaben; PDF ersetzt nicht darstellbare Zeichen | `TrustedPersonDetailsValidationTest`, `InsuranceDocumentTest` |
| T-V6 | Angaben in technischen Logs oder Fehlermeldungen | keine Werte in Logs, Fehler nur mit Feld und Code; Ereignis ohne IBAN | `TrustedPersonDetailsIT`, `MarkerValueLeakIT` |
| T-V7 | Gleichzeitige Änderungen überschreiben sich | `version` mit `STALE_VERSION` | `TrustedPersonDetailsIT` |
| T-V8 | Spätere Änderung ändert ein unterschriebenes Dokument | PDF wird beim Abschluss gespeichert (021 FR-015) | `VersionDocumentIT` |
| T-V9 | Sperre wird über die Schnittstelle umgangen | serverseitige Prüfung in `MandateService.create` und `VersionDocuments.create` | `CreateMandateIT`, `MandateVersionsIT`, `VersionDocumentIT` |

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-V1 bis T-V11; Zugriff nur auf das eigene Konto; Verschlüsselung | ✅ | ✅ |
| II Eingabeprüfung | `TrustedPersonDetailsValidation` an der Modulgrenze, Positivlisten, Negativtests | ✅ | ✅ |
| III Modulith | neues Modul mit eigener Sammlung; `mandate` nutzt `TrustedPersonContact`; `identity` nutzt nur den eigenen Port; keine Zyklen | ✅ | ✅ |
| IV Lesbarkeit | Dienst, Prüfung, Ablage, Controller getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0023, Modul-README, OpenAPI 1.26.0, Release-Hinweise (Sperre nach dem Einspielen), Sicherheitsinventar, `docs/data-retention.md` | ✅ | ✅ |
| VI Test-First | Prüfung, dann Ablage und Endpunkte, dann Sperre und Dokument, dann UI | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Modul, Komponenten, E2E | ✅ | ✅ |
| VIII Einfachheit | Änderungsprotokoll und Verschlüsselung wiederverwendet; kein Schnappschussfeld neben dem PDF | ✅ | ✅ |

**Ergebnis**: bestanden.

## Project Structure

```text
specs/023-vertrauensperson-daten/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md

backend/src/main/java/de/vera/next/trustedperson/          # neues Modul
├── package-info.java, README.md
├── TrustedPersonContact.java, TrustedPersonLine.java
├── TrustedPersonDetailsCompleted.java, TrustedPersonKeyMaintenance.java
└── internal/
    ├── TrustedPersonDetails.java, TrustedPersonDetailsStore.java
    ├── TrustedPersonDetailsService.java, TrustedPersonDetailsValidation.java
    ├── AccountContacts.java              # setzt identity.AccountContactSource um
    ├── TrustedPersonContactAdapter.java  # setzt TrustedPersonContact für mandate um
    ├── DetailsKeyMaintenance.java
    └── web/TrustedPersonDetailsController.java
backend/src/main/java/de/vera/next/identity/AccountContactSource.java
backend/src/main/java/de/vera/next/identity/internal/administration/   # Name, Telefon
backend/src/main/java/de/vera/next/mandate/internal/
├── MandateService.java, VersionDocuments.java, VersionBootstrap.java
└── document/DocumentInput.java, InsuranceDocument.java
backend/src/main/java/de/vera/next/audit/                  # SecurityEventType, Nutzer von ChangeLogExport
backend/src/main/java/de/vera/next/maintenance/MaintenanceOperations.java
backend/src/localDev/java/de/vera/next/trustedperson/localdev/LocalTrustedPersonSeeder.java
frontend/src/features/settings/  SettingsPage.tsx, settingsApi.ts, TrustedPersonContext.tsx
frontend/src/app/Layout.tsx, Router.tsx
frontend/src/features/mandates/MandateCreatePage.tsx, versionsApi.ts (+ Abschluss)
frontend/src/features/admin/AccountsPage.tsx
frontend/e2e/us42-vertrauensperson-angaben.spec.ts
docs/adr/0023-angaben-der-vertrauensperson.md
```

## Umsetzungsreihenfolge und Risiken

1. Modul `trustedperson`: Prüfung, verschlüsselte Ablage, Dienst mit Verlauf, Endpunkte,
   erneute Anmeldung, Ereignis, Schlüsselpflege.
2. Sperre in `mandate`, Dokument mit Name, Telefon, Mobil und E-Mail, nachträgliche Dokumente.
3. Port und Kontenübersicht in `identity`.
4. Testdaten (Seeder, Testhelfer, `e2e.95`, CI), Frontend, E2E, Doku.

Risiken:

- **Bestehende Tests**: Jede Mandatsanlage in Integrations- und E2E-Tests braucht ab jetzt
  Angaben der Vertrauensperson (R10). Der Testhelfer und der Seeder kommen deshalb vor der Sperre.
- **Platz auf Seite 1**: Eingetreten; der Test mit den längsten Eingaben schlug fehl. Jochen hat
  Option B gewählt: eigene Zeile, engerer Feldblock (Zeilenabstand 1,15, Innenabstand 2 Punkt;
  research R4).
- **Einspielen**: Nach dem Update sind alle Vertrauenspersonen gesperrt, bis sie ihre Angaben
  pflegen. Das steht in den Release-Hinweisen, und der Hinweis oben auf jeder Seite erklärt es.

## Complexity Tracking

Ein neues Modul statt einer Erweiterung von `identity`. Begründet in research R1:
personenbezogene Stammdaten mit eigener Verschlüsselung gehören nicht zu Anmeldung und Zugang,
und `identity` darf keine fachlichen Module nutzen.
