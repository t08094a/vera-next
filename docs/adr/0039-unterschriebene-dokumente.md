# ADR 0039: Unterschriebene Dokumente in eigener Sammlung

**Status**: Vorgeschlagen (2026-12-29, mit Feature 044-unterschriebene-dokumente; Grundlage research R1 bis R8, Issue #60).

## Kontext

Eingescannte unterschriebene Dokumente sollen am Mandat liegen: Versicherungsschein, SEPA-Lastschriftmandat, Empfangsbestätigung,
Beratungsprotokoll und Sonstiges. Dabei gilt:

- Ablegen darf niemanden stören, der dasselbe Mandat gerade bearbeitet (044 FR-007).
- Die Arten haben zwei verschiedene Fristen (Entscheidung Jochen, 2026-12-29): zehn oder drei Jahre nach Vertragsende.
- Keine Datei darf ohne Mandat oder mit einem abgelösten Schlüssel zurückbleiben (044 FR-041).
- Schreiben zu einer Kündigung (ADR 0029) hängen am Vorgang und stehen als Verweis im Mandat. Das passt hier nicht.

## Entscheidung

- **Eigene Sammlung `signed_documents`**, ein Eintrag je Datei. Inhalt und Bezeichnung sind mit dem Schlüssel des Mandats verschlüsselt
  und an die Kennung des Eintrags gebunden. Am Mandat steht keine Liste.
- **Technischer Zähler am Mandat** (`signedDocumentsRevision`): Jedes Ablegen und Entfernen erhöht ihn in seiner Transaktion. So stößt es
  mit Löschung, Kürzung und Schlüsselwechsel zusammen und wiederholt mit dem neuen Stand. Version und Inhalt des Mandats bleiben gleich.
- **Höchstens 200 Dokumente und zusammen 200 MB je Mandat**: Der Schlüsselwechsel verschlüsselt alle Dateien eines Mandats in einer
  Transaktion neu, und MongoDB bricht Transaktionen nach 60 Sekunden ab. Ohne Gesamtgrenze ließe sich ein kompromittierter Schlüssel an
  einem sehr vollen Mandat nie ablösen.
- **Die Art bestimmt die Frist**: Die Kürzung ab 1.1. X+4 entfernt Empfangsbestätigung, Beratungsprotokoll und Sonstiges, die Löschung ab
  1.1. X+11 den Rest. Neue Fristen entstehen nicht.
- **Eine Anfrage mit zwei Teilen** (`multipart/form-data`): Die Bezeichnung ist freier Text und darf nicht in der Adresse stehen.
  Multipart ist nur auf diesem Pfad und beim Import (024) erlaubt, seine Teile bleiben im Speicher.
- **Dieselbe Prüfung wie bei Schreiben** (`UploadedFileCheck`) und dieselbe Vorschau als Bild (ADR 0031).
- **Kein Ersetzen**: Ein falsches Dokument wird entfernt und neu abgelegt. Am archivierten Mandat gelten die Regeln für Schreiben.
- **`SignedCertificates` für #78**: gibt nur Versicherungsscheine heraus und prüft keine Person. Das Recht und das Zugriffsprotokoll
  verantwortet der Aufrufer, weil nur er die Rolle kennt.

## Folgen

- `veraApp` und `veraRetention` brauchen Rechte auf die neue Sammlung, bevor die neue Version startet.
- Das Öffnen eines Mandats zählt einen Lesezugriff mehr, weil die Mandatsseite die Liste lädt.
- Das Entfernen vor der Archivierung löscht einen Nachweis endgültig; nur der Protokolleintrag bleibt (R-34).
- Solange nur die hochladende Vertrauensperson die Dateien öffnet, bleiben ADR 0031, R-26 und R-28 gültig. #78 erweitert den Kreis und muss
  neu bewerten.

## Verworfen

- **Verweise im Mandat** wie bei Schreiben: Jede Ablage würde offene Formulare veralten lassen.
- **`mandate_letters` mitbenutzen**: andere Fristen, und Schreiben gehören zu einem Vorgang.
- **Dateien ohne Mandat später aufräumen**: Sie stünden eine Zeit lang ohne Rechtsgrund in der Datenbank.
- **Bezeichnung in der Adresse, Datei als Körper**: Die Bezeichnung stünde in Logs vorgelagerter Systeme.
- **Eigenes Löschdatum je Dokument**: zwei Löschpläne je Mandat ohne Nutzen.
