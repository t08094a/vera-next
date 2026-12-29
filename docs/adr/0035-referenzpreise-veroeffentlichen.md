# ADR 0035: Referenzpreise im Backend veröffentlichen

**Status**: Angenommen (2026-12-28, mit der Umsetzung von Feature 040-erinnerung-ueberpruefung;
Grundlage research R4, R5 und R9, Issue #82).

## Kontext

Das Modul `reference` übernimmt Erträge und Getreidepreise aus fremden Quellen (ADR 0016). Bisher zeigt sie nur die
Oberfläche als Anhalt; im Backend hängt niemand davon ab. Feature 040 soll erinnern, wenn sich der Erntewert eines Mandats
seit der letzten Überprüfung durch die Preise deutlich verändert hat. Dafür braucht `mandate` die übernommenen Preise.

## Entscheidung

- **`reference` veröffentlicht `GrainPrices`**: alle übernommenen Ausgaben des LfL-Preistelegramms mit Monat, Tag der
  Übernahme und den Preisen der vier Getreidearten (`GrainPriceIssue`, `Grain`), nur lesend. Erträge und Stand der Abrufe
  bleiben intern.
- **`mandate` hängt von `reference` ab**, nicht umgekehrt. Vergleich und Schwelle liegen in `mandate/internal/review`.
- **Fremde Werte gelangen weiterhin nie in ein Mandat.** Sie lösen nur einen Hinweis aus, der Quelle und „nur zur
  Orientierung“ nennt. Kein Betrag, keine Version und kein Beitrag ändert sich dadurch.

## Folgen

- Verfälschte Preise können höchstens falsche Hinweise auslösen. Die Prüfung bei der Übernahme (014) bleibt der Schutz davor.
- Ohne eingeschalteten Abruf der Preise (R-21) gibt es höchstens eine alte oder gar keine Ausgabe und damit keinen Hinweis aus
  diesem Grund. Die Erinnerung nach Jahren wirkt davon unabhängig.
- `GrainPrices` gibt es nur in der Webanwendung. Die Beans der Überprüfung sind ebenso darauf beschränkt; Löschlauf und Wartung
  kommen ohne Preise aus.
- Weitere Getreidearten oder Quellen brauchen eine Änderung an `Grain` und an der Rechnung in `mandate`.

## Verworfen

- **Vergleich in der Oberfläche**: Die Liste bräuchte alle Erntewerte im Browser, und der Server könnte beim Zurückstellen
  nicht prüfen, ob ein Mandat fällig ist.
- **Port in `mandate`, den `reference` erfüllt**: `reference` müsste Mandate kennen, um eine allgemeine Preisliste zu liefern.
- **Preis bei jedem Abschluss am Mandat speichern**: Fremde Werte stünden dann doch im Mandat, und für alte Versionen fehlten sie.
