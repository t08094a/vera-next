# UI: Angaben der Vertrauensperson

## Menü und Hinweis

- Für die Rolle Vertrauensperson gibt es den neuen Menüpunkt „Einstellungen“ (`/einstellungen`)
  nach „Meine Mandate“.
- Fehlen Name oder Telefon, steht oben auf jeder Seite (`Layout`, Rolle Vertrauensperson):
  „Bitte tragen Sie Ihren Namen und Ihre Telefonnummer in den
  [Einstellungen](/einstellungen) ein. Bis dahin können Sie keine Mandate anlegen und keine
  Versionen abschließen.“ Der Hinweis hat die Rolle `status` und verschwindet nach dem Speichern
  (FR-012).

## Seite „Einstellungen“

Abschnitt „Meine Angaben“:

| Feld | Beschriftung | Hinweis |
|------|--------------|---------|
| `name` | Name * | „steht auf dem Versicherungsschein“ |
| `phone` | Telefon * | „steht auf dem Versicherungsschein“ |
| `mobile` | Mobil | „steht auf dem Versicherungsschein, wenn ausgefüllt“ |
| `email` | E-Mail | wie Mobil |
| `address.*` | Straße, Hausnummer, PLZ, Ort | Gruppe „Anschrift (freiwillig)“ |
| `bankAccount.*` | Kontoinhaber, IBAN | Gruppe „Bankverbindung für die Einhebegebühr (freiwillig)“; Hinweis „Zum Ändern ist eine erneute Anmeldung nötig.“ |

- „*“ bedeutet Pflicht; die Legende steht über dem Formular.
- Feldfehler stehen am Feld (`aria-describedby`), dazu eine Zusammenfassung oben, wie in den
  Mandatsformularen.
- Die Schaltfläche „Speichern“ meldet nach dem Speichern „Ihre Angaben sind gespeichert.“ (Rolle
  `status`).
- `STALE_VERSION`: „Die Angaben wurden inzwischen geändert. Bitte laden Sie die Seite neu.“ Die
  Eingaben bleiben im Formular.
- `REAUTHENTICATION_REQUIRED`: Es öffnet sich der bekannte Dialog zur erneuten Anmeldung, danach
  wird erneut gespeichert.
- Die IBAN wird in Vierergruppen angezeigt.

Abschnitt „Verlauf“: eine Tabelle mit Zeitpunkt, Feld und alt → neu. Die IBAN ist dort gekürzt.
Gibt es ältere Einträge, lädt „Ältere Einträge anzeigen“ die nächste Seite.

## Mandat anlegen und Version abschließen

- Ist `complete` falsch, zeigt `MandateCreatePage` statt des Formulars einen Hinweis mit Link zu
  den Einstellungen; der Dialog „Version abschließen“ zeigt den Hinweis und deaktiviert
  „Abschließen“.
- Bei `TRUSTED_PERSON_INCOMPLETE` erscheint derselbe Text. Bei `SETTINGS_INCOMPLETE` und
  unvollständigen eigenen Angaben erscheinen beide Texte (FR-007).

## Verwaltung → Konten und Rollen

In der Tabelle gibt es die neuen Spalten „Name“ und „Telefon“; fehlende Angaben zeigen „nicht
gepflegt“. Die Spalten sind nur lesend.
