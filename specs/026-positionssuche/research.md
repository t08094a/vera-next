# Research: Suche nach Versicherungspositionen (026)

## R1 – Suchen nach dem Entschlüsseln, kein Suchindex

**Entscheidung**: Der Server liest die eigenen Mandate, entschlüsselt sie und vergleicht im
Speicher. Es entstehen keine zusätzlichen gespeicherten Daten.

**Messung** (2026-12-24, Wegwerf-Test im Source-Set `performanceTest`, echte MongoDB im Container,
echte Verschlüsselung, Entwicklungsrechner mit 12 Kernen; 1.000 Mandate mit je 50 Positionen, rund 28 KB je
Mandat, je 5 abgeschlossene Versionen; einfacher Textvergleich):

| Ablauf | erster Lauf | Median | Grenze (SC-002) |
|---|---|---|---|
| Mandate nur laden | 129 ms | 79 ms | – |
| laden, entschlüsseln, vergleichen, ein Thread | 590 ms | 359 ms | 3 s |
| dasselbe mit 4 Threads | 647 ms | 859 ms | 3 s |
| alle 5.000 Versionen, ein Thread, je 50 Mandate | 1.834 ms | 1.807 ms | 10 s |

**Begründung**: Es bleibt Reserve für langsamere Server und die aufwendigere Normalisierung. Ein
Index mit Kennzeichen oder Wortteilen müsste geschützt, bei jeder Änderung, Kürzung und Löschung
nachgeführt und bei der Schlüsselpflege erneuert werden, und er verriete auch verschlüsselt
Häufigkeiten. FR-018 ist damit ohne eigene Maßnahme erfüllt.

**Verworfen**: Blinder Index (HMAC je Wort oder Wortteil): siehe oben. Klartextindex: verstößt gegen
001 SC-012. Zwischenspeicher entschlüsselter Mandate: Klartext länger als nötig im Speicher.
Mehrere Threads: in der Messung langsamer und unnötig.

**Grenze**: Die Messung ist kein Nachweis für den Betrieb. `PositionSearchPerformanceTest` prüft
SC-002 dauerhaft im nächtlichen Lauf. Am fertigen Endpunkt gemessen (2026-12-24 und 2026-12-25, 95 % der Aufrufe): 0,6 bis 0,9 s
für den aktuellen Stand, 2,4 bis 2,8 s mit früheren Versionen, rund 30 ms in einem Mandat.

## R2 – Ablauf in Gruppen, mit Zeitgrenze

**Entscheidung**: Mandate werden in Gruppen zu 10 nach Mandatsnummer gelesen (nach Convergence T037, vorher 50). Je Gruppe:

1. Mandate mit Inhalt (Zuständigkeit und wirksamer Status im Filter wie bei der Liste).
2. Köpfe der abgeschlossenen Versionen (`mandateId`, `number`, `validFrom`) ohne Inhalt.
3. Je Mandat, erst wenn es an der Reihe ist: nur die nötigen Schnappschüsse (R4), ohne
   Zusammenfassung, zu je 5 aus der Datenbank gelesen (nach Code-Review, vorher für die ganze Gruppe
   auf einmal).

Entschlüsselt wird ein Mandat nach dem anderen; im Speicher liegen zugleich höchstens 10
verschlüsselte Mandate und die Versionen eines Mandats. Behalten werden nur die Treffer. Nach 15 Sekunden, geprüft
vor jedem Mandat und jeder Version, bricht die Suche ab und meldet das Ergebnis als
unvollständig (FR-013). Dasselbe gilt, wenn sich ein Mandat nicht entschlüsseln oder lesen lässt; es
wird mit ID protokolliert und übersprungen. Fällt die Datenbank aus, endet die ganze Suche mit einem
Fehler.

**Begründung**: Ein Mandatsinhalt darf bis zu 7 MB groß sein (024). Gruppen begrenzen den Speicher,
die Zeitgrenze begrenzt die Last. 15 Sekunden liegen über SC-002 (10 s), sodass die Grenze nur in
Ausnahmen greift. Seiten werden über die letzte Mandatsnummer fortgesetzt, nicht über `skip`:
Gleichzeitig angelegte oder archivierte Mandate verschieben dann nichts.

**Verworfen**: Alle Mandate auf einmal laden (Speicher bei großen Mandaten).

## R3 – Normalisierung und Vergleich

**Entscheidung**: `SearchText` normalisiert Begriff und Angaben gleich: Unicode NFKC,
Kleinschreibung ohne Sprachabhängigkeit, `ä→ae`, `ö→oe`, `ü→ue`, `ß→ss`, danach übrige Akzente
entfernen. Der Begriff wird an Leerraum in Wörter geteilt; Wörter ohne Buchstaben und Ziffern
entfallen. Ein Wort passt zu einer Angabe, wenn

- die normalisierte Angabe das normalisierte Wort enthält oder
- bei Kennzeichen, FIN und Seriennummer die Angabe ohne Leerzeichen, `-`, `.` und `/` das ebenso
  gekürzte Wort enthält.

Eine Position ist ein Treffer, wenn jedes Wort zu mindestens einer Angabe passt und mindestens ein
Wort zu einer Angabe der Position selbst (FR-003). „NEA-AB 123“, „NEAAB123“ und „nea ab 123“ finden so
dasselbe Kennzeichen (FR-004). Verglichen wird mit `contains`, nie mit regulären Ausdrücken; damit
gibt es weder Platzhalter noch teure Muster (FR-005).

**Bezeichnungen**: Fahrzeug-, Maschinen- und Fruchtart zählen mit ihrer angezeigten Bezeichnung.
Sie stehen bisher nur im Frontend. Der Server bekommt `mandate/type-labels.json`; ein Vitest prüft
wie bei `draft-fields.json` (025), dass Frontend und Backend übereinstimmen.

**Verworfen**: Volltextsuche der Datenbank (sieht nur Chiffretext), Lucene im Speicher (neue
Abhängigkeit ohne Bedarf), Tippfehlertoleranz (Spec, Assumptions).

## R4 – Welche Stände durchsucht werden und wie ein Treffer gekennzeichnet wird

**Entscheidung**: Je Mandat gibt es geordnete Stände: Entwurf (falls offen), dann die abgeschlossenen
Versionen von der neuesten zur ältesten. Ohne offene Version ist der Inhalt des Mandats gleich der
neuesten abgeschlossenen Version (020) und vertritt sie. „Heute gültig“ ist die abgeschlossene
Version mit der höchsten Nummer, deren „gültig ab“ heute (Europe/Berlin) erreicht ist (020 FR-018).

| Suche | durchsuchte Stände |
|---|---|
| alle Mandate | Stand der Mandatsseite; bei offener Version die neueste abgeschlossene; die heute gültige, falls älter |
| ein Mandat | der geöffnete Stand (Mandatsseite oder Version N) |
| mit „auch frühere Versionen“ | zusätzlich alle abgeschlossenen Versionen, bei Suche in Version N die älteren als N |

Für jede Position zählt der erste passende Stand. Die Kennzeichnung vergleicht diese Fassung mit den
übrigen Ständen über `VersionChanges.fieldsOf` (ohne Foto und Reihenfolge), also nach denselben
Regeln wie die Zusammenfassung einer Version. Regeln und Reihenfolge stehen im
[Datenmodell](data-model.md#kennzeichnung).

**Folge**: Bei der Suche in allen Mandaten werden Schnappschüsse nur für Mandate mit offener oder
künftig gültiger Version geladen; die meisten Mandate brauchen keinen. Bei der Suche in einem Mandat
werden die Schnappschüsse ab der geöffneten bzw. der heute gültigen Version geladen, je nachdem,
welche älter ist, damit auch ein Treffer in einer alten Version richtig gekennzeichnet ist („nicht
mehr versichert“). Eine beschädigte ältere Version stört so nur eine Suche, die sie braucht (nach
Code-Review, vorher alle Versionen).

**Verworfen**: Kennzeichnung im Frontend (müsste alle Versionen kennen).

## R5 – Schnittstelle: `POST /api/mandates/position-search`

**Entscheidung**: Ein Endpunkt für beide Suchbereiche. Begriff und Auswahl stehen im Rumpf.

**Begründung**: In einer Adresse stünde der Begriff in Zugriffsprotokollen, Verlauf und Referer
(FR-016). `POST` ändert hier nichts; der CSRF-Schutz gilt trotzdem. Unter `/api/mandates/` greifen
Rolle Vertrauensperson, `no-store` und die Sperre während einer Wiederherstellung (`RestoreFilter`)
ohne Änderung. Eine Mandats-ID hat 22 Zeichen und kann nicht `position-search` lauten.

**Verworfen**: `GET` mit Parametern; ein zweiter Endpunkt unter `/api/mandates/{id}/…` (gleiche
Logik doppelt).

## R6 – Protokoll und Nutzungsgrenze

**Entscheidung**: Neuer Ereignistyp `POSITION_SEARCHED` mit den IDs der Mandate, die in den
ausgegebenen Treffern vorkommen (höchstens 200); bei der Suche in einem Mandat immer mit dessen ID.
Das Ereignis wird vor der Antwort geschrieben; schlägt das fehl, antwortet der Server mit 503
(ADR 0007). Der Begriff steht nirgends. Ein fremdes, unbekanntes oder eingeschränktes Mandat ergibt
404 und `MANDATE_NOT_ACCESSIBLE` wie beim Öffnen; eine unbekannte Version ergibt 404.

Neue Nutzungsart `POSITION_SEARCH`: 60 je 10 Minuten, fest, eigener Zähler neben `MANDATE_READ`.
Gezählt wird vor der Prüfung der Eingabe, damit abgewiesene Eingaben die Ereignisse nicht fluten.

**Begründung**: Eine Suche liest viele Mandate; ein eigener Typ macht auffälliges Suchen erkennbar.

**Schlüsselpflege**: Sie verschlüsselt Mandat und Versionen in einer Transaktion. Liest eine Suche
das Mandat davor und seine Versionen danach, passt der Schlüssel nicht; das Mandat gilt als nicht
lesbar, und das Ergebnis ist unvollständig (FR-013). Ein eigener Ausgleich lohnt für diesen
seltenen Wartungslauf nicht.

**Verworfen**: `MANDATE_LIST_READ` mitbenutzen (Suche und Liste nicht unterscheidbar).

## R7 – Trefferliste im Frontend

**Entscheidung**: `PositionSearchProvider` im `Layout` hält Begriff, Auswahl, Bereich und Treffer im
Speicher der Seite. Die Liste steht im `Layout` neben der Seite und bleibt beim Wechsel zwischen
`/mandate` und allen Seiten darunter stehen (FR-012). Sie endet, wenn die Vertrauensperson sie
schließt oder den Bereich verlässt; Treffer einer Suche in einem Mandat enden beim Verlassen dieses
Mandats. Abmelden und Sitzungsende laden die Seite neu und leeren damit den Speicher.

Das Suchfeld steht auf `/mandate`, `/mandate/:id` und `/mandate/:id/version/:nummer`.

**Anordnung**: Die Oberfläche hat kein allgemeines Stylesheet. Eine kleine Datei `search.css` (als
Datei gebündelt, passend zu `style-src 'self'`, wie `print.css`) stellt die Liste ab 60rem Breite
neben die Seite, darunter in einen eigenen Rollbereich mit höchstens 40 % der Fensterhöhe über der
Seite. So verdeckt sie die Position nie. Beim Drucken ist sie ausgeblendet.

**Verworfen**: Treffer in `sessionStorage` (Mandatsdaten auf dem Gerät), in `history.state` (vom
Browser gespeichert), eigene Suchseite (Jochen 2026-12-24: Suche dort, wo man gerade ist).

## R8 – Sprung zur Position

**Entscheidung**: Ein Treffer verlinkt auf `/mandate/<id>#position-<id>` bzw.
`/mandate/<id>/version/<n>#position-<id>`. Beide IDs sind zufällig (001 FR-057) und keine
Mandatsdaten. `useTargetPosition` wartet, bis die Seite geladen ist, scrollt zur Position, setzt den
Fokus darauf und kennzeichnet sie mit Rahmen und dem Text „Gesuchte Position“. Ein erneuter Klick auf
denselben Treffer springt erneut. Fehlt die Position, steht oben auf der Seite „Die gesuchte Position
ist in diesem Stand nicht mehr vorhanden.“

**Begründung**: Positionen lassen sich heute nicht einklappen; es muss nichts aufgeklappt werden. Ein
offenes Formular sichert beim Verlassen seinen Entwurf (025).

## R9 – Fundstelle

**Entscheidung**: Der Server liefert je Treffer die passenden Angaben als Feldname und Text, höchstens
drei, ohne den Titel. Lange Texte kürzt er auf einen Ausschnitt von höchstens 160 Zeichen um das
erste passende Wort. Der Name des Feldes kommt aus den vorhandenen deutschen Bezeichnungen des
Frontends. Bei `internalNote` liefert der Server nur den Feldnamen, `text` ist leer (Jochen
2026-12-24): Der Text verlässt den Server gar nicht erst.

**Begründung**: Die Vertrauensperson erkennt, warum eine Position gefunden wurde, ohne dass ganze
Bemerkungen in der Liste stehen (Datensparsamkeit).
