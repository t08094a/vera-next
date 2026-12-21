# Research: Einzelstücke über 50.000 € mit jährlicher Abschreibung

## R1 Einzelstück-Angaben an der Position

- **Decision**: Neues optionales Feld `Position.singleItem` (Record `SingleItemDetails`):
  `mostlyUsedOutside` und `contractingCommunity` (Ja/Nein, Pflicht im Objekt),
  `firstDepreciationOn` (1. Januar; Pflicht in 2c, in 2a/2b nicht erlaubt), optional
  `acquiredOn`, `price`, und nur bei Art „Allgemein“ `model` (Bauart/Typ),
  `yearOfManufacture`, `registrationPlate`, `serialNumber`. Bei „Kfz“ und „Maschine“ gelten
  deren vorhandene Felder (010 FR-011, 011 FR-002); die vier Zusatzfelder sind dort nicht
  erlaubt. Das Objekt ist genau dann vorhanden, wenn die Position im Toten Inventar (2a, 2b, 2c)
  steht und ihr Betrag je Stück über der heute gültigen Wertgrenze liegt.
- **Rationale**: ein Unterobjekt wie `vehicle`, `machine`, `harvest`; keine doppelte Erfassung
  (FR-004); Gültigkeit klar prüfbar.
- **Alternatives considered**: eigene Positionsart „Einzelstück“ (abgelehnt: Kfz und Maschinen
  verlören ihre Art); Felder direkt an `Position` (abgelehnt: zehn nullable Felder ohne
  Zusammenhang).

## R2 „Versicherungsbetrieb ist gewerblich“ am Mandat

- **Decision**: `MandateContent.commercialOperation` (`Boolean`, nullable; `null` und `false`
  heißen Nein). Eingabe im Mandatsformular als Ja/Nein, Voreinstellung Nein; die API nimmt
  `true`/`false`, fehlt das Feld, gilt Nein.
- **Rationale**: FR-003; nullable, damit gespeicherte Inhalte ohne das Feld lesbar bleiben.
- **Alternatives considered**: Angabe je Position (abgelehnt: gilt für den Betrieb).

## R3 Abschreibungsregeln in den Einstellungen

- **Decision**: Modul `organisation`, Dokument `_id: "single_item_rules"` mit Zeiträumen
  (`validFrom`, `validUntil` oder offen) und je Zeitraum `valueLimit`, `outsideSharePercent`,
  `depreciationPercent`, `floor`; `version`, letzte Änderung. Ohne Dokument gilt die
  Voreinstellung (50.000 €, 50 %, 10 %, 50.000 €) ab 01.01.1900 offen, Version 0; der erste
  Zeitraum beginnt immer am 01.01.1900 (`FIRST_FROM`). Ändern wie
  die Umsatzsteuersätze (008 FR-013): erneute Anmeldung ≤ 5 min, Version, Verlaufsfeld
  `SINGLE_ITEM_RULES` mit altem und neuem Stand, Ereignis `ORGANISATION_CHANGED` mit
  Feldgruppe. Zeiträume lückenlos und ohne Überschneidung, der letzte offen. Veröffentlicht als
  `SingleItemRules.validOn(LocalDate)`.
- **Rationale**: FR-014, Memory-Regel „Grenzwerte in den Einstellungen“; bestehendes Muster.
- **Alternatives considered**: Konfiguration per Umgebung (abgelehnt: nicht durch Administrator
  pflegbar); eine Fassung ohne Zeiträume (abgelehnt: FR-011 braucht die Fassung zu einem Datum).

## R4 Plan berechnet, nicht gespeichert (ADR 0019)

- **Decision**: `DepreciationPlan.of(amount, firstDepreciationOn, rules)` liefert die Zeilen:
  Abschreibung = `amount × depreciationPercent / 100`, HALF_UP auf Cent; je Zeile ab
  `firstDepreciationOn` plus n Jahre; die Summe sinkt höchstens bis `floor` (letzte Zeile
  gekappt), danach Ende. Ein Plan entsteht nur in 2c, wenn der Betrag über `valueLimit` liegt
  und eine Bedingung (`mostlyUsedOutside`, `contractingCommunity`, `commercialOperation`) Ja
  ist; `rules` = Fassung an `firstDepreciationOn` (FR-011). Werte zu einem Stichtag:
  2c = gespeicherte Summe − Σ kumulierte Abschreibung aller Pläne bis zum Stichtag, Vorsorge =
  gespeicherte + dieselbe Σ.
- **Rationale**: FR-010, FR-012, FR-019; kein Stichtagslauf, keine Daten, die veralten können;
  Wegfall und Entfernen ergeben sich von selbst.
- **Alternatives considered**: jährlicher Lauf, der Summen ändert (abgelehnt: ändert den
  Versicherungsschein, FR-012); Plan speichern (abgelehnt: zweite Quelle, FR-019).

## R5 Ausgabe in der API

- **Decision**: `MandateResponse.depreciation` (nur wenn mindestens ein Plan besteht):
  `today` (Stichtag, `deadStockSingleItems`, `precautionaryCover`) und `plans` (je
  `positionId`, `firstDepreciationOn`, Regeln der Fassung, Zeilen mit `from`, `amount`,
  `capped`, `insuredSum`, `precautionaryTotal`). Heute = `LocalDate.now(clock)` in
  Europe/Berlin.
- **Rationale**: eine Rechenstelle (T-A5); Frontend zeigt nur an; Druck nutzt dieselbe Seite.
- **Alternatives considered**: Berechnung im Frontend (abgelehnt: zweite Implementierung,
  Rundungsrisiko); eigener Endpunkt (abgelehnt: zweiter Aufruf je Seite ohne Nutzen).

## R6 Hinweis „gehört nach 2c“

- **Decision**: Im Frontend berechnet (Position in 2a/2b, `singleItem` vorhanden, eine
  Bedingung oder „gewerblich“ Ja); Positionsformular und Abschnitt Positionen zeigen ihn als
  `notice`. Kein Serverfehler (FR-018).
- **Rationale**: reine Anzeige aus vorhandenen Daten, wie die Hinweise aus 013.

## R7 Validierung

- **Decision**: `PositionValidator` prüft: `singleItem` nur im Toten Inventar und nur bei
  Betrag je Stück über der heute gültigen Wertgrenze (sonst `NOT_ALLOWED`), Pflicht dort
  (`REQUIRED`); in 2c Anzahl 1 (`SINGLE_ITEM_QUANTITY`), `firstDepreciationOn` Pflicht und ein
  1. Januar zwischen 1900 und laufendem Jahr + 1 (`INVALID_DATE`); in 2a/2b kein
  `firstDepreciationOn`; Zusatzfelder nur bei Art „Allgemein“; Formate wie 010/011 (Kennzeichen,
  Nummer, Baujahr); `acquiredOn` nicht in der Zukunft; `price` wie Betrag (> 0, zwei
  Nachkommastellen). Regeln: Wertgrenze und Untergrenze 1 bis 999.999.999 €, Untergrenze ≤
  Wertgrenze, Anteil 1–99 %, Satz 0,1–100 %, eine Nachkommastelle.
- **Rationale**: Konstitution II, FR-005, FR-007, FR-015; Feldfehler, nie still korrigiert.
- **Hinweis**: Sinkt die Wertgrenze oder steigt sie über einen gespeicherten Betrag, bleibt die
  gespeicherte Position gültig; geprüft wird nur beim Speichern der Position.

## R8 Aufbewahrung, Änderungsprotokoll, Export

- **Decision**: `commercialOperation` und `positions.*.singleItem.*` sind pflichtig bis X+10
  (`RetentionFields`, `MandateRetentionService` behält sie). Das Änderungsprotokoll erfasst sie
  über `values()` wie `machine.*`. Export: `gewerblich` am Mandat, `positionen[].einzelstueck`
  mit allen Angaben, in beiden Exportarten; Exportversion bleibt 1 (nur neue optionale Felder,
  wie 011 und 014). Kein Plan, keine Werte zum Stichtag (FR-016).

## R9 Optierend

- **Decision**: Plan und Werte heute erhalten die Kennzeichnung nach 018 (`valueBasis` für
  `deadStockSingleItems` und `precautionaryCover`, also netto bei optierenden Mandaten). Der
  Preis trägt den Hinweis aus 018 wie der Betrag.

## R10 Tests und E2E

- **Decision**: Backend und Vitest wie in plan.md; E2E `us38-einzelstueck-abschreibung.spec.ts`
  mit Konto `e2e.92` (Einzelstück in 2c anlegen, Plan sichtbar; Position in 2a mit Bedingung →
  Hinweis) und Administrator `e2eadmin.19` (Regeln ansehen, einen Zeitraum ab einem fernen
  künftigen Datum anlegen, damit andere Tests unberührt bleiben). CI-Seeds bis `e2e.92` und
  `e2eadmin.19`. Datum „Erste Abschreibung zum“ in E2E in der Vergangenheit, damit der Plan
  Zeilen bis heute zeigt.

## R11 Nachträge aus dem Code-Review

- Einzelstück-Angaben unter der heutigen Wertgrenze sind erlaubt (nicht mehr `NOT_ALLOWED`),
  Pflicht bleiben sie darüber; das Formular zeigt gespeicherte Angaben weiter an.
- `commercialOperation` wird als `true` oder `null` gespeichert („Nein“ = keine Angabe), damit
  unverändertes Speichern nichts protokolliert.
- Die Umrechnung auf optierend rechnet auch den Preis eines Einzelstücks netto (auf Cent).
- Die Anzahl bleibt im Formular sichtbar; eine Anzahl über 1 in 2c lehnen Formular und Server ab.
- Fehlen die Regeln im Formular, erklärt eine Meldung den Serverfehler `singleItem` `REQUIRED`.

