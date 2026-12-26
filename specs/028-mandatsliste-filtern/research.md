# Research: Mandatsliste filtern und sortieren (028)

## R1 – Filtern und Sortieren nach dem Entschlüsseln im Server

**Entscheidung**: Je Abruf liest der Server alle eigenen Mandate des gewählten Status, entschlüsselt sie
nacheinander, behält nur die Angaben eines Listeneintrags, filtert, sortiert und gibt eine Seite aus.
Das gilt auch ohne Begriff und bei Sortierung nach Mandatsnummer; es gibt nur diesen einen Weg.

**Grundlage**: 026 research R1 hat das Laden, Entschlüsseln und Vergleichen von 1.000 Mandaten mit je 50
Positionen gemessen: Median 359 ms, erster Lauf 590 ms; am Endpunkt der Positionssuche 0,6 bis 0,9 s
(95 %). Die Liste vergleicht weniger Angaben. Die Grenze ist 2 s (SC-002). Eigene Messung: nicht
gemacht; der Leistungstest entsteht deshalb vor der Oberfläche und prüft SC-002 danach jede Nacht.

**Verworfen**: Filtern im Browser: Jeder Aufruf der Liste gäbe bis zu 1.000 Mandate aus und müsste sie
alle protokollieren (001 FR-045); die Daten lägen länger im Browser. Suchindex oder Sortierfelder im
Klartext: verstößt gegen 001 SC-012 und FR-019. Eigener schneller Weg für die Voreinstellung: zwei Wege
mit unterschiedlichem Verhalten bei nicht lesbaren Mandaten; erst nötig, wenn der Leistungstest es
zeigt. Zwischenspeicher: Klartext länger als nötig im Speicher.

## R2 – Lesen in Gruppen

**Entscheidung**: `ListedMandates` (Paket `mandate.internal`) liest in Gruppen zu 50 über die letzte
Mandatsnummer, wie `MandateRepository.after` bei der Suche. Jedes Mandat wird entschlüsselt, auf den
Listeneintrag verkleinert und losgelassen. Versionen werden nicht gelesen: Der Inhalt des Mandats ist
der Stand der Mandatsseite, `openVersion` zeigt den Entwurf an (FR-010).

Ein Mandat, das sich nicht entschlüsseln lässt, wird gezählt und mit seiner Kennung ins technische
Protokoll geschrieben (FR-014). Fällt die Datenbank aus, scheitert der ganze Abruf wie bisher. Eine
Zeitgrenze wie bei der Suche gibt es nicht: Eine unvollständige Sortierung wäre irreführend, und die
Menge ist durch 1.000 Mandate begrenzt.

## R3 – Vergleich mit dem Begriff

**Entscheidung**: `SearchText` aus 026 wird unverändert genutzt (Wörter, Kleinschreibung, ä/ae, nur
`contains`). Je Mandat werden Mandatsnummer, Firma, Vorname, Nachname, Postleitzahl und Ort
normalisiert; jedes Wort muss in einer dieser Angaben vorkommen. Die Regeln der Trennzeichen bei
Kennzeichen (026 FR-004) gelten hier nicht.

## R4 – Sortierung

**Entscheidung**: Texte vergleicht ein `java.text.Collator` für Deutsch (Stufe `PRIMARY`): „ä“ steht
bei „a“, Groß- und Kleinschreibung sind gleich. Leerzeichen und Bindestriche zählen vor Buchstaben, damit
„Hof Berg“ vor „Hofacker“ steht. Je Abruf ein eigener Collator, weil er nicht für mehrere
Threads gedacht ist. Schlüssel je Spalte: [data-model.md](data-model.md#sortierung). Letzter Schlüssel
ist immer die Mandatsnummer, damit die Reihenfolge eindeutig ist (FR-012, SC-004).

**Verworfen**: Sortierung im Browser: gälte nur für die gezeigte Seite. ICU4J: neue Abhängigkeit ohne
Nutzen für diese Texte. Vergleich der normalisierten Suchtexte: „ä“ stünde als „ae“ zwischen „ad“ und
„af“ (Telefonbuchsortierung), das verlangt die Spec nicht.

## R5 – Schnittstelle `POST /api/mandates/list`

**Entscheidung**: Ein Endpunkt mit Begriff und Auswahl im Rumpf ersetzt `GET /api/mandates`. In einer
Adresse stünde der Begriff in Zugriffsprotokollen und Verlauf (FR-017), wie in 026 R5. Der alte
Endpunkt entfällt: Die Oberfläche ist sein einziger Nutzer, und zwei Listen müssten dieselben Regeln
doppelt einhalten. Die Tests, die ihn nutzen, bekommen eine gemeinsame Hilfsmethode.

**Mengenbegrenzung**: neue Nutzungsart `MANDATE_LIST`, 300 je 10 Minuten; `MANDATE_READ` gilt nur noch
für das Öffnen. Gezählt wird vor dem Lesen des Rumpfes (`RequestBodyAdvice` wie `PositionSearchCounter`),
damit auch unlesbare Eingaben zählen. Vorher ist ein Begriff nicht erkennbar; deshalb zählt die Liste
mit und ohne Begriff gleich.

**Folge**: Liste und Öffnen teilen sich die Grenze nicht mehr. Zusammen sind bis zu 600 Abrufe je 10
Minuten möglich, davon wie bisher höchstens 300 geöffnete Mandate.

**Verworfen**: `GET` behalten und nur mit Begriff `POST`: zwei Wege. Begriff im Kopf der Anfrage:
unüblich und in manchen Protokollen sichtbar.

## R6 – Protokoll

**Entscheidung**: Es bleibt bei `MANDATE_LIST_READ` mit den IDs der ausgegebenen Seite, geschrieben vor
der Antwort. Bei gesetztem Begriff kommt die Angabe `scope=FILTERED` dazu; der Schlüssel `scope` ist
schon erlaubt. Ohne Protokolleintrag 503 wie bisher (ADR 0007).

**Verworfen**: eigene Ereignisart: Es ist derselbe Vorgang mit denselben Angaben.

## R7 – Auswahl im Frontend

**Entscheidung**: `MandateListProvider` im `Layout` hält Begriff, Status, Sortierung und Seite im
Speicher der Seite, wie `PositionSearchProvider`, aber ohne Bindung an den Bereich `/mandate` (FR-013).
Er ist an das angemeldete Konto gebunden und fällt beim Abmelden, Kontowechsel, Sitzungsende und Neuladen
auf die Voreinstellung zurück. Die Liste selbst bleibt im Zustand der Seite und wird bei jeder Rückkehr
neu geladen.

**Tippen**: Der Begriff wirkt 300 ms nach der letzten Eingabe. Jeder Abruf trägt eine laufende Nummer;
nur die Antwort zum letzten zählt. Bis dahin bleibt die alte Liste sichtbar und ist als „wird
aktualisiert“ gekennzeichnet. Ein neuer Abruf bricht den vorigen ab.

**Verworfen**: Adresse, `history.state`, `sessionStorage`: FR-017. Bibliothek für Abfragen: ein Abruf
rechtfertigt keine Abhängigkeit.

## R8 – Getrennte Namensfelder

**Entscheidung**: `Policyholder` hat `company`, `firstName`, `lastName` und `contact` statt `name`. Die
Anzeige bildet `Policyholder.displayName()`; Module außerhalb von `mandate` erhalten wie bisher nur
diesen Text. Im Frontend bildet `policyholderName()` denselben Text aus dem Inhalt des Mandats. Beide
prüfen dieselben Beispiele aus [data-model.md](data-model.md#anzeige).

- **Prüfung**: höchstens 200 Zeichen je Feld und für die Anzeige, damit die Grenzen des
  Versicherungsscheins (021) weiter gelten.
- **Versicherungsschein-Felder**: Die drei Pfade ersetzen `policyholder.name` in `CERTIFICATE_FIELDS`,
  `withCertificateOf`, Änderungsprotokoll und Zusammenfassung.
- **Aufbewahrung**: alle drei `MANDATORY` wie bisher der Name; beim Kürzen bleibt der
  Versicherungsnehmer ohne Kontaktdaten.
- **Export**: `versicherungsnehmer.firma`, `.vorname`, `.nachname` statt `.name`; `ExportFormat.VERSION`
  steigt auf 2, weil ein Feld entfällt.
- **Entwürfe (025)**: `draft-fields.json` nennt die neuen Felder.
- **Bestehende Daten**: keine Umstellung (Spec, Assumptions). Jackson 3 übergeht unbekannte Felder: Ein
  alter Inhalt mit `name` ergäbe still einen leeren Namen (geprüft mit 3.2.4 am 2026-12-25). Deshalb
  weist der Konstruktor von `Policyholder` einen Versicherungsnehmer ohne Firma und Nachname ab. Alte
  Testmandate gelten damit als nicht lesbar statt namenlos. Datenbestände werden neu angelegt; das steht
  in den Release-Hinweisen.

**Verworfen**: Alten Namen weiter lesen: Übergangscode ohne echte Daten. Anzeige zusätzlich speichern:
zwei Wahrheiten.

## R9 – Übernahme aus dem Altsystem

**Entscheidung**: `LegacyMandateMapper` übergibt `firma`, `vorname` und `nachname` getrennt; die Vorschau
zeigt die Anzeige nach R8. Fehlt der Nachname, wird der Vorname Nachname, mit und ohne Firma, mit dem
Hinweis `FIRST_NAME_ONLY`. Ohne alle drei bleibt es beim bisherigen Fehler.

Der Kontoinhaber kommt heute aus demselben zusammengesetzten Namen. Er bleibt Firma, sonst „Vorname
Nachname“, damit sich Lastschriften nicht ändern.

## R10 – Verhältnis zu Feature 027

027 wird zuerst gemergt; dieser Branch wird danach auf `main` nachgezogen. 027 belegt OpenAPI 1.30.0, ADR
0027 und R-24. 028 nimmt deshalb OpenAPI **1.31.0** (Namensfelder) und **1.32.0** (Liste), ADR **0028** und **R-25**. Überschneidungen:
`ContributionMandatesService` (Anzeige des Namens), OpenAPI, Release-Hinweise, `MandateContent` in
Testhilfen.
