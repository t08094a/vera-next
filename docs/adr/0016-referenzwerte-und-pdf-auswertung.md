# ADR 0016: Referenzwerte für Erntewerte aus Destatis und LfL-Preistelegramm

**Status**: Angenommen (2026-12-17, mit der Umsetzung von Feature 014-erntewert-berechnung;
Grundlage research R6–R13).

## Kontext

Für Erntewerte (014) sollen Vertrauenspersonen amtliche Hektarerträge und aktuelle
Erzeugerpreise als Orientierung sehen. Jochen hat am 2026-12-17 entschieden: Erträge
automatisch von Destatis, Preise automatisch und monatlich aus dem LfL-Preistelegramm, nur das
Telegramm, ohne KI. Destatis bietet einen Webdienst mit Token; das Telegramm gibt es nur als
PDF mit wechselnden Dateinamen. Die LfL erlaubt die Weiterverwendung ihrer Inhalte nur mit
Einwilligung.

## Entscheidung

- **Eigenes Modul `reference`** mit eigenen Sammlungen `reference_yields`,
  `reference_price_issues`, `reference_status`; abhängig von `shared` und `audit`. `mandate` und
  `organisation` hängen nicht davon ab; das Frontend liest die Werte über eigene Endpunkte.
- **Nur Anzeige**: Referenzwerte werden nie in Mandate übernommen und nie als Vorgabe eingesetzt.
- **Destatis**: `POST https://genesis.destatis.de/genesisWS/rest/2020/data/tablefile`, Tabelle
  41241-0001 als `ffcsv`; Token aus `VERA_GENESIS_TOKEN`, nur im Header, nie im Log.
- **LfL**: neueste Ausgabe über die Übersichtsseite (Links nur auf `https://www.lfl.bayern.de`
  unter `/mam/cms07/iba/(dateien|bilder)/…pdf`), Auswertung mit **Apache PDFBox 3.0.8** (nur
  Text). Das PDF wird nicht gespeichert, nur die sechs Preise mit Ausgabe, Kalenderwoche,
  Adresse und SHA-256.
- **Prüfung vor Übernahme**: Plausibilität je Wert; bei einem Fehler wird die ganze Ausgabe bzw.
  der ganze Abruf abgelehnt, die bisherigen Werte bleiben, der Grund steht auf der Seite
  „Prüfgrenzen“; Sicherheitsereignisse `REFERENCE_VALUES_ADOPTED` / `REFERENCE_VALUES_REJECTED`.
- **Abschaltbar, standardmäßig aus**: `VERA_REFERENCE_YIELDS_DOWNLOAD`,
  `VERA_REFERENCE_PRICES_DOWNLOAD`. Der Preisabruf wird erst nach schriftlicher Einwilligung der
  LfL eingeschaltet (R-21).

## Gegenmaßnahmen beim PDF (fremde Datei)

Höchstens 5 MB, Anfang `%PDF-`, höchstens 10 Seiten, Speicher der Auswertung auf 32 MB begrenzt
(`MemoryUsageSetting`), Zeitlimit der Übertragung, keine Skripte, Formulare, Bilder oder
Schriften werden ausgewertet; jeder Fehler wird zur Ablehnung, nie zum Absturz. PDFBox hat eine
feste Version mit Prüfsumme und wird im SAST-Job auf Schwachstellen geprüft.

## Verworfene Alternativen

- Eigener PDF-Parser (aufwändiger, unsicherer), `pdftotext` als Fremdprozess (zusätzliches
  Programm im Container).
- KI-gestütztes Auslesen, BayMIS, AMI (Jochen 2026-12-17).
- Speichern des PDFs (Vervielfältigung ohne Einwilligung).
- Ablage in `banking` oder `organisation` (fachfremd).

## Folgen

- Neue Abhängigkeit PDFBox (Apache-2.0) mit `pdfbox-io`, `fontbox`, `commons-logging`.
- Betrieb: ausgehend `genesis.destatis.de:443` und `www.lfl.bayern.de:443`; Rolle `veraApp`
  braucht Rechte auf die drei Sammlungen.
- Ändert die LfL den Aufbau des Telegramms, werden Ausgaben abgelehnt, bis der Parser angepasst
  ist; die Seite „Prüfgrenzen“ hebt das nach zwei Monaten hervor.
