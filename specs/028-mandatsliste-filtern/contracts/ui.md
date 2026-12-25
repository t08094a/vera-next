# UI: Mandatsliste filtern und sortieren (028)

Texte auf Deutsch, Sie-Form. Alles ist per Tastatur bedienbar (FR-021).

## Seite `/mandate`

Reihenfolge: Hinweise, „Neues Mandat“, **Positionssuche** (026, unverändert), dann ein eigener Abschnitt
**„Mandatsliste“** (`<section aria-labelledby>`) mit Filter und Tabelle. So gehört der Filter sichtbar zur
Tabelle (FR-008).

### Filter

| Element | Verhalten |
|---|---|
| Feld „Mandate filtern“ | `type="text"`, `autoComplete="off"`, `spellCheck={false}`, höchstens 100 Zeichen; Hilfetext „Mandatsnummer, Name, Firma, PLZ oder Ort“; wirkt 300 ms nach der letzten Eingabe |
| Auswahl „Status“ | `<select>`: „Laufende“, „Nur gekündigte“, „Archivierte“, „Alle“ |
| Knopf „Filter zurücksetzen“ | nur sichtbar, wenn Begriff oder Status abweichen; danach steht der Fokus im Filterfeld |

Bei einem zu kurzen Begriff steht am Feld „Bitte mindestens 2 Zeichen eingeben.“, bei einem ohne Buchstaben
und Ziffern „Bitte Buchstaben oder Ziffern eingeben.“ Die Liste bleibt dann ungefiltert. Die Eingabetaste
löst keine weitere Aktion aus.

### Statuszeile (`role="status"`)

| Lage | Text |
|---|---|
| ohne Begriff | „340 Mandate“ (bei einem „1 Mandat“) |
| mit Begriff | „12 von 340 Mandaten“ |
| laufender Abruf | Liste bleibt stehen, `aria-busy="true"`, sichtbar „wird aktualisiert …“; dauert er länger als 1 Sekunde, wird „Liste wird geladen“ angesagt |

Die Anzahl ändert sich erst mit der Antwort, also nicht je Zeichen.

### Meldungen

| Lage | Text |
|---|---|
| nichts passt | „Kein Mandat passt zum Filter.“ mit „Filter zurücksetzen“ |
| Liste leer, ohne Begriff | „Laufende“: „Sie haben keine laufenden Mandate.“; „Nur gekündigte“: „Sie haben keine gekündigten Mandate.“; „Archivierte“: „Sie haben keine archivierten Mandate.“; „Alle“: „Sie haben noch keine Mandate.“ (FR-007) |
| nicht lesbare Mandate | „n Mandate konnten nicht gelesen werden und fehlen in dieser Liste.“ (`role="alert"`); dann nie „Kein Mandat passt“ |
| 429 | „Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.“ Eine schon gezeigte Liste bleibt stehen, mit dem Zusatz „Die Liste zeigt noch den vorigen Stand.“ |
| anderer Fehler | wie bisher; eine schon gezeigte Liste bleibt ebenso stehen |

### Tabelle

Spalten: Mandatsnummer (Link), Versicherungsnehmer, PLZ und Ort, Gültig ab, Gesamtsumme (rechtsbündig,
Euro), Letzte Änderung (Datum), Status.

- Jede Überschrift ist ein Knopf im `<th>` mit `aria-sort`; die Sortierspalte trägt zusätzlich „▲“ bzw. „▼“
  (`aria-hidden`). Erste Wahl aufsteigend, erneute Wahl kehrt um.
- Gesamtsumme eines offenen Standes mit dem Zusatz „(Entwurf)“.
- Status mit `statusText`: „aktiv“, „gekündigt zum …“, „ausgeschlossen zum …“, „archiviert“.
- Schmale Bildschirme: Die Tabelle rollt waagerecht in einem fokussierbaren Bereich mit Namen; die Seite
  selbst rollt nicht waagerecht.
- Blättern wie bisher, „Seite x von y“.

## Mandatsformular

Statt „Name“ eine Feldgruppe „Versicherungsnehmer“ mit „Firma“, „Vorname“ und „Nachname“; Hilfetext „Firma
oder Nachname ist Pflicht.“ Alle drei sind nur in einer offenen Version änderbar, wie bisher der Name.

| Fehler | Text |
|---|---|
| Firma und Nachname leer | an beiden Feldern „Bitte Firma oder Nachname angeben.“ |
| Vorname ohne Nachname | am Nachnamen „Bitte auch den Nachnamen angeben.“ |
| Anzeige zu lang | „Firma und Name dürfen zusammen höchstens 200 Zeichen haben.“ |

## Übrige Stellen

Mandatsseite, Versionsseite, Dialoge, Versicherungsschein, Positionssuche, Entwürfe und Beitragseinzug
zeigen die Anzeige nach dem [Datenmodell](../data-model.md#anzeige). Die Änderungszusammenfassung nennt
„Firma“, „Vorname“ und „Nachname“ einzeln.
