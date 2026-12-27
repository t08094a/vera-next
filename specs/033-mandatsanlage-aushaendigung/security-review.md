# Sicherheitsprüfung 033: Mandatsanlage mit Entwurf und Aushändigung

**Stand**: 2026-12-27, nach der Umsetzung (tasks.md T024). Prüfmaßstab: Threat Model in
[plan.md](plan.md#threat-model) (T-H1 bis T-H8), [checklists/security.md](checklists/security.md), OWASP ASVS
5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-H1 | Datum an der Prüfung vorbei gesetzt oder nachträglich geändert | `MandateInput` kennt das Feld nicht mehr (400); nur `MandateVersions.close` setzt es, bei Version 1; später `NOT_ALLOWED` | `MandateHandoverIT.notPartOfTheInput`, `.laterVersion` | erfüllt |
| T-H2 | Künftiges oder zu altes Datum über die Schnittstelle | Prüfung am Server gegen den Tag des Abschlusses (Europe/Berlin) und die an diesem Tag gültige Höchstzahl | `MandateHandoverIT.storedWithClosing`, `.refused`, `.settingOfTheDay` | erfüllt |
| T-H3 | Abschluss ohne Datum oder Datum ohne Abschluss | Datum, Version, Dokument und Protokoll in einer Transaktion auf der gelesenen Version des Mandats | `MandateHandoverIT.refused`, `VersionDocumentFailureIT` | erfüllt |
| T-H4 | Unbefugte ändern die Höchstzahl | `/api/admin/**` nur für Administratoren, erneute Anmeldung, Verlauf, Sicherheitsereignis | `AuthorizationMatrixIT`, `HandoverRulesIT` | erfüllt |
| T-H5 | Unsinnige Einstellung verhindert jeden Abschluss oder hebt die Grenze auf | 1 bis 365 Tage, erster Eintrag ab 01.01.1900, je Tag ein Eintrag, höchstens 50 | `HandoverRulesValidationTest` | erfüllt |
| T-H6 | Fehlende Summen beim Ändern löschen Beträge | `insuredSums` darf nur bei der Anlage fehlen, sonst `REQUIRED` | `MandateHandoverIT.changeNeedsSums`, `MandateInputValidationTest` | erfüllt |
| T-H7 | Name in Adresse, Fenstertitel, Browserverlauf oder Logs | Name nur in der Überschrift; abgewiesene Eingaben nennen Feld und Code, nie den Wert | `MandateDetailPage.test.tsx`, `MarkerValueLeakIT` | erfüllt |
| T-H8 | Pflicht umgangen, indem ein Mandat als übernommen ausgegeben wird | `openVersion.takenOver` setzen nur `MandateImports` und für den Bestand `TakenOverBootstrap` anhand des Eintrags `IMPORTED`; kein Feld einer Anfrage (400) | `MandateHandoverIT.takenOverNotAccepted`, `LegacyImportIT.closesWithoutHandover`, `TakenOverBootstrapIT` | erfüllt |

## Weitere Punkte

- **Widerspruch**: Regeln unverändert (001 FR-068). Übernommene Mandate haben kein Datum der Aushändigung und
  damit keinen Widerspruch (Entscheidung von Jochen, FR-013), außer ein Testmandat trug das Datum schon vor 033; eine Fehlanlage lässt sich weiter löschen.
- **Browser-Speicher**: Das eingegebene Datum steht nur im Dialog und gehört nicht mehr zum gesicherten Entwurf
  (`draft-fields.json`).
- **Keine neuen Abhängigkeiten, Sammlungen oder Datenbankrechte.**
