# Sicherheitsprüfung: Prüfgrenzen der Einzelwerte

**Feature**: 013-pruefgrenzen-einzelwerte · **Stand**: 2026-12-17 · **Grundlage**: Threat Model in
[plan.md](plan.md), [asvs-level2.md](asvs-level2.md)

| # | Bedrohung | Umsetzung | Nachweis | Status |
|---|-----------|-----------|----------|--------|
| T-P1 | Umgehung des Deckels im Browser | `ClearanceCap.require` in `MandateService.create` und `update` (nach Positionsumrechnung), 422 `ABOVE_LIMIT`, keine Korrektur | `MandateClearanceLimitIT`, `ClearanceCapTest` | erledigt |
| T-P2 | Rundungsfehler | Cent als `BigInt`/`BigDecimal`, Anteil in Zehntelprozent, abgerundet; gleiche Fälle in Frontend und Backend | `sumLimits.test.ts`, `ClearanceCapTest` | erledigt |
| T-P3 | Unbefugte oder heimliche Änderung des Anteils | nur `/api/admin/**` (Administrator), erneute Anmeldung ≤ 5 min, Version, Verlauf `CLEARANCE_LIMIT`, Ereignis `ORGANISATION_CHANGED` | `SumLimitsIT`, `AuthorizationMatrixIT` | erledigt |
| T-P4 | Ungültiger Anteil | Positivliste, Bereich 1–50, unbekannte Felder 400 | `ClearanceLimitValidationTest`, `SumLimitsIT` | erledigt |
| T-P5 | Anteil nicht ladbar | Formular nennt es und deckelt nicht; Server prüft | `MandateForm.test.tsx` | erledigt |
| T-P6 | Gesenkter Anteil sperrt bestehende Mandate | Formular senkt beim Öffnen und vor dem Absenden; Detailseite nennt „über dem Höchstbetrag“; Positionsänderungen ungeprüft | `MandateForm.test.tsx`, `MandateDetailPage.test.tsx`, `MandateClearanceLimitIT` | erledigt |
| T-P7 | Ausspähen | Lesen nur Vertrauensperson (beide Faktoren) bzw. Administrator | `SumLimitsIT`, `AuthorizationMatrixIT` | erledigt |

Restrisiko: keines über die bestehenden hinaus. Keine neue Sammlung, keine Personendaten, kein
Aufruf Dritter.
