# Research: Standardgruppen im Häuslichen Inventar, eigene Räume und Gebäude

Grundlage: Spec 016 (geklärt 2026-12-18), Umsetzung von 015 (Stand `main`, 2026-12-18),
Altsystem `VERA.xojo_binary_project` (Methoden `DBCreateTableData`, `FillListBoxRaum`).

## R1 Speicherort der Gebäude

- **Decision**: Neue Liste `buildings` im verschlüsselten `MandateContent`, neben `groups` und
  `positions`. Ein Raum (Gruppe unter `householdContents`) verweist per `buildingId` auf sein
  Gebäude; Positionen verweisen weiter nur auf ihre Gruppe (`groupId`). Das Gebäude einer
  Position ergibt sich aus ihrer Gruppe.
- **Rationale**: Gebäudenamen sind Mandatsinhalt wie Raumbezeichnungen („Altenteil Oma“). So
  gelten Verschlüsselung, Version, Änderungsprotokoll, Export und Aufbewahrung von 010/015 ohne
  neue Sammlung oder Datenbankrechte. Weil Positionen nur auf Gruppen zeigen, verschiebt das
  Ändern von `buildingId` eines Raums alle seine Positionen mit (FR-008) und es gibt keine
  doppelte Zuordnung, die auseinanderlaufen kann.
- **Alternatives considered**: `buildingId` zusätzlich an jeder Position: doppelte Wahrheit,
  muss beim Verschieben eines Raums nachgezogen werden. Gebäude als Gruppe mit Eltern-Gruppe
  (allgemeine Baumstruktur): Gruppen in Gruppen unter allen Summen wären möglich, die Spec will
  sie aber nur unter Summe 4 und nur zweistufig (Prinzip VIII).

## R2 Standardgruppen als gespeicherte Gruppen mit eigener Art

- **Decision**: Zwei neue Werte in `GroupKind`, nur für `householdContents`:
  `HOUSEHOLD_MISC` „Sonstiges häusliches Inventar“ und `HOUSEHOLD_NON_OWNER` „Nicht
  Hauseigent. o. häusliches Inventar“ (Wortlaut nach Jochen 2026-12-18). Jedes Gebäude hat genau
  eine Gruppe jeder dieser Arten; sie werden mit dem Gebäude angelegt und gelöscht. Ihre
  Bezeichnung ist die feste Bezeichnung der Art. Über die Gruppen-Endpunkte lassen sie sich
  weder anlegen noch ändern noch löschen.
- **Rationale**: Als echte Gruppen tragen sie Positionen über das vorhandene `groupId`;
  Zwischensummen, Anzeige, Export und Änderungsprotokoll von 015 gelten unverändert. Die
  Prüfung gegen die Standardgruppen des Gebäudes (R5) verhindert einen Raum, der wie eine
  Standardgruppe heißt (FR-007).
- **Alternatives considered**: Standardgruppen nur in der Anzeige ableiten (Position mit
  Kennzeichen „Sonstiges“ oder „Nicht Hauseigentum“ statt `groupId`): zweite Art der Zuordnung
  neben `groupId`, jede Stelle (Formular, Export, Aufbewahrung) bräuchte einen Sonderfall.

## R3 Bestehende Mandate ohne Umstellung (Normalisierung beim Lesen)

- **Decision**: Der kompakte Konstruktor von `MandateContent` ergänzt fehlende Teile, sodass
  jeder Inhalt, ob neu oder alt gespeichert, diese Invarianten erfüllt:
  1. Gibt es kein Gebäude, entsteht das **erste Gebäude** „Wohnhaus“ mit fester ID
     `FIRST_BUILDING_ID` und seinen zwei Standardgruppen.
  2. Fehlt einem Gebäude eine seiner Standardgruppen, ergänzt VERA sie (Jochen 2026-12-18). Die
     ID einer Standardgruppe ist **immer aus Gebäude-ID und Art abgeleitet**
     (`PositionGroup.standardGroupId(buildingId, kind)`: SHA-256 über `buildingId` und den Namen
     der Art, die ersten 16 Bytes als Base64url, 22 Zeichen wie jede ID), beim Anlegen eines
     Gebäudes ebenso wie beim Ergänzen. Eine ergänzte Standardgruppe hat deshalb bei jedem Lesen
     dieselbe ID.
  3. Ein Raum unter `householdContents` ohne `buildingId` (aus 015) gehört zum ersten Gebäude.
  4. Eine Position unter `householdContents` ohne `groupId` gehört zu „Sonstiges häusliches
     Inventar“ des ersten Gebäudes (FR-004).

  „Erstes Gebäude“ heißt: der erste Eintrag der geordneten Liste `buildings` (R13, FR-006a).
- **Rationale**: 010 und 015 lesen fehlende Felder bereits im Konstruktor als leer; eine
  Datenmigration müsste jeden Inhalt entschlüsseln, neu verschlüsseln und die Version erhöhen.
  Die feste ID des ersten Gebäudes und die abgeleiteten IDs der Standardgruppen sorgen dafür,
  dass ein noch nicht wieder gespeichertes Mandat bei jedem Lesen dieselben IDs zeigt, sodass die
  Oberfläche damit arbeiten kann; eigene Konstanten für die Standardgruppen des ersten Gebäudes
  braucht es nicht. Weil alter und neuer Inhalt
  beim Ändern gleich normalisiert werden, entstehen im Änderungsprotokoll keine Scheineinträge
  für Gebäude und Standardgruppen. Summe 4 ändert sich nicht, weil keine Position wegfällt
  (SC-002). Feste und abgeleitete IDs gelten je Mandat und stoßen mit zufälligen IDs (128 Bit)
  praktisch nicht zusammen; die Ableitung ist kein Geheimnis und muss keines sein, weil IDs nur
  innerhalb des eigenen, berechtigten Mandats aufgelöst werden.
- **Alternatives considered**: Einmalige Migration beim Start: viele Schreibvorgänge, Version
  und Änderungsprotokoll jedes Mandats ändern sich, Fehler mitten im Lauf schwer zu behandeln.
  Zufällige IDs beim Lesen oder Ergänzen: wechseln bei jedem Abruf, bis das Mandat gespeichert
  wird. Feste Konstanten nur für das erste Gebäude: deckt eine fehlende Standardgruppe eines
  weiteren Gebäudes nicht ab.

## R4 Endpunkte für Gebäude

- **Decision**: `POST /api/mandates/{id}/buildings` (hängt ans Ende an), `PUT
  …/buildings/{buildingId}`, `PUT /api/mandates/{id}/household-order` (Reihenfolge von Gebäuden und Räumen, R13), `DELETE
  …/buildings/{buildingId}?version=…&confirmContentsDeleted=…`, nach dem Muster der
  Gruppen-Endpunkte (015 R3): Version im Body bzw. als Parameter, Antwort das ganze Mandat.
  Anlegen erzeugt Gebäude und zwei Standardgruppen in einer Änderung. Löschen ist abgelehnt,
  wenn es das letzte Gebäude ist (`buildings`/`LAST_BUILDING`), und braucht eine Bestätigung,
  wenn das Gebäude Positionen hat (`building`/`CONFIRMATION_REQUIRED`); dann werden Gebäude,
  seine Gruppen, deren Positionen und deren Fotos gelöscht (FR-009, wie 015 FR-007).
- **Rationale**: gleiche Berechtigung, Versionsprüfung und Fehlerform wie bei Gruppen und
  Positionen; ein eigener Dienst `MandateBuildings` über `MandateService.changeContent`.
- **Alternatives considered**: Gebäude als weitere Art im Gruppen-Endpunkt: vermischt zwei
  verschiedene Dinge und deren Regeln (Standardgruppen, letztes Gebäude) in einer Prüfung.

## R5 Bezeichnungen und Namenskonflikte

- **Decision**: Unter `householdContents` darf ein Raum nicht so heißen wie eine Standardgruppe
  seines Gebäudes (ohne Groß-/Kleinschreibung, nach `Locale.ROOT`; `name`/`DUPLICATE`). Räume
  untereinander dürfen gleich heißen, auch im selben Gebäude (Jochen 2026-12-18, FR-007); die
  Oberfläche zeigt dann an den betroffenen Räumen einen Hinweis auf den Namenskonflikt und im
  Raumdialog vor dem Speichern (FR-007a). Der Server meldet Konflikte nicht eigens, die
  Oberfläche erkennt sie aus der Antwort (gleiche Bezeichnung, gleiches Gebäude). Unter allen
  anderen Summen bleibt die Eindeutigkeit je Summe wie in 015. Gebäudebezeichnungen sind
  eindeutig im Mandat.
- **Rationale**: In der Sicherung haben 5 Mandate Räume, die in einem Gebäude gleich hießen
  (R12); eine harte Ablehnung würde die Erfassung solcher Haushalte blockieren. Der Hinweis hält
  die Bezeichnungen für Druck und Export trotzdem unterscheidbar, sobald der Anwender umbenennt.
  Die Standardgruppen bleiben reserviert, weil ihre Bezeichnungen fest sind.
- **Alternatives considered**: eindeutig je Gebäude erzwingen (bisheriger Stand): blockiert die
  Erfassung. Konflikt vom Server melden (eigenes Feld): unnötig, die Oberfläche hat alle Daten.
  Automatisch umbenennen („Küche 2“): ändert Eingaben ohne Zutun des Anwenders.

## R6 Zuordnung von Positionen unter Summe 4

- **Decision**: Unter `householdContents` hat jede Position nach dem Speichern eine `groupId`.
  Kommt eine Position ohne `groupId` (neu, geändert oder aus einer anderen Summe nach 4
  verschoben), setzt der Server „Sonstiges häusliches Inventar“ des ersten Gebäudes (R3 Punkt
  4). Eine `groupId` muss zu einer Gruppe derselben Summe gehören, wie bisher
  (`groupId`/`GROUP_NOT_IN_SUM`); jede Gruppe jedes Gebäudes ist erlaubt (FR-008).
- **Rationale**: ersetzt „ohne Raum“ (FR-004), ohne dass die Oberfläche eine ID kennen muss;
  alte Clients, die keine `groupId` senden, funktionieren weiter.
- **Alternatives considered**: `groupId` unter 4 Pflicht: bricht bestehende Aufrufe, und die
  Oberfläche müsste die ID der Standardgruppe vorab auflösen.

## R7 Räume in Gebäuden und Verschieben

- **Decision**: `PositionGroupInput` bekommt `buildingId`: Pflicht unter `householdContents`
  (`buildingId`/`REQUIRED`, unbekannt → `buildingId`/`UNKNOWN_BUILDING`), unter anderen
  Summen verboten (`buildingId`/`NOT_ALLOWED`). Ändern der `buildingId` eines Raums verschiebt
  ihn mit allen Positionen ans Ende der Räume des neuen Gebäudes (FR-008, FR-006b).
  `sortOrder` ist unter `householdContents` nicht erlaubt (`sortOrder`/`NOT_ALLOWED`), weil dort
  die Reihenfolge per Drag & Drop gilt (R13). Die Grenze von 50 Gruppen (015 FR-010) zählt nur Gruppen,
  die keine Standardgruppen sind; Gebäude haben eine eigene Grenze von 20 (FR-013).
- **Rationale**: ein Feld genügt für Anlegen und Verschieben; Prüfung am Server (Prinzip II).
- **Alternatives considered**: eigener Endpunkt „Raum verschieben“: kein Mehrwert gegenüber
  `PUT` mit geänderter `buildingId`.

## R8 Anzeige und Druck

- **Decision**: Die Gliederung bleibt im Browser (wie 015): `positionGroups.ts` bekommt eine
  Funktion, die Summe 4 nach Gebäuden gliedert. Bei einem Gebäude liefert sie eine flache Liste
  (Räume in Serverreihenfolge, dann `HOUSEHOLD_MISC`, dann `HOUSEHOLD_NON_OWNER`), bei mehreren
  je Gebäude einen Abschnitt mit Bezeichnung, Räumen, Standardgruppen und Zwischensumme. Der Druck
  bleibt der Browser-Druck der Detailseite: Abschnitte ohne Positionen (Raum, Standardgruppe,
  Gebäude) bekommen eine Klasse, die `print.css` unter `@media print` ausblendet; hat Summe 4
  gar keine Positionen, bleibt im Druck nur die Überschrift „4. Häusliches Inventar: 0,00 €“.
  Die Aktionsschaltflächen sind im Druck ohnehin nicht nötig und werden mit ausgeblendet.
- **Rationale**: kein neuer Druckbogen, keine Serverlogik für Anzeige; CSS aus einer Datei
  bleibt mit der CSP `style-src 'self'` vereinbar. Die Regel gilt nur unter Summe 4; unter
  anderen Summen zeigt der Druck leere Gruppen weiter wie 015.
- **Alternatives considered**: eigener Druckbogen wie die Umrechnungsvorschau (008): doppelte
  Darstellung derselben Liste. Leere Gruppen auch am Bildschirm ausblenden: die
  Vertrauensperson fände die Standardgruppen nicht (Edge Cases der Spec).

## R9 Export

- **Decision**: Exportformat (005, `version` bleibt 1, nur ergänzt): neue Liste `gebaeude` je
  Mandat (`bezeichnung`) in der Reihenfolge der Gebäude, immer mit mindestens einem Eintrag;
  `gruppen[].gebaeude` (Bezeichnung, nur bei `hausrat`); `positionen[].gebaeude` (nur bei
  `hausrat`); neue Arten `SONSTIGES_HAUSRAT` und `NICHT_HAUSEIGENTUM`. Die Standardgruppen
  erscheinen in `gruppen` wie andere Gruppen, sodass `gruppen` bei jedem Mandat vorhanden ist.
  Ein Namenskonflikt (R5) wird im Export nicht eigens ausgewiesen (Jochen 2026-12-18).
- **Rationale**: Gleiche Raumnamen in verschiedenen Gebäuden machen `positionen[].gruppe`
  allein mehrdeutig. Der Export gibt den gespeicherten Inhalt vollständig wieder, auch bei nur
  einem Gebäude; das Ausblenden ist nur eine Regel der Anzeige.
- **Alternatives considered**: Gebäude nur bei mehreren exportieren: der Export hinge an einer
  Anzeigeregel, und das Umbenennen des einzigen Gebäudes ginge verloren.

## R10 Aufbewahrung und Änderungsprotokoll

- **Decision**: Gebäude werden wie Gruppen behandelt: Änderungsprotokoll mit
  `buildings.<id>.name`, `buildings.<id>.position`, `groups.<id>.buildingId` und
  `groups.<id>.position` (Räume unter 4);
  `MandateRetentionService.withoutNotMandatory` übernimmt `buildingId` beim Neuaufbau der Gruppen
  und die Gebäude in ihrer Reihenfolge. `RetentionFields`: `buildings.*.name`,
  `buildings.*.position`, `groups.*.buildingId` und `groups.*.position` aufbewahrungspflichtig
  wie `groups.*.name`
  (die Reihenfolge ist Teil der Gliederung und enthält keine personenbezogenen Daten); die
  Ersetzung der IDs durch `*` kennt zusätzlich die Liste `buildings.`.
- **Rationale**: FR-012; gleiche Datenkategorie wie Raumbezeichnungen.
- **Alternatives considered**: keine.

## R11 Bezeichnung des ersten Gebäudes

- **Decision**: „Wohnhaus“. Bei nur einem Gebäude erscheint die Bezeichnung nirgends in Anzeige
  und Druck, der Export enthält sie. Ab zwei Gebäuden ist sie sichtbar und änderbar; Umbenennen
  ist auch bei nur einem Gebäude über den Gebäudedialog möglich, sobald es angezeigt wird.
- **Rationale**: Spec FR-006 und Assumptions; ein Hof hat in aller Regel ein Wohnhaus.
- **Alternatives considered**: leere Bezeichnung beim ersten Gebäude: verletzt die Regel
  „1 bis 100 Zeichen“ und wäre beim Anlegen des zweiten Gebäudes eine Rückfrage.

## R12 Wortlaut und Abgleich mit dem Altsystem

- **Decision**: Raumarten aus 015 bleiben (decken alle Raumarten des Altsystems ab).
  Standardgruppen mit dem Wortlaut nach Jochen: „Sonstiges häusliches Inventar“ und „Nicht
  Hauseigent. o. häusliches Inventar“. SC-004 wird an einem Mandat der Sicherung geprüft, dessen
  Räume das Gebäude im Namen tragen: Räume je Gebäude neu anlegen, Zwischensummen mit dem
  Altsystem vergleichen (Aufgabe in tasks.md, auf „buero“ wie 015).
- **Rationale**: Spec Clarifications 2026-12-18.
- **Alternatives considered**: keine.
- **Ergebnis des Abgleichs (T052, 2026-12-18)**: statt auf „buero“ lokal an der Sicherung vom
  2026-11-22 (50 entschlüsselte Mandate, nur lesend, Auswertung gibt nur Zahlen aus):
  - Alle 50 Mandate haben Häusliches Inventar: 248 Räume mit 934 Positionen, 666 Positionen in
    „Sonstiges“ (4155) und 73 in „Nicht Hauseigent.“ (4160); keine Position ohne Raumkopf. Damit
    gehen alle Positionen in Räume oder die beiden Standardgruppen auf.
  - Grenzen reichen: höchstens 24 Räume je Mandat (Grenze 50), höchstens 7 Räume derselben Art,
    Raumbezeichnungen höchstens 35 Zeichen (mit Art unter 100).
  - Summe 4 = Summe aller Positionen unter 4 bei 48 von 49 Mandaten mit gedrucktem Antrag (Bezug:
    letzter Eintrag der Tabelle `print`, wie im Altsystem); eines weicht um 2.000 € ab (vermutlich
    nach dem letzten Druck geändert), eines hat keinen gedruckten Antrag. Die Zwischensummen je
    Raum sind in beiden Systemen die Summe der Positionen.
  - Bei 9 Mandaten trägt dieselbe Bezeichnung Räume verschiedener Art, ein Hinweis auf Gebäude
    oder Bewohner (bis zu 7 solcher Bezeichnungen je Mandat, Grenze 20 Gebäude).
  - Bei 5 Mandaten hätten 9 Räume in einem Gebäude dieselbe Bezeichnung (gleiche Art ohne oder
    mit gleicher Beschreibung). Daraufhin hat Jochen gleiche Raumnamen erlaubt; VERA zeigt einen
    Hinweis auf den Namenskonflikt (R5, FR-007a).
  - Kein Raum heißt wie eine Standardgruppe.
  - SC-005 (Bedienzeit) ist eine Messung am Bildschirm und mit der Sicherung nicht prüfbar; die
    Abläufe sind im E2E-Test `us35` automatisiert.

## R13 Reihenfolge von Gebäuden und Räumen, Drag & Drop

- **Decision**: Die Reihenfolge der Gebäude ist die Reihenfolge der Liste
  `MandateContent.buildings`, die Reihenfolge der Räume eines Gebäudes ihre Reihenfolge in
  `MandateContent.groups`; beide ohne Zahlenfeld (Jochen 2026-12-18: „Wohnhaus“ zuerst, neue
  Gebäude ans Ende, Gebäude und Räume per Drag & Drop umordnen). Ein einziger Endpunkt `PUT
  /api/mandates/{id}/household-order` nimmt die vollständige neue Gliederung `{version,
  buildings: [{buildingId, roomIds: [...]}, …]}`: jedes Gebäude genau einmal, jeder Raum unter 4
  genau einmal, keine Standardgruppe (`buildings`/`NOT_A_PERMUTATION`,
  `rooms`/`NOT_A_PERMUTATION`). Steht ein Raum unter einem anderen Gebäude als bisher, wechselt
  er dorthin; so ist auch das Ziehen eines Raums in ein anderes Gebäude eine einzige,
  atomare Änderung. Inhalt vor 016 bekommt beim Lesen einmal die Reihenfolge nach der Regel von
  015 (data-model.md Invariante 7).

  Oberfläche: Ziehgriffe an Gebäuden und Räumen mit **Pragmatic Drag and Drop** von Atlassian
  (`@atlaskit/pragmatic-drag-and-drop`, Element-Adapter: `draggable`, `dropTargetForElements`,
  `monitorForElements`; dazu `@atlaskit/pragmatic-drag-and-drop-hitbox` für die nächste Kante
  und `reorderWithEdge`). Die Bibliothek nutzt das Drag & Drop des Browsers; auf dem Mobiltelefon
  startet das Ziehen nach langem Drücken. Die Einfügestelle zeigt eine CSS-Klasse aus einer
  gebündelten Datei. Wie aus einem Ablegen die neue Gliederung wird, steht in einer reinen
  Funktion (`householdOrder.ts`), die sich ohne Browser testen lässt. Räume lassen sich innerhalb ihres Gebäudes und in ein anderes Gebäude
  ziehen, aber nur zwischen Räume, nie hinter die Standardgruppen. Dazu „Nach oben“ und „Nach
  unten“ an jedem Gebäude und Raum als Alternative ohne Ziehen (WCAG 2.2, 2.5.7 Dragging
  Movements, und Tastatur); im Raumdialog wechselt die Auswahl „Gebäude“ das Gebäude. Nach dem
  Ablegen eine Anfrage; die Anzeige folgt der Antwort des Servers, bei 409 bittet eine Meldung
  wie bei Positionen, die Seite neu zu laden. Standardgruppen haben keinen Ziehgriff. Ziehbar ist nur ein Zieh-Symbol „⠿“, nie der
  ganze Abschnitt, damit der Text der Positionen markierbar bleibt (Befund der Code-Review).
- **Rationale**: Eine Liste ohne Zahlenfeld kann keine Lücken oder Gleichstände haben, und
  „neu ans Ende“ ist einfaches Anhängen. Die ganze Gliederung in einer Anfrage hält Umordnen und
  Verschieben zwischen Gebäuden atomar und am Server prüfbar. Pragmatic Drag and Drop ist die
  einzige der geprüften Bibliotheken, die **keine `<style>`-Elemente einfügt**; die CSP von VERA
  (`style-src 'self'` ohne Nonce, `SecurityHeadersConfiguration`) bleibt unverändert
  (Prinzip I). Laut Hersteller funktioniert sie in Firefox, Safari, Chrome, iOS und Android; die
  Eigenheiten der Browser beim Ziehen, besonders auf Android und iOS, löst die Bibliothek, nicht
  eigener Code. Sie ist ohne Darstellung („headless“), sodass Aussehen und die Alternative ohne
  Ziehen bei VERA bleiben; die Doku der Bibliothek verlangt eine solche Alternative ausdrücklich.

  Begründung der neuen Abhängigkeit (Prinzip VIII):
  - Bedarf: Drag & Drop für Gebäude und Räume mit Maus und Touch über zwei Ebenen und zwischen
    Listen (FR-006a, FR-006b); eigener Code müsste die Browser-Eigenheiten selbst lösen.
  - Pflege: Atlassian, aktiv gepflegt, im Einsatz in Jira, Confluence und Trello.
  - Lizenz: Apache-2.0, bei der Installation zu bestätigen (T028).
  - Bekannte Schwachstellen: Abhängigkeitsprüfung in CI wie für alle Pakete; Version fest in
    `package-lock.json`.
  - Größe: Kern ca. 4,7 kB gzip, Hitbox klein; keine weiteren Laufzeitabhängigkeiten außer den
    kleinen Hilfspaketen der Bibliothek selbst (bei der Installation zu prüfen).
  - React 19: laut Hersteller unterstützt, aber nicht eigens getestet; die Bibliothek ist ohne
    Framework gebaut, die Anbindung an React schreibt VERA selbst (`useHouseholdDrag.ts`).
  - Prüfung bei der Installation (T030, 2026-12-18): `@atlaskit/pragmatic-drag-and-drop` 4.0.1 und
    `@atlaskit/pragmatic-drag-and-drop-hitbox` 3.0.0, beide Apache-2.0, ohne Peer-Abhängigkeit
    auf React. Neu im Lockfile nur `bind-event-listener` 3.0.0 und `raf-schd` 4.0.3 (beide MIT);
    `@babel/runtime` 7.29.16 (MIT) war schon als Entwicklungsabhängigkeit da und ist jetzt auch
    Laufzeitabhängigkeit. `npm audit`: 0 Schwachstellen. Versionen fest in `package.json`
    (`--save-exact`) und `package-lock.json`.
- **Alternatives considered**: `sortOrder` wie in 015: Jochen will Drag & Drop, und neue Einträge
  müssten eine Zahl bekommen. Getrennte Endpunkte für Gebäude- und Raumreihenfolge: Ziehen eines
  Raums in ein anderes Gebäude bräuchte zwei Anfragen (Gebäude wechseln, dann ordnen) mit
  Zwischenstand und Versionskonflikt. Eigener Code mit Pointer Events: mehr Code und
  Browser-Eigenheiten (Scrollen beim Ziehen, Touch) selbst zu lösen; die frühere Annahme, das
  Drag & Drop des Browsers sei auf Mobilbrowsern unzuverlässig, ist laut Hersteller von
  Pragmatic Drag and Drop überholt. dnd-kit (`@dnd-kit/react`, ca. 27 kB) und @hello-pangea/dnd
  (ca. 31 kB): besseres Ziehen per Tastatur und Ansagen für Screenreader, fügen aber
  `<style>`-Elemente ein und brauchen eine CSP-Nonce oder `'unsafe-inline'`; das schwächt die
  CSP (Prinzip I) und bräuchte eine Risikoakzeptanz. Ziehen auch unter anderen Summen: nicht
  gewünscht; dort bleibt `sortOrder`.
