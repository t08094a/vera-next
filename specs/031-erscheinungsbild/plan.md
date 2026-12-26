# Implementation Plan: Ansprechendes, einheitliches Erscheinungsbild

**Branch**: `031-erscheinungsbild` | **Date**: 2026-12-26 | **Spec**: [spec.md](spec.md) |
**Issue**: [#146](https://github.com/t08094a/vera-next/issues/146)

**Input**: Feature specification from `/specs/031-erscheinungsbild/spec.md`

## Summary

Tailwind CSS v4 erzeugt beim Bauen eine CSS-Datei, die VERA selbst ausliefert (research R1). Alle neuen Regeln gelten
nur am Bildschirm; der Druck bleibt dadurch unberührt (R2). Farben, Schrift und Abstände stehen als Tokens an einer
Stelle, die mitgelieferte Farbpalette ist abgeschaltet (R3). Ansehnliche Vorgaben für alle HTML-Elemente machen schon
nach dem ersten Teil jede Seite lesbar; die Bausteine sind Klassen, meist unter den heutigen Namen (R4). Neues
Verhalten gibt es nur bei Rückfragen (`inert`, R5) und bei den drei Formularen neben dem Mandat (Sperre über
`fieldset`, R6).

## Technical Context

**Language/Version**: unverändert: TypeScript 5.9 mit React 19, Vite 8; Backend unverändert

**Primary Dependencies**: neu, nur zur Entwicklung: `tailwindcss` und `@tailwindcss/vite` 4.3.5 (MIT),
`@axe-core/playwright` 4.14.1 (MPL-2.0, nur Tests). Begründung in R1 und R9

**Storage**: keine

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt ist V3 (Web-Frontend, CSP): bleibt unverändert. V2, V6 bis V8
und V16 sind nicht berührt: keine neue Eingabe, kein Endpunkt, keine neue Ausgabe von Mandatsdaten.

**Testing**:

- **`check:styles`** (neu, in `npm run check`): Regeln nur am Bildschirm, Farbwerte nur als Token, Kontraste, keine
  fremden Adressen.
- **Vitest:** `Modal`, `SidePanel`, `LockedArea`, `LockableLink`, `useReturnFocus`, `ActionMark`, `StatusBadge`,
  Kopfzeile und Verwaltung (`aria-current`), Mandatsliste (zwei Links). Vorhandene Tests behalten ihre Erwartungen
  an Texte und Abläufe (SC-004).
- **Playwright:** `us49` (Schritt 1), `us50` (Schritt 2), `us51` (Schritt 3), je mit Barrieren, drei Breiten, CSP,
  fremden Anfragen und Bildschirmfotos; alle vorhandenen Dateien laufen weiter.
- **Von Hand:** Vergleich der Ausdrucke, Screenreader-Stichprobe, Freigabe durch Jochen (SC-007).

**Target Platform**: aktuelle Desktop- und Mobilbrowser; Untergrenze Chrome 111, Safari 16.4, Firefox 128 (R1)

**Project Type**: Webanwendung, nur Oberfläche

**Performance Goals**: kein eigenes Ziel in der Spec; die CSS-Datei wird einmal geladen und liegt danach im
Zwischenspeicher (`immutable`)

**Constraints**: CSP `style-src 'self'`, keine Inline-Styles; Ausdrucke unverändert (FR-017); Texte und Abläufe
unverändert (FR-004)

**Scale/Scope**: 31 Seiten, rund 20 Dialoge, 154 Schaltflächen, 88 Eingabefelder, 20 Tabellen; 0 Endpunkte

Keine offenen NEEDS CLARIFICATION.

## Threat Model

Geschützte Werte sind die angezeigten Mandatsdaten, die Entscheidungen der Benutzer und die Lieferkette des Baus.
Eine neue Vertrauensgrenze entsteht nicht.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-G1 | Gelockerte CSP öffnet Einschleusen von Gestaltung oder Skript | CSP unverändert, eine gebaute Datei, keine `style`-Attribute | `WebHardeningIT`, `check:styles`, E2E (0 Verstöße) |
| T-G2 | Abfluss über Schriften, Bilder oder CSS von fremden Servern | nur eigene Dateien, Systemschrift | `check:styles`, E2E (0 fremde Anfragen) |
| T-G3 | Manipuliertes Paket in der Lieferkette | feste Versionen und Prüfsummen, keine Installationsskripte, Mindestalter bei der Installation (7 Tage) und bei Dependabot (R1), OSV-Scanner | CI; Mindestalter von Hand |
| T-G4 | Endgültige Aktion versehentlich ausgelöst | Liste in FR-012, abgesetzte Schaltfläche, „Abbrechen“ mit erstem Fokus, Eingabetaste bricht ab, Klick daneben wirkungslos | Vitest, `us50`, `us51` |
| T-G5 | Gesperrte Seite hinter Formular oder Rückfrage doch bedienbar, dadurch Änderung an veraltetem Stand | `inert` bzw. `fieldset disabled`; maßgeblich bleibt die Versionsprüfung am Server (FR-024) | Vitest, `us50`, vorhandene Tests zum Versionskonflikt |
| T-G6 | Versehentliches Öffnen erzeugt falsche Lesezugriffe | nur Links reagieren, Mindesthöhe bei Touch | `us49` |
| T-G7 | Sitzungswarnung verdeckt oder gesperrt, dadurch Verlust von Eingaben | oberste Ebene, von der Sperre ausgenommen | Vitest, `us50` |
| T-G8 | Echte Daten in Klassennamen, Bildschirmfotos, Beispielen oder Vergleichsausdrucken im öffentlichen Repository | Klassen nur aus festen Werten (FR-018); überall nur erfundene Daten, kein echtes Logo (FR-005) | Review, E2E-Testdaten |
| T-G9 | Sperre verhindert das Abmelden oder den Wechsel zur Anmeldung, Mandatsdaten bleiben sichtbar | „Abmelden“ von der Sperre ausgenommen, volle Navigation zur Anmeldung (FR-020, FR-025) | Vitest, `us50` |
| T-G10 | Sperre bleibt nach einem Fehler bestehen | Sperre endet mit dem Dialog oder Formular (FR-024) | Vitest |

**Restrisiken**: keine neuen.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-G1 bis T-G10; CSP unverändert | ✅ | ✅ |
| II Eingabeprüfung | keine neue Eingabe; Prüfungen unverändert | ✅ | ✅ |
| III Modulith | Backend unverändert; gemeinsame Teile in `shared/ui`, nicht zwischen Bereichen | ✅ | ✅ |
| IV Lesbarkeit | Tokens, Elemente, Bausteine und Seiten getrennt; Sperre und Fokus als eigene Einheiten | ✅ | ✅ |
| V Dokumentation | ADR 0030, `frontend/design.md`, Verweis in `CLAUDE.md`, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Teil zuerst Prüfungen und Tests, dann Gestaltung; Ausdrucke vor der ersten Änderung gesichert | ✅ | ✅ |
| VII Testschichten | Bauprüfung, Unit, Komponenten, E2E; jede User Story hat ein E2E-Szenario | ✅ | ✅ |
| VIII Einfachheit | Komponenten nur mit Verhalten; drei Abhängigkeiten begründet | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/031-erscheinungsbild/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── contracts/ui.md
└── checklists/requirements.md, checklists/security.md

frontend/
├── design.md                       # Tokens und Bausteine mit Zweck und Verwendung (FR-005)
├── package.json, package-lock.json, vite.config.ts
├── scripts/check-styles.mjs        # Prüfung des gebauten CSS, mit check-styles.test.mjs
└── src/
    ├── main.tsx                    # bindet app.css vor print.css ein
    ├── print.css                   # Druck; ergänzt um LockedArea und den Link am Namen
    ├── styles/
    │   ├── app.css                 # Tokens und Einbindung nur für den Bildschirm
    │   ├── base.css                # Vorgaben für HTML-Elemente
    │   └── components.css          # Bausteine
    ├── shared/ui/
    │   ├── Modal.tsx, SidePanel.tsx
    │   ├── PageLock.tsx            # PageLockContext, LockedArea, LockableLink
    │   ├── useReturnFocus.ts
    │   └── StatusBadge.tsx, ActionMark.tsx
    ├── app/                        # Layout, LogoutConfirmation, SessionExpiryWarning
    └── features/                   # Seiten je Schritt laut contracts/ui.md
frontend/e2e/us49-…, us50-…, us51-erscheinungsbild-….spec.ts, support/appearance.ts
frontend/e2e/ausdrucke.spec.ts      # erzeugt die PDFs für den Vergleich, nur mit E2E_PRINTS
.github/workflows/ci.yml            # E2E-Konten ab e2e.110
.github/dependabot.yml              # Gruppe für Tailwind
docs/adr/0030-erscheinungsbild-mit-tailwind.md, docs/release-notes.md, CLAUDE.md
```

**Structure Decision**: Gestaltung liegt zentral in `src/styles`, Verhalten in `src/shared/ui`. Die Bereiche unter
`features` behalten ihre Dateien und bekommen nur Klassen für Anordnung und die gemeinsamen Komponenten.

## Umsetzungsreihenfolge und Risiken

Jeder Teil ist ein eigener Pull Request und lässt `main` auslieferbar. Nach den Teilen 3, 6 und 8 gibt Jochen den
Schritt frei (SC-007).

1. **Schritt 1, Teil A – Grundlage:** Ausdrucke sichern, Pakete, Tokens, `base.css`, `components.css`,
   `check:styles`, `Modal`, `useReturnFocus`, `ActionMark` (weil `visually-hidden` seinen Text ausblendet, FR-014),
   ADR 0030, `design.md`, Release-Hinweise.
2. **Schritt 1, Teil B – Kopfzeile und Anmeldung:** Kopfzeile, die 11 Seiten rund um die Anmeldung, Abmelden,
   Sitzungswarnung.
3. **Schritt 1, Teil C – Mandatsliste:** haftende Kopfzeile und Spalte, zwei Links, Statusmarke, Filter.
4. **Schritt 2, Teil A – Rückfragen:** `Modal` für alle Dialoge des Mandats; umkehrbare Bestätigungen, auch die der
   Verwaltung, weil sie dieselbe Komponente benutzen.
5. **Schritt 2, Teil B – Formulare neben dem Mandat:** `PageLock`, `SidePanel`, Trefferliste.
6. **Schritt 2, Teil C – Mandatsseiten:** ansehen, anlegen, bearbeiten, Positionen, Versionen, Entwürfe, Übernahme.
7. **Schritt 3, Teil A – Verwaltung:** Seitennavigation, Organisation und Listen mit ihren Dialogen.
8. **Schritt 3, Teil B – übrige Seiten:** Werte der Verwaltung, Einstellungen, Zugang, Export, Beitragseinzug,
   Abschluss.

Risiken:

- **Vorhandene E2E-Tests klicken hinter ein offenes Formular.** Gegenmaßnahme: Alle Dateien laufen in jedem Teil,
  besonders wichtig ist das in Teil 4 und 5. Ein Test darf nur nach SC-004 angepasst werden, hier wegen der Sperre aus
  FR-011 oder FR-020.
- **Ausdruck ändert sich doch**, z. B. durch neue Elemente. Gegenmaßnahme: Bildschirmregeln technisch getrennt,
  PDF-Vergleich je Teil.
- **Sperre vergisst neue Bedienelemente**, wenn später jemand einen gewöhnlichen `Link` auf der Mandatsseite einbaut.
  Gegenmaßnahme: Test, der bei offenem Formular jedes fokussierbare Element außerhalb sucht; Regel in `design.md`.
- **Pakete lassen sich vor dem 2026-12-28 nicht regulär installieren** (Mindestalter von Vite 8.4.5, R1). Gegenmaßnahme:
  Sperrdatei vorbereitet, Pull Request 1 bleibt bis dahin Entwurf; Bedingung für den Merge in tasks.md.
- **Laufzeit der CI steigt** durch drei neue E2E-Dateien. Gegenmaßnahme: Seiten eines Schritts in einer Anmeldung
  prüfen, Breiten nacheinander auf derselben Seite.

## Complexity Tracking

| Abweichung | Warum nötig | Einfachere Lösung verworfen, weil |
|---|---|---|
| Zwei Arten der Sperre (`inert` und `fieldset disabled`) | FR-020 verlangt ein lesbares Mandat, FR-011 eine ganz gesperrte Seite | `inert` überall verbirgt das Mandat vor Screenreadern; `disabled` überall ließe Text hinter Rückfragen erreichbar |
