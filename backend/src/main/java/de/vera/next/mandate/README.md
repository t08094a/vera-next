# Modul `mandate`

Mandate der Vertrauenspersonen: anlegen, auflisten, öffnen, bearbeiten, kündigen, ausschließen,
archivieren, als Fehlanlage löschen, Widerspruch (US2 bis US5, US7; FR-010 bis FR-029,
FR-063 bis FR-072).

**Veröffentlicht**: `MandateKeyMaintenance` (nur Wartungswerkzeug). Fachlicher Zugang nur über
HTTP (`/api/mandates/**`).

**Daten**: `mandates` (Inhalt mit Datenschlüssel je Mandat verschlüsselt), `sequences`.

**Regeln**: Jede Abfrage filtert nach der zuständigen Vertrauensperson; fremde, gelöschte und
unbekannte Mandate verhalten sich gleich. Eingaben werden nach Positivliste geprüft. Änderung,
gezählte Nutzung und Protokolleintrag in einer Transaktion auf der aktuellen Version.
Lesezugriffe werden vor der Ausgabe protokolliert. Der wirksame Status archiviert ab dem 1.1.
nach dem Vertragsende; ein stündlicher Lauf speichert ihn (`ArchivingJob`).

**Tests**: `MandateInputValidationTest`, `TotalSumsTest`, `TerminationRulesTest`,
`CreateMandateIT`, `ReadMandatesIT`, `ForeignMandateReadIT`, `UpdateMandateIT`, `TerminationIT`,
`ArchivingJobIT`, `ErroneousDeletionIT`, `ObjectionIT`, `MandateModuleTest`,
`ForeignMandateAccessIT`, `MarkerValueLeakIT`, `MandatePerformanceTest`.

## Ergänzung Feature 004

**Veröffentlicht zusätzlich**: `MandateRetention` (`findDue`, `reduce`, `restrict`, `erase`,
`eraseResidue`), `DueMandate`, `DueRule`; nur für das Modul `retention`, ändernde Methoden
nur in dessen Transaktion mit der Rolle `veraRetention`.

**Daten zusätzlich**: `retention.reducedAt`, `retention.restrictedAt`, `erased` (Grabstein).

**Regeln zusätzlich**: Fälligkeiten werden aus den Daten berechnet, nie gespeichert
(`DueDates`). `REDUCE` entfernt die nicht pflichtigen Felder (`RetentionFields`) und
verschlüsselt den Rest mit Gleichheitsprüfung neu; die Antwort trägt `retentionReduced`.
Eingeschränkte Mandate verhalten sich für Vertrauenspersonen wie gelöschte. Nach `ERASE` bleibt
ein Grabstein, der die Nummer belegt hält.

**Tests zusätzlich**: `RetentionFieldsTest`, `MandateRetentionFindDueIT`,
`RestrictedMandateIT`; die Läufe prüft das Modul `retention`.
