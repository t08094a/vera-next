# Contract: Oberfläche

## Menü

„Meldungen (4)“ für die Rollen „Geschäftsführer“ und „Schreibkraft“; die Zahl zählt neue Meldungen und wird bei jedem Seitenwechsel und nach jeder Änderung
gelesen. Startseite eines Kontos, das weder Vertrauensperson noch Administrator ist, aber eine dieser Rollen hat: `/geschaeftsstelle`.

## „Meldungen“ (`/geschaeftsstelle`)

- Auswahl „Status“ mit „Offen“ und „Erledigt“
- Tabelle: Eingang, Art, Mandatsnummer, Versicherungsnehmer, Vertrauensperson, Gesamtsumme, Status; unter „Erledigt“ auch „Erledigt
  von“. Die Art verweist auf die Meldung. Neue Zeilen tragen „neu“ als Kennzeichen mit Text, nicht nur mit Farbe; „Rückfrage offen“
  und „Antwort da“ ebenso.
- Blättern wie in der Mandatsliste

| Fall | Text |
|------|------|
| keine offenen | „Es gibt keine offenen Meldungen.“ |
| keine erledigten | „Es gibt noch keine erledigten Meldungen.“ |
| Mandat nicht verfügbar | „Mandat nicht mehr verfügbar“ statt Name |
| Mandat nicht lesbar | „Mandat derzeit nicht lesbar“ statt Name |
| Fehler | „Die Meldungen konnten nicht geladen werden. Bitte versuchen Sie es erneut.“ |

## Meldung (`/geschaeftsstelle/meldungen/:id`)

- Überschrift: Art und Mandatsnummer, darunter Eingang, Vertrauensperson, Versicherungsnehmer
- „Änderungen“: Version und „gültig ab“, Gesamtsumme vorher und nachher, geänderte Summen als Tabelle, „1 Position neu, 2 geändert, 0
  entfernt“, gegebenenfalls „Wechsel des Versicherungsnehmers“; bei einer aufgehobenen Version (045) zuerst der Hinweis „Diese Version
  ist am TT.MM.JJJJ aufgehoben worden und gilt nicht mehr.“
- „Kündigung“: Art, Eingang, Vertragsende, falls eine gilt; bei „Kündigung aufgehoben“ ohne geltende Kündigung: „Es gilt keine
  Kündigung.“
- „Versicherungsschein“: „Versicherungsschein ansehen“ öffnet die Vorschau (032) mit Drucken und Herunterladen; darunter je
  abgelegtem Blatt (044) „Unterschriebener Versicherungsschein (PDF, 1,2 MB)“ und „abgelegt am …“, sonst „Noch kein unterschriebener
  Versicherungsschein abgelegt.“ Die Vorschau behandelt sie als fremde Dateien.
- „Bearbeitung“: „Gesehen am … von …“, „Erledigt am … von …“
- „Rückfragen“: Frage und Antwort mit Person und Zeitpunkt; Feld „Rückfrage an die Vertrauensperson“ mit Zähler, Hinweis „Die
  zuständige Vertrauensperson liest diesen Text.“ und „Rückfrage senden“, solange keine offen ist
- Hauptaktion „Als erledigt markieren“, bei erledigten „Wieder öffnen“; danach bleibt die Seite und meldet das Ergebnis. Bei offener
  Rückfrage steht daneben: „Die offene Rückfrage wird dabei ohne Antwort geschlossen.“
- Die Schreibkraft sieht keine Aktionen und kein Feld für Rückfragen
- „Zurück zu den Meldungen“

| Fall | Text |
|------|------|
| erledigt | „Die Meldung ist erledigt.“ |
| schon von anderer Person erledigt | „Die Meldung war schon erledigt.“ |
| wieder geöffnet | „Die Meldung ist wieder offen.“ |
| `MANDATE_REMOVED` | „Das Mandat wurde nach einem Widerspruch oder als Fehlanlage gelöscht. Der Versicherungsschein ist nicht mehr gültig.“ |
| Mandat nicht verfügbar | „Das Mandat ist nicht mehr verfügbar.“ |
| Rückfrage gesendet | „Die Rückfrage ist gesendet.“ |
| `NOTICE_UNREAD` | Seite lädt neu: „Es gibt eine neue Antwort. Bitte lesen Sie sie zuerst.“ |
| `QUERY_OPEN` | „Zu dieser Meldung ist schon eine Rückfrage offen. Bitte die Seite neu laden.“ |
| `NOTICE_DONE` | „Die Meldung ist inzwischen erledigt. Bitte die Seite neu laden.“ |
| `TOO_MANY_QUERIES` | „Zu dieser Meldung gibt es bereits 20 Rückfragen. Weitere sind nicht möglich.“ |
| keine Rückfragen | „Es gibt keine Rückfragen.“ |
| 404 | „Diese Meldung gibt es nicht.“ |
| `DOCUMENT_DAMAGED` | Text der Vorschau aus 032 |

## Mandatsliste der Vertrauensperson

Hinweis über der Liste, nur bei offenen Rückfragen: „Die Geschäftsstelle hat eine Rückfrage zu 1 Mandat.“ oder „… Rückfragen zu 3
Mandaten.“, darunter je Mandat ein Verweis „10001, Erika Beispiel“ auf das Mandat.

## Mandat der Vertrauensperson

Abschnitt „Rückfragen der Geschäftsstelle“, nur wenn es welche gibt: Frage mit Zeitpunkt, Antwort oder „ohne Antwort geschlossen“. Bei
offener Rückfrage das Feld „Ihre Antwort“ mit Zähler, Hinweis „Die Geschäftsstelle liest diesen Text. Danach lässt er sich nicht mehr
ändern.“ und „Antwort senden“. Erfolg: „Die Antwort ist gesendet.“ `QUERY_NOT_OPEN`: „Die Rückfrage ist inzwischen geschlossen.“ und
neu geladen. Entwürfe (025) gibt es für beide Felder nicht; ein Fehler lässt den Text stehen.

## „Konten und Rollen“

Weitere Rollen mit Hinweis: „Geschäftsführer“: „Sieht Meldungen und Versicherungsscheine aller Mandate, erledigt sie und stellt
Rückfragen.“ „Schreibkraft“: „Sieht Meldungen und Versicherungsscheine aller Mandate.“ Der Hinweis steht in der Nachfrage vor dem Speichern. Am eigenen Konto sind beide nicht wählbar.
