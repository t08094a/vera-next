# Gestaltung von VERA next

Regeln für alle Seiten ([FR-005](../specs/031-erscheinungsbild/spec.md#fr-005), [ADR 0030](../docs/adr/0030-erscheinungsbild-mit-tailwind.md)).
Eine neue Seite braucht meist keine eigenen Regeln: HTML-Elemente sind schon gestaltet, für den Rest gibt es Bausteine.
Beispiele, Testdaten und Bildschirmfotos zeigen nur erfundene Personen, Mandate und Organisationen, auch kein Logo einer
echten Organisation.

## Wo was steht

| Datei                                     | Inhalt                                                                |
| ----------------------------------------- | --------------------------------------------------------------------- |
| `src/styles/app.css`                      | Farben, Schriftgrößen, Breiten und Ebenen; einziger Ort für Farbwerte |
| `src/styles/base.css`                     | Aussehen der HTML-Elemente ohne Klasse                                |
| `src/styles/components.css`               | Bausteine, jeder genau einmal                                         |
| `src/shared/ui/`                          | Bausteine mit Verhalten (`Modal`, `TableScroll`, `StatusBadge` …)     |
| `src/print.css`, CSS-Dateien der Bereiche | Druckregeln und Besonderheiten eines Bereichs                         |

Reihenfolge bei einer neuen Seite: HTML-Element ohne Klasse, sonst Baustein, sonst Tailwind-Klasse für die Anordnung
(`flex`, `grid`, `gap-3`). Dieselbe Klassenfolge an mehreren Stellen wird ein Baustein in `components.css`.

## Farben

Jede Farbe gibt es als Tailwind-Klasse (`bg-accent-soft`, `text-muted`, `border-line`) und als Variable
(`var(--color-accent-soft)`). Die Farben von Tailwind sind abgeschaltet; `bg-red-500` bewirkt nichts.

| Farbe                     | Verwenden für                                                           | Nicht verwenden für                                    |
| ------------------------- | ----------------------------------------------------------------------- | ------------------------------------------------------ |
| `page`, `surface`         | Seitenhintergrund; Formulare, Tabellen, Dialoge, Kopfzeile              |                                                        |
| `ink`                     | Text                                                                    |                                                        |
| `muted`                   | ergänzende Hinweise, gesperrte Elemente                                 | Text, den man lesen muss, um weiterzukommen            |
| `line`                    | Trennlinien ohne Bedeutung                                              | Rand von Feldern und Schaltflächen (zu wenig Kontrast) |
| `control`                 | Rand von Feldern und Nebenaktionen                                      | Text                                                   |
| `accent`, `accent-strong` | Hauptaktion, Link, aktueller Menüpunkt, Fokus; dunkler unter dem Zeiger | Überschriften, Schmuck                                 |
| `accent-soft`             | aktueller Menüpunkt, Hinweis, Zeile unter dem Zeiger                    |                                                        |
| `mark`, `mark-soft`       | Fläche für „!“, gesuchte Position; Fläche von Warnungen                 | Schrift, Rand oder Zeichen auf hellem Grund            |
| `danger`, `danger-soft`   | Fehler und endgültige Aktionen                                          | andere Hervorhebungen                                  |
| `success`, `success-soft` | Erfolg                                                                  |                                                        |

Farbe allein trägt nie eine Bedeutung. Dazu gehört immer ein Zeichen, ein Rand oder ein Text. Eine neue Kombination aus
Schrift und Fläche kommt in die Liste in `scripts/check-styles.mjs` und in
[data-model.md](../specs/031-erscheinungsbild/data-model.md#geprüfte-farbpaare).

## Schrift, Abstände, Breiten

- Text, Felder, Schaltflächen und Tabellen haben die Grundgröße von 1 rem. Kleiner (`text-small`) sind nur ergänzende
  Hinweise und Marken. Überschriften bekommen ihre Größe vom Element (`h1` bis `h4`); die Stufe folgt der Gliederung, nicht
  dem Aussehen.
- Größen stehen in `rem`, nicht in Bildpunkten, damit eine größere Schrift des Browsers wirkt.
- Felder haben 1,25 rem Abstand, Tabellen sind enger.
- Zuerst für schmale Bildschirme gestalten. `wide:` gilt ab 64 rem, `full:` ab 90 rem. Ab 320 Bildpunkten Breite scrollt keine
  Seite seitlich, nur breite Tabellen in `TableScroll`.
- Was über der Seite liegt, benutzt die Ebenen `--layer-*` aus `app.css`, keine eigenen Zahlen.

## Bausteine

### Schaltflächen

| Klasse    | Zweck                                                                                                                        |
| --------- | ---------------------------------------------------------------------------------------------------------------------------- |
| `primary` | Hauptaktion; höchstens eine je Formular oder Dialog. Auch für den Link zur wichtigsten Aufgabe einer Seite                   |
| ohne      | alle anderen Aktionen                                                                                                        |
| `danger`  | genau die Schaltfläche, die eine [endgültige Aktion](#endgültige-aktionen) auslöst, nicht die, die erst die Rückfrage öffnet |

Eine Datei wählt man mit `file-button`, wenn der Klick sofort hochlädt: Die Beschriftung umschließt das Feld und sieht aus wie
eine Schaltfläche. Ersetzt die Datei eine vorhandene, gehört `danger` dazu. Wird erst danach gespeichert, bleibt es beim
gewöhnlichen Feld. `link` ist eine Schaltfläche im Text, die eine Datei öffnet.

Mehrere Schaltflächen stehen in `actions`, in Dialogen in `dialog-actions`. Beide halten bei `danger` den nötigen Abstand zu
„Abbrechen“ ein. Links führen zu Seiten, Schaltflächen lösen etwas aus.

```html
<div class="actions">
  <button type="button">Abbrechen</button>
  <button type="submit" class="primary">Speichern</button>
</div>
```

### Felder

Ein Feld steht mit Beschriftung, Hinweis und Fehler in `field`. Die Beschriftung steht über dem Feld, bei Auswahlknopf und
Kontrollkästchen umschließt sie es. Zusammengehörige Felder stehen in `fieldset` mit `legend`.

```html
<div class="field">
  <label for="ort">Ort</label>
  <input id="ort" aria-invalid="true" aria-describedby="ort-hinweis ort-fehler" />
  <p id="ort-hinweis" class="hint">Ohne Ortsteil</p>
  <p id="ort-fehler" class="field-error">Bitte einen Ort angeben, zum Beispiel Musterstadt.</p>
</div>
```

### Meldungen

| Kennzeichen                   | Zweck                                                                             |
| ----------------------------- | --------------------------------------------------------------------------------- |
| `role="alert"`, `field-error` | Fehler; `field-error` direkt am Feld                                              |
| `warning`                     | etwas, das man vor dem Weitermachen bedenken muss; hat Vorrang vor `role="alert"` |
| `notice`                      | Hinweis, der nichts verlangt oder auf eine Aufgabe zeigt                          |
| `success`                     | abgeschlossene Aktion                                                             |
| `failure`                     | fehlgeschlagene Aktion in `role="status"`, die Screenreader nicht unterbricht     |
| `role="status"` ohne Klasse   | laufender Zustand, zum Beispiel „Wird gespeichert …“                              |

### Abschnitte und Werte

| Klasse           | Zweck                                                                                                        |
| ---------------- | ------------------------------------------------------------------------------------------------------------ |
| `box`            | Abschnitt einer Seite auf eigener Fläche, mit Überschrift. In Formularen übernimmt das `fieldset`            |
| `entries`        | `dl` mit Angaben, je Angabe ein `div` mit der Klasse `entry`; so viele Spalten, wie Platz haben              |
| `entries sums`   | `dl` mit Beträgen untereinander, Hinweise unter dem Betrag; `total` kennzeichnet die Summe                   |
| `amount`         | Zelle und Spaltenüberschrift mit Betrag oder Anzahl: rechtsbündig, gleich breite Ziffern, kein Zeilenumbruch |
| `preserve-lines` | Freier Text, der seine Zeilenumbrüche behält                                                                 |

```html
<section class="box" aria-label="Adresse">
  <h2>Adresse</h2>
  <dl class="entries">
    <div class="entry">
      <dt>Ort</dt>
      <dd>Musterstadt</dd>
    </div>
  </dl>
</section>
```

### Übrige

| Baustein             | Zweck                                                                                                                                                                                                |
| -------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `badge`              | kurze Angabe mit Text, zum Beispiel die Art einer Position                                                                                                                                           |
| `StatusBadge`        | Status eines Mandats: laufend mit durchgezogenem, gekündigt mit gestricheltem, archiviert mit doppeltem Rand                                                                                         |
| `TableScroll`        | Bereich um jede Tabelle, die breiter oder länger als der Bildschirm werden kann; `label` nennt ihn für Screenreader, die Tastatur erreicht ihn                                                       |
| `visually-hidden`    | Text nur für Screenreader. Fehlt Sehenden dadurch etwas, muss es anders erkennbar sein                                                                                                               |
| `access-page`        | Seite rund um die Anmeldung: eine schmale Spalte auf eigener Fläche                                                                                                                                  |
| `MenuLink`           | Punkt im Hauptmenü; `area` nennt den Pfad, unter dem er als aktuell gilt; `current` legt es fest, wenn ein anderer Punkt darunter liegt                                                              |
| `AdminPage`          | Rahmen jeder Seite der Verwaltung: Navigation, Hinweise, Inhalt; ab 64 rem steht die Navigation links                                                                                                |
| `ResultMessage`      | Meldung nach einer Aktion; `succeeded` und `refused` legen fest, ob sie Erfolg oder Fehler zeigt                                                                                                     |
| `code-display`       | Code zum Weitergeben, in gleich breiten Zeichen                                                                                                                                                      |
| `useDocumentPreview` | Vorschau eines Dokuments oder Bildes mit Blättern, Zoom, Drehen, Drucken und Herunterladen; `open` zeigt den Dialog sofort, `openLoaded` erst mit der Datei, wenn Fehler an Feldern der Seite stehen |
| `ActionMark`         | „!“ an einem Menüpunkt, der auf eine Aktion wartet; steht im Link nach dessen Text                                                                                                                   |

## Dialoge

Rückfragen und kurze Dialoge stehen in `Modal`, einfache Rückfragen in `ConfirmDialog`. Die Formulare für Position,
Gruppe/Raum und Gebäude stehen in `SidePanel` neben dem Mandat, siehe „Formulare neben dem Mandat“.

- `Modal` sperrt die Seite dahinter, hält den Fokus und gibt ihn danach zurück. Das verhindert nur Bedienfehler; Rechte und
  Eingaben prüft allein der Server.
- Das Element für den ersten Fokus nennt der Dialog mit `initialFocus`, nicht mit einem eigenen `focus()`. Ohne Angabe
  bekommt ihn die Überschrift.
- `ConfirmDialog` kennzeichnet seine Bestätigung als endgültig. Lässt sich die Aktion zurücknehmen, gehört `reversible` dazu;
  dann ist sie die Hauptaktion.
- Der erste Fokus steht nie auf einer endgültigen Aktion. Ein Klick neben den Dialog bewirkt nichts.
- Ein Dialog bleibt an seiner Stelle im Dokument, kein Portal: Sonst ändert sich der Ausdruck.
- Über allem liegt nur die Warnung vor dem Sitzungsende (`data-above-dialogs`). Sie sperrt und verdunkelt nichts; danach steht
  der Fokus, wo er war, und die Seite scrollt nicht. Verdeckt sie das Element mit dem Fokus ganz, wechselt sie an den anderen
  Rand.
- `size="large"` ist nur für Dokumente gedacht: fast die ganze Fläche, schmal die ganze. Der Inhalt braucht einen eigenen
  Scrollbereich, damit die Bedienelemente stehen bleiben. Dokumente zeigt `useDocumentPreview`, nicht ein eigener Dialog.
  Er wird als einziger Dialog nicht mitgedruckt: Strg+P druckt die Seite dahinter, „Drucken“ darin nur das Dokument.
- Eine Schaltfläche, die einen Dialog erst nach dem Laden öffnet, ist solange `aria-disabled`, nicht `disabled`. Sonst verliert
  sie den Fokus und bekommt ihn nach dem Schließen nicht zurück.

```tsx
{
  open && (
    <Modal title="Version abschließen" initialFocus={cancel}>
      <p>Mandat 10042, Versicherungsnehmer Erika Mustermann</p>
      <div className="dialog-actions">
        <button ref={cancel} type="button" onClick={close}>
          Abbrechen
        </button>
        <button type="button" className="primary" onClick={finish}>
          Abschließen
        </button>
      </div>
    </Modal>
  );
}
```

## Formulare neben dem Mandat

`SidePanel` steht ab 64 rem am rechten Rand, die Seite macht Platz und bleibt lesbar; darunter füllt es den Bildschirm.
Solange es offen ist, sind die Bedienelemente der Seite gesperrt, ab 64 rem außer „Abmelden“
([FR-020](../specs/031-erscheinungsbild/spec.md#fr-020)). Das gilt auch ohne die CSS-Datei.

- **Neue Bedienelemente** auf der Mandatsseite, in der Kopfzeile und in der Trefferliste stehen in `LockedArea`. Es sperrt
  Schaltflächen und Felder, aber weder Links noch `summary`.
- **Neue Links** dort sind `LockableLink` statt `Link` oder `<a>`, aufklappbare Angaben `LockableSummary` statt `summary`.
- `LockedArea` hat keine eigene Fläche, auch im Druck nicht. Ein Formular oder ein `Modal` steht nie darin, sonst wäre es selbst
  gesperrt.
- Den ersten Fokus bekommt das Angebot, einen Entwurf fortzusetzen, sonst die Überschrift.
- Beim Öffnen und Schließen bleibt stehen, was man gerade liest.
- Haftende Bereiche dürfen das Element mit dem Tastaturfokus nicht verdecken; `scroll-margin-top` hält den Abstand.

## Endgültige Aktionen

Endgültig ist, was etwas löscht, verwirft, ablehnt oder archiviert, das VERA nicht zurückholen kann. Maßgeblich ist
[FR-012](../specs/031-erscheinungsbild/spec.md#fr-012); eine neue endgültige Aktion wird dort und hier ergänzt.

- **Am Mandat:** Ausschluss, Löschen als Fehlanlage, Widerspruch, Widerruf der Einzugsermächtigung, eine Kündigung, die
  sofort archiviert, und die Berichtigung einer irrtümlich erfassten Kündigung oder Rücknahme.
- **Im Mandat:** Löschen von Position, Gruppe, Raum und Gebäude, Entfernen und Ersetzen eines Fotos oder Schreibens,
  Verwerfen einer Version.
- **An Eingaben:** Löschen oder Verwerfen eines Entwurfs, Verwerfen ungespeicherter Änderungen und ein Abmelden, bei dem
  Eingaben verloren gehen.
- **In Verwaltung und Zugang:** Ablehnen eines Kontos, Freigeben einer Löschung, Entfernen und Ersetzen eines Logos,
  Entfernen eines Passkeys und Ersetzen der Ersatzcodes.
- **An Vorschlägen für Vorlagen:** Ablehnen und Zurückziehen (048).

„Version abschließen“ gehört nicht dazu, weil nichts verloren geht.

## Schutz und Druck

- Kein `style`-Attribut, keine fremden Schriften, Bilder oder Stylesheets: Die Content-Security-Policy sperrt sie.
- Kein durchsichtiger Rand als Platzhalter: Im Kontrastmodus des Betriebssystems ist er sichtbar. Den Platz hält der
  Innenabstand frei.
- Klassennamen sind feste Werte im Programm. Sie entstehen nie aus Eingaben oder Mandatsdaten, auch nicht
  zusammengesetzt; Tailwind fände sie ohnehin nicht.
- Alle Gestaltung gilt nur für den Bildschirm. Klassen mit `print:` wirken nicht. Druckregeln stehen in `print.css` und in
  den CSS-Dateien der Bereiche.

## Prüfen

- `npm run check:styles` (Teil von `npm run check`): Farbwerte nur in `app.css`, Kontraste, keine fremden Adressen, Regeln
  nur für den Bildschirm.
- `e2e/support/appearance.ts`: Barrieren, Breiten von 320, 768 und 1280 Bildpunkten, Verstöße gegen die
  Sicherheitsvorgaben. Jede neue Seite und jeder neue Dialog bekommt diese Prüfung in einem E2E-Test.
- Von Hand: nur mit der Tastatur bedienen, bei 200 % Schrift und mit den Kontrasteinstellungen des Betriebssystems ansehen.
