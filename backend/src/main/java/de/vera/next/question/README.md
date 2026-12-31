# Modul `question`

Fragen der Vertrauenspersonen an die Geschäftsstelle und die Antworten darauf (Feature 050; ADR 0045; specs/050-fragen-geschaeftsstelle).

**Nutzt**: `mandate` (lesend `ReportedMandates` für den Bezug, Ereignis `MandateRemoved`), `identity.AccountDirectory` und
`trustedperson.TrustedPersonContact` für Namen, `protection`, `audit.SecurityEventLog`, `shared`. Kein Modul außer `maintenance` kennt dieses.

**Veröffentlicht**: `QuestionKeyMaintenance` (nur Wartungswerkzeug).

**Eigene Daten**: `office_questions`: fragende Person, Betreff und Beiträge (verschlüsselt mit einem Datenschlüssel je Frage), Stand, höchstens ein Mandat
mit Kennung und Nummer. TTL 731 Tage nach dem letzten Beitrag oder Abschluss; wartende Fragen haben kein Ende.

**Pakete**:

- `internal`: `OwnQuestions` (Vertrauensperson), `OfficeQuestions` (Geschäftsstelle), `Participants` (Rollen und Faktoren), `QuestionChanges` (Beiträge und
  Abschluss in einer Transaktion), `Question` und `QuestionStatus` (Regeln der Übergänge), `QuestionStore`, `QuestionIndexes`, `QuestionTexts`
  (Verschlüsselung), `QuestionInput` (Prüfung), `MandateReferences` (Bezug), `QuestionEvents` (Protokoll), `QuestionViews` und `QuestionView` (Ausgabe),
  `QuestionRemoval` (Löschung mit dem Mandat), `ReencryptQuestions`.
- `internal.web`: `OwnQuestionController` (`/api/questions/**`) und `OfficeQuestionController` (`/api/office/questions/**`).

**Regeln**:

- Fragen sieht nur, wer sie gestellt hat, und die Geschäftsstelle. Geschäftsführer und Schreibkraft antworten und schließen ab; `Participants` prüft das
  zusätzlich zur Filterkette. Fremde, unbekannte und falsch geformte Kennungen antworten gleich.
- Jede Änderung nennt `seenEntries`, die Zahl der gesehenen Beiträge. Stimmt sie nicht, wird nichts gespeichert (`QUESTION_CHANGED`).
- Die Geschäftsstelle schließt erst nach einer eigenen Antwort ab (`QUESTION_UNANSWERED`), die Vertrauensperson jederzeit. Abgeschlossen ist endgültig.
- Vor jeder Ausgabe an die Geschäftsstelle steht `QUESTIONS_READ`; ohne Protokoll keine Daten. `QUESTION_CHANGED` entsteht in der Transaktion der Änderung.
- Die Vertrauensperson erfährt nicht, wer in der Geschäftsstelle geantwortet hat. Die Geschäftsstelle bekommt vom Mandat nur die Nummer.
- Als Bezug zählen nur eigene Mandate mit abgeschlossener Version. Eine Übergabe (049) ändert die Frage nicht.
- Ein nicht lesbarer Betreff oder Text verdeckt die übrigen nicht.

**Tests**: `QuestionIT`, `OfficeQuestionIT`, `QuestionRemovalIT`, `QuestionKeyMaintenanceIT`, `QuestionLoadIT`, `QuestionModuleTest`; außerdem
`AuthorizationMatrixIT`, `HttpSurfaceIT`, `RestoreIT`, `DatabaseRoleIT`, `UsageLimiterIT`, `MarkerValueLeakIT.questionMarkersNowhere`, `MaintenanceIT`.
