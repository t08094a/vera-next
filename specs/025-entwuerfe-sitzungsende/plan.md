# Implementation Plan: Eingaben als Entwurf auf dem Server sichern

**Branch**: `025-entwuerfe-sitzungsende` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md) |
**Issue**: [#64](https://github.com/t08094a/vera-next/issues/64)

**Input**: Feature specification from `/specs/025-entwuerfe-sitzungsende/spec.md`

## Summary

Mandatsformulare sichern ihre Werte etwa 2 Sekunden nach der letzten Eingabe als Entwurf auf dem
Server. Ein gemeinsamer Hook im Frontend steuert das (research R7). Der Server legt je Konto und
Formularziel einen Entwurf in der neuen Sammlung `mandate_drafts` des Moduls `mandate` ab (R1, R4),
verschlüsselt mit einem eigenen Datenschlüssel wie Mandatsinhalte (R2) und geprüft gegen eine
Positivliste je Formular (R3). Nach einem Sitzungsende öffnet VERA bei der nächsten Anmeldung das
Formular des zuletzt gesicherten Entwurfs. Der Server erkennt das Ende daran, dass sich das Konto
nicht abgemeldet hat (R5). Die Seite „Meine Entwürfe“ zeigt und löscht Entwürfe. Beim Fortsetzen
auf geändertem Mandat markiert das Formular abweichende Felder mit dem gespeicherten Wert. Zwei
Minuten vor dem Sitzungsende warnt VERA; vor der harten Grenze sichert es sofort (R6). Entwürfe
werden im selben Vorgang wie Reduzieren, Einschränken und Löschen des Mandats gelöscht (R10).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: keine neuen; `DataProtector` (Tink) für die Verschlüsselung,
React Router (`useBlocker`) für das Verlassen von Formularen

**Storage**: neue Sammlung `mandate_drafts` ([data-model.md](data-model.md)); Konto um
`lastLogoutAt` ergänzt; Sitzungsattribut `vera.login.previousExpired`

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind:

- V3/V7: Sitzungsende, Warnung, keine Daten auf dem Gerät; bestehende `Clear-Site-Data` und
  `no-store`.
- V8: nur eigenes Konto, Mandat nur für die zuständige Vertrauensperson; fremd = nicht vorhanden.
- V2/V5: Positivliste, Längen, Steuerzeichen, Größe und Anzahl.
- V11: Verschlüsselung mit eigenem Datenschlüssel, Kontext gebunden.
- V16: Ereignis ohne Werte; Nutzungsgrenze.

**Testing**:

- **JUnit:**
  - `DraftFormTest`: Positivliste je Formular, Längen, Steuerzeichen, Zeilenumbrüche nur in
    mehrzeiligen Feldern, unbekannte Felder, Pfadschlüssel.
  - `DraftTargetTest`: `targetKey` je Formular und Fälle mit `new`.
  - `DraftStateTest`: abgeleitete Zustände und `mandateChanged`.
- **Integration:**
  - `DraftServiceIT`: Sichern, Ersetzen, ein Entwurf je Ziel, zwei Tabs, `saved`, Löschen, Liste,
    Anzahl, 32 KB, 500 Entwürfe, Nutzungsgrenze, archiviert, eingeschränkt, fremdes Mandat, Objekt
    gelöscht, `mandateChanged`.
  - `DraftAccessIT`: fremdes Konto, Administrator ohne Rolle Vertrauensperson, nicht
    freigeschaltetes Konto, identische `404`, Ereignis `DRAFT_NOT_ACCESSIBLE` ohne Werte.
  - `DraftRetentionIT`: Löschen mit Reduzieren, Einschränken, Löschen und irrtümlichem Löschen in
    derselben Transaktion; archiviert und wieder aktiv.
  - `KeyMaintenanceIT` (erweitert): Entwürfe neu verschlüsselt.
  - `AuthStateIT` bzw. `SessionLifetimeIT` (erweitert): `sessionEndsAt`, `previousSessionExpired`
    nach Ablauf, nach Abmelden `false`.
  - `AuthorizationMatrixIT`, `HttpSurfaceIT`, `MarkerValueLeakIT` (Markerwerte aus Entwürfen),
    `DatabaseRoleIT` (Rechte der drei Rollen), `SecurityEventLogIT`.
- **Vitest:**
  - `useDraft`: Pause, eine Anfrage zugleich, Wiederholung, `flush`, `markSaved`, keine Sicherung
    ohne Änderung.
  - `DraftOffer` und `DraftDifference`.
  - `DraftsPage`.
  - `SessionExpiryWarning`: beide Fälle, Fokus, Ansagen.
  - Abmelden mit Anzahl, Wächter der Einstellungen.
  - Einbau in die vier Formulare.
  - Abgleich der Feldlisten mit dem Backend (`draftFields.json`, R3).
- **Playwright:** `us44-entwuerfe.spec.ts` mit Entwurf nach Sitzungsende, „Meine Entwürfe“,
  Warnung mit `page.clock`, kein Speicher im Browser nach Abmelden.

**Target Platform**: wie 001

**Project Type**: Webanwendung. Betroffen sind:

- `mandate` (Entwürfe, Aufbewahrung, Schlüsselpflege)
- `identity` (`AuthState`, `lastLogoutAt`)
- `audit`, `web` (Ereignis, Nutzungsgrenze)
- im Frontend `features/drafts` (neu), `features/mandates`, `app` (Sitzung, Menü, Abmelden),
  `features/settings` und `features/admin` (Wächter)

**Performance Goals**: Sichern unter 300 ms (p95) bei 32 KB; die Eingabe blockiert nie
(SC-007), Liste mit 500 Entwürfen unter 1 s.

**Constraints**:

- Nichts auf dem Endgerät (FR-015).
- Feste Grenzen: 32 KB, 500, 1.200 je Stunde (FR-010).
- Keine Änderung am Mandat durch Entwürfe (FR-017).

**Scale/Scope**:

- 6 neue Endpunkte, 2 geänderte Antworten bzw. Abläufe; OpenAPI 1.28.0.
- 1 Sammlung, 1 Ereignistyp, 1 Nutzungsgrenze, 1 Kontofeld.
- 4 Formulare umgebaut, 1 neue Seite, 2 neue Dialoge.
- ADR 0025.

Keine offenen NEEDS CLARIFICATION. Die Spec ist geklärt (fünf Antworten von Jochen). Beim Planen
korrigiert und in der Spec vermerkt:

- Konten lassen sich heute nicht löschen. FR-012 gilt erst für das Feature, das das Löschen
  einführt.
- Sicherungen enthalten Entwürfe wie Mandate, bis sie ablaufen (R20).
- Das Sitzungsende erkennt der Server am fehlenden Abmelden (R5).

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-D1 | Ein anderes Konto liest oder überschreibt einen Entwurf (Rate von IDs, Administrator) | Jede Abfrage filtert nach `accountId` der Sitzung; nur Rolle Vertrauensperson; fremd = `404` wie nicht vorhanden; Ereignis | `DraftAccessIT` |
| T-D2 | Entwurf zu einem fremden oder eingeschränkten Mandat (Mandatsdaten erraten, fremdes Objekt) | Mandat über das lesende Repository mit Zuständigkeitsfilter; Objekt muss zum Mandat gehören; bei jeder Sicherung | `DraftServiceIT` |
| T-D3 | Formularwerte bleiben auf dem Gerät (geteilter PC) | kein Web Storage, keine IndexedDB; `no-store`; `Clear-Site-Data` beim Abmelden; Warnung und Wechsel zur Anmeldung leeren den Zustand | Vitest, `us44` (Speicher leer) |
| T-D4 | Entwürfe unterlaufen Löschfristen | Löschen in derselben Transaktion wie Reduzieren, Einschränken, Löschen; Archiv nur verwerfen | `DraftRetentionIT` |
| T-D5 | Klartext in Datenbank, Log, Ereignis | Verschlüsselung mit eigenem Datenschlüssel, Kontext gebunden; Werte nie in Fehlern | `MarkerValueLeakIT` |
| T-D6 | Speicher erschöpfen oder Server überlasten | 32 KB je Entwurf, 500 je Konto, 1.200 Sicherungen je Stunde; bestehende Größengrenze für JSON | `DraftServiceIT` |
| T-D7 | Einschleusen über Entwurfswerte (Markup, Steuerzeichen) | Positivliste, Längen, Steuerzeichen verboten; Ausgabe nur als Text (React) | `DraftFormTest`, Vitest |
| T-D8 | Offene Weiterleitung über die Rückkehr ins Formular | Ziel nur aus dem Entwurf auf dem Server; in der Adresse nur `grund=abgelaufen` und `entwurf=<uuid>` des eigenen Kontos | Vitest, `us44` |
| T-D9 | Entwurf verdrängt gespeicherte Werte unbemerkt | Hinweis und Markierung abweichender Felder; Speichern mit `STALE_VERSION` unverändert | `DraftOffer`-Test, `us44` |
| T-D10 | Schlüssel kompromittiert | Schlüsselpflege verschlüsselt Entwürfe neu | `KeyMaintenanceIT` |

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-D1 bis T-D10; Verschlüsselung wie Mandate; nichts auf dem Gerät | ✅ | ✅ |
| II Eingabeprüfung | Positivliste je Formular mit Längen und Zeichen; Größe, Anzahl, Rate; fachliche Prüfung beim Speichern unverändert | ✅ | ✅ |
| III Modulith | Entwürfe in `mandate` (R1); `identity` liefert nur `AuthState`; keine neuen Modulabhängigkeiten | ✅ | ✅ |
| IV Lesbarkeit | Bausteine `DraftForm`, `DraftStore`, `DraftService`, Hook `useDraft`, Komponenten `DraftOffer` und `SessionExpiryWarning` | ✅ | ✅ |
| V Dokumentation | ADR 0025, OpenAPI 1.28.0, README `mandate` und `identity`, Sicherheitsinventar, Aufbewahrung (`docs/data-retention.md`), Release-Hinweise, Rollenskripte | ✅ | ✅ |
| VI Test-First | Positivliste und Zugriff zuerst, dann Aufbewahrung, dann Hook und Formulare, dann E2E | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E | ✅ | ✅ |
| VIII Einfachheit | keine neue Abhängigkeit; abgeleitete Zustände statt zusätzlicher Schreibvorgänge; kein Port für noch nicht vorhandenes Löschen von Konten | ✅ | ✅ |

**Ergebnis**: bestanden.

## Project Structure

```text
specs/025-entwuerfe-sitzungsende/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md

backend/src/main/java/de/vera/next/mandate/internal/draft/
├── DraftForm.java            # Formulare, Positivliste, Höchstlängen
├── DraftTarget.java          # Formularziel, targetKey
├── DraftDocument.java, DraftStore.java    # Sammlung mandate_drafts, Indizes
├── DraftProtection.java      # eigener Datenschlüssel, Kontext
├── DraftService.java         # Sichern, Lesen, Liste, saved, Löschen, Zustände
└── web/DraftController.java
backend/src/main/java/de/vera/next/mandate/internal/MandateRetentionService.java   # removeAllOf
backend/src/main/java/de/vera/next/mandate/internal/MandateService.java            # deleteErroneous
backend/src/main/java/de/vera/next/mandate/internal/KeyMaintenance.java            # Entwürfe
backend/src/main/java/de/vera/next/identity/internal/{AuthFlow,LoginSession,Account…}.java
deploy/mongodb/{app,retention,maintenance}-role.js
frontend/src/features/drafts/
├── useDraft.ts, draftsApi.ts, draftFields.ts
├── DraftOffer.tsx, DraftDifference.tsx, DraftStatus.tsx
└── DraftsPage.tsx
frontend/src/app/{SessionContext.tsx, SessionExpiryWarning.tsx, Router.tsx, Menü, Abmelden}
frontend/src/shared/useUnsavedChanges.ts
frontend/src/features/mandates/{MandateForm,BuildingForm,PositionForm,PositionGroupForm,PositionsSection,MandateCreatePage,MandateEditPage}.tsx
frontend/e2e/us44-entwuerfe.spec.ts
docs/adr/0025-entwuerfe-auf-dem-server.md
```

## Umsetzungsreihenfolge und Risiken

1. **Backend, Grundlage:** `DraftForm` mit Positivliste und Tests; Sammlung, Rollen, Verschlüsselung;
   `DraftService` mit Zugriff und Grenzen; Controller; Ereignis und Nutzungsgrenze; OpenAPI.
2. **Backend, Anschlüsse:** Aufbewahrung und irrtümliches Löschen; Schlüsselpflege; `AuthState`
   mit `sessionEndsAt` und `previousSessionExpired`; `lastLogoutAt`.
3. **Frontend, Bausteine:** `draftsApi`, `useDraft`, `DraftStatus`, `DraftOffer`, `DraftDifference`;
   Einbau in die vier Formulare samt Fortsetzen über `?entwurf=`.
4. **Frontend, Seiten und Abläufe:** „Meine Entwürfe“, Hinweis und Rückkehr nach der Anmeldung,
   Warnung, Abmelden, Wächter der Einstellungen.
5. **Abschluss:** E2E, Doku, ADR.

Risiken:

- **PositionForm ist groß (rund 1.300 Zeilen, viele Felder):** Abbildung auf flache Werte und
  zurück fehleranfällig. Gegenmaßnahme: eine Abbildung je Formular mit Rundlauf-Test (Werte →
  Entwurf → Werte gleich), Feldliste gemeinsam mit dem Backend geprüft.
- **Zeitgeber in Tests:** Pause, Wiederholung und Warnung hängen an Zeit; Vitest mit gefälschter
  Uhr, Playwright mit `page.clock`.
- **Zwei Tabs und gleichzeitige Sicherungen:** „Zuletzt gewinnt“ ist gewollt; der eindeutige
  Index verhindert Doppel. Ein gleichzeitiges Anlegen wird mit Wiederholung bei Schlüsselkonflikt
  aufgelöst.
- **Rückkehr nach der Anmeldung bei parallelen Sitzungen:** siehe research R5, Grenzen.

## Complexity Tracking

Keine Abweichungen von der Constitution.
