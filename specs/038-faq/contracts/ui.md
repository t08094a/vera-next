# Oberfläche 038

## Hauptmenü

„Häufige Fragen“ nach „Einstellungen“, nur mit der Rolle Vertrauensperson. Damit die Kopfzeile auch mit dem breitesten
Logo bei 1280 Bildpunkten einzeilig bleibt, stehen ihre Teile und die Menüpunkte etwas enger (031 contracts/ui.md
„Kopfzeile“ bleibt sonst gültig).

## Seite „Häufige Fragen“ (`/haeufige-fragen`)

- Überschrift „Häufige Fragen“, je Thema eine Überschrift zweiter Ebene, darunter die Fragen zum Aufklappen; alle zu.
- Antwort als Text mit ihren Zeilenumbrüchen.
- Am Ende: „Ihre Frage ist nicht dabei? Bitte wenden Sie sich an die Geschäftsstelle.“
- Ohne Einträge: „Es sind noch keine Fragen hinterlegt.“
- Beim Laden: „Häufige Fragen werden geladen …“. Fehler: „Die häufigen Fragen konnten nicht geladen werden. Bitte später
  erneut versuchen.“

## Verwaltung „Häufige Fragen“ (`/verwaltung/haeufige-fragen`)

- Text: „Diese Fragen und Antworten sehen alle Vertrauenspersonen im Hauptmenü unter „Häufige Fragen“. Tragen Sie deshalb keine
  Namen und keine Angaben aus Mandaten ein.“ und „Fragen mit gleich geschriebenem Thema stehen zusammen. Antworten sind reiner
  Text; Absätze entstehen durch Leerzeilen.“
- Letzte Änderung mit Verweis auf „Organisation“ oder der Hinweis, dass die mitgelieferten Fragen gelten.
- Je Eintrag ein aufklappbarer Bereich „1. Thema: Frage“ (neu: „1. Neue Frage“) mit den Feldern „Thema“, „Frage“, „Antwort“ und
  den Schaltflächen „Nach oben“, „Nach unten“, „Entfernen“. Einträge mit Fehler sind offen.
- Fokus: nach dem Hinzufügen im Feld „Thema“, nach dem Verschieben auf dem verschobenen Eintrag, nach dem Entfernen auf „Frage
  hinzufügen“.
- „Frage hinzufügen“ (gesperrt bei 50), „Fragen speichern“ (gesperrt ohne erneute Anmeldung).
- Erfolg: „Die häufigen Fragen wurden gespeichert. Vertrauenspersonen sehen sie ab sofort.“
- Entfernen fragt nicht nach: Endgültig wird es erst mit „Fragen speichern“, und beim Verlassen fragt VERA nach.

| Code | Text |
|------|------|
| `REQUIRED` | „Bitte ausfüllen.“ |
| `TOO_SHORT` | „Der Text ist zu kurz.“ |
| `TOO_LONG` | „Der Text ist zu lang.“ |
| `INVALID_CHARACTERS` | „Der Text enthält unsichtbare Zeichen, zum Beispiel Tabulatoren. Bitte neu eintippen.“ |
| `DUPLICATE` | „Diese Frage gibt es in diesem Thema schon.“ |
| `TOO_MANY` | „Es sind höchstens 50 Fragen möglich.“ |
| `TOTAL_TOO_LONG` | „Alle Texte zusammen dürfen höchstens 20.000 Zeichen haben.“ |
| `STALE_VERSION` | „Die Fragen wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.“ |

## Verlauf auf „Organisation“

Feld `FAQ` heißt „Häufige Fragen“; vorher und nachher wie bei den übrigen Feldern.
