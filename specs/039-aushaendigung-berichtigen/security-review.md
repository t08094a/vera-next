# Sicherheitsprüfung 039: Datum der Aushändigung berichtigen

**Stand**: 2026-12-28, nach der Umsetzung (tasks.md T022). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-B1 bis
T-B9), [checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-B1 | Datum außerhalb der Regel über die Schnittstelle | `HandoverDates` prüft Abschluss und Berichtigung gleich, bezogen auf den Tag, an dem Version 1 abgeschlossen wurde, und die an diesem Tag gültige Höchstzahl | `HandoverDatesTest`, `HandoverCorrectionIT.corrects`, `.refused`, `.longAfterClosing`, `.closedBeforeMidnight` | erfüllt |
| T-B2 | Frist absichtlich verschoben | enger Zeitraum, Pflicht zur Begründung, Nachfrage, Eintrag `HANDOVER_CORRECTED` mit beiden Daten, 20 Änderungen je Tag | `HandoverCorrectionIT.corrects`, `.usageLimit`, `HandoverCorrectionDialog.test.tsx` | Restrisiko R-30, akzeptiert am 2026-12-28 (Jochen) |
| T-B3 | Berichtigung an fremden Mandaten | Suche nur in eigenen Mandaten, sonst 404 wie bei unbekannter Kennung; nur Vertrauenspersonen | `ForeignMandateAccessIT`, `AuthorizationMatrixIT` | erfüllt |
| T-B4 | Mandat ohne Datum bekommt eines, vorhandenes wird entfernt | 409 `HANDOVER_NOT_CORRECTABLE`; Datum ist Pflicht; die Datenbankabfrage verlangt ein vorhandenes Datum | `HandoverCorrectionIT` (ohne Datum, übernommen, Version 1 offen, reduziert) | erfüllt |
| T-B5 | Ausnahme für archivierte Mandate öffnet weitere Änderungen | `storeCorrectedHandover` setzt nur Datum, Version und Zeitpunkt | `HandoverCorrectionIT` (gekündigt, beendet, archiviert) | erfüllt |
| T-B6 | Datum ohne Eintrag oder Eintrag ohne Datum | eine Transaktion auf der gelesenen Version; Kennzeichen des Löschlaufs in der Bedingung | `HandoverCorrectionIT.atomic`, `.stale` | erfüllt |
| T-B7 | Datum oder Begründung in Logs, Adressen, Ereignissen, Browser-Speicher | nur im Body der Anfrage; Fehler nennen Feld und Code; kein Entwurf | `MarkerValueLeakIT.correctionMarkersNowhere`, `HandoverCorrectionDialog.test.tsx` | erfüllt |
| T-B8 | Begründung als Einfallstor | Positivliste der Zeichen, 500 Zeichen, Ausgabe nur als Text im Export | `HandoverCorrectionIT.refused`, `.reasonLength`, `FullExportIT` | erfüllt |
| T-B9 | Begründung überlebt das Datum oder gelangt an die Finanzbehörde | nicht aufbewahrungspflichtig, entfällt mit dem Datum; Feld nur im Vollexport | `RetentionFieldsTest`, `ReduceIT.reducesCorrection`, `MandateExportIT.correctionInFullHistoryOnly`, `ExportFormatContractTest` | erfüllt |

## Weitere Punkte

- **Lesen des Zeitraums**: `GET` prüft Anmeldung und Zuständigkeit, entschlüsselt nichts und zählt deshalb nicht als
  Lesezugriff auf den Inhalt.
- **Ohne Bestätigung** (`confirmed`) und mit unbekannten Feldern antwortet der Server mit 400 (`HandoverCorrectionIT.malformed`).
- **Keine neuen Abhängigkeiten, Sammlungen oder Datenbankrechte.**
