# Data Model: Vorschau für Dokumente und Bilder

Es gibt keine neuen gespeicherten Daten, keine neue Sammlung und keinen neuen Endpunkt. Beschrieben ist der Zustand im
Arbeitsspeicher der Seite; er endet mit dem Schließen (FR-026).

## Quellen

| Quelle | Abruf (unverändert) | Lesezugriff | Dateiname | Vertrauen |
|---|---|---|---|---|
| Versicherungsschein | `GET /api/mandates/{id}/versions/{n}/document` | je Abruf | vom Server | von VERA erzeugt |
| Schreiben | wie Download in 030 | je Abruf | vom Server | fremd |
| Foto | `GET /api/mandates/{id}/positions/{p}/photo` | gehört zum Öffnen des Mandats | `Foto-<Mandatsnummer>.jpg` | von VERA neu geschrieben |
| Probedokument | `POST` wie Download in 021 und 022 | keiner, erfundene Daten | vom Server | von VERA erzeugt |

## `PreviewRequest`: was geöffnet wird

| Feld | Regel | Bedeutung |
|---|---|---|
| `title` | Pflicht, aus Angaben in VERA, nie aus der Datei | Überschrift des Dialogs (FR-004) |
| `details` | 0 bis 3 kurze Angaben | Mandatsnummer, Version, Eingangsdatum, Titel der Position |
| `description` | optional, aus Angaben in VERA | wird statt des Textes der Datei vorgelesen, z. B. „Foto: Schlepper“ (FR-033) |
| `origin` | `VERA` oder `FOREIGN` | `FOREIGN`: kein Text aus der Datei (FR-021); Druck als JPEG, wie auch Bilder von VERA (research R7) |
| `load` | Funktion, liefert Inhalt und Dateiname | wird je Öffnen oder „Erneut versuchen“ einmal aufgerufen |
| `describeProblem` | Funktion | Meldungen wie beim Download (FR-031) |

## `PreviewState`

```text
LOADING ──► READY ──► CLOSED
   │          │
   ├──► FAILED (Abruf)          „Erneut versuchen“ ──► LOADING
   └──► UNSUPPORTED (Anzeige)   „Herunterladen“ aus der geladenen Datei
READY ──► UNSUPPORTED           nach Zeitüberschreitung
jeder Zustand ──► CLOSED
```

- `FAILED`: keine Datei vorhanden. `UNSUPPORTED`: Datei vorhanden, aber Bibliothek oder Datei nicht darstellbar.
- Auch das Verlassen der Seite (`pagehide`) führt zu `CLOSED`, damit „Zurück“ im Browser nichts mehr zeigt (FR-026).
- Nach `CLOSED` eintreffende Antworten werden verworfen. Bibliothek, Worker, Canvas und Datei werden freigegeben.

## `PreviewDocument`: geladene Datei

| Feld | Regel | Bedeutung |
|---|---|---|
| `kind` | `PDF`, `IMAGE` nach dem Format der Antwort | andere Formate: `UNSUPPORTED` |
| `pageCount` | ab 1; bei `IMAGE` immer 1 | |
| `pages[n].size` | Breite und Höhe ohne Zoom | Platzhalter und Seitenlage beim Druck |
| `pages[n].incomplete` | wahr nach einer Warnung (research R4) | Hinweis an der Seite (FR-030) |
| `pages[n].text` | nur bei `origin = VERA` | für Screenreader (FR-033) |

## `ViewState`: Ansicht

| Feld | Regel | Startwert |
|---|---|---|
| `page` | 1 bis `pageCount`; ungültige Eingaben ändern nichts | 1 |
| `zoom` | 1 bis 4 | 1 (Seitenbreite) |
| `rotation` | 0, 90, 180, 270; gilt für alle Seiten | 0 |
| `layout` | `SCROLL` ab `64rem`, sonst `SINGLE` | nach Breite |

Übergänge: Drehen setzt `zoom` auf 1 und behält `page` (FR-014). Ein Wechsel von `layout` behält `page` (FR-009). Bei `SCROLL` ist
`page` die Seite mit dem größten sichtbaren Anteil (FR-006).

## Feste Schutzgrenzen (nicht einstellbar)

| Grenze | Wert |
|---|---|
| Bild in einem PDF | 40 Megapixel |
| Canvas | 16 Megapixel |
| Laden und Zeichnen je Seite | 15 s; beim Zeichnen ohne die Zeit in einem verdeckten Tab |
| Zoom | 400 % der Breite |
| Druck | 300 dpi |
