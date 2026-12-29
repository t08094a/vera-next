# Contract: Oberfläche

## „Meine Mandate“ (`/mandate`)

- Ab einem fälligen Mandat über der Suche ein Hinweis: „1 Mandat ist zur Überprüfung der Versicherungssummen fällig.“ oder
  „3 Mandate sind …“, dahinter der Link „Fällige Mandate ansehen“.
- Ohne fälliges Mandat steht nur der Link „Zur Überprüfung fällig“ bei den übrigen Wegen, damit die Liste erreichbar bleibt.
- Lässt sich die Zahl nicht laden: „Die Zahl der zur Überprüfung fälligen Mandate konnte nicht geladen werden.“ mit dem Link.

## „Zur Überprüfung fällig“ (`/mandate/ueberpruefung`)

- Einleitung: Die Summen dieser Mandate sollten mit dem Mitglied überprüft werden, damit im Schadenfall keine
  Unterversicherung besteht.
- Tabelle: Mandat (Nummer als Link), Versicherungsnehmer, Zuletzt überprüft, Grund, Version in Bearbeitung. Am Telefon wie die
  Mandatsliste.
- Gründe:
  - „Letzte Überprüfung vor mindestens 5 Jahren“ (1: „vor mindestens 1 Jahr“)
  - „Erntewert: Getreidepreise seit der letzten Überprüfung gestiegen, der Erntewert wäre rund 25 % höher (Stand November 2023
    und Dezember 2026)“; bei gefallenen Preisen „gefallen“ und „niedriger“
- Unter der Tabelle bei einem Grund „Erntewert“: „Quelle der Preise: LfL-Preistelegramm. Die Angaben dienen nur der
  Orientierung.“
- Leer: „Zurzeit ist kein Mandat zur Überprüfung fällig.“
- Nicht lesbar: „2 Mandate konnten nicht gelesen werden und fehlen hier.“
- Blättern ab 51 Einträgen. Ladefehler als Meldung mit „Erneut versuchen“, nie als leere Liste.

## Mandatsseite: Hinweis

- Fällig: Kasten „Versicherungssummen überprüfen“ mit letzter Überprüfung, Gründen und, beim Erntewert, der Quelle.
- Ohne offene Version zwei Schaltflächen: „Neue Version anlegen“ und „Überprüft, keine Änderung“.
- Mit offener Version statt der Schaltflächen: „Version 3 ist in Bearbeitung. Mit ihrem Abschluss ist die Überprüfung
  erledigt.“
- Nach einem Zurückstellen, solange keine spätere Version abgeschlossen ist: „Versicherungssummen zuletzt überprüft am
  28.12.2026, keine Änderung.“
- Lässt sich der Stand nicht laden: „Ob die Versicherungssummen zu überprüfen sind, konnte nicht geladen werden.“ Die übrige
  Seite bleibt benutzbar.

## Dialog „Überprüft, keine Änderung“

- Nennt Mandat und Versicherungsnehmer.
- Folgen: Die Summen bleiben unverändert. Der Hinweis erscheint nach 1 Jahr wieder (eingestellte Zahl), früher nur,
  wenn sich die Getreidepreise deutlich verändern. Der Vermerk steht danach im Änderungsprotokoll.
- Pflichtfeld „Vermerk“ (mehrzeilig, leer) mit Hinweis: „Zum Beispiel: Mit dem Mitglied besprochen. Bitte nur angeben, was für
  die Überprüfung nötig ist.“
- Schaltflächen „Abbrechen“ und „Überprüfung bestätigen“. Fehler am Feld, Eingabe bleibt erhalten. Der Vermerk bleibt nur im
  Dialog.
- Danach Meldung „Die Überprüfung ist festgehalten.“

| Code | Meldung |
|------|---------|
| `note` `REQUIRED` | Bitte einen Vermerk eintragen. |
| `note` `LENGTH` | Der Vermerk darf höchstens 500 Zeichen lang sein. |
| `note` `INVALID_CHARACTERS` | Der Vermerk enthält unzulässige Zeichen. |
| `REVIEW_NOT_DUE` | Für dieses Mandat ist keine Überprüfung mehr fällig. Bitte die Seite neu laden. |
| `VERSION_OPEN` | Inzwischen ist eine Version in Bearbeitung. Mit ihrem Abschluss ist die Überprüfung erledigt. |

## Administration: „Überprüfung der Summen“ (`/verwaltung/ueberpruefung`)

- Aufbau wie „Aushändigung der Unterlagen“; je Eintrag „Gültig ab“, „Erinnern nach Jahren“ (1 bis 10), „Nach
  ‚Überprüft, keine Änderung‘ wieder erinnern nach Jahren“ (1 bis 10) und „Abweichung des
  Erntewerts in Prozent“ (5 bis 100).
- Hinweis: Es zählt der Eintrag, der heute gilt, auch für ältere Versionen. Der Erntewert wird nur verglichen, wenn der Abruf der
  Preise eingeschaltet ist.
- Voreinstellung: „Es gilt die Voreinstellung: 5 Jahre, nach ‚Überprüft, keine Änderung‘ 1 Jahr, und 20 %. Sie wurde noch nicht geändert.“
- Eintrag im Menü und Bezeichnung „Überprüfung der Summen“ im Änderungsverlauf der Organisation.
