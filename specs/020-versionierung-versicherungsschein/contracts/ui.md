# UI-Vertrag 020

## Mandatsseite

- **Versionsleiste** oben: ohne offene Version „Version n, gültig ab …, abgeschlossen am …“ und
  „Versicherungsschein aktualisieren“; bei offener Version deutlich „Version n in Bearbeitung
  (Entwurf) seit …“, Buttons „Version abschließen …“ und (ab V2) „Version verwerfen …“; bei V1
  zusätzlich der Hinweis, dass das Mandat erst nach dem Abschluss für Beitrag und Export zählt.
  Archiviert mit offener Version: „Entwurf, nicht abgeschlossen“ ohne Buttons.
- Ohne offene Version: keine Buttons zum Hinzufügen, Ändern, Löschen von Positionen, Gruppen,
  Räumen, Gebäuden; Hinweis „Zum Ändern zuerst ‚Versicherungsschein aktualisieren‘“.
- Bei offener Version: in der Versionsleiste aufklappbar „Änderungen dieser Version“ mit jeder
  neuen, geänderten und entfernten Position, Gruppe, jedem Raum und Gebäude (Kennzeichen „neu“,
  „geändert“, „umbenannt“, „entfernt“) und je Eintrag „Zurücksetzen“; bei entfernten Elementen
  stellt „Zurücksetzen“ sie wieder her. (Umsetzung 2026-12-22: Liste statt Kennzeichen an jeder
  Position.)
- **Abschluss-Dialog**: Vorschau der Zusammenfassung (neu, entfernt, geändert mit Feldern alt →
  neu; Gruppen, Räume, Gebäude; Einzelwerte und Angaben; Gesamtsumme alt → neu; abgeleitete Art),
  Feld „gültig ab“ (ab V2; vorbelegt heute; Hinweis zur Grenze), „Abschließen“. Ohne Änderungen
  ist „Abschließen“ gesperrt mit Hinweis. Bei V1 seit 033 das Pflichtfeld „Unterlagen ausgehändigt
  am“ ([033](../../033-mandatsanlage-aushaendigung/contracts/ui.md)).
- **Verwerfen-Dialog**: Bestätigung „Alle Änderungen dieser Version gehen verloren.“
- **Abschnitt „Versionen“**: Liste mit Nummer, Art, „gültig ab“, Abschluss, Gesamtsumme;
  aufklappbar die Zusammenfassung; „Version n ansehen“ öffnet `/mandate/:id/version/:number` mit
  dem Stand der Version (nur lesbar, mit den Stammdaten zum Abschluss, Summen mit netto/brutto).
- **Historie** im Abschnitt „Versionen“ als Tabelle je Position, Gruppe, Raum und Gebäude, auch
  für entfernte Elemente: „hinzugekommen V1 (01.02.2026), geändert V3 (…)“. (Umsetzung
  2026-12-22: Tabelle statt Aufklappen an der Position.)

## Mandatsformular

- Ohne offene Version sind Name, öffentliche Bemerkung, Einzelwerte 5 bis 7, „Optierend“,
  „gewerblich“ nur lesbar mit Hinweis; Stammdaten bleiben änderbar.

## Administration „Prüfgrenzen“

- Neues Feld „‚gültig ab‘ einer Version höchstens … Monate in der Zukunft“ (1 bis 36, Vorgabe 12).
