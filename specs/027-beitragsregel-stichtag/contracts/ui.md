# UI: Beitragsregel mit Stichtag für Reduzierungen (027)

Texte auf Deutsch, Sie-Form. Alles ist per Tastatur bedienbar.

## Seite „Beitragseinzug“ (`/beitragseinzug`)

**Einleitung**: „… Der Beitrag richtet sich nach der Gesamtsumme am gewählten Tag. Reduzierungen nach
dem Stichtag senken ihn nicht. Die Summe wird auf volle 1.000 € aufgerundet und mit dem Prämiensatz des
Wirtschaftsjahres multipliziert. …“

**Auswahl** statt „Wirtschaftsjahr“: Gruppe „Welcher Stand soll zählen?“

- ◉ „Heute (25.12.2026)“, vorausgewählt
- ○ „Bestimmter Tag“ mit Datumsfeld, vorbelegt mit dem letzten Tag des vorigen Wirtschaftsjahres;
  `min` und `max` nach dem Server. Hinweis: „Zum Beispiel der 31.12., um im Januar noch den Beitrag für
  das vorige Jahr einzuziehen.“

Darunter hervorgehoben und als Live-Region: „Eingezogen wird für das **Wirtschaftsjahr 2026**
(01.01.2026 bis 31.12.2026).“, dann Prämiensatz und „Stichtag für Reduzierungen: 28.02.2026“.
Eine Änderung verwirft Vorschau und Bestätigung und wählt die neueste Version des Jahres vor.

| Lage | Text |
|---|---|
| Tag außerhalb | „Bitte einen Tag zwischen 01.01.2025 und heute wählen.“ (am Feld) |
| `NO_REDUCTION_CUTOFF` | „Für dieses Wirtschaftsjahr ist kein Stichtag für Reduzierungen hinterlegt. Ein Administrator trägt ihn unter „Verwaltung“, „Beitragseinzug“ ein.“ |
| `PREVIEW_OUTDATED` | „Seit der Vorschau haben sich Mandate oder Einstellungen geändert. Bitte die Vorschau erneut anzeigen und prüfen.“ |
| Stichtag nach dem Bezugstag | „Der Stichtag 28.02.2027 liegt nach dem gewählten Tag. Es zählt nur die Summe am gewählten Tag.“ |

**Vorschau**: Überschrift „Vorschau Wirtschaftsjahr 2026, Stand 31.12.2026“. In der Übersicht zusätzlich
„Stichtag für Reduzierungen“ und, wenn größer 0, „davon inzwischen archiviert: 3 Mandate“.
Die Warnung vor einer weiteren Datei nennt den Stand jeder früheren Datei. Schaltfläche: „Datei für 2026
erzeugen und herunterladen“. Beide Druckblätter tragen den Vermerk „Vertraulich – nur für den
Beitragseinzug, danach vernichten“.

**Neuer Abschnitt „Mandate mit höherer beitragsrelevanter Summe“** vor „Mandate ohne Lastschrift“:

- Erklärung: „Diese Mandate wurden nach dem 28.02.2026 reduziert. Für den Beitrag zählt noch die Summe
  vom Stichtag.“
- Spalten: Mandat, Versicherungsnehmer, Gesamtsumme am 31.12.2026, Beitragsrelevante Summe, Beitrag,
  Zahlung („Lastschrift“, „Barzahler“ oder „Bankverbindung unvollständig“)
- Knopf „Liste drucken / als PDF sichern“; Druckblatt „Beitrag 2026: Mandate mit höherer
  beitragsrelevanter Summe“
- leer: „Keine. Bei allen Mandaten zählt die Gesamtsumme am gewählten Tag.“

**„Mandate ohne Lastschrift“**: Grund „Barzahler (keine Einzugsermächtigung)“ statt bisher „keine
Einzugsermächtigung“. Spalte „Gesamtsumme“; bei Abweichung darunter „beitragsrelevant:
150.000,00 €“. Gedruckt wird immer nur die gewählte Liste.

**„Erzeugte Dateien“**: neue Spalte „Stand vom“; bei früheren Einträgen „Tag der Erzeugung“.

## Mandatsseite, archiviertes Mandat

Hinweis mit Zusatz „Nur die Einzugsermächtigung lässt sich noch widerrufen.“ und Schaltfläche
„Einzugsermächtigung widerrufen“, solange eine besteht und keine Angaben nach 004 gelöscht sind. Die
Nachfrage nennt Mandat, Versicherungsnehmer und die Folgen: „Das Mandat wird auf Barzahler umgestellt. Es
wird nicht mehr eingezogen, auch nicht rückwirkend für das vorige Jahr.“ und „Die Bankverbindung wird aus
dem Mandat entfernt. Das lässt sich nicht rückgängig machen.“

## Verwaltung → Beitragseinzug

Neuer Abschnitt „Stichtag für Reduzierungen“ nach den Prämiensätzen:

- Erklärung: „Reduzierungen, die nach diesem Tag gelten, senken den Beitrag des laufenden
  Wirtschaftsjahres nicht. Erhöhungen zählen immer. Ein neuer Stichtag gilt ab dem Wirtschaftsjahr, das
  in seinem Zeitraum beginnt.“
- Je Eintrag (Gruppe „Stichtag 1“): „Monat“ (Auswahl), „Tag“ (Auswahl „letzter Tag“ oder 1 bis 31),
  „Gültig ab“, „Gültig bis“, „Vermerk“, „Entfernen“ (nicht beim letzten Eintrag)
- „Stichtag hinzufügen“; Verlauf: „Stichtage für Reduzierungen“

| Code | Text |
|---|---|
| `day` `INVALID` | „Diesen Tag gibt es nicht in jedem Jahr. Für das Monatsende bitte „letzter Tag“ wählen.“ |
| `OVERLAP` | „Dieser Zeitraum überschneidet sich mit einem anderen Stichtag. Bitte beim früheren ein Ende eintragen.“ |

**Warnung bei schon erzeugter Datei** (`CUTOFF_CHANGE_NOT_CONFIRMED`): „Für das laufende oder das vorige
Wirtschaftsjahr gibt es schon eine Datei, und Ihre Änderung verschiebt oder entfernt den Stichtag dieses
Jahres oder ändert das Wirtschaftsjahr selbst. Eine weitere Datei würde andere Beträge enthalten.“ Dazu
das Kästchen „Ich will die Einstellungen trotzdem ändern.“ Die Eingaben bleiben stehen; ohne Haken lässt sich nicht speichern.

## Dialog „Version abschließen“ (ab Version 2)

Beim Öffnen einmal die Untergrenzen laden. Unter „Gültig ab“, als `role="note"` in einer Live-Region:

> „Der Beitrag für 2026 sinkt durch diese Reduzierung nicht unter den Stand vom 28.02.2026: Es zählen
> weiter mindestens 150.000,00 €. Reduzierungen senken den Beitrag nur, wenn sie bis zum Stichtag
> gelten.“

Bedingung: [Datenmodell](../data-model.md#contributionfloor-antwort-an-die-vertrauensperson-nicht-gespeichert).
Bei ungültigem Datum oder Ladefehler erscheint nichts; „Abschließen“ bleibt möglich.
