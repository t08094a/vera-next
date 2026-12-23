# Research: Mandate aus dem Altsystem übernehmen (024)

Grundlage: [spec.md](spec.md), Stand nach `/speckit-clarify` am 2026-12-23. Gelesen wurden der
Artikelkatalog und die Umschlüsselung (`vera_template.sql`), die Tabellendefinitionen und der als
Text lesbare Xojo-Quellcode des Altsystems sowie, nur als Zählungen ohne Inhalte, die 50
entschlüsselten Datenbanken einer Sicherung. Keine Mitgliederdaten stehen in diesem Dokument oder im
Repository.

## R1 Entschlüsselung in Java

**Decision**: `LegacyFileDecryptor` im Paket `mandate.internal.legacy` setzt das Verfahren von
`vera-decrypt` mit JCE um: je Seite (4096 Byte, Seitennummer 1-basiert) `AES/OFB/NoPadding` mit
dem 16-Byte-Schlüssel und der Seitennummer als 32-Bit little endian mit 12 Nullbytes als IV (das
Werkzeug bildet denselben OFB-Strom von Hand durch wiederholtes Verschlüsseln; seit der Prüfung
durch SonarCloud am 2026-12-23 nutzt VERA next den OFB-Modus der JCE direkt); die Bytes 16 bis 23 der ersten Seite bleiben unverändert. Danach muss das Ergebnis mit
`SQLite format 3\0` beginnen, sonst `FILE_UNREADABLE`. Eingaben, deren Länge kein Vielfaches von
4096 ist, werden abgelehnt.

Der Schlüssel kommt aus `vera.legacy-import.key` (Umgebung `VERA_LEGACY_IMPORT_KEY`), genau 16
Zeichen, als Byte-Array gehalten, nie geloggt; `toString` zeigt nichts. Ohne Schlüssel gibt es den
Import nicht (FR-001).

**Rationale**: Keine neue Abhängigkeit; das Verfahren ist im Werkzeug belegt. Der OFB-Modus ohne
Authentisierung ist das Format des Altsystems und wird nur gelesen; die Prüfung des
Datenbankkopfs und der eigene Leser mit Grenzen fangen falsche oder manipulierte Dateien ab.

## R2 SQLite nur im Speicher lesen: eigener Leser

**Decision**: Ein kleiner, nur lesender Leser des SQLite-Dateiformats (`SqliteReader`) in reinem
Java: Kopf (Seitengröße, Textkodierung UTF-8), `sqlite_master`, Tabellen-B-Bäume (Innen- und
Blattseiten), Datensatzformat mit Varints und Serial Types (NULL, Ganzzahlen, Gleitkomma, Text,
Blob), Überlaufseiten. Die Textkodierung im Kopf muss UTF-8 sein (so legt Xojo die Dateien an);
andere Kodierungen werden abgelehnt. Gelesen werden nur die Tabellen `client`, `data`, `sums`,
`print`.
Schutz gegen manipulierte Dateien: jede Seitennummer in Grenzen, jede Seite höchstens einmal je
Durchlauf (Zyklen), Tiefe des Baums und Zahl der Zeilen begrenzt, Längen gegen die Seite geprüft;
jeder Verstoß ergibt `FILE_UNREADABLE`.

**Rationale**: Die Daten dürfen nur im Speicher entschlüsselt sein (FR-004). Die übliche Bibliothek
(sqlite-jdbc) braucht eine Datei oder eine native Bibliothek, die beim Start in ein temporäres
Verzeichnis entpackt wird; beides wollen wir nicht. Die Dateien sind klein (in der Stichprobe
90 KB, je Mandat unter 300 Positionen), der benötigte Teil des Formats ist überschaubar und gut
dokumentiert.

**Alternatives considered**: sqlite-jdbc mit `deserialize` (native Bibliothek, neue Abhängigkeit
mit Lieferkettenrisiko); entschlüsselte Datei in ein temporäres Verzeichnis (verboten nach FR-004).

## R3 ZIP-Pakete sicher lesen

**Decision**: `java.util.zip.ZipInputStream` über dem Anfragekörper im Speicher; jeder Eintrag
wird gelesen, nie auf die Festplatte geschrieben. Betrachtet werden nur Einträge auf `.vera` ohne
Verzeichnisanteil mit `..`, ohne führenden Schrägstrich oder Laufwerk; andere Einträge werden
übersprungen und genannt. Feste Grenzen (FR-012):

| Grenze | Wert |
|---|---|
| Anfragegröße Import (ZIP oder `*.vera`) | 25 MB |
| Größe einer `*.vera` nach dem Entpacken | 2 MB |
| Einträge je Paket (alle Arten) | 500 |
| Entpackte Gesamtgröße je Paket | 200 MB, gezählt während des Lesens |
| Verhältnis entpackt zu gepackt je Eintrag | höchstens 100 |
| Importe (Vorschau oder Übernahme) je Stunde und Konto | 30 (`LEGACY_IMPORT`) |

Dateien werden nacheinander verarbeitet; im Speicher liegt jeweils nur eine entschlüsselte Datei.

**Rationale**: Eine Sicherung hat 50 Dateien zu je etwa 90 KB; die Grenzen lassen viel Reserve und
stoppen ZIP-Bomben und Pfadangriffe, bevor Speicher knapp wird.

## R4 Abbildung der Artikel

**Decision**: Eine Abbildungstabelle `legacy-articles.csv` (Ressource im Modul `mandate`) aus dem
Artikelkatalog und dem Quellcode des Altsystems. Jede Artikel-ID besteht aus Summe (1. Ziffer),
Gruppe (bis Stelle 7) und Artikel; ein Zusatz `#n` nummeriert mehrfach angelegte Gruppen (z. B.
Ställe). Zeilen ohne Artikel-ID oder mit IDs, die nicht im Katalog stehen und keine erkennbare
Summe haben, zählt das Altsystem nicht mit (es verknüpft über den Katalog); sie werden nicht
übernommen und in der Vorschau genannt. Grundregeln:

| Altsystem | VERA next |
|---|---|
| 1 Getreide, Getreide 2 (`…010`, `…020`): `attribut1` ha, `attribut2` dt/ha, `attribut3` € je dt | Summe 1, Erntewert `GRAIN` mit Fläche, Ertrag und Preis (014) |
| 1 Futter (`…030`) wie Getreide | Erntewert `FORAGE` |
| 1 Hackfrüchte, Hackfrüchte 2 (`…050`, `…051`) wie Getreide | Erntewert `ROOT_CROPS` |
| 1 Silomais (`…040`): `attribut1` Menge, `attribut3` Preis | Erntewert `SILAGE_MAIZE` mit Menge und Preis |
| 1 Futter 2 (`…031`): `attribut2` Menge, `attribut3` Preis | Erntewert `PURCHASED_FEED` mit Menge und Preis |
| 1 Zeilen mit Betrag 0 und Attributen 0 | nicht übernommen (leere Zeilen des Formulars), ohne Hinweis |
| 1 Vorräte aus alter Ernte, Aufräumarbeiten | Summe 1, Erntewert mit Fruchtart `OLD_HARVEST_STOCKS` bzw. `CLEARANCE_WORK` (nur Betrag) |
| 2A Gruppen 2a bis 2f (Bodenbearbeitung, Saat und Pflege, Ernte, Transport, Innenwirtschaft, Haus-/Hofwerkstatt) | Summe 2a, Maschine mit Maschinenart nach Gruppe; Fahrzeuge (Artikel mit Attribut „Kennzeichen“) als Fahrzeug |
| 2g Stall (`#n` je Stall) | Summe 2a, Stallgruppe nach Art (Rind, Schwein, sonst) |
| 2h Nicht aufgeführt | Summe 2a, Allgemein |
| 2B Gewerbebetrieb | Summe 2b, Allgemein |
| 2C Einzelstücke | Summe 2c, Einzelstück; Beginn der Abschreibung 1.1. des Folgejahres von „gültig ab“ (Jochen 2026-12-23), gekennzeichnet zur Prüfung (019) |
| 3 Lebendes Inventar | Summe 3, Allgemein |
| 4 Räume (`4140004` bis `4140504`) | Summe 4, Raum der Art nach Gruppe im Gebäude „Wohnhaus“ |
| 4 Sonstiges häusliches Inventar (`4140554`), Nicht Hauseigentümer (`4140604`) | Summe 4, Gruppe `HOUSEHOLD_MISC` bzw. `HOUSEHOLD_NON_OWNER` |
| 5, 6, 7 | Beträge am Mandat aus `sums` (Clarification), nicht aus `data` |

Attribute (`attribut1` bis `attribut8`, Bedeutung je Artikel aus `article_template.attrib1…8`:
5 Typ, 10 Fabrikat, 15 Fahrgestellnummer, 25 Kennzeichen, 30 Anzahl, 40 Beschreibung, 50 Baujahr …)
gehen in die passenden Felder der Position (Fabrikat/Typ, Kennzeichen); die übrigen als Text in die
öffentliche Bemerkung der Position. Der Betrag ist der Gesamtbetrag der Zeile (das Altsystem
summiert `value`); die Position erhält Anzahl 1 und diesen Betrag. „Sonstiges“ (Attribut 998) nimmt
die eingegebene Bezeichnung. Nicht zuordenbare Artikel nach FR-008 (allgemeine Position der Summe
aus der ersten Ziffer, gekennzeichnet).

**Erntewerte** (Hinweis von Jochen 2026-12-23): Das Altsystem erfasst sie wie VERA next mit
Fläche, Ertrag und Preis bzw. Menge und Preis. In allen 50 Datenbanken einer Sicherung gilt
Betrag = Fläche × Ertrag × Preis (Getreide, Futter, Hackfrüchte) bzw. Menge × Preis (Silomais);
geprüft nur an Zahlen. Sie werden daher als berechnete Erntewerte übernommen; VERA berechnet den
Betrag neu (014, bei optierenden Mandaten mit der 50-€-Rundung). Weicht er vom Betrag im Altsystem
ab, nennt die Vorschau beide (FR-009).

**Rationale**: Die Gesamtsumme bleibt exakt oder die Abweichung ist genannt; was VERA next anders
erfasst (Einzelstücke mit Abschreibung), wird übernommen und zur Prüfung vor dem Abschluss
gekennzeichnet.

**Prüfung gegen echte Daten**: Ein lokales Prüfwerkzeug (nur Profil `local`, nie im Repository mit
Ergebnissen) übernimmt die Dateien einer Sicherung probeweise im Speicher und meldet nur Zahlen:
Dateien gesamt, übernehmbar, abgelehnt je Grund, Abweichungen je Summe zwischen Abbildung und
`sums`. Ziel: 0 Abweichungen außer den erwarteten Kennzeichnungen.

## R5 Ablauf Vorschau und Übernahme ohne Zwischenspeicher

**Decision**: Zwei zustandslose Anfragen. `POST /api/legacy-import/preview` (multipart, Teil
`file`) entschlüsselt, bildet ab und prüft je Datei und antwortet mit der Vorschau; nichts wird
gespeichert. `POST /api/legacy-import` (multipart, Teile `file` und `decisions` als JSON) erhält
dieselbe Datei erneut und je Eintrag die Entscheidung (`IMPORT`, `SKIP`, `REPLACE`) und ggf. „gültig
ab“; der Server wiederholt alle Prüfungen und übernimmt je Datei in einer eigenen Transaktion. Die
Einträge werden über die SHA-256 der verschlüsselten Datei bezeichnet, damit eine geänderte Datei
nicht zu einer alten Entscheidung passt.

**Rationale**: Kein Klartext und kein Paket bleibt zwischen den Schritten auf dem Server
(FR-004); der Browser hält die gewählte Datei ohnehin. Zweimal entschlüsseln ist bei 50 kleinen
Dateien billig.

**Alternatives considered**: Paket verschlüsselt zwischenspeichern (zusätzliche Ablage und
Aufräumen); nur einen Schritt ohne Vorschau (widerspricht FR-003).

## R6 Ort im Code und Einstellung

**Decision**: Import im Modul `mandate` (`mandate.internal.legacy`), weil er Mandate mit eigener
Nummer, offene Version 1 und Protokolleinträge anlegt; die Mandatslogik bleibt in einem Modul. Die
Einstellung „Import aus dem Altsystem“ liegt in `organisation` (Dokument `legacy_import` mit
`enabled`, `version`, Verlauf und Ereignis `ORGANISATION_CHANGED` wie die übrigen Einstellungen) und
wird über den neuen Port `LegacyImportSetting` (`enabled()`) gelesen. Ob ein Schlüssel konfiguriert
ist, liest `organisation` aus derselben Eigenschaft, nur als „vorhanden“; ohne Schlüssel lehnt das
Einschalten mit `KEY_MISSING` ab.

## R7 Mandatsnummern

**Decision**: Übernommene Mandate behalten ihre Nummer (10000 bis 99999). Danach wird der Zähler
neuer Nummern auf mindestens größte übernommene Nummer + 1 gesetzt, damit keine Nummer doppelt
vergeben wird. Hat die Datei keine gültige Nummer (leer, nicht numerisch wie „unbekannt“, außerhalb
des Bereichs; 2 von 50 in der Stichprobe), fragt die Vorschau, ob es inzwischen eine zugewiesene
Nummer gibt (Jochen 2026-12-23): Die Vertrauensperson gibt sie ein (geprüft wie eine Nummer aus
der Datei, also auch Doppel- und Fremdprüfung), oder sie wählt „neue Nummer vergeben“; dann vergibt
VERA eine Nummer wie beim Anlegen.

## R8 Anlage und Protokoll

**Decision**: Je übernommener Datei: Validierung wie beim Anlegen (Mandat, Positionen, Gebäude,
Gruppen), Anlage mit offener Version 1 und deren Zusammenfassung wie in 020, Gesamtsumme alt aus
dem letzten Ausdruck, Änderungsprotokoll mit der neuen Aktion `IMPORTED` (alle Felder mit Werten,
verschlüsselt). Ersetzen: nur bei eigenem Mandat ohne abgeschlossene Version; Stammdaten und
Positionen der offenen Version 1 werden ersetzt, Protokoll `UPDATED`. Ein Sicherheitsereignis
`LEGACY_IMPORT_PERFORMED` je Übernahme mit Zahlen (übernommen, ersetzt, übersprungen, abgelehnt),
`LEGACY_IMPORT_REJECTED` bei abgelehntem Paket; keine Inhalte. Die Nutzungsgrenze für einzelne
Anlagen (10 je Tag) gilt nicht; es gilt `LEGACY_IMPORT` (R3).

## R9 Oberfläche

**Decision**: Neue Seite „Übernahme aus dem Altsystem“ (`/mandate/uebernahme`) für
Vertrauenspersonen, verlinkt aus „Meine Mandate“, nur wenn der Import eingeschaltet ist. Datei
wählen (`.zip` oder `.vera`), Vorschau als Tabelle je Datei mit Hinweisen und Fehlern, Auswahl
übernehmen/überspringen/ersetzen, Datumsfeld „gültig ab“ bei Dateien ohne Ausdruck, Ergebnis je
Datei mit Link zum Mandat. Für Administratoren ein Abschnitt „Import aus dem Altsystem“ auf der
Seite „Organisation“ mit Schalter, erneuter Anmeldung und Verlauf.

## R10 Künstliche Testdateien

**Decision**: Ein Python-Skript im Repository (`backend/src/test/resources/legacy/generate.py`)
erzeugt künstliche Datenbanken mit erfundenen Daten nach dem Schema des Altsystems und
verschlüsselt sie mit einem Testschlüssel (nur für Tests, im Testprofil gesetzt). Die erzeugten
Dateien liegen unter `backend/src/test/resources/legacy/`, dazu Angriffsdateien (ZIP-Bombe,
Pfadangriff, falscher Typ, zu viele Einträge, manipulierte Seitenzeiger). Echte Dateien kommen nie
ins Repository (Issue #76).
