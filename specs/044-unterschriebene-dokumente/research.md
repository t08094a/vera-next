# Research: Unterschriebene Dokumente am Mandat ablegen

Grundlage ist der Code auf `main` (`8f995a6`) am 2026-12-29. Neue Abhängigkeiten sind nicht nötig.

## R1: Wo stehen Dateien und Angaben?

- **Decision**: eigene Sammlung `signed_documents`, ein Eintrag je Datei mit Angaben und verschlüsseltem Inhalt. Am Mandat steht keine
  Liste.
- **Rationale**: Ablegen darf Version und Bearbeitungsstand des Mandats nicht ändern (FR-007). 10 MB passen in einen Eintrag
  (Grenze 16 MB). Die Liste lässt den Inhalt weg.
- **Alternatives considered**: Verweise im Mandat wie bei Schreiben (jede Ablage würde offene Formulare veralten lassen und mit #94
  zusammenstoßen); `mandate_letters` mitbenutzen (andere Fristen, Schreiben hängen am Vorgang); GridFS (kein Nutzen bei 10 MB).

## R2: Wie bleiben Mandat und Dokumente zusammen?

- **Decision**: Ablegen und Entfernen lesen das Mandat in ihrer Transaktion neu und erhöhen dort den Zähler
  `signedDocumentsRevision`. Der Filter verlangt Eigentümer, gelesenen Schlüssel und keine Kürzung oder Einschränkung.
- **Rationale**: MongoDB-Transaktionen sehen einen Schnappschuss; nur Schreiben auf dasselbe Dokument stößt zusammen. Ohne den Zähler
  könnte eine Datei neben einem gerade gelöschten Mandat oder mit einem abgelösten Schlüssel entstehen. Der Verlierer eines
  Konflikts wiederholt (`TransactionRetries`, höchstens 5 s) und sieht dann den neuen Stand.
- **Folge**: Speichern des Mandats ersetzt das Dokument und verliert den Zähler. Das ist unschädlich, weil nur der Konflikt zählt, nicht
  der Wert.
- **Alternatives considered**: Version des Mandats erhöhen (verletzt FR-007); Aufräumlauf für verwaiste Dateien (Dateien wären eine
  Zeit lang ohne Mandat, FR-041).

## R3: Wie kommen Datei und Angaben in einer Anfrage an?

- **Decision**: `multipart/form-data` mit den Teilen `file` und `details` (JSON).
- **Rationale**: Die Bezeichnung ist frei und darf nicht in der Adresse stehen (FR-037, CLAUDE.md). Multipart gibt es schon für den
  Import (024), mit Teilen nur im Speicher.
- **Alternatives considered**: Datei als Körper und Angaben in der Adresse wie bei Schreiben (Bezeichnung in Logs von Proxys);
  Base64 in JSON (ein Drittel größer, Zeichenkette von 14 MB); zwei Schritte (Datei ohne Angaben als Zwischenzustand).
- **Folge**: `LegacyMultipartResolver` erlaubt neben den zwei Pfaden des Imports auch diesen und heißt `RestrictedMultipartResolver`.
  Die Grenze ist 10 MB und 64 KB für Angaben und Trennzeilen.

## R4: Prüfung der Datei

- **Decision**: Die Prüfung aus `MandateLetters` wird als `UploadedFileCheck` herausgelöst; Schreiben und Dokumente benutzen sie.
- **Rationale**: gleiche Regeln (FR-005), eine Stelle für Korrekturen, gemeinsame Grenze von zwei gleichzeitigen Prüfungen.

## R5: Fristen je Art

- **Decision**: Jede Art nennt, ob sie bei der Kürzung (1.1. X+4) entfällt. `reduce` löscht diese Arten, `erase` alle.
- **Rationale**: Die Frist hängt an der Aufbewahrungspflicht des Inhalts: Versicherungsschein und SEPA-Lastschriftmandat belegen Vertrag
  und Buchung (§ 257 HGB, § 147 AO), die übrigen dienen der Abwehr von Ansprüchen (§ 195 BGB). Die Fristen selbst stehen wie bisher
  in `DueDates` und Feature 004; eine neue Zahl entsteht nicht.
- **Alternatives considered**: eigenes Datum je Dokument (zwei Löschpläne je Mandat, kein Nutzen).

## R6: Schnittstelle für #78

- **Decision**: `SignedCertificates` im Modul `mandate`: Angaben der Versicherungsscheine einer Version und Lesen einer Datei.
- **Rationale**: #78 braucht genau das. Recht und Zugriffsprotokoll gehören zum Aufrufer, weil nur er die Rolle kennt.
- **Alternatives considered**: erst in #78 bauen (abgestimmt ist, dass #60 sie anbietet).

## R7: Oberfläche

- **Decision**: eigener Bereich „Unterschriebene Dokumente“ auf der Mandatsseite nach „Versionen“, der seine Liste selbst lädt. Vorschau
  über `useDocumentPreview` mit Herkunft `FOREIGN`, Dateiauswahl nach dem Muster von `LetterField`.
- **Rationale**: Die Liste enthält auch die abgeschlossenen Versionen, so braucht der Dialog keinen zweiten Lesezugriff.
- **Folge**: Das Öffnen eines Mandats zählt einen Lesezugriff mehr. Bei 300 je 10 Minuten bleibt das unkritisch.

## R8: Neubewertung von ADR 0031, R-26 und R-28

- In diesem Feature öffnet weiterhin nur die hochladende, zuständige Vertrauensperson eine Datei. pdf.js zeichnet nur Bilder, die
  Content-Security-Policy bleibt. Die Entscheidung und die Risiken bleiben daher unverändert, ihr Gegenstand wird um unterschriebene
  Dokumente erweitert.
- Die Auflage „neu bewerten, bevor andere die Dateien öffnen“ trifft #78 und bleibt ausdrücklich bestehen.
