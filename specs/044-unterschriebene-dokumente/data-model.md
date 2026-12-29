# Data Model: Unterschriebene Dokumente

## Entität `SignedDocument` (Sammlung `signed_documents`)

| Feld | Typ | Inhalt |
|---|---|---|
| `_id` | Text | 128 Zufallsbits, Base64url, 22 Zeichen |
| `mandateId` | Text | Mandat; Index |
| `kind` | Text | Dokumentart, siehe unten |
| `versionNumber` | Zahl, optional | abgeschlossene Version des Mandats |
| `label` | Binär, optional | Bezeichnung, verschlüsselt, Kontext `signed_documents.label` und `_id` |
| `mediaType` | Text | `application/pdf` oder `image/jpeg`, beim Prüfen erkannt |
| `bytes` | Zahl | 1 bis 10.485.760 |
| `storedAt` | Zeitpunkt | Zeit der Ablage |
| `addedToArchived` | Wahrheitswert, optional | am archivierten Mandat abgelegt |
| `content` | Binär | Datei, verschlüsselt mit dem Schlüssel des Mandats, Kontext `signed_documents.content` und `_id` |

## Dokumentarten

| Art | Anzeige | Dateiname | Version | Bezeichnung | Löschung |
|---|---|---|---|---|---|
| `CERTIFICATE` | Versicherungsschein | `Versicherungsschein` | Pflicht | nein | mit dem Mandat, 1.1. X+11 |
| `SEPA_MANDATE` | SEPA-Lastschriftmandat | `SEPA-Lastschriftmandat` | freiwillig | nein | mit dem Mandat, 1.1. X+11 |
| `RECEIPT` | Empfangsbestätigung | `Empfangsbestaetigung` | freiwillig | nein | Kürzung, 1.1. X+4 |
| `CONSULTATION_RECORD` | Beratungsprotokoll | `Beratungsprotokoll` | freiwillig | nein | Kürzung, 1.1. X+4 |
| `OTHER` | Sonstiges | `Dokument` | freiwillig | Pflicht | Kürzung, 1.1. X+4 |

Vorgeschlagener Dateiname: `<Dateiname>-<Mandatsnummer>[-V<Version>].<pdf|jpg>`.

## Prüfregeln

Reihenfolge: Form der Anfrage (fehlende oder unbekannte Art, unbekanntes Feld: `400`), Recht am Mandat, Zustand des Mandats, Angaben,
Tagesgrenze, Datei, Speichern.

| Feld | Regel | Code |
|---|---|---|
| `versionNumber` | Pflicht bei `CERTIFICATE` | `REQUIRED` |
| `versionNumber` | abgeschlossene Version dieses Mandats | `UNKNOWN` |
| `label` | Pflicht bei `OTHER`, nach Entfernen von Leerraum am Rand 1 bis 100 Zeichen | `REQUIRED`, `LENGTH` |
| `label` | keine Steuer-, Format- und Ersatzzeichen, keine Zeilenumbrüche | `INVALID_CHARACTERS` |
| `label` | leer bei allen anderen Arten | `NOT_ALLOWED` |
| `confirmed` | `true` am archivierten Mandat | `REQUIRED` |
| `file` | Regeln aus 030 | `SIZE`, `FORMAT`, `UNREADABLE`, `DIMENSIONS`, `PAGES`, `PASSWORD`, `ACTIVE_CONTENT` |

## Zustände

| Mandat | Ablegen | Entfernen |
|---|---|---|
| aktiv, auch gekündigt | ja | ja |
| archiviert, bis 31.12. X+3 | ja, mit Bestätigung | nur dort Abgelegtes, 24 Stunden lang |
| archiviert, danach oder gekürzt | nein (`ARCHIVED`) | wie oben, faktisch nein |
| eingeschränkt, gelöscht, fremd | wie nicht vorhanden | wie nicht vorhanden |

## Mandat

Neues technisches Feld `signedDocumentsRevision` (Zahl): wird bei jedem Ablegen und Entfernen erhöht, von niemandem gelesen
([research.md](research.md) R2). Es entfällt mit der Löschung.

## Änderungsprotokoll

`SIGNED_DOCUMENT_STORED` und `SIGNED_DOCUMENT_REMOVED`, Feld `signedDocument`, Wert `<Art>[ V<Version>] <Kennung>`; Klasse „mit
Aufbewahrungspflicht“, weil es den Nachweis selbst betrifft und keine Angaben zur Person enthält.

## Tagesgrenze

Nutzungsart `SIGNED_DOCUMENT_CHANGE`, 100 je Vertrauensperson und Kalendertag (Europe/Berlin).
