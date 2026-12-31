# Contract: Oberfläche

## Wege zur Frage

- „Häufige Fragen“: Der Schlusssatz lautet „Ihre Frage ist nicht dabei? Stellen Sie eine Frage an die Geschäftsstelle.“; „Stellen Sie eine Frage an die
  Geschäftsstelle“ verweist auf `/fragen/neu`. Er steht auch da, wenn die Texte nicht geladen werden konnten.
- „Meine Mandate“: neben „Übergaben“ der Verweis „Fragen an die Geschäftsstelle“ auf `/fragen`.
- Über der Liste, wenn es Neues gibt: „Die Geschäftsstelle hat Ihre Frage beantwortet oder abgeschlossen.“ (bei mehreren „Zu 2 Ihrer Fragen gibt es
  Neues von der Geschäftsstelle.“) mit Verweis „Fragen ansehen“. Lässt sich die Zahl nicht laden: „Ob es Antworten auf Ihre Fragen gibt, konnte nicht
  geladen werden.“
- Das Hauptmenü der Vertrauensperson bleibt unverändert.

## „Meine Fragen“ (`/fragen`)

- Hauptaktion „Frage stellen“
- Tabelle: Betreff (Verweis), Mandat, letzte Änderung, Stand; bei Neuem das Zeichen „neu“
- keine Fragen: „Sie haben noch keine Frage gestellt.“

## „Frage an die Geschäftsstelle“ (`/fragen/neu`)

1. Betreff, einzeilig
2. „Die Frage betrifft ein Mandat“, Kontrollkästchen; danach Suche „Nummer oder Name“ mit „Suchen“ und Auswahl „Mandat“. Mehr als 50 Treffer: „Es werden 50
   von 320 Mandaten gezeigt. Bitte grenzen Sie die Suche ein.“ Keine: „Kein Mandat gefunden.“
3. Frage, mehrzeilig, mit Zähler; Hinweis: „Geschäftsführer und Schreibkraft lesen diesen Text. Bitte nennen Sie Angaben zu Mitgliedern nur, wenn sie nötig sind.“
4. „Frage senden“; danach die Seite der Frage mit „Ihre Frage ist bei der Geschäftsstelle eingegangen.“

Fehler am Feld: „Bitte einen Betreff eintragen.“, „Der Betreff muss 3 bis 120 Zeichen lang sein.“, „Der Betreff enthält unzulässige Zeichen.“, „Bitte ein Mandat
wählen.“, „Zu diesem Mandat können Sie keine Frage stellen. Möglich sind eigene Mandate mit mindestens einer abgeschlossenen Version.“; Text wie im
gemeinsamen Textformular.

## Frage der Vertrauensperson (`/fragen/:id`)

- Überschrift ist der Betreff; Mandat, Stand
- Überschrift „Verlauf“; je Beitrag „Sie, am 12.03.2026, 10:15“ oder „Geschäftsstelle, am …“ und der Text
- Formular „Ihre Nachricht“ mit demselben Hinweis, „Nachricht senden“; danach „Ihre Nachricht ist gesendet.“
- „Frage abschließen“ mit Rückfrage: „Danach kann niemand mehr etwas dazu schreiben. Für Weiteres stellen Sie eine neue Frage.“; danach „Die Frage ist
  abgeschlossen.“

## „Fragen“ der Geschäftsstelle (`/geschaeftsstelle/fragen`)

- Menü „Fragen (3)“ nach „Meldungen“; „Meldungen“ ist auf diesen Seiten nicht als aktuelle Seite gekennzeichnet
- Auswahl „Stand“: „Wartet auf Antwort“, „Beantwortet“, „Abgeschlossen“
- Tabelle: Betreff (Verweis), Vertrauensperson, Mandat, „Seit“ (seit wann der Stand gilt)
- leer: „Es wartet keine Frage auf eine Antwort.“, „Es gibt keine beantworteten Fragen.“, „Es gibt keine abgeschlossenen Fragen.“

## Frage der Geschäftsstelle (`/geschaeftsstelle/fragen/:id`)

- dazu Vertrauensperson und Telefon; Beiträge „Vertrauensperson, am …“ oder „Geschäftsstelle (geschaeftsfuehrer.a), am …“
- Formular „Antwort“, Hinweis: „Die Vertrauensperson und alle in der Geschäftsstelle lesen diesen Text. Bitte nennen Sie Angaben zu Mitgliedern
  nur, wenn sie nötig sind.“, „Antwort senden“; danach „Die Antwort ist gesendet.“
- sobald es eine Antwort der Geschäftsstelle gibt: „Frage abschließen“ mit derselben Rückfrage

## Gemeinsame Texte

Verweise zurück: „Zu meinen Fragen“, „Zu den Fragen“ (Geschäftsstelle), „Zur Mandatsliste“.

| Fall | Text |
|------|------|
| Stand | „wartet auf Antwort“, „beantwortet“, „abgeschlossen“ |
| nicht lesbar | „Betreff derzeit nicht lesbar“, „Text derzeit nicht lesbar“ |
| 404 | „Diese Frage gibt es nicht.“ |
| `QUESTION_CHANGED` | „Inzwischen gibt es einen neuen Beitrag. Bitte lesen Sie ihn zuerst.“; die Seite lädt neu, die Eingabe bleibt |
| `QUESTION_CLOSED` | „Die Frage ist inzwischen abgeschlossen.“; die Seite lädt neu, die Eingabe bleibt zum Kopieren stehen |
| `TOO_MANY_ENTRIES` | „Zu dieser Frage gibt es schon 50 Beiträge. Bitte stellen Sie eine neue Frage.“, für die Geschäftsstelle „… Weitere sind nicht möglich.“ |
| Grenze | „Zu viele Anfragen in kurzer Zeit. Bitte später erneut versuchen.“ |

Texte stehen nur im Zustand der Seite, nie in Adresse oder Browser-Speicher. Alle Seiten sind bis 320 Bildpunkte Breite nutzbar und mit der Tastatur bedienbar.
