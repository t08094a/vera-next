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
