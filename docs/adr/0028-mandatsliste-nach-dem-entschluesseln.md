# ADR 0028: Mandatsliste nach dem Entschlüsseln filtern und sortieren

**Status**: Angenommen (2026-12-26, mit der Umsetzung von Feature 028-mandatsliste-filtern; Grundlage
research R1 bis R7, Issue #77).

## Kontext

Vertrauenspersonen sollen ihre Mandatsliste nach Mandatsnummer, Name, Firma, Postleitzahl und Ort
filtern und nach jeder Spalte sortieren. Diese Angaben liegen bis auf Mandatsnummer, Status und letzte
Änderung je Mandat verschlüsselt (001 R20). Die Datenbank kann darin weder suchen noch sortieren. Bisher
las die Liste genau eine Seite; eine Vertrauensperson kann bis zu 1.000 Mandate betreuen (001 SC-004).

## Entscheidung

- **Alle Mandate der gewählten Stufe lesen**: Der Server wählt Zuständigkeit, Sperren und Status in der
  Datenbank, liest in Gruppen zu 50, entschlüsselt und behält je Mandat nur die Angaben der Liste. Gefiltert,
  sortiert und geblättert wird danach im Speicher. Es entsteht weder ein Index noch ein Zwischenspeicher.
- **Ein Endpunkt `POST /api/mandates/list`** ersetzt `GET /api/mandates`: Der Begriff steht nur im
  Rumpf, nie in Adresse, Protokoll, Ereignis oder Fehlermeldung.
- **Vergleich** wie in ADR 0026 (`SearchText`, `contains`, keine regulären Ausdrücke): Jedes Wort muss in
  einer der Angaben vorkommen.
- **Sortierung** mit dem deutschen `Collator`, Stufe `PRIMARY`: „ä“ steht bei „a“, Groß- und
  Kleinschreibung zählen nicht. Bei Gleichstand entscheidet immer die Mandatsnummer, damit jedes Mandat
  beim Blättern genau einmal erscheint.
- **Nicht lesbare Mandate** zählt die Antwort; die Oberfläche nennt sie und behauptet dann nie „Kein
  Mandat passt“. Bisher ließ ein einziges solches Mandat die ganze Liste scheitern.
- **Protokoll**: weiter `MANDATE_LIST_READ` mit den IDs der ausgegebenen Seite vor der Antwort, mit
  Begriff zusätzlich `scope=FILTERED` (ADR 0007).
- **Feste Schutzgrenzen**: 2 bis 100 Zeichen, 300 Abrufe je 10 Minuten getrennt vom Öffnen
  (`MANDATE_LIST`), höchstens 100 Einträge je Seite.
- **Auswahl nur im Speicher der Seite**, an das Konto gebunden: Sie bleibt beim Öffnen eines Mandats und
  beim Wechsel des Bereichs erhalten, nicht nach Neuladen, Abmelden oder Sitzungsende.

## Folgen

- Gemessen mit 1.000 Mandaten auf dem Entwicklungsrechner (`MandateListPerformanceTest`): 95 % der
  Abrufe unter 1 Sekunde, mit und ohne Begriff. Die Grenze von 2 Sekunden (SC-002) prüft der nächtliche Lauf.
- Jeder Abruf entschlüsselt alle Mandate der Stufe statt einer Seite. Der Aufwand wächst mit dem Bestand;
  Listen der Geschäftsstelle über alle Mandate (#91, #97) brauchen eine eigene Entscheidung.
- Liste und Öffnen teilen sich die Mengenbegrenzung nicht mehr.
- Eine übernommene Sitzung kann die Angaben der Liste vollständig lesen (Risikoakzeptanz R-25).

## Verworfen

- **Blinder Index, Klartextindex, Zwischenspeicher**: Gründe wie in ADR 0026.
- **Filtern und sortieren im Browser**: Alle Mandate lägen auf dem Gerät, und jeder Abruf gäbe alle aus.
- **`GET` mit Parametern**: Begriff in Zugriffsprotokollen und Verlauf.
- **Sortieren mit ausgeschriebenen Umlauten** („ae“): „ä“ stünde zwischen „ad“ und „af“.
