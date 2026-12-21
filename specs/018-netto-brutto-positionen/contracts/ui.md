# UI-Vertrag: Netto oder brutto bei optierenden Mandaten

Alle Texte erscheinen nur bei einem optierenden Mandat (data-model.md). Bei „Nein“ oder ohne
Angabe erscheint nichts davon (FR-006).

## Positionsformular (`PositionForm.tsx`)

Absatz mit Stil `notice` direkt nach „Versicherungssumme“, vor Gruppe, Titel und Betrag; das
Betragsfeld (bei Erntewerten das Preisfeld) verweist per `aria-describedby` darauf.

| Gewählte Summe | Text |
|----------------|------|
| alle außer 4 | „Optierendes Mandat: Betrag netto (ohne Umsatzsteuer) eingeben.“ |
| 4. Häusliches Inventar | „Häusliches Inventar: Betrag immer brutto (mit Umsatzsteuer) eingeben, auch bei optierenden Mandaten.“ |

Der Text wechselt sofort mit der Auswahl der Summe. Keine Bestätigung.

## Formular „Neues Mandat“ / „Mandat bearbeiten“ (`MandateForm.tsx`)

Ersetzt den Optierend-Hinweis aus 017; Absatz mit Stil `notice` über den Versicherungssummen,
sobald „Optierend“ auf „Ja“ steht:

„Optierend: Alle Beträge außer Häuslichem Inventar netto (ohne Umsatzsteuer) eingeben, auch die
Positionen auf der Mandatsseite. Häusliches Inventar immer brutto.“

## Mandatsseite (`MandateDetailPage.tsx`, `PositionsSection.tsx`)

- Versicherungssummen 1 bis 7: im Wert ein Zusatz „netto“ bzw. „brutto“ (Stil `hint`), z. B.
  „12.500,00 (aus Positionen) netto“; Beschriftungen unverändert.
- Abschnitt Positionen: Überschrift je Summe mit demselben Zusatz, z. B.
  „2a) Totes Inventar: 12.500,00 € netto“; `aria-label` des Abschnitts unverändert.
- Druck: Zusätze werden mitgedruckt.
