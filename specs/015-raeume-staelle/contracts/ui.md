# UI-Vertrag: Räume, Ställe und Gruppen

- **Positionsliste** (Detailseite, Abschnitt „Versicherungspositionen“): Unter jeder Summe mit
  Gruppen je Gruppe eine Unterüberschrift mit Bezeichnung und Art in Klammern, wenn sie sich
  unterscheiden (z. B. „Rinderstall Nord (Rinderstall)“), mit „Zwischensumme: 12.345,00 €“,
  darunter ihre Positionen; danach „ohne Raum“ (Summe 4) bzw. „ohne Gruppe“. Ohne Gruppen bleibt
  die Liste wie bisher.
- **Schaltflächen** je Summe mit Positionen: „Raum hinzufügen“ (Summe 4), sonst „Gruppe
  hinzufügen“; je Gruppe „Bearbeiten“ und „Löschen“ (Bezeichnung im zugänglichen Namen).
- **Dialog Gruppe**: Art (Auswahl je Summe: Raumarten + „Gruppe“ unter 4, Stallarten + „Gruppe“
  unter 2a, sonst nur „Gruppe“ und dann ausgeblendet), Bezeichnung (vorbelegt mit der Art,
  änderbar), Sortierreihenfolge; Fehlertexte für `DUPLICATE` („Diese Bezeichnung gibt es unter
  dieser Summe schon.“), `TOO_MANY`.
- **Löschen mit Positionen**: Bestätigung „Die Gruppe enthält 3 Positionen. Sie bleiben erhalten
  und stehen danach ohne Gruppe.“ (unter 4 „Der Raum … ohne Raum“).
- **Positionsformular**: bei vorhandenen Gruppen der gewählten Summe Auswahl „Gruppe“ (unter 4
  „Raum“) mit „ohne Gruppe“/„ohne Raum“; wechselt die Summe, wird die Auswahl geleert.
- **Druckansicht**: wie Liste (Browser-Druck der Detailseite, 008).
