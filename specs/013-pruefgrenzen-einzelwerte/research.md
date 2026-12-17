# Research: Prüfgrenzen der Einzelwerte

**Feature**: 013-pruefgrenzen-einzelwerte · **Stand**: 2026-12-17

Jede Entscheidung mit Begründung und verworfenen Alternativen. Fachliche Grundlage ist das
Altsystem (Xojo, gelesen über den Rechner „buero“) und die Klärungen in [spec.md](spec.md).

## R1 Grundlage der Prozentwerte

**Entscheidung**: Grundlage ist die Gesamte Versicherungssumme neu (001 FR-018), also alle neun
Summen einschließlich Vorsorge, ungerundet (FR-001). Das Altsystem rundete die Grundlage vorher
auf volle 1.000 € auf; das verschiebt Grenzen um bis zu 999,99 € und ist für die
Vertrauensperson nicht nachvollziehbar.

**Verworfen**: Grundlage ohne den geprüften Einzelwert (anders als Altsystem und Spezifikation).

## R2 Rechnung ohne Gleitkomma

**Entscheidung**: Beträge in Cent (`BigInt` im Frontend, `BigDecimal` mit Skala 2 im Backend),
der Höchstanteil in Zehntelprozent (15 % = 150). Vergleiche über Kreuzmultiplikation:

- Vorsorge-Hinweis: `vorsorge × 1000 > grundlage × 200`
- Aufräumung-Hinweis: `aufräumung × 1000 < grundlage × 75`
- Feuerwehr-Hinweis: `feuerwehr < 500000` (Cent)
- Höchstbetrag (FR-005): `floor(übrige × p10 ÷ (1000 − p10))`, übrige = Grundlage ohne
  Aufräumung. Beispiel: 85.000.000 ct × 150 ÷ 850 = 15.000.000 ct = 150.000,00 €.

Angezeigte Prozentwerte: eine Nachkommastelle, kaufmännisch gerundet (nur Anzeige; die
Entscheidung fällt immer über die exakte Rechnung). Bei Grundlage 0 € zeigt VERA keine
Prozent-Hinweise (keine Division durch 0); der Feuerwehr-Hinweis gilt trotzdem.

## R3 Ort der Einstellung

**Entscheidung**: Modul `organisation`, Dokument `_id: "sum_limits"` in der Sammlung
`organisation`, nach dem Muster der Umsatzsteuersätze (008 R9): Version, letzte Änderung,
Verlauf in `organisation_history` (Feld `CLEARANCE_LIMIT`), Ereignis `ORGANISATION_CHANGED`
(Feldgruppe `CLEARANCE_LIMIT`). Bis zur ersten Änderung gilt die Vorgabe 15 % mit Version 0.
`mandate` liest den Anteil über die veröffentlichte Schnittstelle `ClearanceCostLimit`.
Verwaltungsseite `/verwaltung/pruefgrenzen` („Prüfgrenzen“): zeigt die festen Grenzen zur
Information und den änderbaren Höchstanteil.

**Verworfen**: eigene Sammlung (neue Rechte der Rolle `veraApp` in Atlas); Einstellung im Modul
`contribution` (fachfremd); Erweiterung der Seite „Umsatzsteuersätze“ (vermischt Themen).

## R4 Lesen für Vertrauenspersonen

**Entscheidung**: `GET /api/organisation/sum-limits` für Vertrauenspersonen (wie
`/api/organisation/vat-rates`), Antwort nur `{ "clearanceMaxPercent": "15" }`. Formular und
Detailseite laden ihn einmal. Administratoren lesen und ändern über
`/api/admin/organisation/sum-limits` (mit Version und letzter Änderung).

## R5 Prüfung am Server

**Entscheidung**: Beim Anlegen (`POST /api/mandates`) und Ändern (`PUT /api/mandates/{id}`)
rechnet der Server den Höchstbetrag aus den gespeicherten bzw. übermittelten Summen (nach einer
etwaigen Umrechnung der Positionen, 010 FR-030) und dem aktuellen Anteil; liegt
`clearanceAndSalvageCosts` darüber: 422 mit Feldfehler
`insuredSums.clearanceAndSalvageCosts` / `ABOVE_LIMIT` (FR-012). Keine stillschweigende
Korrektur (001 FR-022).

Positionsänderungen (Anlegen, Ändern, Löschen einer Position) prüft der Server **nicht**: Sie
können die übrigen Summen senken und damit den Höchstbetrag; eine Sperre würde das Löschen
einer Position verhindern. Ebenso wenig wirkt das Absenken des Anteils durch einen
Administrator auf gespeicherte Mandate. In beiden Fällen gilt der Edge Case der Spezifikation:
Das Formular setzt beim Öffnen den Höchstbetrag mit Hinweis; die Detailseite zeigt „über dem
Höchstbetrag“.

**Verworfen**: Prüfung bei jeder Positionsänderung (blockiert Löschen); automatische Senkung
gespeicherter Mandate (stille Änderung ohne Vertrauensperson, widerspricht 001 FR-022).

## R6 Hinweise nur im Frontend

**Entscheidung**: Die drei Hinweise (Vorsorge > 20 %, Feuerwehr < 5.000 €, Aufräumung < 7,5 %)
berechnet nur das Frontend (Modul `sumLimits.ts`); sie blockieren nichts. Die festen Grenzen
sind Konstanten; der Server kennt nur den Deckel.

## R7 Deckel im Formular: wann setzen

**Entscheidung**: Der Hinweis erscheint sofort bei der Eingabe (FR-006). Den Höchstbetrag setzt
das Formular beim Verlassen des Feldes Aufräumungskosten, wenn eine andere Summe das Feld
verlässt (neuer Höchstbetrag), beim Öffnen und vor dem Absenden. Der Hinweis „gedeckelt auf
15,0 % (Höchstbetrag 150.000,00 €)“ bleibt danach stehen, bis der Wert wieder darunter liegt.

**Verworfen**: Setzen bei jedem Tastendruck (springt während der Eingabe anderer Summen).

## R8 Vorsorge-Vorschlag

**Entscheidung**: übrige = Summe 1–4, 6, 7 in Cent; Gesamtsumme =
`ceil(übrige × 100 ÷ 85 ÷ 100000) × 100000`; Vorsorge = Gesamtsumme − übrige. Beispiele:
850.000,00 → 150.000,00; 850.100,00 → 150.900,00 (Gesamtsumme 1.001.000,00). Der Knopf
„Vorsorge vorschlagen“ ist bei übrige = 0 nicht aktiv. Übernehmen setzt nur das Feld; danach
gilt der Deckel mit der neuen Grundlage.

## R9 Anteil nicht ladbar

**Entscheidung**: Das Formular nennt „Höchstanteil der Aufräumungskosten nicht geladen“,
deckelt nicht und zeigt die übrigen Hinweise; der Server prüft trotzdem. Kein geratener Wert.

## R10 Format und Prüfung des Anteils

**Entscheidung**: Zeichenkette mit Punkt, Muster `^[0-9]{1,2}(\.[0-9])?$`, Wert 1,0 bis 50,0;
gespeichert normalisiert ohne „.0“ (wie `VatRatePercent`). Fehlercodes `INVALID_FORMAT`, `OUT_OF_RANGE` (wie bei den Steuersätzen).
Änderung nur mit erneuter Anmeldung ≤ 5 min und Version (`STALE_VERSION` 409), wie 008.

## R11 Fehlercode und Meldung

**Entscheidung**: neuer Code `ABOVE_LIMIT` an `insuredSums.clearanceAndSalvageCosts`; Meldung
„Höher als der Höchstbetrag von … € (… % der Gesamtsumme).“ Der Client hat den Betrag aus dem
Anteil; der Server nennt ihn nicht im Problem (keine neue Struktur).

## R12 Abgrenzung

Der Hinweis zu den Aufräumarbeiten im Erntewert (7,5–30 % von Summe 1) gehört zu 014. Keine
Änderung an Export, Löschfristen, Positionen oder Atlas-Rolle.
