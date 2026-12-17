# UI-Vertrag: Räume, Ställe und Gruppen

- **Positionsliste** (Detailseite, Abschnitt „Versicherungspositionen“): Unter jeder Summe mit
  Gruppen je Gruppe eine Unterüberschrift mit Bezeichnung und Art in Klammern, wenn sie sich
  unterscheiden (z. B. „Rinderstall Nord (Rinderstall)“), mit „Zwischensumme: 12.345,00 €“,
  darunter ihre Positionen; danach „ohne Raum“ (Summe 4) bzw. „ohne Gruppe“. Ohne Gruppen bleibt
  die Liste wie bisher.
- **Schaltflächen**: neben „Position hinzufügen“ eine Schaltfläche „Raum oder Gruppe
  hinzufügen“; der Dialog fragt zuerst die Summe (1 bis 4, ohne Einzelwerte, vorbelegt 4), damit
  auch eine Summe ohne Positionen Gruppen bekommen kann. Je Gruppe „Bearbeiten“ und „Löschen“
  (zugänglicher Name z. B. „Raum „Küche“ löschen“). Eine Summe erscheint in der Liste, sobald sie
  Positionen oder Gruppen hat; eine leere Gruppe zeigt „Keine Positionen zugeordnet.“
- **Dialog Gruppe** (Titel „Raum …“ unter 4, sonst „Gruppe …“; beim Ändern ohne Summe): Art (Auswahl je Summe: Raumarten + „Gruppe“ unter 4, Stallarten + „Gruppe“
  unter 2a, sonst nur „Gruppe“ und dann ausgeblendet), Bezeichnung (vorbelegt mit der Art,
  änderbar), Sortierreihenfolge; Fehlertexte für `DUPLICATE` („Diese Bezeichnung gibt es unter
  dieser Summe schon.“), `TOO_MANY`.
- **Löschen mit Positionen**: Bestätigung „Die Gruppe und ihre 3 Positionen werden gelöscht, auch
  die Fotos.“ und „Die Versicherungssumme wird neu berechnet.“ (unter 4 „Der Raum und seine …“).
- **Positionsformular**: bei vorhandenen Gruppen der gewählten Summe Auswahl „Gruppe“ (unter 4
  „Raum“) mit „ohne Gruppe“/„ohne Raum“; wechselt die Summe, wird die Auswahl geleert.
- **Druckansicht**: wie Liste (Browser-Druck der Detailseite, 008).
