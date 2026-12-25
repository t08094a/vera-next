# UI: Suche nach Versicherungspositionen (026)

Texte auf Deutsch, Sie-Form. Alles ist per Tastatur bedienbar (FR-019).

## Suchfeld (FR-001)

| Seite | Beschriftung | Auswahl |
|---|---|---|
| `/mandate` | „Positionen in allen Ihren Mandaten suchen“ | „auch archivierte Mandate“, „auch frühere Versionen“ |
| `/mandate/:id`, kein Entwurf offen | „Positionen in diesem Mandat suchen“ | „auch frühere Versionen“ |
| `/mandate/:id`, Entwurf offen | „Positionen im Entwurf dieses Mandats suchen“ | „auch frühere Versionen“ |
| `/mandate/:id/version/:n` | „Positionen in Version n suchen“ | „auch frühere Versionen“, wenn n größer als 1 ist |

- `<form role="search">` mit einem Feld (`type="text"`, `autoComplete="off"`, `spellCheck={false}`,
  höchstens 100 Zeichen) und „Suchen“. Eingabetaste sucht; Tippen löst nichts aus.
- Beispieltext unter dem Feld: „Zum Beispiel Kennzeichen, Hersteller oder Bezeichnung“; auf `/mandate`
  zusätzlich „auch zusammen mit Name, Raum oder Gebäude: huber traktor“.
- Fehler stehen am Feld (`aria-describedby`): „Bitte mindestens 2 Zeichen eingeben.“, „Bitte höchstens
  100 Zeichen eingeben.“, „Bitte Buchstaben oder Ziffern eingeben.“

## Trefferliste (FR-008 bis FR-013)

`<section aria-label="Gefundene Positionen">` im `Layout`, neben der Seite oder auf schmalen
Bildschirmen darüber mit eigenem Rollbereich (research R7).

- Kopf: „Suche nach „nea ab“ in allen Ihren Mandaten“ (bzw. „im Entwurf dieses Mandats“, „in diesem
  Mandat“, „in Version n“), dazu die gewählte Auswahl und „Trefferliste schließen“. Nach dem Schließen
  steht der Fokus im Suchfeld der Seite, ohne Suchfeld auf dem Seiteninhalt (FR-019).
- Eigene Statuszeile als Live-Region (`role="status"`): „Suche läuft …“, „7 Treffer“, „Keine Position
  gefunden. …“.

| Lage | Text |
|---|---|
| kein Treffer | „Keine Position gefunden. Durchsucht wurden alle Ihre aktiven Mandate im aktuellen Stand.“ (Bereich und Auswahl jeweils passend) |
| kein Treffer im Mandat, frühere Versionen vorhanden und nicht gewählt | zusätzlich „Mit „auch frühere Versionen“ suchen Sie auch in älteren Versionen.“ |
| mehr als 200 | „Mehr als 200 Treffer; gezeigt werden die ersten 200. Bitte genauer suchen.“ |
| unvollständig | „Nicht alle Mandate konnten durchsucht werden. Das Ergebnis ist unvollständig.“ (`role="alert"`) |
| unvollständig ohne Treffer | nur die Meldung „unvollständig“, nie „Keine Position gefunden“ |
| 429 | „Zu viele Suchen in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.“ |
| 503, Netz | „Die Suche ist gerade nicht möglich. Bitte später erneut versuchen.“ |

Ob es frühere Versionen gibt, weiß die Seite aus dem geladenen Mandat: `openVersion.number` größer als 1
oder, ohne offene Version, `lastVersion.number` größer als 1; auf der Versionsseite n größer als 1.

Je Treffer ein Listeneintrag mit einem Link:

- Link: Titel der Position
- Mandatsnummer und Versicherungsnehmer (bei der Suche in einem Mandat weggelassen)
- Versicherungssumme, Gebäude, Gruppe bzw. Raum
- Betrag, bei Anzahl über 1 mit „n ×“
- Fundstelle: „Kennzeichen: NEA-AB 123“; bei der internen Bemerkung nur „gefunden in: Bemerkung
  intern“ ohne Text
- Kennzeichnung als Text ([Datenmodell](../data-model.md#kennzeichnung)), zusätzlich der Status des
  Mandats mit `statusText` der Mandatsliste, außer bei „aktiv“

Der geöffnete Treffer trägt `aria-current="true"` und den Text „geöffnet“.

## Sprung (FR-011, FR-012)

- Der Klick öffnet Mandatsseite oder Version, scrollt zur Position und setzt den Fokus darauf. Die
  Position trägt einen Rahmen und „Gesuchte Position“.
- Die Trefferliste bleibt unverändert stehen, auch ihr Rollstand.
- Fehlt die Position: „Die gesuchte Position ist in diesem Stand nicht mehr vorhanden.“ (`role="alert"`)
- Bei fremden oder gelöschten Mandaten gilt die vorhandene Meldung der Mandatsseite.

## Lebensdauer (FR-012, FR-016)

| Ereignis | Trefferliste einer Suche in allen Mandaten | Trefferliste einer Suche in einem Mandat |
|---|---|---|
| Wechsel zwischen Seiten unter `/mandate` | bleibt | bleibt nur in diesem Mandat |
| neue Suche | ersetzt | ersetzt |
| „Trefferliste schließen“, andere Bereiche, Neuladen, Abmelden, Sitzungsende | leer | leer |

Adresse, Verlauf und Browser-Speicher enthalten nie den Begriff oder Treffer; im Link stehen nur IDs.
Beim Drucken sind Suchfeld und Trefferliste ausgeblendet.
