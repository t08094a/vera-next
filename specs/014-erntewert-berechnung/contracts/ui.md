# UI-Vertrag 014

## Positionsformular unter „1. Erntewerte“

- Art: nur „Erntewert“ (keine Auswahl). Pflichtfeld „Fruchtart *“ (Auswahl in der Reihenfolge
  aus research R1).
- Je Fruchtart erscheinen nur ihre Felder:
  - Getreide, Stroh, Futter, Hackfrüchte: „Fläche (ha) *“, „Ertrag (dt je ha) *“,
    „Preis (€ je dt) *“.
  - Sonderkultur: „Bezeichnung *“ (Titel), „Fläche (ha) *“, „Einheit *“ (dt, kg, t, l, Stück),
    „Ertrag (<Einheit> je ha) *“, „Preis (€ je <Einheit>) *“.
  - Futterzukauf: „Menge (dt) *“, „Preis (€ je dt) *“.
  - Silomais: „Menge (m³) *“, „Preis (€ je m³) *“.
  - Vorräte aus alter Ernte, Aufräumarbeiten: „Betrag (€) *“.
- Titel: vorbelegt mit der Fruchtart, änderbar (außer Sonderkultur: leer, Pflicht).
- Keine Anzahl. Berechneter Betrag als Text „Betrag: 112.000,00 €“ (`role="status"`), nicht
  editierbar; Vorschau im Browser, maßgeblich ist der Server.
- Optierendes Mandat: Preisfeld „Preis ohne Umsatzsteuer (€ je dt) *“, unter dem Betrag
  „Preis ohne Umsatzsteuer, Betrag auf volle 50 € aufgerundet (ungerundet 14.082,50 €)“
  (FR-011).
- Referenzwerte (nur Text, `class="hint reference-hint"`):
  - am Ertrag: „Durchschnitt Deutschland 2026: 69,9 dt/ha. Quelle: Statistisches Bundesamt
    (Destatis), GENESIS-Online 41241-0001, Datenlizenz by-2-0“; Hackfrüchte: Kartoffeln und
    Zuckerrüben; Silomais (an der Menge): „… 363,5 dt/ha Grünmasse“.
  - am Preis (Getreide): „LfL-Preistelegramm 11/2026 (KW 47), netto: B-Weizen 16,50 €/dt,
    Braugerste …, Futtergerste …, Körnermais …, Raps …, Sojabohnen … Quelle: LfL Bayern;
    Datenbasis: BBV-Marktberichtstelle, AMI, LfL-IBA, LfL-IQE“; Futterzukauf: nur Futtergerste.
  - Ohne Werte keine Zeile. Werte werden nie eingesetzt.

## Positionsliste und Detailseite

- Erntewert-Zeile: Titel, Fruchtart und Rechnung („70 ha × 80 dt/ha × 20,00 €/dt“), Betrag;
  bei optierend zusätzlich der Hinweis aus FR-011 mit ungerundetem Wert.
- Unter „1. Erntewerte“: „darunter Vorräte aus alter Ernte: …“ und „darunter Aufräumarbeiten:
  …“, sobald es solche Positionen gibt (FR-008).
- Hinweis bei Summe 1 (`role="note"`, `class="hint limit-hint"`): „Aufräumarbeiten in der Regel
  zwischen 7,5 % und 30 %; aktuell 5,0 % der Erntewerte.“ (Spanne aus `sum-limits`).

## Vorschau der Umrechnung (008/010)

Berechnete Erntewerte mit altem und neuem Preis, ungerundetem Wert und Betrag sowie dem Hinweis
aus FR-011.

## Verwaltung → Prüfgrenzen

- Neue Felder „Aufräumarbeiten im Erntewert: Untergrenze (%) *“, „Obergrenze (%) *“; ein Knopf
  „Prüfgrenzen speichern“ für alle drei Werte (ersetzt „Höchstanteil speichern“).
- Abschnitt „Referenzwerte“:
  - „Referenzerträge: Erntejahr 2026, übernommen am 03.12.2026; letzter Versuch 03.12.2026,
    Ergebnis: übernommen“.
  - „Referenzpreise: LfL-Preistelegramm 11/2026, übernommen am 03.12.2026“; älter als zwei
    Monate: zusätzlich „Seit mehr als zwei Monaten keine neue Ausgabe übernommen.“ als
    `role="alert"` (FR-021).
  - Abgelehnter Versuch: „Ausgabe abgelehnt am …: <Grund in Worten>“ (FR-016, FR-018).
  - Nicht eingerichtet: „Abruf ausgeschaltet“.
  - Tabelle „Verlauf der Referenzpreise“: Ausgabe, KW, sechs Preise, übernommen am (FR-019).
