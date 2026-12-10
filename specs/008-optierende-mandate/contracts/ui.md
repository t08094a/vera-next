# UI-Vertrag 008 – Ergänzung zu 001 contracts/ui.md (Formulare)

Keine neue Route, kein neuer Endpunkt. Alle Werte bleiben im Browser, bis „Änderungen speichern“
die bestehende Änderung `PUT /api/mandates/{id}` sendet.

## Feld „Optierend“ (Anlage und Bearbeitung)

- Unter dem Feld: aufklappbares `<details>` „Was bedeutet „optierend“?“ (FR-002) mit den
  Abschnitten Landwirte, Andere Mitglieder, Folgen für die Versicherungssummen, Wichtig,
  Rechtsgrundlagen mit Stand.
- „Ja“ gewählt: Hinweis am Anfang der Versicherungssummen „Optierend: Alle Summen außer
  Häuslichem Inventar ohne Umsatzsteuer (netto) eintragen. Häusliches Inventar mit
  Umsatzsteuer.“ (FR-003).
- Bearbeitung, gespeichert „Ja“, jetzt anderer Wert: Hinweis `role="status"` „Nicht mehr
  optierend: … VERA rechnet sie nicht um; bitte prüfen und anpassen.“ (FR-011).

## Vorschau (nur Bearbeitung, gespeichert ≠ „Ja“, gewählt „Ja“)

Abschnitt `region` „Vorschau: Summen ohne Umsatzsteuer“ zwischen „Weitere Angaben“ und den
Versicherungssummen (FR-004):

1. Kurztext: noch nichts geändert, übernehmen und speichern.
2. Auswahl „Umsatzsteuersatz zum Herausrechnen“ (Radio, Name `vatRate`) mit Erläuterung je Satz;
   19 % vorausgewählt (FR-005).
3. Tabelle: Summe | bisher | Umsatzsteuer | ohne Umsatzsteuer; Häusliches Inventar „unverändert
   (privat)“; nicht lesbare Beträge „nicht umrechenbar“; Fußzeile Gesamte Versicherungssumme.
4. Schaltfläche „Umgerechnete Beträge übernehmen“; danach Text und „Übernahme rückgängig machen“
   (FR-007, FR-008). Ein Satzwechsel nach der Übernahme rechnet die Felder neu.
5. „Drucken / als PDF sichern“ → `window.print()` (FR-009).

Wird „Optierend“ nach einer Übernahme wieder umgestellt, verschwindet die Vorschau; ein Hinweis
mit „Übernahme rückgängig machen“ bleibt, bis zurückgenommen oder gespeichert wird.

## Druckblatt

React-Portal `article.print-sheet` direkt in `body`, nur solange die Vorschau angezeigt wird.
`print.css`: am Bildschirm ausgeblendet; im Druck nur das Blatt (`body:has(> .print-sheet) >
#root` ausgeblendet), A4, 15 mm Rand.

Inhalt: „Vorschau – noch nicht gespeichert“, Überschrift, Mandatsnummer, Versicherungsnehmer (Name
wie gespeichert), Datum, „Hinweis zur Situation“, Tabelle wie oben, gewählter Satz, Hinweis
„Vorschlag, maßgeblich Bedingungen und Satzung, keine Steuerberatung“. Keine IBAN, Kontaktdaten,
Anschrift oder Bemerkungen.
