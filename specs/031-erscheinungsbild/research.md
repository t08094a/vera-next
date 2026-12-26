# Research: Ansprechendes, einheitliches Erscheinungsbild (031)

## R1 – Tailwind CSS v4 zur Bauzeit

**Entscheidung**: `tailwindcss` und `@tailwindcss/vite`, beide 4.3.5, als Entwicklungsabhängigkeiten. Das
Ergebnis ist eine gewöhnliche CSS-Datei, die VERA selbst ausliefert.

**Begründung** (Constitution VIII): Vorgabe von Jochen (2026-12-26). MIT-Lizenz, aktiv gepflegt; das Plugin
nennt Vite 8 als unterstützt. Zur Laufzeit läuft kein zusätzlicher Code, und `style-src 'self'` genügt. Im
Versuch entstanden weder `data:`-Adressen noch Verweise auf fremde Server.

**Zu beachten**:

- Mindestversionen laut Tailwind-Dokumentation: Chrome 111, Safari 16.4, Firefox 128. VERA verlangt „aktuelle
  Desktop- und Mobilbrowser“ (001 plan.md); die Grenze kommt in ADR 0030 und die Release-Hinweise.
- Neue Pakete werden nur installiert, wenn sie mindestens 7 Tage alt sind. Das verlangt die Umgebung auf dem
  Entwicklungsrechner (`npm_config_min_release_age=7`), nicht `frontend/.npmrc`; für Aktualisierungen wartet
  Dependabot (`cooldown`, 3 bis 30 Tage). Vite 8.4.5 ist vom 2026-12-21 08:26 UTC, deshalb scheitert `npm install`
  neuer Pakete bis zum 2026-12-28 mit `ERESOLVE`. Die neuen
  Pakete selbst sind älter (am 2026-12-26 mindestens 11 Tage). Deshalb ist die Sperrdatei vorbereitet: npm hat die
  neuen Einträge bei aktiver Altersregel ermittelt, nur der Abgleich mit Vite entfiel (`--legacy-peer-deps`).
  Übernommen sind nur neue Einträge, kein vorhandener ist geändert oder entfernt. Ab dem 2026-12-28
  muss npm ohne diese Option dieselbe Sperrdatei bestätigen (tasks.md, Pull Request 1).
- Dependabot: `tailwindcss` und `@tailwindcss/*` in eine gemeinsame Gruppe, weil ihre Versionen gleich sein
  müssen.

**Verworfen**: eigenes CSS ohne Tailwind (von Jochen abgelehnt); shadcn/ui: Radix Select und Scroll Area fügen
Inline-Styles ein, die ohne Nonce an der CSP scheitern.

## R2 – Gestaltung nur am Bildschirm, Druck bleibt unberührt

**Entscheidung**: Alle neuen Regeln, auch Preflight und die Utility-Klassen, werden mit dem Medium `screen`
eingebunden:

```css
@layer theme, base, components, utilities;
@import 'tailwindcss/theme.css' layer(theme);
@import 'tailwindcss/preflight.css' layer(base) screen;
@import './base.css' layer(base) screen;
@import './components.css' layer(components) screen;
@import 'tailwindcss/utilities.css' layer(utilities) screen;
```

**Begründung**: Im Druck gelten dann wie bisher nur die Vorgaben des Browsers und `print.css` (FR-017). Im
Versuch (Tailwind 4.3.5, Vite 8.4.4, auch minimiert) stand jede Gestaltungsregel unter `@media screen`.
Außerhalb blieben nur Variablen (`:root`, `@property`, `@layer properties`), die allein nichts gestalten.

**Folgen**:

- Klassen mit `print:` wirken nicht. Druckregeln stehen weiter in `print.css`, `search.css` und den Dateien der
  Bereiche, ohne Ebene (`@layer`), und haben dort Vorrang.
- Neue Elemente dürfen den Ausdruck nicht verändern: Der neue Link am Namen (FR-022) wird im Druck wie Text
  dargestellt, `LockedArea` (R6) bekommt für alle Medien `display: contents`.
- `npm run check:styles` prüft das gebaute CSS bei jedem Lauf (R9).

**Verworfen**: Preflight weglassen (Browser-Unterschiede bleiben, der Druck wäre durch die übrigen Regeln
trotzdem betroffen); Ausdrucke neu gestalten (widerspricht FR-017).

## R3 – Farben, Schrift und Abstände als Tokens

**Entscheidung**: `@theme` löscht mit `--color-*: initial` die mitgelieferte Palette und legt nur die Werte aus
[data-model.md](data-model.md#gestaltungswerte) fest. Klassen mit anderen Farbnamen, z. B. `bg-red-500`,
erzeugen dann kein CSS (im Versuch bestätigt).

**Begründung**: SC-001 gilt damit weitgehend von selbst. Alle Größen stehen in `rem`, so wirkt eine größere
Grundschrift des Browsers (FR-023).

**Gelb**: Das Logo-Gelb `#ffff00` ist als größere Fläche sehr grell. VERA nutzt `#ffe94a` für Marken und
`#fff8d1` für die Fläche von Warnungen. Gelb hat auf Weiß nur einen Kontrast von 1,2:1; Marken bekommen deshalb einen
dunklen Rand.

**Schrift**: die Systemschrift über Tailwinds Vorgabe `--font-sans`; keine Schriftdatei.

**Heller Modus**: `color-scheme: light` für den Bildschirm, damit der Browser Felder und Bildlaufleisten auch
bei dunklem Betriebssystem hell zeichnet (FR-003).

## R4 – Wo die Gestaltung steht

**Entscheidung**: drei Ebenen.

1. **`base.css`**: ansehnliche Vorgaben für die HTML-Elemente (Überschriften, Absätze, Listen, Felder,
   Schaltflächen, Tabellen, `fieldset`).
2. **`components.css`**: die Bausteine als Klassen, soweit vorhanden unter den heutigen Namen (`dialog`,
   `field`, `field-error`, `hint`, `notice`, `warning`, `actions`, `danger`, `badge`, `visually-hidden`).
3. **Utility-Klassen in den Seiten** nur für Anordnung und Abstände, nicht für das Aussehen von Bausteinen.

React-Komponenten entstehen nur, wo Verhalten dazugehört: `Modal`, `SidePanel`, `LockedArea`, `LockableLink`,
`StatusBadge`, `ActionMark`.

**Begründung**: Durch Ebene 1 sind nach dem ersten Teil auch alle noch nicht bearbeiteten Seiten lesbar (FR-019).
Es gibt 154 Schaltflächen, 88 Eingabefelder und 80 Beschriftungen; sie alle in Komponenten umzubauen, wäre
eine große Änderung ohne Nutzen für Benutzer. Jeder Baustein ist trotzdem genau einmal festgelegt (FR-001).

**Verworfen**: `Button`, `Field` und `Table` als Komponenten für alle Stellen; lange Klassenlisten an jeder
Stelle (Abweichungen wären nur eine Frage der Zeit).

## R5 – Rückfragen und kurze Dialoge

**Entscheidung**: Eine Komponente `Modal` umschließt die vorhandenen Dialoge. Der Dialog bleibt an seiner Stelle
im Dokument und wird mit `position: fixed` über die Seite gelegt. Solange er offen ist, setzt `Modal` auf dem Weg
vom Dialog bis `body` bei allen Nachbarelementen `inert`, außer bei Elementen mit `data-above-dialogs`. Gerät der
Fokus trotzdem hinaus, holt `Modal` ihn zurück. Maßgeblich ist immer der zuletzt geöffnete Dialog; schließt er sich,
gilt wieder die Sperre des Dialogs darunter. So geben sich zwei offene Dialoge nicht gegenseitig frei, und keiner sperrt
den, der über ihm liegt. Was während des Dialogs auf der Seite hinzukommt, wird ebenfalls gesperrt.

**Begründung**: `inert` sperrt Maus, Tastatur und Screenreader zugleich. Weil der Dialog nicht umzieht, bleiben
Druckreihenfolge, React-Struktur und die Bezüge der Tests erhalten. Eingabe- und Escape-Taste bleiben Sache der
Dialoge wie heute (001 FR-072).

**Erster Fokus und Anfang des Dialogs**: Setzt ein Dialog selbst keinen Fokus (heute Kündigung, Ausschluss und
Widerspruch vor „Weiter“, Version abschließen), setzt `Modal` ihn auf die Überschrift (`tabindex="-1"`). Dort löst die
Eingabetaste nichts aus. Weil „Abbrechen“ in hohen Dialogen weit unten steht, würde der Fokus den Titel aus dem Bild
schieben; `Modal` stellt den Bildlauf nach dem ersten Fokus auf den Anfang. Damit die Reihenfolge feststeht, nennt ein
Dialog sein Element für den ersten Fokus mit `initialFocus`, statt ihn in einem eigenen Effekt zu setzen.

**Übergang** (FR-019): Fenster und Abdunkeln hängen an einer eigenen Klasse von `Modal`, nicht an `dialog` und
`dialog-backdrop`. Diese tragen heute auch die Sitzungswarnung und die Formulare. Bis zur Umstellung bleiben alle
Dialoge als Kasten im Seitentext und verdecken nichts.

**Ende der Sperre** (FR-024): Die Sperre hängt am Aufräumen des Effekts von `Modal` und `SidePanel`, nicht an den
Schaltflächen. Sie endet deshalb auch, wenn der Dialog aus einem anderen Grund verschwindet.

**Ältere Browser** (FR-026): Ohne `inert` (vor Chrome 102, Safari 15.5, Firefox 112) bleibt die Seite dahinter wie heute
bedienbar. Es gibt keinen Ersatz dafür; maßgeblich ist die Prüfung am Server.

**Sitzungswarnung**: `SessionExpiryWarning` trägt `data-above-dialogs`, liegt auf der obersten Ebene, dunkelt
nichts ab und benutzt `Modal` nicht (FR-011). Schließt sie sich, kehrt der Fokus dorthin zurück, wo er vorher war.

**Verworfen**: `<dialog>` mit `showModal()`: Es macht alles außerhalb unbedienbar, also auch die Sitzungswarnung.
Umzug per Portal nach `body`: ändert die Druckreihenfolge bei offenem Dialog.

## R6 – Formulare neben dem Mandat

**Entscheidung**: `PositionForm`, `PositionGroupForm` und `BuildingForm` benutzen `SidePanel`. Ab 64 rem Breite
(1024 Bildpunkte) steht das Formular als fester Bereich von 30 rem am rechten Rand, und die Seite macht ihm Platz;
darunter füllt es die ganze Fläche.

- **Sperren ohne `inert`**: `inert` würde das Mandat auch vor Screenreadern verbergen und widerspräche FR-020.
  Stattdessen umschließt `LockedArea` Kopfzeile, Suche und Mandat mit `<fieldset role="none">`, das bei offenem
  Formular `disabled` ist. Der Browser sperrt damit alle Schaltflächen und Felder darin und sagt sie als gesperrt
  an. Links kennen kein `disabled`; `LockableLink` zeigt sie dann als gesperrten Text (`aria-disabled`, ohne Ziel).
- **„Abmelden“** steht außerhalb der `LockedArea` der Kopfzeile und bleibt auf breiten Bildschirmen bedienbar (FR-020).
  `requestDraftFlush` sichert das offene Formular wie heute, danach fragt `LogoutConfirmation` als `Modal` über dem
  Formular. Auf schmalen Bildschirmen verdeckt das Formular die Kopfzeile; dann ist auch „Abmelden“ gesperrt, damit der
  Fokus nicht auf ein verdecktes Element gerät (FR-013).
- **Das Formular selbst** steht im Dokument neben, nicht in einem gesperrten Bereich. Kopfzeile, die übrigen
  Abschnitte der Mandatsseite und die Positionsliste bekommen deshalb je eine eigene `LockedArea`; den Zustand
  teilt `PageLockContext` in `Layout`.
- **Ziehen von Räumen und Gebäuden** kennt schon eine Bedingung (029 FR-014); „Formular offen“ kommt hinzu.
- **Lesen mit der Tastatur**: Der Bereich des Mandats bekommt bei offenem Formular auf breiten Bildschirmen
  `tabindex="0"` und scrollt dann mit den Pfeiltasten. Auf schmalen Bildschirmen entfällt das, weil er verdeckt ist.
- **Leseposition**: Beim Öffnen und Schließen ändert sich die Breite und damit der Umbruch. `SidePanel` merkt sich
  die Lage des auslösenden Elements und gleicht den Bildlauf aus.
- **Trefferliste der Suche (026)**: Drei Spalten passen erst ab 90 rem. Darunter rückt die Liste bei offenem
  Formular über die Seite, wie heute auf schmalen Bildschirmen.

**Verworfen**: Formular per Portal außerhalb des gesperrten Bereichs (Druckreihenfolge); Klicks nur abfangen, ohne
die Elemente zu sperren (nicht erkennbar, für Screenreader irreführend).

## R7 – Fokus nach dem Schließen

**Entscheidung**: `useReturnFocus` merkt sich beim Öffnen das fokussierte Element. Nach dem Schließen, und erst wenn
die Sperre aufgehoben ist, bekommt es den Fokus zurück. Gibt es das Element nicht mehr oder hatte keines den Fokus
(Safari fokussiert angeklickte Schaltflächen nicht), geht er an die Überschrift des umgebenden Abschnitts
(`tabindex="-1"`), ebenso bei einem gesperrten Element und bei einer endgültigen Aktion (`danger`). Folgt auf einen
Dialog ein zweiter, etwa auf das Datum die Rückfrage, gilt das Element, das den ersten geöffnet hat. Liegt darunter noch
ein offener Dialog, bekommt dessen Überschrift den Fokus, weil alles andere gesperrt ist.

## R8 – Tabellen

**Entscheidung**: `.table-scroll` bleibt der Bereich zum seitlichen Scrollen.

- **Reicht die Breite** (Mandatsliste ab 64 rem), ist er kein eigener Scrollbereich; die Kopfzeile haftet am
  Fensterrand (`position: sticky; top: 0`).
- **Reicht sie nicht**, ist er höchstens 80 % der Fensterhöhe hoch und scrollt in beide Richtungen; die Kopfzeile
  haftet an ihm. Ein Element, das seitlich scrollt, ist für `sticky` immer auch der senkrechte Bezug, deshalb geht
  es nicht ohne eigene Höhe.
- **Stehende Spalte** (FR-021): Die zweite Spalte haftet links, die Mandatsnummer davor wandert hinaus. Die
  Reihenfolge der Spalten bleibt. Breite `45vw` (erlaubt ist die Hälfte), damit bei 320
  Bildpunkten die längste Überschrift daneben passt.
- **Ränder**: `border-collapse: separate` mit Abstand 0, weil Ränder sonst nicht mit haften.
- **Links** (FR-022): bei `pointer: coarse` mindestens 44 Bildpunkte hoch.

## R9 – Prüfungen

**Entscheidung**:

- **`npm run check:styles`** (neu, Teil von `npm run check`) baut das CSS und prüft: Gestaltungsregeln nur unter
  `@media screen` oder in den bekannten Druckregeln; keine fremden Adressen; keine Farbwerte und keine
  `style`-Attribute außerhalb der Token-Datei; Kontrast der Farbpaare aus data-model.md.
- **Barrieren** (SC-002): `@axe-core/playwright` 4.14.1 als Entwicklungsabhängigkeit (MPL-2.0, wird nicht ausgeliefert),
  Regeln WCAG 2.0 bis 2.2, A und AA. Automatisch findet das nur einen Teil; Tastatur prüfen eigene E2E-Schritte,
  Screenreader eine Stichprobe von Hand.
- **Breiten** (SC-003): E2E bei 320, 768 und 1280 Bildpunkten: kein waagrechtes Scrollen der Seite, Bedienelemente im
  Bild.
- **Selbstprüfung**: `frontend/e2e/erscheinungsbild-pruefung.spec.ts` legt der Hilfsfunktion absichtlich fehlerhafte
  Seiten vor, damit „keine Befunde“ etwas bedeutet. Sie braucht weder Konto noch Daten.
- **Schutz** (FR-018, SC-006): E2E zählt Verstöße gegen die CSP und Anfragen an fremde Server; Soll ist 0.
- **Druck**: Vor der ersten Änderung entstehen auf `main` PDFs der vier Ausdrucke mit festen Testdaten. Danach werden
  Text, Reihenfolge und Seitenzahl verglichen, dazu das Bild von Hand (SC-005).
- **Freigabe**: E2E legt je Seite und Breite ein Bildschirmfoto in den Playwright-Bericht (nur erfundene Daten).

**Verworfen**: Bildvergleich als Pflichtprüfung in der CI: Schriften unterscheiden sich je Rechner, die Prüfung
wäre unzuverlässig (Constitution VI).

## R10 – Markierung offener Aktionen

**Entscheidung**: `ActionMark` zeigt „!“ auf gelber Fläche mit dunklem Rand (`aria-hidden`). Der Text „(Aktion
erforderlich)“ steht wie heute im Link. Er wird bei Zeiger oder Tastaturfokus sichtbar; sein Platz im Eintrag ist
immer reserviert. Bei Geräten ohne Zeiger (`hover: none`) ist er nur für Screenreader da.

**Begründung**: Ohne überlagernde Blase springt nichts, und nichts wird verdeckt; die Regeln für eingeblendete
Inhalte (WCAG 1.4.13, Schließen mit Escape) greifen nicht.

## R11 – Meldungen ohne Farbe unterscheiden

**Entscheidung**: Fehler, Warnung, Erfolg und Hinweis bekommen je ein eigenes Zeichen vor dem Text und einen
kräftigen linken Rand. Das Zeichen kommt aus dem CSS (`::before`) mit leerem Ersatztext, damit Screenreader es nicht
vorlesen und die Texte unverändert bleiben (FR-004). Kann ein Browser den Ersatztext nicht, zeigt er nur das Zeichen.

Nicht jede Statuszeile (`role="status"`) ist eine Meldung: „2 von 5 Mandaten“ oder „wird geladen“ bleiben Text. Als
Kasten erscheint nur, was eine der Klassen aus dem [UI-Vertrag](contracts/ui.md#meldungen) trägt.
