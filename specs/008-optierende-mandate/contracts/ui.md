# UI-Vertrag 008 – Ergänzung zu 001 contracts/ui.md (Formulare)

Neue Route `/verwaltung/steuersaetze` (Administratoren). Die Vorschau lädt beim Öffnen einmal
`GET /api/organisation/vat-rates`; alle Beträge bleiben im Browser, bis „Änderungen speichern“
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
2. Auswahl „Umsatzsteuersatz zum Herausrechnen“ (Radio, Name `vatRate`, Beschriftung
   „19 %: Bezeichnung“) mit Zeitraum („Gilt seit 01.01.2021.“) und Erläuterung je heute
   gültigem Satz; der vorausgewählte ist gewählt (FR-005, FR-012). Gilt heute kein Satz,
   `alert` „Für heute ist kein Umsatzsteuersatz hinterlegt …“ und keine Vorschau. Während des Ladens „Umsatzsteuersätze werden geladen …“
   (`status`); scheitert es, `alert` und keine Vorschau.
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

## Verwaltung → Umsatzsteuersätze (`/verwaltung/steuersaetze`, FR-012, FR-013)

- Link „Umsatzsteuersätze“ in der Navigation der Verwaltung.
- Text: wofür die Sätze dienen, Rechtsgrundlage § 12 UStG, nur bei Gesetzesänderung ändern.
- Letzte Änderung mit Verweis auf den Verlauf der Seite „Organisation“; vor der ersten Änderung
  Hinweis „Es gelten die gesetzlichen Sätze …“.
- Je Satzart eine Gruppe „Satzart N: Bezeichnung“ mit „Bezeichnung“, „Erläuterung
  (freiwillig)“, Radio „In der Vorschau vorausgewählt“, darin je Zeitraum eine Gruppe
  „Zeitraum M: 19 % (gilt heute)“ mit „Satz in Prozent“ (Dezimalkomma erlaubt, gesendet mit
  Punkt), „Gültig ab“ und „Gültig bis (leer lassen für offenes Ende)“ (Datumsfelder) und
  „Zeitraum M entfernen“ (nicht beim letzten); „Zeitraum zu Satzart N hinzufügen“ (bis 20,
  offen ab heute), „Satzart N entfernen“ (nicht bei der letzten). „Satzart hinzufügen“ bis 6.
- Erneute Anmeldung (Komponente `Renewal`) vor „Umsatzsteuersätze speichern“; Fehler je Feld
  (`kinds[i].label|note`, `kinds[i].periods[j].rate|validFrom|validUntil`, z. B. `OVERLAP`,
  `BEFORE_VALID_FROM`) am Feld, Fehler der Liste (`kinds`, `kinds[i].periods`) als `alert`;
  `STALE_VERSION` lädt neu.
