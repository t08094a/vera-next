# Research: Vorschau für Dokumente und Bilder

Grundlage ist der Code auf `031-erscheinungsbild` (`c71bd1b`) am 2026-12-26. Die Versuche liefen mit `pdfjs-dist` 6.5.438 und
ausschließlich erfundenen PDFs auf einem Testserver, der die Content-Security-Policy (CSP) von VERA wörtlich setzt, in
Chromium, Firefox und WebKit (Playwright 1.66). Der Versuchscode ist nicht Teil des Repositorys.

## R1: Womit stellt VERA PDFs dar?

- **Decision**: `pdfjs-dist` 6.5.438 (Mozilla, Apache-2.0), Variante `legacy`, fest eingebunden und nur bei Bedarf geladen.
  Benutzt wird nur die Kernbibliothek; die fertige Oberfläche (`web/`), Skriptausführung (`pdf.sandbox`), XFA und die
  Ebene für Links und Formulare bleiben weg. Festgehalten in ADR 0031.
- **Rationale**: Die CSP bleibt unverändert: 0 Verstöße und 0 fremde Anfragen in allen drei Browsern. Das Ergebnis ist ein Bild
  auf einem Canvas, in dem nichts anklickbar ist (FR-020, FR-021). Die Darstellung ist überall gleich, auch auf Handys.
- **Alternatives considered**:
  - *Betrachter des Browsers* (`iframe`, `object`): braucht `frame-src blob:` oder `object-src`, führt Links und je nach Browser
    Skripte aus, fehlt auf vielen Handys, Zoom und Seitenzahl sind nicht steuerbar.
  - *Seitenbilder vom Server* (PDFBox): Das Zeichnen fremder PDFs auf dem Server hat ADR 0029 als angreifbar verworfen.
  - *`react-pdf`*: acht weitere Pakete für wenige Zeilen; nutzt dieselbe Bibliothek.
  - *Viewer in einem abgeschotteten `iframe`*: siehe R9.

Bekannte Lücken: GHSA-hq66-cqwq-w95j (behoben in 6.2.108) und GHSA-wgrm-67xf-hhpq (behoben in 4.2.67) setzen
Skriptausführung bzw. `eval` voraus; beides ist hier nicht vorhanden und durch die CSP gesperrt.

## R2: Welche Browser?

- **Decision**: Vorschau ab Chrome und Edge 125, Safari 18 und dem aktuellen Firefox ESR, so wie Mozilla die Variante `legacy` unterstützt.
  Für ältere Browser gibt es keine Versionsabfrage: Scheitert das Laden oder Starten der Bibliothek, erscheint der Hinweis mit
  „Herunterladen“ (FR-034).
- **Rationale**: VERA läuft laut 031 ab Chrome 111, Safari 16.4 und Firefox 128. Ein Fehler beim Start ist verlässlicher zu
  erkennen als eine Versionsnummer. Entscheidung von Jochen, 2026-12-26.
- **Alternatives considered**: ältere pdf.js-Version (enthält GHSA-hq66, der OSV-Scan würde den Bau stoppen); Mindestversion von
  ganz VERA anheben (schließt Personen mit älteren Handys aus).

## R3: Wie kommen Bibliothek und Schriften zum Browser?

- **Decision**:
  - Bibliothek und Worker bündelt Vite als eigene Dateien unter `/assets/`. Ein dynamischer Import lädt sie erst mit der ersten
    Vorschau (etwa 0,5 MB und 1,3 MB vor der Kompression).
  - Ein kleines Vite-Plugin im Repository kopiert `standard_fonts/` sowie `openjpeg_nowasm_fallback.js` und
    `jbig2_nowasm_fallback.js` samt Lizenztexten nach `/assets/pdfjs-<Version>/`.
  - `useWasm: false`, `useSystemFonts: false`.
- **Rationale**: Der Versicherungsschein nutzt Helvetica ohne eingebettete Schrift (021 R2). Ohne mitgelieferte Schrift hinge
  das Bild vom Gerät ab; Liberation Sans hat dieselben Laufweiten. WebAssembly verlangt `'wasm-unsafe-eval'` in der CSP; die
  JavaScript-Fassungen stellten JPEG 2000 in rund 1 s dar. Die Version im Pfad verträgt sich mit `immutable`. Spring liefert
  `.mjs` und `.js` als `text/javascript`, `nosniff` stört also nicht.
- **Alternatives considered**: CMaps und ICC-Profile mitliefern (1,7 MB für nicht eingebettete ostasiatische Schriften; fehlt
  etwas, greift R4); `vite-plugin-static-copy` (Abhängigkeit für rund 30 Zeilen).

## R4: Wie erkennt VERA eine unvollständige Seite? (FR-030)

- **Decision**: pdf.js zeichnet weiter, was es kann (`stopAtErrors: false`). Ein eigener Worker-Einstieg lädt den Worker von
  pdf.js und meldet jede seiner Warnungen als bloßes Zeichen „Warnung“, ohne Text, an die Seite. Kommt beim Zeichnen einer
  Seite eine Warnung, steht
  an ihr „Diese Seite ist möglicherweise nicht vollständig dargestellt.“ mit „Herunterladen“. Es wird immer nur eine Seite
  gleichzeitig gezeichnet, damit die Zuordnung stimmt. `isImageDecoderSupported: false`.
- **Rationale**: pdf.js verschluckt fehlende Bilder. Versuchsergebnis:

  | Datei | `stopAtErrors: true` | gewählter Weg, alle drei Browser |
  |---|---|---|
  | kein gültiges JPEG, kein gültiges JPEG 2000 | nur Warnung | Warnung |
  | abgeschnittenes JPEG | in Firefox **nicht erkannt** (Dekoder des Browsers) | Warnung |
  | Bild über 40 Megapixel | **nicht erkannt** | Warnung |
  | fehlendes Bild | nur beim Lesen des Textes | Warnung |
  | 6 heile Dateien (Text, Scan, JPEG, JPEG 2000, Fax G4, Links) | – | keine Warnung |

  Der Worker muss pdf.js mit einem statischen Import laden; ein nachgeladener Import verliert die ersten Nachrichten.
- **Gemeinsame Schriften** (bei der Umsetzung gefunden, 2026-12-26): Fehlt eine Schrift, die mehrere Seiten benutzen, warnt pdf.js
  nur auf der ersten; die zweite sähe vollständig aus. Nach jeder Warnung verwirft VERA deshalb die gemerkten Schriften und Bilder,
  dann warnt pdf.js auf jeder Seite. Warnt pdf.js schon beim Öffnen, tragen alle Seiten den Hinweis, weil die betroffene
  Seite nicht feststeht.
- **Abgebrochene Seiten** (Review, 2026-12-26): Wer weiterblättert, wartet nicht auf die alte Seite, VERA bricht ihr Zeichnen ab. Der
  Worker wertet sie trotzdem zu Ende aus, seine Warnung kann also während der nächsten Seite kommen. Deshalb gilt eine Warnung
  auch für jede abgebrochene Seite, bis diese einmal ganz gezeichnet ist. Ein Hinweis zu viel ist möglich, einer zu wenig nicht.
- **Nachweis**: Heile und defekte Prüfdateien laufen in der CI in Chromium und in Firefox, weil Firefox beim abgeschnittenen
  JPEG abwich. Den virtuellen Passkey der E2E-Tests gibt es nur in Chromium; der Test in Firefox meldet sich deshalb nicht an,
  sondern liefert die Antworten der Schnittstelle selbst. Seite, Bibliothek und Content-Security-Policy kommen vom Server.
- **Folge**: Auch eine harmlose Warnung, etwa zu einer Schrift, löst den Hinweis aus. Das ist die sichere Richtung. Für
  Dokumente von VERA prüft ein Test, dass keine Warnung entsteht. Jede neue Version von pdf.js muss die Prüfdateien bestehen.
- **Alternatives considered**: nur die Objekte der Bilder abfragen (erkennt nur zwei der fünf defekten Dateien); den Dekoder des
  Browsers für JPEG (2026-12-27 geprüft: drei- bis fünfmal schneller, aber bei sieben beschädigten JPEGs fehlte der Hinweis in
  Chromium viermal und in Firefox sechsmal).
- **Vorbereitung des Dekoders** (bei der Umsetzung gefunden, 2026-12-27): Chromium verwirft den schnellen Code des JPEG-Dekoders beim
  zweiten bis vierten großen Bild einmal und braucht für diese Seite 1,6 bis 1,9 s statt 0,3 s. Ein Sprung ans Ende gleich
  nach dem Öffnen verletzte damit SC-002. Vor der ersten Seite eines fremden PDFs dekodiert VERA deshalb 200 winzige eigene Bilder
  (`decoderWarmUp.ts`, rund 0,1 s). Die Wirkung hängt an der Engine; der Test mit dem Scan in `us53` zeigt, wenn sie
  nach einem Update ausbleibt. Schlägt die Vorbereitung fehl, erscheint das Schreiben trotzdem.
- **Bilder als Schreiben** (2026-12-27): Bilder zeichnet der Browser. Firefox zeigt eine abgeschnittene Datei, als wäre sie vollständig;
  VERA prüft deshalb, ob das Ende der Datei vorhanden ist. Schäden mitten im Bild kommen nicht vor, weil der Server jedes Bild neu
  schreibt (030).

## R5: Grenzen gegen Überlastung (FR-023)

- **Decision**: Bilder in PDFs höchstens 40 Megapixel (wie 030), Canvas höchstens 16 Megapixel, Laden und Zeichnen je Seite
  höchstens 15 s. Danach wird der Worker beendet und FR-030 greift. Alle Werte sind feste technische Schutzgrenzen.
  Beim Zeichnen zählt nur die Zeit, in der der Tab sichtbar ist: Browser zeichnen in verdeckten Tabs nicht, sonst gälte ein heiles
  Dokument nach einem Tabwechsel als defekt (Review, 2026-12-26). Laden und Lesen des Textes sind immer begrenzt.
- **Schließen**: pdf.js entfernt seine Schriften erst, wenn der Worker geantwortet hat. Er bekommt dafür höchstens 1 s, danach endet er,
  und VERA entfernt die Schriften selbst (FR-026).
- **Rationale**: Mit einer Seite aus 400.000 Kurven (15 MB) blieb VERA bedienbar, die längste Pause der Oberfläche war 180 ms;
  der Abbruch dauerte 3 ms. Safari auf iPhones zeichnet nur bis knapp 17 Megapixel. Eine Seite mit 70 m Kantenlänge passt durch
  die Skalierung auf die Fensterbreite ohne Sonderfall.
- **Alternatives considered**: Zeichnen in einem zweiten Worker (neu in pdf.js 6): brachte im Versuch keinen Vorteil.

## R6: Zoom, Scrollen, Drehen

- **Decision**: Stufen 100, 125, 150, 200, 300 und 400 % der Breite. Je sichtbarer Seite ein Canvas, das nach dem Zoomen neu
  gezeichnet wird; sichtbare Seiten kommen vor ihren Nachbarn an die Reihe (SC-002);
  Seiten außerhalb des Sichtbereichs geben ihren Canvas frei. Während der Zwei-Finger-Geste wird das vorhandene Bild
  gestreckt, danach neu gezeichnet. Drehung über den Blickwinkel von pdf.js. Breit ist ab `64rem` (wie `SidePanel`, 031 R6).
- **Rationale**: 16 Megapixel entsprechen bei DIN A4 rund 400 dpi, Text ist also auch bei 400 % scharf (FR-007).
- **Alternatives considered**: alle Seiten auf einmal zeichnen (bei 40 Seiten mehrere Gigabyte); zusätzlicher Canvas für den
  Ausschnitt (nur oberhalb von 400 dpi nötig).

## R7: Drucken (FR-011)

- **Decision**: Nach „Drucken“ zeichnet VERA jede Seite mit 300 dpi, legt sie als `data:`-Bild in einen eigenen Druckbereich am Ende
  von `body` und ruft `window.print()` auf. PNG für Dokumente von VERA, JPEG für Schreiben und Fotos. Benannte Druckseiten hoch
  und quer mit `margin: 0`; `body` bekommt dabei ebenfalls `margin: 0`. Seiten über DIN A4 werden auf ein Blatt verkleinert, kleinere
  nicht vergrößert; die 300 dpi gelten für das Blatt. Der Druckbereich blendet alles andere aus, auch den
  Druckbogen der Netto-Umrechnung (008). Fortschritt und Abbrechen im Dialog; nach `afterprint` wird alles verworfen.
- **Rationale**: `img-src` erlaubt `data:`, aber nicht `blob:`. Versuch mit 40 Seiten: 6 s, 62 MB, 40 Seiten A4, Lage auf 0,25 mm
  gleich dem PDF. Ohne `margin: 0` am `body` war alles um 2 mm verschoben. JPEG für Scans, weil PNG dort ein Vielfaches braucht.
- **Grenze**: Safari beachtet `@page` mit Rand nach bisherigem Stand erst ab 18.2; vorher kommen die Ränder des Browsers dazu.
  Im Versuch nicht geprüft, daher Abnahme von Hand; das Ergebnis steht in den Release-Hinweisen.
- **Alternatives considered**: PDF an den Browser übergeben (R1); sichtbare Canvas drucken (falsche Auflösung, nicht alle Seiten).

## R8: Fotos und Bilder

- **Decision**: Laden wie bisher über die Schnittstelle, `createImageBitmap` und Zeichnen auf denselben Canvas. Der Dateiname
  `Foto-<Mandatsnummer>.jpg` entsteht im Browser.
- **Rationale**: Ein Weg für Zoom, Drehen und Drucken; die Datei wird einmal geladen (FR-013), und `blob:` in `img-src` bleibt
  unnötig.
- **Alternatives considered**: `<img>` mit der Adresse des Fotos (zweiter Abruf beim Herunterladen).

## R9: Fremde PDFs auf der Seite von VERA

- **Decision**: Darstellung in der Seite von VERA, geschützt durch: Prüfung beim Hochladen (030 FR-012), kein `eval` und keine
  fremden Skripte durch die CSP, keine Ebene für Links und Formulare, nur ein Bild und keine Angaben aus der Datei, Grenzen aus R5,
  zeitnahe Updates. Das Restrisiko steht als R-28 in der Risikoakzeptanz.
- **Rationale**: Eine Lücke in pdf.js müsste ohne `eval` und ohne einschleusbares Skript auskommen.
- **Alternatives considered**: `iframe` mit `sandbox` und eigener Herkunft: stärker getrennt, verlangt aber eine gelockerte CSP
  (`frame-src`, `frame-ancestors`) und eine eigene Verständigung für Zoom, Tastatur und Druck. Neu zu bewerten, sobald Dateien
  anderer Personen angezeigt werden (#60, #75, #78, #80).

## R10: Text für Screenreader (FR-033)

- **Decision**: Für Dokumente von VERA liest pdf.js den Text je Seite; er steht unsichtbar neben dem Canvas. Schreiben und Fotos
  bekommen nur eine Beschreibung aus den Angaben in VERA.
- **Alternatives considered**: Textebene von pdf.js über dem Bild (zum Markieren mit der Maus; nicht verlangt).

## R11: Abruf und Protokoll

- **Decision**: Kein neuer Endpunkt. Der Abruf startet im Klick, nicht beim Anzeigen der Komponente, und läuft je Öffnen einmal.
  Vorschau und Download benutzen dieselben Adressen, Rechte, Grenzen und Lesezugriffe.
- **Ergänzung (2026-12-27, Umsetzung von US1)**: `GET /api/mandates/{id}/versions/{n}` liefert zusätzlich `mandateNumber`. Die Seite der
  Version kannte die Mandatsnummer nicht, die Vorschau muss sie nennen (FR-004). Verworfen: aus dem Dateinamen lesen (kein
  verlässlicher Vertrag) und das Mandat zusätzlich abrufen (zweiter Eintrag im Zugriffsprotokoll).
- **Rationale**: Ein Abruf im Effekt liefe in Reacts StrictMode doppelt und stünde doppelt im Protokoll (SC-005).

## Messwerte zu SC-002

| Fall | Chromium | Firefox | WebKit | Ziel |
|---|---|---|---|---|
| Dokument mit 40 Seiten Text, erste Seite | 0,13 s | 0,23 s | 0,18 s | 2 s |
| Scan, 20 Seiten, 13 MB, erste Seite | 0,36 s | 0,58 s | 1,74 s | 3 s |

Gemessen am Entwicklungsrechner, ohne Laden der Bibliothek. Auf einem Handy ist das von Hand abzunehmen.

Seitenwechsel im Scan mit 20 Seiten und knapp 10 MB, Chromium, 2026-12-27, Ziel 1 s:

| Fall | ohne Vorbereitung | mit Vorbereitung (R4) |
|---|---|---|
| erster Sprung ans Ende | 1,7 bis 1,9 s | 0,3 bis 0,5 s |
| weitere Sprünge | 0,3 bis 1,1 s | 0,3 bis 1,03 s |
| Blättern zur nächsten Seite | – | unter 0,03 s |

Bei weiteren Sprüngen braucht Chromium für etwa jede dritte Seite rund 0,5 s länger. Das liegt an der Engine und ließ sich nicht
abstellen; auf dem Entwicklungsrechner überschritten zwei von 40 Sprüngen das Ziel um höchstens 0,03 s.
