# Contract: Oberfläche

## Beim Versicherungsschein einer Version

Versionsleiste, Versionsliste, Seite der Version. Schaltflächen in dieser Reihenfolge:

| Schaltfläche | Wirkung |
|--------------|---------|
| „Versicherungsschein ansehen“ | Vorschau des gespeicherten Dokuments, wie bisher |
| „Drucken …“ | Dialog „Versicherungsschein drucken“; steht nicht auf dem Ausdruck der Seite |
| „Dokument herunterladen (PDF)“, in der Liste „Herunterladen (PDF)“ | Dialog „Versicherungsschein als PDF“; Beschriftung unverändert, weil sie auf dem Ausdruck der Seite steht |

In der Vorschau des Versicherungsscheins öffnen „Drucken …“ und „Herunterladen …“ dieselben Dialoge über der Vorschau.

## Dialog

- Mandatsnummer und Version
- Auswahlfeld „Druckprofil“ bzw. „PDF-Profil“; der Favorit ist gewählt und trägt „(Favorit)“ bzw. „(Standard)“
- Zusammenstellung des gewählten Profils, z. B. „3× Versicherungsschein, 2× Inhalt, mit Leerseiten für beidseitigen Druck“
- Druck mit Leerseiten: Hinweis „Bitte im Druckdialog den beidseitigen Druck wählen.“
- „Drucken“ bzw. „Herunterladen“ (Hauptaktion), „Abbrechen“; Escape bricht ab
- Beim Drucken Fortschritt „Seite 3 von 14 wird für den Druck vorbereitet …“; „Abbrechen“ beendet die Vorbereitung
- Nach Erfolg schließt der Dialog.

## Meldungen im Dialog

| Fall | Text |
|------|------|
| Profile nicht ladbar | „Die Profile konnten nicht geladen werden.“ mit „Erneut versuchen“ |
| `PROFILE_NOT_AVAILABLE` | „Dieses Profil gibt es nicht mehr. Bitte ein anderes wählen.“; die Auswahl wird neu geladen |
| Abruf scheitert | wie bisher beim Herunterladen |
| Druck nicht möglich | wie in der Vorschau (032) |

## Einstellungen, Abschnitt „Druck- und PDF-Profile“

Steht nach „Meine Angaben“ und vor „Verlauf“. Zwei Unterabschnitte „Druckprofile“ und „PDF-Profile“, je Profil ein Eintrag:

- Name, Zusammenstellung, Kennzeichen „Favorit“ bzw. „Standard“, bei vorgegebenen „vorgegeben“
- „Als Favorit“ bzw. „Als Standard“ (nicht beim aktuellen), „Bearbeiten“, „Kopieren“, „Löschen“ (nur eigene); jede Schaltfläche
  nennt für Screenreader das Profil
- „Neues Druckprofil“ bzw. „Neues PDF-Profil“

Formular für ein Profil:

- „Name“ mit Hinweis „Bitte keine Namen von Mitgliedern eintragen.“
- „Dokumente“: je Eintrag Dokument, Anzahl, „Nach oben“, „Nach unten“, „Entfernen“; „Dokument hinzufügen“
- „Leerseiten einfügen“ mit Hinweis „Jedes Dokument beginnt dann auf einer Vorderseite. Für beidseitigen Druck.“
- vorgegebenes Profil: nur „Leerseiten einfügen“ änderbar, Name und Abfolge als Text
- „Speichern“, „Abbrechen“

Meldungen: „Das Profil ist gespeichert.“, „Das Profil ist gelöscht.“, „Die Profile wurden inzwischen geändert. Bitte laden Sie die
Seite neu.“, „Sie haben in dieser Stunde bereits 60-mal gespeichert. Bitte versuchen Sie es später erneut.“

Löschen fragt nach; beim Favoriten nennt die Rückfrage das Profil, das danach Favorit ist.
