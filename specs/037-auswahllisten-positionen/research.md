# Research: Auswahllisten für Versicherungspositionen

## R1: Wo der Katalog liegt

- **Entscheidung**: Neues Modul `catalog`, das `shared`, `audit` und `mandate` nutzt. `mandate` veröffentlicht zwei
  Schnittstellen: `TemplateRules` (Regeln für Vorlagen und mitgelieferte Liste, in `mandate` erfüllt) und den Port
  `PositionTemplates` (vorhandene Vorlagen, IDs zu Artikelnummern, Titel), den `catalog` erfüllt.
- **Begründung**: Der Katalog hat andere Schutzbedürfnisse als Mandate (unverschlüsselt, für alle lesbar, nur Administratoren
  schreiben) und einen eigenen Verlauf. Die Listen für Art, Maschinenart, Fruchtart, Raum und Stall gehören aber `mandate`; so
  bleibt jede Regel an einer Stelle, und es entsteht kein Kreis. Der Port folgt `ContributionCutoffs` aus 027.
- **Verworfen**: Ablage in `organisation` (`mandate` hängt davon ab, die Regeln müssten nach `shared`); Ablage in `mandate`
  (siehe Complexity Tracking); Aufzählungen nach `shared` verschieben (fachliche Typen im gemeinsamen Kern, große Änderung).

## R2: Eine Sammlung mit einem Dokument je Vorlage

- **Entscheidung**: `position_templates` mit einem Dokument je Vorlage und eigener Version; `position_template_history` für den
  Verlauf mit Ablauf nach 731 Tagen. Eindeutigkeit je Summe, Gruppe und Titel sichert ein eindeutiger Index auf `activeKey`; das
  Feld fehlt bei zurückgezogenen Vorlagen.
- **Begründung**: Zwei Administratoren können verschiedene Vorlagen gleichzeitig ändern. Der Index hält auch bei gleichzeitigem
  Anlegen. Ohne `activeKey` blockiert eine zurückgezogene Vorlage keinen Titel (FR-003).
- **Verworfen**: ein Dokument für den ganzen Katalog wie bei den Umsatzsteuersätzen (jede Änderung sperrt alles; Verlauf mit 2.000
  Einträgen je Änderung).

## R3: Zurückziehen statt löschen

- **Entscheidung**: Vorlagen bekommen `active = false`. Die Datenbankrolle darf in beiden Sammlungen nichts löschen.
- **Begründung**: Positionen verweisen auf die Vorlage; ihr Titel bleibt anzeigbar (FR-010). Weil Mandate verschlüsselt sind,
  könnte niemand prüfen, ob eine Vorlage noch gebraucht wird.
- **Verworfen**: Löschen nach Ablauf einer Frist (nicht prüfbar, kein Nutzen bei höchstens 2.000 kleinen Einträgen).

## R4: Herkunft an der Position

- **Entscheidung**: Die Position speichert nur `templateId`. Beim Anlegen muss die Vorlage vorhanden sein, auch zurückgezogen.
  Beim Ändern gilt immer die gespeicherte Herkunft; eine andere mitgeschickte ID ist ein Fehler, eine fehlende ändert nichts.
- **Begründung**: Der Verweis reicht für #90 und den Titel. Eine unveränderliche Herkunft braucht keine Regel, wann sie noch
  zutrifft. Der Verweis ist nicht aufbewahrungspflichtig und zählt beim Vergleich der Versionen nicht, weil er am Vertrag nichts
  ändert; im Änderungsprotokoll steht er wie jedes Feld der Position.
- **Verworfen**: Titel zusätzlich kopieren (die Position hat ihren eigenen Titel); Herkunft bei geändertem Titel löschen (verliert
  gerade die Fälle, die #90 braucht).

## R5: Auswahl im Formular

- **Entscheidung**: Der Browser lädt beim Öffnen des Formulars alle Vorlagen (rund 60 KB bei 378, höchstens rund 400 KB bei
  2.000) und sucht selbst. Er zeigt höchstens 20 Treffer und nennt die Zahl der weiteren. Zurückgezogene kommen mit
  Kennzeichen mit, damit das Formular einer alten Position ihren Titel nennen kann.
- **Begründung**: Treffer erscheinen sofort, auch bei schlechtem Netz im Stall. Kein Suchbegriff verlässt den Browser. Eine
  einfache Liste aus Schaltflächen ist mit Tastatur und Vorleseprogramm ohne eigene Tastenbehandlung bedienbar; so gibt es
  keine Combobox, die das Projekt sonst nirgends hat.
- **Verworfen**: Suche am Server (Verzögerung, Mengenbegrenzung nötig); `<select>` mit 378 Einträgen (auf dem Telefon nicht
  durchsuchbar); Zwischenspeicher im Browser (Änderungen sollen sofort wirken, FR-013).

## R6: Erneute Anmeldung bei der Pflege

- **Entscheidung** (vorläufig): Anlegen, Ändern, Zurückziehen und Übernehmen verlangen keine erneute Anmeldung.
- **Begründung**: Sie gilt nur fünf Minuten; wer 50 Vorlagen einträgt, müsste sich ständig neu anmelden. Eine falsche Vorlage
  ändert keine Position und keinen Betrag. Verlauf, Ereignis und Mengengrenze machen Missbrauch sichtbar und begrenzen ihn.
- **Verworfen**: Anmeldung wie bei Umsatzsteuersätzen (dort wirkt eine Zahl sofort auf Beträge).

## R7: Liste des Altsystems

- **Entscheidung**: Quelle ist die vorhandene Tabelle `legacy-articles.csv` (024). Übernommen werden Zeilen mit 13-stelliger
  Artikelnummer ohne „Sonstiges“ (Merkmal 998), ohne Kopfzeilen (Titel „0“) und ohne die Doppel „… 2“ der Erntewerte: 378 von
  411. Die Einheit der Menge kommt aus denselben Merkmalen wie bei der Übernahme alter Mandate, wenn die Art sie zulässt. Die
  Übernahme ist ein eigener Schritt eines Administrators und läuft in einer Transaktion.
- **Begründung**: Die Tabelle ist geprüft und enthält keine Mitgliederdaten. Ohne eigenen Schritt bekäme jeder Verein ungefragt
  378 Vorlagen. Wer die Doppel weglässt, verliert nichts: Im neuen Katalog lässt sich dieselbe Vorlage beliebig oft wählen.
- **Verworfen**: Übernahme beim Start der Anwendung; Hochladen einer Datei je Verein (kein Bedarf bekannt, neue Angriffsfläche).

## R8: Übernahme alter Mandate

- **Entscheidung**: `LegacyMandateMapper` fragt den Port nach IDs zu den Artikelnummern der Datei und setzt `templateId`. Die
  gekürzten Titel und Gruppen der Übernahme bleiben unverändert. Umsetzung nach dem Merge von PR 175, der dieselbe Datei ändert.
- **Begründung**: Die Artikelnummer steht nur in der Datei; später ist sie nicht mehr bekannt.
- **Verworfen**: Artikelnummer an der Position speichern (Fremdschlüssel eines abgeschalteten Systems im Mandat).
