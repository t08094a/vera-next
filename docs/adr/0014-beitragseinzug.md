# ADR 0014: SEPA-Lastschriftdatei für den Jahresbeitrag

**Status**: Angenommen (2026-12-11, mit der Umsetzung von Feature 009-sepa-einzug; Grundlage
research R1–R8 und Jochens Entscheidungen vom 2026-12-10/11). Seit 2026-12-25 ergänzt durch
[ADR 0027](0027-beitragsregel-mit-stichtag.md): Es zählt die beitragsrelevante Summe am gewählten
Bezugstag, nicht mehr die Gesamtsumme am Tag der Erzeugung.

## Kontext

Der Verein zieht den Jahresbeitrag jedes Jahr im Dezember für das laufende Wirtschaftsjahr ein.
Der Beitrag ist die Gesamtsumme neu des Mandats, aufgerundet auf volle 1.000 €, mal Prämiensatz
(derzeit 0,6 ‰). Bisher fehlte eine Datei für das Online-Banking. Eine Lastschriftdatei enthält
Namen, IBANs und Beträge aller Mandate und lenkt Geld auf das Vereinskonto; sie ist damit das
schutzbedürftigste Ergebnis, das VERA erzeugt.

## Entscheidung

- **Eigenes Modul `contribution`**, das die laufenden Mandate über die nur dafür veröffentlichte
  Schnittstelle `mandate.ContributionMandates` liest; Gesamtsumme und Bankverbindung verlassen
  `mandate` nur für diesen Zweck (R6).
- **Eigene Rolle `DIRECT_DEBIT` („Lastschrift“)**, von Administratoren vergeben, auch an sich
  selbst (wie „Export“). Die Rolle öffnet nur `/api/contribution`, keine Mandate; die Rolle
  Administrator allein genügt nicht.
- **Formatversionen mit Gültigkeit**: VERA kennt pain.008.001.02 und .08; Administratoren pflegen
  ihre Gültigkeit. Angeboten werden höchstens die zwei neuesten, die im Wirtschaftsjahr und heute
  gültig sind (R1).
- **Datei nur als Antwort**: Die Datei wird beim Abruf erzeugt und nicht gespeichert; festgehalten
  werden nur Kennzahlen und SHA-256 (drei Jahre), damit eine Wiederholung erkannt wird. Eine weitere
  Datei für dasselbe Jahr verlangt eine ausdrückliche Bestätigung.
- **Vier Augen bei Gläubigerdaten**: Ändert ein Administrator Gläubiger-ID oder IBAN, ist keine
  Datei möglich, bis eine andere Person (Administrator oder Lastschrift) die neuen Angaben bestätigt
  (R7). Erzeugen und Ändern der Einstellungen verlangen eine erneute Anmeldung (≤ 5 min).
- **Rechnen in Cent mit Ganzzahlen**, Prämiensatz in Tausendstel Promille, Rundung kaufmännisch auf
  Cent (R4). Fälligkeit frühestens am zweiten TARGET2-Geschäftstag, höchstens 30 Tage (R5).
- **Zeichensatz**: Namen und Verwendungszweck werden auf den SEPA-Zeichensatz umgeschrieben
  (ä → ae); der Verwendungszweck der Administratoren muss ihn schon erfüllen (R3).

## Folgen

- Vier neue Sammlungen; die Rolle `veraApp` braucht Rechte darauf, in Atlas vor dem Einspielen
  (docs/operations/atlas-rolle-veraapp.md).
- Mandate ohne Einzugsermächtigung erscheinen mit Betrag auf einer druckbaren Liste für die
  Rechnung; VERA erstellt keine Rechnungen.
- Ändern Banken die angenommenen Versionen, passt ein Administrator die Gültigkeit an. Eine neue
  Version (z. B. pain.008.001.11) braucht ein Update von VERA.
- Ein übernommenes Administratorkonto allein kann das Zielkonto nicht unbemerkt ändern; zwei
  übernommene Konten können es (Restrisiko, siehe security-review.md).
