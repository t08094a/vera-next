# ADR 0034: Katalog der Positionsvorlagen

**Status**: Angenommen (2026-12-28, mit der Umsetzung von Feature 037-auswahllisten-positionen;
Grundlage research R1 bis R8, Issue #89).

## Kontext

Vertrauenspersonen erfassen gleiche Gegenstände unter verschiedenen Namen. Eine gemeinsame Liste von
Vorlagen gab es nur im Altsystem. Der neue Katalog gilt für alle Mandate, Administratoren pflegen ihn, und
Positionen verweisen dauerhaft auf ihre Vorlage. Mandate liegen verschlüsselt in der Datenbank: Ob eine
Vorlage noch verwendet wird, kann niemand abfragen.

## Entscheidung

- **Eigenes Modul `catalog`** mit den Sammlungen `position_templates` und `position_template_history`. Es
  nutzt `mandate`; `mandate` kennt es nicht. Die Regeln für Summe, Art und Eigenschaften bleiben in
  `mandate` und werden als `TemplateRules` veröffentlicht. Vorlagen fragt `mandate` über den Port
  `PositionTemplates` ab, den `catalog` erfüllt.
- **Ein Dokument je Vorlage** mit eigener Version. Ein eindeutiger Index auf Summe, Gruppe und Titel
  verhindert Doppel auch bei gleichzeitigem Anlegen.
- **Zurückziehen statt löschen**: Eine zurückgezogene Vorlage steht nicht mehr zur Auswahl, bleibt aber für
  alte Positionen lesbar. Die Datenbankrolle darf in beiden Sammlungen nichts löschen.
- **Die Position speichert nur die ID der Vorlage.** Eine Vorlage füllt das Formular; danach ist die
  Position unabhängig. Änderungen am Katalog ändern keine Position, keine Summe und keine Version.
- **Keine erneute Anmeldung für die Pflege**, anders als bei Umsatzsteuersätzen und Prüfgrenzen: Eine
  Vorlage ändert keinen Betrag. Verlauf, Sicherheitsereignis und eine Mengengrenze machen Missbrauch
  sichtbar und begrenzen ihn.
- **Die Liste des Altsystems ist ein eigener Schritt** eines Administrators, nicht Teil des Starts.

## Folgen

- Neue Sammlungen: Die Rolle `veraApp` braucht Rechte, bevor VERA startet.
- Der Browser lädt den ganzen Katalog und sucht selbst. Die feste Grenze von 2.000 Vorlagen hält das klein.
- Vorlagen sind nicht verschlüsselt. Titel dürfen deshalb keine Namen von Mitgliedern enthalten; die
  Pflegeseite weist darauf hin.
- Ein falsch angelegter Titel bleibt als zurückgezogene Vorlage bestehen. Er lässt sich ändern.

## Verworfen

- **Ablage im Modul `organisation`**: `mandate` hängt davon ab; die Regeln für Positionen müssten in den
  gemeinsamen Kern wandern.
- **Ablage im Modul `mandate`**: vermischt verschlüsselte Mitgliederdaten mit einem Katalog, den alle lesen.
- **Ein Dokument für den ganzen Katalog**: Jede Änderung sperrt alle anderen.
- **Löschen nach einer Frist**: Es ließe sich nicht prüfen, ob noch eine Position auf die Vorlage verweist.
