# Research: Erntewert-Berechnung

**Feature**: 014-erntewert-berechnung · **Stand**: 2026-12-17

Jede Entscheidung mit Begründung und verworfenen Alternativen. Fachliche Grundlage sind das
Altsystem (Xojo, `Calculate1Erntewerte`), die Klärungen in [spec.md](spec.md) und die unten
genannten Quellen (abgerufen am 2026-12-17).

## R1 Positionsart und Fruchtart

**Entscheidung**: neue Positionsart `HARVEST` mit Angaben `harvest` (`HarvestDetails`), wie
`machine` bei `MACHINE` (011). Fruchtarten als Aufzählung `cropType`:

| Fruchtart | Code | Eingaben | Betrag |
|---|---|---|---|
| Getreide | `GRAIN` | `area`, `yieldPerHectare`, `price` | Fläche × Ertrag × Preis |
| Stroh | `STRAW` | wie Getreide | wie Getreide |
| Futter | `FORAGE` | wie Getreide | wie Getreide |
| Hackfrüchte | `ROOT_CROPS` | wie Getreide | wie Getreide |
| Sonderkultur | `SPECIAL_CROP` | wie Getreide und `yieldUnit` | wie Getreide |
| Futterzukauf | `PURCHASED_FEED` | `quantity` (dt), `price` | Menge × Preis |
| Silomais | `SILAGE_MAIZE` | `quantity` (m³), `price` | Menge × Preis |
| Vorräte aus alter Ernte | `OLD_HARVEST_STOCKS` | keine, Betrag von Hand | Betrag |
| Aufräumarbeiten | `CLEARANCE_WORK` | keine, Betrag von Hand | Betrag |

Einheit der Sonderkultur `yieldUnit`: `QUINTAL`, `KILOGRAM`, `TONNE`, `LITRE`, `PIECE`. Die ersten
vier sind dieselben Codes wie `MeasureUnit` aus 011; `PIECE` ist neu und nur hier zulässig.
Die Einheiten von Getreide und Co. (ha, dt je ha, € je dt), Futterzukauf (dt) und Silomais (m³)
stehen fest und werden nicht gespeichert.

`HARVEST` gehört nur zur Summe `harvestValue` und umgekehrt (FR-001). Bei neuen Positionen
und beim Wechsel der Summe einer Position prüft der Server beides:
`kind` ≠ `HARVEST` unter `harvestValue` → 422 `KIND_NOT_ALLOWED` am Feld `kind`;
`HARVEST` unter einer anderen Summe → 422 `KIND_NOT_ALLOWED` am Feld `insuredSum`. Bestehende
`GENERAL`- und `MACHINE`-Positionen unter `harvestValue` lassen sich weiter ändern, solange sie
dort bleiben (Edge Case der Spezifikation). Die Art einer bestehenden Position ist nicht
änderbar (wie 010).

**Verworfen**: Fruchtart als eigene Positionsart je Zeile (neun Arten, unübersichtlich);
Erntewert als Unterfeld von `GENERAL` (Betrag dann von Hand, widerspricht FR-005);
`measure` aus 011 für die Eingaben (eine Menge reicht nicht für Fläche × Ertrag × Preis).

## R2 Rechnung

**Entscheidung**: `BigDecimal` am Server, `BigInt` in Hundertsteln im Frontend (nur Anzeige
vor dem Speichern). Fläche, Ertrag und Menge haben höchstens zwei Nachkommastellen, Preise
höchstens zwei (FR-004). Das Produkt hat höchstens sechs Nachkommastellen und ist exakt; es
wird einmal auf Cent gerundet (`HALF_UP`). Beispiel aus US1-4: 12,5 × 65,5 × 18,40 =
15.065,000 → 15.065,00 €.

Bei optierenden Mandaten (FR-010):

1. Nettopreis = Preis × 1000 ÷ (1000 + Satz in Zehntelprozent), `HALF_UP` auf Cent
   (18,40 € bei 7 % → 17,196… → 17,20 €).
2. Ungerundeter Wert = Fläche × Ertrag × Nettopreis bzw. Menge × Nettopreis, auf Cent
   (12,5 × 65,5 × 17,20 = 14.082,50 €).
3. Betrag = ungerundeter Wert auf volle 50 € aufgerundet (`CEILING`): 14.100,00 €.

Bei der Umstellung auf optierend (010 FR-030) rechnet `PositionVatConversion` für berechnete
Erntewerte die Schritte 1–3 aus dem gespeicherten Bruttopreis; für Vorräte und Aufräumarbeiten
gilt die bisherige Regel (Betrag netto, auf 50 € aufgerundet). Neue und geänderte berechnete
Erntewerte eines optierenden Mandats: Der eingegebene Preis gilt bereits als Nettopreis
(Schritt 1 entfällt), Schritte 2 und 3 gelten.

Der ungerundete Wert wird nicht gespeichert; die Antwort enthält ihn als
`harvest.unroundedAmount`, berechnet aus den gespeicherten Eingaben (nur wenn das Mandat
optierend ist, sonst gleich dem Betrag und weggelassen). Betrag über 999.999.999,99 € → 422
`TOO_LARGE` am Feld `amount` (wie 010).

**Verworfen**: Gleitkomma (Rundungsfehler, Konstitution II); Rundung der Zwischenergebnisse
(Fläche × Ertrag) auf zwei Stellen (weicht vom Altsystem ab).

## R3 Übernahme des Betrags

**Entscheidung**: Für berechnete Fruchtarten ignoriert der Server ein mitgesendetes `amount`
(FR-005); `quantity` ist immer 1, ein anderer Wert → 422 `OUT_OF_RANGE` am Feld `quantity`. Für
`OLD_HARVEST_STOCKS` und `CLEARANCE_WORK` ist `amount` Pflicht wie bei `GENERAL`; Eingaben von
Fläche, Ertrag, Menge oder Preis → 422 `NOT_ALLOWED` am jeweiligen Feld (Positivliste je
Fruchtart, Konstitution II).

**Verworfen**: Betrag stillschweigend überschreiben, wenn er nicht passt, aber anzeigen (für
die Vertrauensperson nicht nachvollziehbar).

## R4 Titel

**Entscheidung**: Fehlt der Titel, setzt der Server den Namen der Fruchtart („Getreide“,
„Vorräte aus alter Ernte“ …), FR-006. Bei `SPECIAL_CROP` ist der Titel Pflicht (FR-003,
„Hopfen“), sonst `REQUIRED` am Feld `title`.

## R5 Spanne der Aufräumarbeiten

**Entscheidung**: im Dokument `sum_limits` aus 013 zwei weitere Felder
`harvestClearanceMinPercent` (Vorgabe 7.5) und `harvestClearanceMaxPercent` (Vorgabe 30),
Format `^[0-9]{1,3}(\.[0-9])?$`, Bereich 0 bis 100, Untergrenze < Obergrenze (sonst 422
`OUT_OF_RANGE` am Feld `harvestClearanceMinPercent`). Gemeinsame Version mit dem Höchstanteil;
`PUT /api/admin/organisation/sum-limits` nimmt alle drei Werte (der Body wird vollständig,
Version 1.17.0). Verlauf als eigenes Feld `HARVEST_CLEARANCE_RANGE` (Wert „7,5–30“). Der Hinweis
(FR-007) entsteht nur im Frontend wie die Hinweise aus 013 (`sumLimits.ts`): Anteil =
Aufräumarbeiten ÷ Summe 1, Vergleich in Zehntelprozent über Kreuzmultiplikation, Grenzen
einschließlich. Summe 1 = 0 €: kein Hinweis; Summe 1 > 0 € ohne Aufräumarbeiten: Hinweis
„unter 7,5 %“ (Edge Case). Der Hinweis erscheint nur, wenn Summe 1 aus Erntewert-Positionen besteht; eine von Hand
eingetragene Summe 1 sagt nichts über die Aufräumarbeiten (bei der Umsetzung ergänzt).

**Verworfen**: eigenes Dokument (zweite Version, zweiter Verlauf für dieselbe Seite); Prüfung
am Server (die Spezifikation verlangt nur einen Hinweis).

## R6 Referenzerträge (Destatis GENESIS-Online)

Quelle: [GENESIS-Webservices Einführung](https://genesis.destatis.de/datenbank/online/docs/GENESIS-Webservices_Einfuehrung.pdf),
[Open Data GENESIS-Online](https://www.destatis.de/DE/Service/OpenData/genesis-api-webservice-oberflaeche.html).

**Entscheidung**:

- Abruf `POST https://genesis.destatis.de/genesisWS/rest/2020/data/tablefile`,
  `Content-Type: application/x-www-form-urlencoded`; der persönliche API-Token (32 Zeichen) geht
  im Header `username`, `password` bleibt leer (laut Einführung kein Passwort bei Token).
  Parameter: `name=41241-0001` (Feldfrüchte: Deutschland, Jahre, Fruchtarten; Anbaufläche,
  Hektarertrag, Erntemenge), `area=all`, `startyear` = laufendes Jahr − 2, `format=ffcsv`,
  `language=de`, `compress=false`. Ohne Token antwortet der Dienst 401 (geprüft 2026-12-17,
  Code 15). Tabellenkennung und Spaltennamen prüft die erste Umsetzungsaufgabe
  gegen eine echte Antwort und hält sie in einer Test-Fixture fest (dafür braucht
  es den Token in der Entwicklungsumgebung, siehe R11).
- Token aus der Umgebungsvariablen `VERA_GENESIS_TOKEN` (Konstitution I, nie im Repository, nie
  im Log). Ohne Token kein Abruf, Status „nicht eingerichtet“.
- Zuordnung (FR-013): Getreide ← „Getreide zur Körnergewinnung insgesamt“; Hackfrüchte ←
  „Kartoffeln“ und „Zuckerrüben“ (beide angezeigt); Silomais ← „Silomais“ (dt/ha Grünmasse,
  angezeigt als Hinweis zur Menge, da Silomais in m³ erfasst wird); Futter ← „Klee, Kleegras,
  Luzerne“ bzw. „Grasanbau auf dem Ackerland“, soweit die Tabelle sie enthält; Stroh wird
  amtlich nicht erhoben (kein Wert). Je Fruchtart der Wert des neuesten Erntejahrs mit Zahl.
- Plausibilität (FR-015): Einheit dt/ha, Erntejahr ≤ laufendes Jahr und ≥ laufendes Jahr − 3,
  Bereiche Getreide 20–150, Kartoffeln 150–700, Zuckerrüben 300–1.200, Silomais 150–800,
  Futter 20–200 dt/ha. Eine Fruchtart außerhalb → der ganze Abruf wird abgelehnt (Grund
  `IMPLAUSIBLE`), die bisherigen Werte bleiben.
- Lizenz: [Datenlizenz Deutschland – Namensnennung – 2.0](https://www.govdata.de/dl-de/by-2-0);
  Anzeige „Quelle: Statistisches Bundesamt (Destatis), GENESIS-Online, Tabelle 41241-0001,
  Datenlizenz by-2-0“ (FR-014).

**Stand der Umsetzung (2026-12-17)**: Laut Einführung liefert `ffcsv` englische Spaltennamen
(`time`, `value`, `value_unit`, `value_variable_label`, `*_variable_attribute_label`), einen Wert
je Zeile und je nach Größe eine ZIP-Datei; `GenesisYields` liest beides. Die echte Antwort ist
noch nicht geprüft (es fehlt der Token in der Entwicklungsumgebung); bis dahin folgt die
Fixture der Dokumentation (T035).

**Verworfen**: Abruf über `GET` mit Zugangsdaten in der URL (von Destatis abgeschaltet, und
Token im Log des Proxys); Landesdatenbank Bayern (Spezifikation nennt Deutschland).

## R7 Referenzpreise (LfL-Preistelegramm)

Quellen: [Übersichtsseite](https://www.lfl.bayern.de/iba/agrarmarkt/356221/index.php), Ausgaben
Januar, Juni und November 2026 (abgerufen 2026-12-17).

Befund:

- Die Übersichtsseite verlinkt die aktuelle Ausgabe und die Vormonate mit Linktext
  „LfL Preistelegramm <Monat> <Jahr>“. Dateipfade wechseln: `/mam/cms07/iba/dateien/lfl-preistelegramm_2026-11.pdf`,
  `…_2026_02.pdf`, `/mam/cms07/iba/bilder/lfl-preistelegramm__januar_2026.pdf`.
- Das Telegramm enthält Fleisch, Milch und „Tabelle 3: Getreide und Ölsaaten“ in €/dt mit den
  Zeilen **B-Weizen, Braugerste, Futtergerste, Körnermais, Raps, Sojabohnen** und Spalten der
  letzten drei Kalenderwochen, Vorwoche in %, Vorjahr, Vorjahr in %. Werte mit einer
  Nachkommastelle („16,5“). Zusatz: „netto, konventionelle Ware, frei Lager Erfasser. Quelle:
  BBV Marktberichtstelle“. Kopfzeile „LfL-Preistelegramm für <Monat> <Jahr>“,
  „Bearbeitungsstand <Datum>“.
- **Es gibt keine Preise für Stroh, Futter, Silomais oder Hackfrüchte.**
- Geprüft am echten PDF (Ausgabe November 2026, 1 Seite, 500 KB, Text-PDF): Kopfzeile
  „LfL-Preistelegramm für November 2026“, „Tabelle 3: Niveau und Änderungen der Preise für
  Getreide und Ölsaaten“ mit KW46–KW48, „Bearbeitungsstand: 01.12.2026“ in der Fußzeile. Die
  Nummern von Tabellen und Abbildungen wechseln zwischen Ausgaben; zwischen den Zahlen einer
  Zeile kann Fremdtext stehen („Details: …“). Der Parser sucht deshalb nach Text, nicht nach
  Nummern, und überspringt Zeilen ohne Zahl.

**Entscheidung**:

- Auffinden: Übersichtsseite laden (≤ 1 MB, 10 s), nur Links auf demselben Origin
  `https://www.lfl.bayern.de` mit Pfad `^/mam/cms07/iba/(dateien|bilder)/[a-z0-9._-]{1,120}\.pdf$`
  und Linktext `LfL[- ]Preistelegramm,? <Monat> <Jahr>`; neueste nach Monat/Jahr aus dem
  Linktext. Sonst Ablehnung `PAGE_CHANGED` (Muster `BundesbankPage`, 007 R12).
- Laden: höchstens 5 MB, 60 s; Prüfung auf `%PDF-` am Anfang.
- Auslesen mit Apache PDFBox 3.0.8 (`PDFTextStripper`, nur Text, höchstens 10 Seiten,
  Speicher begrenzt mit `MemoryUsageSetting.setupMainMemoryOnly(32 MB)`); keine Ausführung
  von Skripten, keine Formulare, keine Bilder. Ohne KI (Spezifikation).
- Auswertung: Ausgabemonat aus „für <Monat> <Jahr>“, muss zum Linktext passen. Im Abschnitt
  ab „Getreide und Ölsaaten“ je erwarteter Zeile die dritte Zahl (aktuelle Kalenderwoche) als
  €/dt; die Kalenderwoche aus dem Spaltenkopf wird mitgespeichert. Fehlt eine Zeile oder ist
  eine Zahl nicht lesbar → Ablehnung `ROW_MISSING`.
- Plausibilität (FR-018): Getreide 5–100 €/dt, Raps und Sojabohnen 10–150 €/dt; Ausgabe nicht
  älter als die letzte übernommene und nicht nach dem laufenden Monat. Ablehnung der ganzen
  Ausgabe mit Grund `IMPLAUSIBLE`; bisherige Werte bleiben. Dieselbe Ausgabe wird nur einmal
  übernommen.
- Zuordnung (FR-020): Getreide ← alle vier Getreidezeilen und Raps, Sojabohnen (als Liste,
  die Vertrauensperson wählt selbst); Futterzukauf ← Futtergerste; andere Fruchtarten: kein
  Referenzpreis. Hinweis immer „netto (ohne Umsatzsteuer)“, da das Telegramm Nettopreise nennt.
- Quelle in der Anzeige: „LfL-Preistelegramm 11/2026 (KW 47), Quelle: LfL Bayern; Datenbasis:
  BBV-Marktberichtstelle, AMI, LfL-IBA, LfL-IQE“.

**Prüfung gegen die echte Quelle (2026-12-17, T035)**: `LfLOverviewPage` fand auf der
Übersichtsseite die Ausgabe 11/2026 (`/mam/cms07/iba/dateien/lfl-preistelegramm_2026-11.pdf`),
`PriceTelegram` las KW 48, Bearbeitungsstand 01.12.2026 und sechs Preise (B-Weizen 19,0,
Braugerste 20,6, Futtergerste 17,3, Körnermais 24,3, Raps 50,9, Sojabohnen 51,6 €/dt).

**Verworfen**: feste Dateinamen (wechseln); Auslesen über Seitenkoordinaten (bricht bei
kleinen Layoutänderungen); KI-gestütztes Auslesen, BayMIS, AMI (Jochen 2026-12-17).

## R8 Nutzungsrechte der LfL

Befund: Das Impressum der LfL verweist auf die
[Urheberrechtsseite des StMELF](https://www.stmelf.bayern.de/service/124874/index.php):
Inhalte nur zum eigenen Gebrauch nach § 53 UrhG; Vervielfältigung oder Veröffentlichung in
anderen elektronischen Werken nur mit Einwilligung der für den Inhalt Verantwortlichen. Eine
offene Lizenz gibt es nicht.

**Entscheidung**: VERA speichert nur einzelne Zahlen mit Quellenangabe, nie das PDF, und zeigt
sie nur angemeldeten Vertrauenspersonen. Trotzdem holt der Betreiber vor dem Einschalten die
schriftliche Einwilligung der LfL ein (marktinformation@lfl.bayern.de). Der Abruf ist deshalb
standardmäßig aus (`VERA_REFERENCE_PRICES_DOWNLOAD=false`) und wird erst nach der Einwilligung
eingeschaltet; ohne Werte zeigt VERA keine Referenzpreise (FR-015 sinngemäß). Offener Punkt
R-21 in `docs/risk-acceptance.md` (Status „offen“ bis zur Einwilligung).

**Verworfen**: Einschalten ohne Einwilligung (Rechtsrisiko); PDF als Test-Fixture ins
Repository (Vervielfältigung): Die Tests erzeugen ein synthetisches PDF gleichen Aufbaus mit
PDFBox.

## R9 Zeitplan

**Entscheidung**: ein Job im neuen Modul, täglich 06:15 Europe/Berlin an den Tagen 3 bis 10
(`0 15 6 3-10 * *`). Ist die Ausgabe des Vormonats schon übernommen, tut er für die Preise
nichts; die Erträge holt er einmal im Monat (erster erfolgreicher Lauf). Jeder Versuch wird mit
Zeitpunkt und Ergebnis im Status festgehalten (FR-016). Schalter
`VERA_REFERENCE_YIELDS_DOWNLOAD` und `VERA_REFERENCE_PRICES_DOWNLOAD` (Vorgabe `false`, wie
`VERA_BANK_DIRECTORY_DOWNLOAD`).

Hinweis auf das letzte Update (FR-021): hervorgehoben, wenn die letzte übernommene Preisausgabe
mehr als zwei Monate vor dem laufenden Monat liegt (z. B. Ausgabe 09/2026 im Dezember 2026).

## R10 Modul

**Entscheidung**: neues Modul `reference` („Referenzwerte“): Abruf, Prüfung, Speicherung und
Lesen der Referenzerträge und -preise. Es hängt von `shared` und `audit` (Sicherheitsereignis
bei Ablehnung) ab; `mandate` und `organisation` hängen nicht davon ab (das Frontend liest die
Werte direkt). Sammlungen `reference_yields` (aktueller Stand je Fruchtart),
`reference_price_issues` (Historie, FR-019) und `reference_status` (ein Dokument: letzte
Versuche, Gründe). Keine Personendaten, keine Verschlüsselung nötig; keine Löschfrist (Historie
ist klein: zwölf Dokumente im Jahr).

Abweichung von 007 FR-017 (FR-018 „wie 007“): kein eigener Hinweis mit Bestätigung je
Administrator, sondern eine hervorgehobene Ablehnung auf der Seite „Prüfgrenzen“, bis eine
spätere Ausgabe übernommen ist. Referenzwerte sind nur Orientierung und ändern keine Daten;
ein Bestätigungsablauf wäre unverhältnismäßig (Konstitution VIII).

**Verworfen**: Ablage im Modul `banking` (fachfremd) oder `organisation` (Einstellungen, keine
externen Daten).

## R11 Netz

Produktion braucht ausgehend `genesis.destatis.de:443` und `www.lfl.bayern.de:443` (wie
`www.bundesbank.de` für 007, `docs/operations`). Seit 2026-12-17 sind beide in der
Cloud-Entwicklungsumgebung freigegeben (Jochen); die automatischen Tests laufen trotzdem mit
Fixtures und einem lokalen HTTP-Server. Die Prüfung gegen echte
Antworten ist eine eigene Aufgabe (manuell oder nach Freigabe der Hosts).

## R12 Export, Protokoll, Aufbewahrung

**Entscheidung**: Export (005) bekommt die Gruppe `erntewert` (`fruchtart`, `flaeche`,
`ertragJeHa`, `ertragseinheit`, `menge`, `preis`); Änderungsprotokoll mit Pfaden
`positions.<id>.harvest.<feld>`; Aufbewahrung `MANDATORY` (bis X+10) wie Betrag und Titel
(FR-009). Referenzwerte werden nie in Mandaten gespeichert (FR-014, FR-020).

## R13 Abhängigkeit PDFBox

**Entscheidung**: `org.apache.pdfbox:pdfbox:3.0.8` (Apache-2.0) nur im Modul `reference`, in
`libs.versions.toml` mit fester Version und `verification-metadata.xml`. ADR 0016 hält fest:
Parsen fremder PDFs ist Angriffsfläche; Gegenmaßnahmen Größenlimit, Seitenlimit,
Speicherlimit, Zeitlimit, nur Text, eigener Thread mit Abbruch, Abhängigkeitsprüfung in CI
(SAST-Job).

**Verworfen**: eigener PDF-Parser (unsicherer und aufwändiger); externes Werkzeug `pdftotext`
(zusätzlicher Prozess im Container).
