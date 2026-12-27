# Implementation Plan: Vorschau für Dokumente und Bilder

**Branch**: `032-dokumentvorschau` | **Date**: 2026-12-26 | **Spec**: [spec.md](spec.md) |
**Issue**: [#61](https://github.com/t08094a/vera-next/issues/61)

**Input**: Feature specification from `/specs/032-dokumentvorschau/spec.md`

## Summary

Versicherungsschein, Schreiben, Fotos und Probedokument öffnen sich in einem großen Dialog mit Blättern, Zoom, Drehen, Drucken
und Herunterladen. PDFs zeichnet die mitgelieferte Bibliothek pdf.js als Bild (research R1); nichts aus der Datei wird
ausgeführt oder anklickbar. Die Content-Security-Policy bleibt unverändert. Im Backend kommt nur die Mandatsnummer im Stand
einer Version dazu. Die Vorschau benutzt die Adressen, Rechte und Lesezugriffe der heutigen Downloads (R11). Ein eigener
Worker-Einstieg meldet unvollständige Seiten, die pdf.js sonst verschweigt (R4). Gedruckt wird mit 300 dpi (R7).

## Technical Context

**Language/Version**: unverändert: TypeScript 5.9 mit React 19, Vite 8; Backend bis auf ein Feld unverändert (R11)

**Primary Dependencies**: neu zur Laufzeit: `pdfjs-dist` 6.5.438 (Apache-2.0, Mozilla, monatliche Versionen). Begründung in R1,
Lücken und Lieferkette in R1 und R9. Das Paket nennt `@napi-rs/canvas` als optionale Abhängigkeit; sie dient nur Node und
gelangt nicht in den Browser

**Storage**: keine; alles nur im Arbeitsspeicher der Seite ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V3 (Web-Frontend, CSP unverändert), V5 (Umgang mit Dateien), V14
(keine Mandatsdaten im Browser-Speicher) und V15 (Abhängigkeiten). V8 und V16 gelten unverändert über die bestehenden Abrufe.

**Testing**:

- **Vitest**: Zustände des Dialogs, ein Abruf je Öffnen, verworfene späte Antworten, Seitenfeld, Zoom, Drehen, breit und schmal, Fokus,
  Freigabe beim Schließen, Dateinamen, Druckbereich. pdf.js wird dabei durch eine Attrappe ersetzt, weil jsdom kein Canvas hat.
- **Playwright** (Chromium; heile und defekte Prüfdateien zusätzlich in Firefox, R4): `us52` Versicherungsschein, `us53`
  Schreiben und Fotos, `us54` Probedokument. Darin: 0 CSP-Verstöße, 0
  fremde Anfragen, präparierte PDFs, Lesezugriffe, Browser-Speicher, Barrieren mit axe, drei Breiten, Ausdruck als PDF im Vergleich
  zur Datei, Zeiten aus SC-002.
- **Backend**: vorhandene Tests bleiben; `WebHardeningIT` prüft zusätzlich Typ und Kopfzeilen der Dateien unter `/assets/pdfjs-…`.
- **Von Hand**: Safari am Mac, iPhone, Android, Firefox, ein älterer Browser, Probedruck, Screenreader-Stichprobe.

**Target Platform**: Vorschau ab Chrome und Edge 125, Safari 18 und dem aktuellen Firefox ESR (R2). Darunter Hinweis und Download

**Project Type**: Webanwendung, nur Oberfläche

**Performance Goals**: SC-002: erste Seite in 2 s (200 Positionen) bzw. 3 s (10 MB, 20 Seiten), Seitenwechsel 1 s. Im Versuch 0,1 bis
1,7 s

**Constraints**: CSP unverändert, keine `style`-Attribute (031), keine Inhalte in Adressen, Logs oder Browser-Speicher, bestehende
Ausdrucke unverändert

**Scale/Scope**: 7 Stellen in der Oberfläche, 4 Arten von Dateien, 0 Endpunkte, 0 Sammlungen; Versicherungsscheine mit bis zu 200
Positionen

Keine offenen NEEDS CLARIFICATION.

## Threat Model

Geschützte Werte sind die Mandatsdaten in den Dateien, die angemeldete Sitzung und die Lieferkette. Neue Vertrauensgrenze: Der
Browser verarbeitet auf der Seite von VERA den Inhalt fremder PDFs. Auch wenn nur die hochladende Person eine Datei öffnet, kann
ein Angreifer sie ihr als Brief geschickt haben.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-V1 | Fremdes PDF nutzt eine Lücke in pdf.js und handelt in der Sitzung der Vertrauensperson | Prüfung beim Hochladen (030 FR-012), CSP ohne `eval` und fremde Skripte, keine Skript-, Formular- und XFA-Teile, feste Version, zeitnahe Updates | E2E mit präparierten Dateien, OSV-Scan; Restrisiko R-28 |
| T-V2 | Links oder Formulare in der Datei führen auf fremde Seiten oder täuschen Bedienung vor | nur ein Bild der Seite, keine Ebene für Links und Formulare; Leiste außerhalb der Seitenfläche | `us53` (Klick auf Link bleibt wirkungslos) |
| T-V3 | Mandatsdaten fließen an fremde Dienste ab | Bibliothek, Worker und Schriften nur von VERA; CSP `default-src 'self'` | `us52` bis `us54` (0 fremde Anfragen) |
| T-V4 | Datei überlastet den Browser | Grenzen aus R5, Abbruch beendet den Worker, Zeichnen nur sichtbarer Seiten | `us53` mit aufwendiger und riesiger Seite |
| T-V5 | Inhalte bleiben auf dem Gerät zurück | nur Arbeitsspeicher, `no-store`, Freigabe beim Schließen und beim Verlassen der Seite (`pagehide`); volle Navigation beim Abmelden; Seitentitel bleibt unverändert | Vitest, `us52` (Speicher und Cache leer, „Zurück“ nach dem Abmelden) |
| T-V6 | Öffnen ohne oder mit doppeltem Lesezugriff | bestehende Abrufe, Start im Klick, Drucken und Herunterladen aus der geladenen Datei | Vitest, `us52`, `us53` |
| T-V7 | Unvollständige Seite wirkt vollständig, z. B. fehlt ein handschriftlicher Zusatz | Warnungen von pdf.js führen zum Hinweis; Druck wird dann verweigert | `us53-vorschau-pruefdateien` mit fünf defekten Dateien, Chromium und Firefox |
| T-V8 | Texte aus einer fremden Datei täuschen Angaben von VERA vor | Überschrift und Angaben nur aus VERA, kein Text und kein Titel aus der Datei | Vitest |
| T-V9 | Inhalte in Fehlermeldungen oder Logs | feste Meldungen, der Worker meldet nur, dass gewarnt wurde | Vitest |
| T-V10 | Manipuliertes oder veraltetes Paket | feste Version mit Prüfsumme, keine Installationsskripte, Mindestalter 7 Tage (nicht für Sicherheitsupdates), OSV-Scan, Dependabot, Frist aus FR-028 | CI, `docs/operations/dependency-updates.md` |
| T-V11 | Echte Daten in Prüfdateien im öffentlichen Repository | Prüfdateien entstehen im Test aus erfundenen Angaben | Review |

**Restrisiken**: neu R-28 (T-V1). R-26 (kein Virenscan) nennt als Schutz „Ausgabe nur als Download“ und wird angepasst. Jochen hat
beidem am 2026-12-26 zugestimmt. Am selben Tag hat
Jochen auch zugestimmt, dass das Limit von 15 s beim Zeichnen in einem verdeckten Tab pausiert (T-V1, research R5).

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-V1 bis T-V11, CSP unverändert, Rechte unverändert, R-28 dokumentiert | ✅ | ✅ |
| II Eingabeprüfung | keine neue Eingabe an den Server; Prüfung der Schreiben aus 030 bleibt; Format vor der Anzeige geprüft | ✅ | ✅ |
| III Modulith | Backend bis auf ein Feld in `mandate` unverändert (R11); gemeinsamer Baustein in `shared/preview`, die Bereiche kennen pdf.js nicht | ✅ | ✅ |
| IV Lesbarkeit | pdf.js hinter einer einzigen Datei; Zustand, Seiten, Leiste und Druck getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0031, Ergänzung ADR 0029, Specs 010, 021, 030, `design.md`, Sicherheitsinventar, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests; Prüfdateien vor der Anbindung von pdf.js | ✅ | ✅ |
| VII Testschichten | Unit, Komponenten, E2E je User Story, Leistung und Sicherheit | ✅ | ✅ |
| VIII Einfachheit | eine Abhängigkeit, begründet; kein zweiter Zeichen-Worker, keine Textebene, keine CMaps | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/032-dokumentvorschau/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/ui.md
└── checklists/requirements.md

frontend/
├── package.json, package-lock.json     # pdfjs-dist
├── eslint.config.js                    # nur zwei Dateien dürfen pdf.js importieren
├── playwright.config.ts                # Firefox nur für die Prüfdateien
├── vite.config.ts                      # Worker als ES-Modul, Plugin für Schriften und Dekoder
├── scripts/pdfjs-assets.mjs            # das Plugin, mit Test
├── design.md                           # große Ausführung des Dialogs
└── src/
    ├── print.css                       # Druckbereich der Vorschau
    ├── styles/components.css           # Dialog, Leiste, Seitenfläche
    ├── shared/ui/Modal.tsx             # große Ausführung
    ├── shared/preview/
    │   ├── useDocumentPreview.tsx      # Öffnen, ein Abruf je Öffnen
    │   ├── DocumentPreview.tsx         # Dialog, Leiste, Zustände
    │   ├── PreviewPages.tsx, PreviewPage.tsx
    │   ├── viewState.ts                # Seite, Zoom, Drehung (reine Funktionen)
    │   ├── previewDocument.ts          # einzige Stelle mit pdf.js, dazu Bilder
    │   ├── pdf.worker.ts               # Worker-Einstieg mit Meldung der Warnungen
    │   ├── decoderWarmUp.ts            # kleine eigene Bilder, die den JPEG-Dekoder vorbereiten (R4)
    │   ├── PrintControl.tsx            # „Drucken“ mit Fortschritt und Abbrechen
    │   └── printDocument.ts
    ├── features/mandates/              # DocumentDownload, VersionBar, VersionHistory, MandateVersionPage,
    │                                   # LetterActions, PositionsSection
    └── features/admin/                 # LetterheadSection, LogoSection
frontend/e2e/us52-…, us53-…, us54-….spec.ts, support/previewFiles.ts, support/preview.ts
frontend/e2e/us40-…, us48-….spec.ts     # geänderte Bezeichnungen und getrennter Download
backend/src/test/…/WebHardeningIT.java
.github/workflows/ci.yml                # E2E-Konten ab e2e.116, e2eadmin.24 und .25
.github/scripts/e2e-prepare.sh          # Firefox für die Prüfdateien
docs/adr/0031-dokumentvorschau-mit-pdfjs.md, docs/adr/0029-…, docs/risk-acceptance.md,
docs/operations/security-inventory.md, docs/operations/dependency-updates.md (Frist aus FR-028),
docs/data-retention.md (FR-041), docs/release-notes.md
```

**Structure Decision**: Die Vorschau liegt in `shared/preview`, weil Mandate und Verwaltung sie benutzen. Nur
`previewDocument.ts` und `pdf.worker.ts` importieren pdf.js; so bleibt ein Wechsel der Bibliothek auf zwei Dateien begrenzt.

## Umsetzungsreihenfolge und Risiken

Voraussetzung: 031 ist mindestens bis zum Schritt mit `Modal` auf `main`. Jeder Schritt ist ein eigener Pull Request.

1. **Grundlage:** Paket, Plugin, Prüfdateien, Worker-Einstieg, Dialog mit Blättern, Zoom, Drehen, Herunterladen; ADR 0031 und
   Sicherheitsinventar. Für Nutzer noch nicht sichtbar.
2. **Versicherungsschein (US1):** Einbau an drei Stellen. Danach ist das MVP nutzbar.
3. **Drucken (US2):** Druckbereich, Vergleich mit dem PDF, Probedruck durch Jochen.
4. **Schreiben (US3):** Hinweise, Bilder, Prüfung in Firefox; Ergänzung von ADR 0029 und 030, Risikoakzeptanz.
5. **Fotos (US4):** eigener Schritt seit 2026-12-27, weil 031 `PositionsSection` noch umbaut (#159); erst danach.
6. **Probedokument (US5)** und Abschluss: Unterlagen, Release-Hinweise, Abnahme von Hand auf den Geräten.

Risiken:

- **031 ändert gleichzeitig `Modal`, `PositionsSection`, `VersionBar` und `print.css`.** Gegenmaßnahme:
  Voraussetzung je Pull Request nach tasks.md; vor jedem Pull Request auf den Stand von `main` bringen.
- **Neue Version von pdf.js ändert Warnungen oder Optionen.** Gegenmaßnahme: Prüfdateien in `us53` laufen bei jedem Update.
- **Harmlose Warnungen erzeugen unnötige Hinweise bei Scans aus ungewöhnlichen Geräten.** Gegenmaßnahme: in der Abnahme mehrere echte
  Scanner und Handy-Apps mit erfundenen Schreiben prüfen; einzelne Warnungen nur mit Test ausnehmen.
- **Druckränder in Safari vor 18.2** (R7). Gegenmaßnahme: Abnahme von Hand, Release-Hinweis, Download.
- **Speicher auf Handys beim Druck langer Dokumente** (rund 1,5 MB je Seite). Gegenmaßnahme: ein Canvas für alle Seiten, Abbrechen,
  Prüfung mit 40 Seiten auf einem iPhone.

## Complexity Tracking

| Abweichung | Warum nötig | Einfachere Lösung verworfen, weil |
|---|---|---|
| Eigener Worker-Einstieg statt des mitgelieferten | FR-030: pdf.js verschweigt fehlende Bilder | Die Schnittstelle von pdf.js erkannte nur zwei von fünf defekten Dateien (R4) |
| Eigenes Vite-Plugin für Schriften und Dekoder | Versicherungsschein ohne eingebettete Schrift; CSP ohne WebAssembly | Schriften des Geräts wären je Gerät anders; ein fertiges Plugin wäre eine weitere Abhängigkeit (R3) |
| Vorbereitung des JPEG-Dekoders mit eigenen Bildern | SC-002: Sprung ans Ende dauerte in Chromium bis 1,9 s | Der schnellere Dekoder des Browsers zeigt beschädigte Bilder ohne Hinweis (R4, FR-030) |
