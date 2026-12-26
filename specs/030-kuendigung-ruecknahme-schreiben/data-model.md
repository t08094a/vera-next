# Data Model: Kündigung und Rücknahme mit Termin und Schreiben

## `mandates` (erweitert)

`MandateDocument.termination` (geltende Kündigung oder Ausschluss, optional) und neu `MandateDocument.pastTerminations`
(Liste, fehlt wenn leer; frühere Kündigungen, die älteste zuerst).

### Entität `Termination` (Feld `termination`)

| Feld | Typ und Regel | Bedeutung |
|---|---|---|
| `Termination.kind`, `Termination.endsOn`, `Termination.receivedOn` | wie bisher | Art, Vertragsende, Eingang |
| `Termination.letter` | `LetterReference`, optional; nie bei `NON_PAYMENT` | Kündigungsschreiben |

### Entität `PastTermination` (Einträge von `pastTerminations`)

| Feld | Typ und Regel | Bedeutung |
|---|---|---|
| `PastTermination.termination` | `Termination`, Pflicht, nie `NON_PAYMENT`; im Dokument flach gespeichert | Stand beim Ende der Kündigung |
| `PastTermination.end` | Pflicht: `REVOKED`, `EXCLUDED` | zurückgenommen oder durch Ausschluss ersetzt |
| `PastTermination.revokedOn` | Datum; genau bei `REVOKED` | Termin der Rücknahme |
| `PastTermination.revocationLetter` | `LetterReference`, optional; nur bei `REVOKED` | Rücknahmeschreiben |

### Entität `LetterReference`

| Feld | Typ und Regel | Bedeutung |
|---|---|---|
| `LetterReference.id` | 128 Zufallsbits, Pflicht | Kennung der Datei in `mandate_letters` |
| `LetterReference.mediaType` | `application/pdf`, `image/jpeg` | beim Prüfen erkanntes Format |
| `LetterReference.bytes` | 1 bis 10.485.760 | Größe |
| `LetterReference.storedAt` | Zeitpunkt, Pflicht | Ablage |
| `LetterReference.addedToArchived` | wahr oder fehlt | am archivierten Mandat nachgereicht |

**Nummer** einer Kündigung: Platz in `pastTerminations` ab 1; die geltende hat `pastTerminations.length + 1`. Sie wird
berechnet, nicht gespeichert. Bestehende Dokumente bleiben gültig, eine Umstellung ist nicht nötig.

Beide Felder stehen wie `termination` heute im Klartext des Dokuments (nur Daten und Arten, keine Namen).

## `mandate_letters` (neu, Entität `MandateLetter`)

| Feld | Bedeutung |
|---|---|
| `MandateLetter._id` | Kennung der Datei |
| `MandateLetter.mandateId` | Mandat, mit Index |
| `MandateLetter.content` | Datei, verschlüsselt mit dem Schlüssel des Mandats, gebunden an `mandate_letters.content` und `_id` |
| `MandateLetter.createdAt` | Zeitpunkt der Ablage, für Betrieb und Fehlersuche |

Der ursprüngliche Dateiname wird nicht gespeichert (FR-015). Rechte: Anwendung `find, insert, update, remove`; Löschlauf
`find, remove`.

## Regeln

| Vorgang | Voraussetzung | Wirkung | Protokoll |
|---|---|---|---|
| Rücknahme | nicht archiviert, Kündigung gilt, `receivedOn` ≤ Termin ≤ heute | Kündigung wandert mit `REVOKED` in den Verlauf | `TERMINATION_REVOKED` |
| Kündigung irrtümlich | nicht archiviert, Kündigung gilt | Kündigung und Schreiben entfallen | `TERMINATION_RECORDED_IN_ERROR` |
| Rücknahme irrtümlich | nicht archiviert, keine Kündigung gilt, letzter Eintrag `REVOKED` | letzter Eintrag gilt wieder, Rücknahmeschreiben entfällt; Vertragsende in früherem Jahr: sofort `ARCHIVED` | `REVOCATION_RECORDED_IN_ERROR` |
| Ausschluss nach Kündigung | wie 001 | bisherige Kündigung wandert mit `EXCLUDED` in den Verlauf | `TERMINATED` |
| Schreiben ablegen, ersetzen, entfernen | nicht archiviert | Verweis geändert, alte Datei gelöscht | `LETTER_STORED`, `LETTER_REPLACED`, `LETTER_REMOVED` |
| Schreiben nachreichen | archiviert, Stelle leer, laufendes Jahr ≤ X+3, nicht gekürzt, bestätigt | nur Verweis (mit `addedToArchived`) und Version geändert | `LETTER_STORED` |
| Nachgereichtes entfernen | archiviert, `addedToArchived`, höchstens 24 Stunden nach `storedAt` | Verweis entfernt, Datei gelöscht, Stelle wieder leer | `LETTER_REMOVED` |

```text
        kündigen              zurücknehmen
(keine) ────────▶ GILT ──────────────────────▶ VERLAUF: REVOKED
   ▲               │ ▲                              │
   └─ irrtümlich ──┘ └──────── irrtümlich ──────────┘  nur letzter Eintrag, keine neue Kündigung
                   │ Ausschluss
                   └────────▶ VERLAUF: EXCLUDED, Mandat archiviert
```

Status, Zähler, Protokoll und Mandat ändern sich zusammen in einer Transaktion oder gar nicht.

## Felder im Änderungsprotokoll und Aufbewahrung (004)

| Feldpfad | Klasse | Export |
|---|---|---|
| `termination.revokedOn` | pflichtig | `beendigung.ruecknahmeEingegangenAm`, nur Verlauf |
| `termination.letter`, `termination.revocationLetter` | pflichtig | nein |
| `pastTerminations` (Dokumentfeld) | pflichtig | nein |

Wert der Schreiben im Protokoll: Eingangsdatum des Schreibens und Kennung der Datei, z. B. `2026-03-10 kX3…`.

| Ereignis | Mandat | `mandate_letters` |
|---|---|---|
| Kürzung ab X+4 | `termination`, `pastTerminations` bleiben | bleiben |
| Einschränkung | nicht mehr zu öffnen | bleiben, nicht mehr zu öffnen |
| Löschung ab X+11, Fehlanlage, Widerspruch | entfernt | alle Dateien des Mandats entfernt |
| Schlüsselwechsel | neu verschlüsselt | neu verschlüsselt, in derselben Transaktion |

## Technische Grenzen (fest)

10 MB je Datei, 20 Seiten, 50.000 Objekte, 20 MB entpackte Objektströme, 40 Megapixel, 3.500 Bildpunkte, zwei Prüfungen
gleichzeitig, 24 Stunden zum Entfernen eines nachgereichten Schreibens, 100 Änderungen an Schreiben je Tag und Konto.
