# Sicherheitsprüfung 040: Erinnerung an die Überprüfung der Versicherungssummen

**Stand**: 2026-12-28, nach der Umsetzung (tasks.md T034). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-U1 bis
T-U11), [checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-U1 | Fremde Mandate in Liste oder Hinweis, Erraten von Kennungen | `ReviewCandidates` filtert jede Abfrage nach der zuständigen Person; der Hinweis liest über `MandateService.readOwn`, sonst 404 wie bei unbekannter Kennung; nur Vertrauenspersonen | `ForeignMandateAccessIT`, `AuthorizationMatrixIT`, `SumReviewIT.lists` | erfüllt |
| T-U2 | Zurückstellen ohne Fälligkeit, mit offener Version, gekündigt oder archiviert | Der Server berechnet die Fälligkeit im selben Aufruf neu und antwortet mit 409 | `SumReviewIT.notDue`, `.openVersion` | erfüllt |
| T-U3 | Tag ohne Eintrag oder Eintrag ohne Tag | eine Transaktion auf der gelesenen Version | `SumReviewIT.atomic`, `.stale` | erfüllt |
| T-U4 | Eine spätere Änderung verliert den Tag | Jeder Konstruktor von `MandateDocument` verlangt das Feld | `MandateDocumentTest.keepsDay`, `SumReviewIT.dayStays` | erfüllt |
| T-U5 | Vermerk als Einfallstor | Positivliste der Zeichen, 500 Zeichen, Ausgabe nur als Text im Vollexport | `SumReviewIT.refusedNote`, `.noteLength`, `FullExportIT` | erfüllt |
| T-U6 | Vermerk, Namen oder Beträge in Logs, Adressen, Ereignissen, Browser-Speicher | Vermerk nur im Body der Anfrage; Adressen nennen höchstens Kennung und Seite; Fehler nennen Feld und Code; kein Entwurf | `MarkerValueLeakIT.reviewMarkersNowhere`, `SumReviewHint.test.tsx` | erfüllt |
| T-U7 | Vermerk überlebt die Löschfrist oder gelangt an die Finanzbehörde | nicht aufbewahrungspflichtig, entfällt mit dem Tag; Felder nur im Vollexport | `RetentionFieldsTest`, `ReduceIT.reducesReview`, `MandateExportIT.reviewInFullHistoryOnly`, `ExportFormatContractTest.reviewInFullExportOnly` | erfüllt |
| T-U8 | Massenabruf, Überlast durch Entschlüsseln | Liste und Zahl zählen zu den 300 Abrufen in 10 Minuten; Seiten zu 50; Entschlüsseln nur, wenn die Preise die Schwelle erreichen; Lesezugriff mit Kennungen protokolliert | `SumReviewIT.listLimit`, `.usageLimit`, `.recordsReads`, `SumReviewPerformanceTest` | erfüllt |
| T-U9 | Verfälschte Preise lösen falsche Hinweise aus | Prüfung bei der Übernahme (014); VERA ändert keinen Betrag; Quelle und „nur zur Orientierung“ am Hinweis | `HarvestDeviationTest`, `SumReviewIT.harvestValue`, `SumReviewHint.test.tsx` | erfüllt |
| T-U10 | Fehler beim Lesen sieht aus wie „nichts fällig“ | Fehlermeldung statt leerer Liste; Zahl der nicht lesbaren Mandate; die Mandatsseite meldet einen fehlenden Stand | `SumReviewIT.unreadable`, `SumReviewListPage.test.tsx`, `SumReviewHint.test.tsx` | erfüllt |
| T-U11 | Einstellung ohne Berechtigung oder mit unsinnigen Werten | nur Administratoren mit erneuter Anmeldung; beide Fristen 1 bis 10 Jahre, 5 bis 100 %; Verlauf | `SumReviewRulesIT`, `SumReviewRulesValidationTest`, `AuthorizationMatrixIT` | erfüllt |

## Weitere Punkte

- **Zahl der fälligen Mandate** steht nicht im Protokoll der Lesezugriffe: Sie nennt kein Mandat (FR-012), zählt aber zur Grenze
  der Liste.
- **Missbrauch durch die Vertrauensperson**: Wer ohne Gespräch bestätigt, lässt den Hinweis ein Jahr ruhen. VERA verhindert das
  nicht (spec.md, Out of Scope), erinnert danach aber wieder und hält aber Person, Zeitpunkt und Vermerk unveränderlich fest.
- **Technische Schutzgrenzen** im Code: Länge des Vermerks vor der Prüfung, höchste Seitenzahl.
- **Keine neuen Abhängigkeiten, Sammlungen oder Datenbankrechte.**
