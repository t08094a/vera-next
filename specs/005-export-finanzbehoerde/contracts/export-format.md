# Aufbau der Exportdatei

Verbindlich für `export.json` und `schema.json` im verschlüsselten ZIP-Archiv (FR-009, FR-010,
FR-012; research R3, R4). Das JSON Schema im Archiv wird aus dieser Beschreibung erzeugt; ein
Vertragstest prüft jeden Testexport dagegen (SC-004).

## Archiv

| Datei | Inhalt |
|-------|--------|
| `export.json` | Kopf, Mandate, Verlauf; UTF-8 ohne BOM |
| `schema.json` | JSON Schema (Draft 2020-12) von `export.json` mit `description` je Feld |
| `LIESMICH.txt` | Öffnen mit 7-Zip o. ä. (AES-256), Aufbau, Prüfung der Kontrollsummen |

Verschlüsselung: AES-256 nach WinZip-AES für jeden Eintrag, Kompression Deflate. Dateiname des
Archivs: `vera-export-<JJJJ-MM-TT>-finanzbehoerde.zip` bzw. `…-vollexport.zip`.

## `export.json`

```text
{
  "format": "vera-export",
  "version": 2,
  "art": "FINANZBEHOERDE" | "VOLLEXPORT",
  "erzeugtAm": "2027-03-01T09:15:00Z",
  "umfang": { "typ": "ALLE" | "VERTRAUENSPERSON" | "ZEITRAUM",
              "vertrauensperson"?: "vp-ab12cd34", "von"?: "2021-01-01", "bis"?: "2025-12-31" },
  "kontrollsummen": { "mandate": 1234, "verlauf": 5678, "summeVersicherungssummen": "123456789.00" },
  "mandate": [ Mandat, … ],
  "verlauf": [ Verlaufseintrag, … ]
}
```

Version 2 (seit [028 FR-025](../../028-mandatsliste-filtern/spec.md#fr-025)): Firma, Vorname und Nachname
stehen einzeln; Version 1 hatte dafür ein Feld `versicherungsnehmer.name`.

### Mandat (beide Arten)

| Feld | Typ | Pflicht | Bedeutung |
|------|-----|---------|-----------|
| `mandatsnummer` | Ganzzahl | ja | Versicherungsscheinnummer, 10000–99999 |
| `status` | Text | ja | `AKTIV`, `GEKUENDIGT` (aktiv mit Beendigung), `ARCHIVIERT` (wirksamer Status, 001) |
| `eingeschraenkt` | Wahrheitswert | ja | nach 004 FR-010 eingeschränkt |
| `nichtPflichtigeAngabenGeloescht` | Wahrheitswert | ja | nach 004 FR-003 reduziert |
| `versicherungsnehmer.firma` | Text | nein | Firma; fehlt bei einer Person |
| `versicherungsnehmer.vorname` | Text | nein | nur zusammen mit `nachname` |
| `versicherungsnehmer.nachname` | Text | nein | fehlt nur, wenn `firma` angegeben ist |
| `anschrift.strasse`, `.hausnummer`, `.postleitzahl`, `.ort` | Text | ja | |
| `gueltigAb` | Datum | ja | |
| `lastschrift` | Wahrheitswert | ja | |
| `bankverbindung.kontoinhaber`, `.iban` | Text | bei Lastschrift | |
| `versicherungssummen.<art>` | Betrag (Text) | ja | je Art der neun Summen aus 001 (z. B. `erntewert`, `hausrat`); die vollständige Liste nennt `schema.json` |
| `versicherungssummen.gesamt` | Betrag (Text) | ja | |
| `beendigung.art` | Text | bei Beendigung | `KUENDIGUNG` (`ORDINARY`), seit 042 `KUENDIGUNG_ERWERBER_SOFORT` (`ACQUIRER_IMMEDIATE`) und `KUENDIGUNG_ERWERBER_JAHRESENDE` (`ACQUIRER_YEAR_END`) statt `KUENDIGUNG_TOD`, `AUSSCHLUSS` (`NON_PAYMENT`) |
| `beendigung.eingangAm` | Datum | bei Kündigung | Eingang der Kündigung |
| `beendigung.endetAm` | Datum | bei Beendigung | Vertragsende bzw. Tag des Ausschlusses |

### Zusätzlich nur im Vollexport (`VOLLEXPORT`)

| Feld | Typ | Bedeutung |
|------|-----|-----------|
| `zustaendig` | Text | Benutzerkennung der zuständigen Vertrauensperson |
| `versicherungsnehmer.telefon`, `.mobil`, `.email` | Text? | |
| `mitgliedSeit` | Datum? | |
| `bemerkungOeffentlich`, `bemerkungIntern` | Text? | |
| `optierend` | Wahrheitswert? | |
| `unterlagenAusgehaendigtAm` | Datum? | |
| `summenUeberprueftAm` | Datum? | seit 040: Tag, an dem die Versicherungssummen zuletzt ohne Änderung überprüft wurden |

Fehlt eine Angabe, weil sie nach 004 gelöscht ist, wird das Feld weggelassen, nicht mit `null`
gefüllt (FR-022).

### Position (seit 010, im Feld `positionen` eines Mandats)

`positionen` fehlt, wenn das Mandat keine Positionen hat. Fotos und die Bemerkung intern der
Positionen werden nie exportiert (010 FR-032).

| Feld | Typ | Pflicht | Bedeutung |
|------|-----|---------|-----------|
| `art` | Text | ja | `ALLGEMEIN`, `KFZ`, `MASCHINE` (seit 011) oder `ERNTEWERT` (seit 014) |
| `versicherungssumme` | Text | ja | Name der Summe wie in `versicherungssummen` (z. B. `totesInventar`) |
| `titel` | Text | ja | |
| `betrag` | Betrag (Text) | ja | Betrag je Stück |
| `anzahl` | Ganzzahl | ja | |
| `fahrzeug.kennzeichen`, `.fin`, `.hersteller`, `.modell` | Text? | | nur bei `KFZ` |
| `fahrzeug.art` | Text? | | `PKW`, `LKW`, `ZUGMASCHINE`, `ANHAENGER`, `ARBEITSMASCHINE`, `KRAFTRAD`, `SONSTIGES` |
| `fahrzeug.erstzulassung` | Datum? | | |
| `maschine.fabrikat` | Text | ja bei `MASCHINE` | seit 011, nur bei `MASCHINE` |
| `maschine.typ`, `.seriennummer`, `.ausfuehrung` | Text? | | nur bei `MASCHINE` |
| `maschine.baujahr` | Ganzzahl? | | nur bei `MASCHINE` |
| `maschine.art` | Text? | | `BODENBEARBEITUNG_SAAT_PFLEGE`, `ERNTEMASCHINE`, `MAEHDRESCHER` (seit 021), `LADE_TRANSPORTGERAET`, `INNENWIRTSCHAFT_ANLAGEN`, `WERKSTATT`, `SONSTIGES` |
| `menge.wert` | Text? | ja mit `menge` | seit 011, bei `ALLGEMEIN` und `MASCHINE`; Dezimalzahl mit Punkt, höchstens drei Nachkommastellen |
| `menge.einheit` | Text? | ja mit `menge` | `T`, `DT`, `KG`, `M3`, `L`, `M2`, `M`, `KW` |
| `erntewert.fruchtart` | Text | ja bei `ERNTEWERT` | seit 014: `GETREIDE`, `STROH`, `FUTTER`, `HACKFRUECHTE`, `SONDERKULTUR`, `FUTTERZUKAUF`, `SILOMAIS`, `VORRAETE_ALTE_ERNTE`, `AUFRAEUMARBEITEN` |
| `erntewert.flaeche`, `.ertragJeHa` | Text? | | Fläche in ha und Ertrag je ha; Dezimalzahl mit Punkt, höchstens zwei Nachkommastellen |
| `erntewert.ertragseinheit` | Text? | | nur bei `SONDERKULTUR`: `DT`, `KG`, `T`, `L`, `STUECK` (sonst dt) |
| `erntewert.menge` | Text? | | dt bei `FUTTERZUKAUF`, m³ bei `SILOMAIS`; Format wie `flaeche` |
| `erntewert.preis` | Text? | | € je Einheit; bei optierenden Mandaten netto; Format wie `flaeche` |
| `gruppe` | Text? | | seit 015: Bezeichnung der Gruppe (Raum, Stall, Gruppe) wie in `gruppen`; fehlt ohne Gruppe; bei `hausrat` seit 016 immer vorhanden |
| `gebaeude` | Text? | | seit 016: Bezeichnung des Gebäudes der Gruppe wie in `gebaeude`; nur bei `hausrat` |
| `sortierung` | Ganzzahl? | | nur im Vollexport |
| `beschreibung`, `bemerkungExtern` | Text? | | nur im Vollexport |
| `vorlage` | Text? | | seit 037, nur im Vollexport: heutiger Titel der Positionsvorlage, aus der die Position entstand |

Änderungen an Positionen erscheinen nicht im `verlauf`; sie stehen im Änderungsprotokoll von
VERA.

### Gruppe (seit 015, im Feld `gruppen` eines Mandats)

`gruppen` fehlt, wenn das Mandat keine Gruppen hat. Auch Gruppen ohne Positionen erscheinen.
Seit 016 hat jedes Mandat unter `hausrat` je Gebäude die zwei Standardgruppen
(`SONSTIGES_HAUSRAT`, `NICHT_HAUSEIGENTUM`), deshalb ist `gruppen` bei jedem Mandat vorhanden.

| Feld | Typ | Pflicht | Bedeutung |
|------|-----|---------|-----------|
| `versicherungssumme` | Text | ja | Name der Summe wie in `versicherungssummen` |
| `gebaeude` | Text? | | seit 016: Bezeichnung des Gebäudes wie in `gebaeude`; nur bei `hausrat` |
| `art` | Text | ja | `WOHNZIMMER`, `ESSZIMMER`, `KUECHE`, `SCHLAFZIMMER`, `KINDERZIMMER`, `JUGENDZIMMER`, `FREMDENZIMMER`, `NAEH_BUEGELZIMMER`, `BAD_WC`, `FLUR_DIELE`, `ARBEITSZIMMER`, `KELLER`, `DACHBODEN`, `GARAGE`, `SONSTIGER_RAUM` (nur `hausrat`), `RINDERSTALL`, `SCHWEINESTALL`, `SONSTIGER_STALL` (nur `totesInventar`), `GRUPPE`; seit 016 die Standardgruppen `SONSTIGES_HAUSRAT` („Sonstiges häusliches Inventar“) und `NICHT_HAUSEIGENTUM` („Nicht Hauseigent. o. häusliches Inventar“), nur `hausrat` |
| `bezeichnung` | Text | ja | Bezeichnung der Gruppe; so in `positionen[].gruppe` (bei `hausrat` zusammen mit `gebaeude`) |
| `sortierung` | Ganzzahl? | | nur im Vollexport |

### Gebäude (seit 016, im Feld `gebaeude` eines Mandats)

`gebaeude` ist bei jedem Mandat vorhanden, mit mindestens einem Eintrag, in der Reihenfolge der
Gebäude; der erste Eintrag ist das erste Gebäude („Wohnhaus“, solange nicht umbenannt). Die
Anzeige blendet ein einzelnes Gebäude aus, der Export enthält es immer.

| Feld | Typ | Pflicht | Bedeutung |
|------|-----|---------|-----------|
| `bezeichnung` | Text | ja | eindeutig im Mandat; so in `gruppen[].gebaeude` und `positionen[].gebaeude` |

### Version (seit 020, im Feld `versionen` eines Mandats)

`versionen` enthält die abgeschlossenen Versionen des Versicherungsscheins, älteste zuerst; es
fehlt ohne abgeschlossene Version. Die Angaben des Mandats sind die der am Tag des Exports
geltenden Version mit den aktuellen Stammdaten. Beim Export für die Finanzbehörde fehlen Mandate
ohne geltende Version; der Vollexport enthält sie mit `entwurf: true`.

| Feld | Typ | Pflicht | Bedeutung |
|------|-----|---------|-----------|
| `nummer` | Ganzzahl | ja | ab 1, lückenlos je Mandat |
| `gueltigAb` | Datum | ja | ab wann die Version gilt |
| `abgeschlossenAm` | Zeitpunkt | ja | Abschluss |
| `aufgehobenAm` | Zeitpunkt | nein | seit 045: Zeitpunkt der Aufhebung; die Version zählt für keinen Stichtag mehr |
| `aufhebungsgrund` | Text | mit `aufgehobenAm` | `RUECKNAHME` (Kündigung zurückgenommen) oder `IRRTUEMLICH_ERFASST` |
| `art` | Text | ja | `NEUAUFNAHME`, `ERHOEHUNG`, `REDUZIERUNG`, `DATENAENDERUNG` |
| `gesamtsummeNeu`, `gesamtsummeAlt` | Betrag | ja | Gesamtsumme dieser und der vorigen Version |
| `zusammenfassung` | Liste | ja | je Eintrag `element` (`POSITION`, `GRUPPE`, `GEBAEUDE`, `ANGABE`), `id`?, `aenderung` (`HINZUGEKOMMEN`, `GEAENDERT`, `UMBENANNT`, `ENTFERNT`), `bezeichnung`?, `feld`?, `alterWert`?, `neuerWert`?; bei `FINANZBEHOERDE` nur Felder mit Aufbewahrungspflicht |

### Verlaufseintrag

| Feld | Typ | Bedeutung |
|------|-----|-----------|
| `mandatsnummer` | Ganzzahl | |
| `zeitpunkt` | Zeitpunkt | ISO 8601, UTC |
| `vorgang` | Text | `ANGELEGT`, `GEAENDERT`, `GEKUENDIGT`, `ARCHIVIERT`, seit 020 `VERSION_GEOEFFNET`, `VERSION_ABGESCHLOSSEN`, `VERSION_VERWORFEN`, `ZURUECKGESETZT`, seit 024 `UEBERNOMMEN`, seit 030 `KUENDIGUNG_IRRTUEMLICH_ERFASST`, `RUECKNAHME_IRRTUEMLICH_ERFASST`, seit 039 `AUSHAENDIGUNG_BERICHTIGT`, seit 040 `SUMMEN_UEBERPRUEFT`, seit 042 `VERSICHERUNGSNEHMER_GEWECHSELT`, `WECHSEL_ZURUECKGENOMMEN`, seit 045 `AUF_NULL_GESETZT`, seit 049 `UEBERGEBEN`, … wie im Änderungsprotokoll |
| `feld` | Text | Feldname wie in `mandate` (Punktschreibweise) |
| `alterWert`, `neuerWert` | Text? | Werte als Text; Beträge mit zwei Nachkommastellen |

Bei `FINANZBEHOERDE` nur Einträge zu Feldern der Tabelle „Mandat (beide Arten)“ und zu Feldern, die nur im
Verlauf vorkommen, darunter seit 030 `beendigung.ruecknahmeEingegangenAm` (Datum, Eingang der Rücknahme einer
Kündigung). Die Berichtigung der Aushändigung steht nur im Verlauf des Vollexports, mit `unterlagenAusgehaendigtAm`
und seit 039 `unterlagenAusgehaendigtBegruendung` (Text, nur im Verlauf). Ebenso steht die Überprüfung der Summen nur im Verlauf des
Vollexports, mit `summenUeberprueftAm` und seit 040 `summenUeberprueftVermerk` (Text, nur im Verlauf). Seit 042 kommen
`versicherungsnehmerwechsel.grund` (`HOFUEBERGABE`, `ERBFALL`), `.uebergangAm`, `.kenntnisAm` und `.lastschriftBisheriger` (nur beim Widerruf nach einer
Kündigung des Erwerbers) dazu, im Vollexport auch `.unterlagenAusgehaendigtAm`. Seit 045 nennt
`version.aufgehoben` die Nummer der aufgehobenen Version, als alten Wert, wenn sie wieder gilt. Eine Übergabe an eine andere Vertrauensperson (`UEBERGEBEN`) steht seit 049
nur im Verlauf des Vollexports, mit `uebergabe.grund` (`WUNSCH_DES_MITGLIEDS`, `UMZUG_DES_MITGLIEDS`, `NACHFOLGE`, `AUSFALL`,
`ANDERER_GRUND`) und ohne die Personen. Eingescannte Schreiben sowie ihr Ablegen, Ersetzen und Entfernen stehen in keinem Export (030 FR-032).

## Regeln

- Beträge: Text `^[0-9]+\.[0-9]{2}$`, keine Rundung; Datum: `JJJJ-MM-TT`; Zeitpunkt: ISO 8601 mit `Z`.
- Reihenfolge: Mandate nach Mandatsnummer, Verlauf nach Mandatsnummer und Zeitpunkt.
- Kontrollsummen: Zahl der Einträge in `mandate` und `verlauf`; Summe von
  `versicherungssummen.gesamt` über alle Mandate.
