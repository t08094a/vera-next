# Sicherheitsprüfung 008 – Optierende Mandate

**Stand**: 2026-12-10 · **Anlass**: Constitution I; neue Ausgabe personenbezogener Daten auf
Papier/PDF · **Grundlage**: [plan.md §Threat Model](plan.md), [asvs-level2.md](asvs-level2.md)
· **Durchgeführt**: vom Assistenten bei der Umsetzung; Bestätigung durch einen menschlichen
Prüfer steht aus.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|---|---|---|---|
| T-O1 | Manipulierte Umrechnung | Vorschau und Übernahme ändern nur den Zustand des Formulars; `MandateForm.submit` sendet wie bisher über `toInput`; der Server prüft Beträge (0 bis 999.999.999,99), berechnet Summen und protokolliert | `VatConversionPreview.test.tsx` „übernimmt die Beträge …“, bestehende Server-Tests | erfüllt |
| T-O2 | Rundungsfehler | `BigInt` in Cent, kein `Number` | `vatConversion.test.ts` (Grenzen, Höchstbetrag) | erfüllt |
| T-O3 | Zu viele Daten im Druck | `PrintSheet` bekommt nur Nummer, Name, Zeilen, Datum | Komponententest, E2E `us30` US3 | erfüllt |
| T-O4 | Abfluss an Dritte | keine neue Anfrage; `window.print()`; CSS ohne externe Schriftarten oder Bilder | E2E `us30` US2 (keine Anfrage außer Speichern, nur eigener Ursprung) | erfüllt |
| T-O5 | XSS über den Namen | Ausgabe als Text; Portal ohne HTML-Strings | Komponententest mit `<script>` | erfüllt |
| T-O6 | Blatt für gültig gehalten | „Vorschau – noch nicht gespeichert“, Datum, „Vorschlag“ | Komponententest, E2E | erfüllt |
| T-O7 | Irreführende Rechtsauskunft | Quellen, Stand, „keine Steuerberatung“, Vorrang der Bedingungen | Abnahme Jochen (T016) | offen bis Abnahme |

## Restrisiken

- Gedruckte Blätter und PDF-Dateien liegen außerhalb von VERA in der Verantwortung der
  Vertrauensperson (wie jede Bildschirmansicht). Datenminimierung nach FR-009 begrenzt den Umfang.
- Ändern sich die Umsatzsteuersätze, zeigt VERA bis zur nächsten Version die alten Sätze an
  (release-notes.md).
