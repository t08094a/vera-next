# Research: Positionsliste im Mandat filtern (029)

## R1 – Filtern im Browser, kein Endpunkt

**Entscheidung**: Der Filter arbeitet auf den schon geladenen Positionen. `Mandate` und `VersionState`
enthalten `positions`, `positionGroups` und `buildings` vollständig.

**Begründung**: Der Begriff verlässt den Browser nicht (FR-015), es werden keine weiteren Daten ausgegeben
(FR-016), und der Filter wirkt sofort beim Tippen (FR-004).

**Verworfen**: `POST /api/mandates/position-search` mit `mandateId`: überträgt den Begriff, schreibt je Aufruf
ein Ereignis und erlaubt nur 60 Aufrufe je 10 Minuten (026 FR-017); beim Tippen wäre das schnell verbraucht.

## R2 – Gleiche Regeln in Java und TypeScript

**Entscheidung**: `searchText.ts` und `positionMatch.ts` bilden `SearchText` und `PositionMatcher` nach.
`backend/src/test/resources/mandate/search-cases.json` enthält Prüffälle aus Position, Umfeld, Begriff und
erwarteten Fundstellen. `SearchCasesTest` (JUnit) und `positionMatch.test.ts` (Vitest) wenden alle an, wie
heute schon `type-labels.json` von beiden Seiten geprüft wird. Die Bezeichnungen der Arten kommen aus
`VEHICLE_TYPES`, `MACHINE_TYPES` und `CROP_TYPES`; `typeLabels.test.ts` hält sie gleich.

**Unterschiede der Sprachen**, die der Nachbau beachten muss:

| Java | TypeScript |
|---|---|
| `\s` trifft nur ASCII-Leerraum | ausdrücklich `[ \t\n\v\f\r]`, nicht `\s` |
| `Character.isLetterOrDigit` = Buchstabe oder Dezimalziffer | `[\p{L}\p{Nd}]` mit `u` |
| `NON_SPACING_MARK` | `\p{Mn}` |
| `Character.isWhitespace`, `DASH_PUNCTUATION`, `.`, `/` | `[\p{Z}\t-\r\x1c-\x1f\p{Pd}./]` (geschützte Leerzeichen macht NFKC schon zu normalen) |
| `toLowerCase(Locale.ROOT)` | `toLowerCase()`, unabhängig von der Sprache |

**Verworfen**: nur Stichproben je Seite (Abweichungen blieben unbemerkt); Übersetzen von Java nach JavaScript
(neue Abhängigkeit für rund 150 Zeilen).

## R3 – Ausblenden statt Weglassen

**Entscheidung**: Nicht passende Positionen und leere Überschriften bekommen die Klasse `filtered-out`.
`search.css` blendet sie nur unter `@media screen` mit `display: none` aus.

**Begründung**: Der Ausdruck enthält ohne weiteres Zutun alle Positionen (FR-010). `display: none` nimmt die
Zeilen auch aus Tastaturfolge und Screenreader. Nichts wird abgebaut, also gehen weder offene Dialoge noch
laufende Uploads verloren (FR-011). Bei höchstens 200 Positionen kostet das keine spürbare Zeit.

**Verworfen**: Zeilen weglassen und beim Ereignis `beforeprint` wieder einfügen: Der Browser wartet nicht
sicher auf das neue Zeichnen. Attribut `hidden`: wirkt auch beim Drucken.

## R4 – Eine Wartezeit für Liste und Ansage

**Entscheidung**: Das Feld zeigt jede Eingabe sofort; Liste, Anzahl und Hinweise folgen 300 ms nach der letzten.
„Filter zurücksetzen“ wirkt sofort.

**Begründung**: Erfüllt FR-004 (höchstens 0,5 s) und FR-017 (Ansage erst nach der Eingabe) mit einem
Mechanismus; beim ersten Zeichen erscheint nicht gleich ein Hinweis auf die Mindestlänge.

**Verworfen**: sofort filtern und nur die Ansage verzögern: zwei Zustände, und die Liste springt je Zeichen.

## R5 – Sprung zu einer ausgeblendeten Position

**Entscheidung**: `useTargetPosition` gibt zusätzlich `key` zurück, die Kennung des letzten Seitenwechsels.
Ändert er sich und die Zielposition ist ausgeblendet, setzt die Ansicht den Filter noch beim Zeichnen zurück.

**Begründung**: Ein Zustandswechsel während des Zeichnens wird vor den Effekten übernommen; das Scrollen in
`useTargetPosition` findet die Position also schon sichtbar vor. Ein erneuter Klick auf denselben Treffer hat
einen neuen `key` und wirkt wieder (026 FR-011). Tippt man danach einen Begriff, der die Zielposition
ausblendet, bleibt der Filter, weil der `key` gleich ist. Wartet beim Sprung noch eine Eingabe (R4), zählt auch
sie: Würde sie die Zielposition gleich ausblenden, wird ebenfalls geleert, sonst bleibt sie.

**Verworfen**: Zurücksetzen in einem Effekt: Er liefe nach dem Scrollen, das dann ins Leere geht.

## R6 – Hinweis auf ausgeblendetes Gespeichertes

**Entscheidung**: Nach dem Speichern in einem Dialog merkt sich die Mandatsseite die ID des Objekts: bei einer
Änderung die des Dialogs, sonst die ID, die es vorher nicht gab. Ist das Objekt bei aktivem Filter nicht
sichtbar, erscheint der Hinweis (FR-012). Er endet mit der nächsten Eingabe im Filter, dem Zurücksetzen oder
der nächsten Änderung.

**Begründung**: Der Vergleich der Listen vor und nach dem Speichern reicht; der Server braucht nichts zu melden.

## R7 – Verschieben gesperrt

**Entscheidung**: Bei aktivem Filter ist `useHouseholdDrag` abgeschaltet, „Nach oben“ und „Nach unten“ sind
gesperrt und verweisen mit `aria-describedby` auf den Grund, der einmal beim Filterfeld steht (FR-014).

**Verworfen**: Verschieben unter den sichtbaren Nachbarn: Das Ergebnis hinge von ausgeblendeten Räumen ab.
