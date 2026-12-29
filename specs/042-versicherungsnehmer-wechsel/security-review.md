# Sicherheitsprüfung 042: Wechsel des Versicherungsnehmers

**Stand**: 2026-12-29, nach der Umsetzung (tasks.md T027). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-W1 bis T-W10),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-W1 | Einzug vom falschen Konto | `PolicyholderChanges.payer` ist die einzige Stelle, die den Zahler bestimmt; Anschrift und Konto kommen aus einem `Holder`, der Name aus einer Version derselben Person; ein schon geänderter Name (409 `POLICYHOLDER_EDITED`) und ein Ausschluss nach der Kündigung des Erwerbers werden abgewiesen; Widerruf für jeden bisherigen | `PolicyholderChangesTest`, `ContributionPayerIT` (offen, abgeschlossen, Vorjahr, Kündigung des Erwerbers), `PolicyholderChangeIT.editedName`, `AcquirerTerminationIT.noExclusionAfterTermination`, `.revokesDirectDebitOfPrevious` | erfüllt |
| T-W2 | Wechsel an fremden Mandaten | Suche nur in eigenen Mandaten, sonst 404 wie bei unbekannter Kennung; nur Vertrauenspersonen | `ForeignMandateAccessIT`, `AuthorizationMatrixIT` | erfüllt |
| T-W3 | Regeln über die Schnittstelle umgangen | Prüfung am Server in `MandateInputValidator.validateChange`, ungültige Eingaben ganz abgewiesen; Version 1 offen, archiviert und veraltet mit 409 | `PolicyholderChangeIT.dates`, `.holderData`, `.conflicts` | erfüllt |
| T-W4 | Kündigung außerhalb der Frist oder ohne Hofübergabe | `AcquirerTerminations.period` aus gespeichertem Wechsel und Einstellung; eine wiederaufgelebte Kündigung wird erneut geprüft und gilt nur für ihren Wechsel | `AcquirerTerminationIT.period`, `.periodFromKnowledge`, `.onlyAfterFarmTransfer`, `.notFoundedOnLaterTransfer`, `TerminationRulesTest` | erfüllt |
| T-W5 | Angaben beider Personen vermischt | Zurücknehmen, Verwerfen und Ersetzen gehen immer über `asOfVersion`; solange der Erwerber gekündigt hat, gesperrt | `PolicyholderChangeIT.restores`, `.replacesInOpenVersion`, `PolicyholderChangesTest.asOfVersion`, `AcquirerTerminationIT.locks` | erfüllt |
| T-W6 | Personenbezogene Daten oder „Erbfall“ in Logs, Ereignissen, Klartextfeldern, Browser-Speicher | Grund und Tage nur im verschlüsselten Inhalt und im Body; Fehler nennen Feld und Code; `toString` ohne Werte; kein Entwurf | `MarkerValueLeakIT.policyholderChangeMarkersNowhere`, us62 (Browser-Speicher) | erfüllt |
| T-W7 | Kontaktdaten oder Aushändigung überleben die Kürzung | Kürzung auch in den Einträgen des Wechsels, in Inhalt und Versionen | `RetentionFieldsTest`, `ReduceIT` | erfüllt |
| T-W8 | Halb gespeicherter Wechsel, zwei Fenster | eine Transaktion auf der gelesenen Version (`MandateService.versionStep`) | `PolicyholderChangeIT.conflicts` | erfüllt |
| T-W9 | Frist unter dem gesetzlichen Mindestmaß | 1 bis 12 Monate fest am Server; Ändern mit erneuter Anmeldung, Verlauf und Sicherheitsereignis | `AcquirerTerminationRulesValidationTest`, `AcquirerTerminationRulesIT` | erfüllt |
| T-W10 | Absichtlich falscher Tag des Übergangs | Tage nur in der Vergangenheit und nicht vor dem vorigen Wechsel; Eintrag mit altem und neuem Wert | `PolicyholderChangeIT.dates`, `.secondChange` | Restrisiko R-33, akzeptiert am 2026-12-28 (Jochen) |

## Weitere Punkte

- **Mandatsreferenz**: Beide Zahler teilen sich die Mandatsnummer als Referenz (Entscheidung Jochen, FR-017). Name, Konto und
  Unterschriftsdatum in einer Lastschrift gehören trotzdem immer derselben Person.
- **Export für die Finanzbehörde**: nennt Grund und Tage des Wechsels, aber keine Aushändigung (`ExportFormatContractTest`).
- **Versicherungsschein**: nennt nur „Wechsel des Versicherungsnehmers“, nie den Grund (`InsuranceDocumentTest`).
- **Schutz vor Missbrauch**: Erfassen und Zurücknehmen zählen zu den 20 Änderungen je Tag (`PolicyholderChangeIT.usage`).
- **Keine neuen Abhängigkeiten, Sammlungen oder Datenbankrechte.**
