# Sicherheitsprüfung 050: Fragen an die Geschäftsstelle

**Stand**: 2026-12-30, nach der Umsetzung (tasks.md T025). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-Q1 bis T-Q11),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-Q1 | Jemand liest oder ändert fremde Fragen | Filter nach `askedBy`; Rollen und beide Faktoren in Filterkette und Dienst; fremd, unbekannt und falsch geformt gleich beantwortet | `QuestionIT.hidesForeignQuestions`, `OfficeQuestionIT.checksRoles`, `.unknownQuestion`, `AuthorizationMatrixIT` | erfüllt |
| T-Q2 | Jemand außerhalb der Geschäftsstelle antwortet in ihrem Namen, oder es ist nicht erkennbar, wer geantwortet hat | nur `OFFICE_MANAGER` und `OFFICE_CLERK`, geprüft in Filterkette und Dienst; Verfasser an jedem Beitrag und im Ereignis | `OfficeQuestionIT.checksRoles`, `.opens`, `AuthorizationMatrixIT` | erfüllt |
| T-Q3 | Fremdes Mandat als Bezug, oder die Antwort verrät, ob es eines gibt | nur eigene Mandate mit abgeschlossener Version; jede Abweisung gleich | `QuestionIT.refersToMandate`, `.refusesOtherMandates` | erfüllt |
| T-Q4 | Eine Frage öffnet der Geschäftsstelle Angaben aus dem Mandat | gespeichert ist nur Kennung und Nummer, ausgegeben nur die Nummer; keine Entschlüsselung des Mandats beim Anzeigen | `OfficeQuestionIT.opens` | erfüllt |
| T-Q5 | Eingeschleustes Skript oder Steuerzeichen im Text | Positivliste der Zeichen, Länge, Ausgabe als Text | `QuestionIT.refusesInvalidTexts`, `QuestionPage.test` | erfüllt |
| T-Q6 | Texte in Datenbank, Logs, Adressen, Ereignissen oder Browser-Speicher | Verschlüsselung mit eigenem Schlüssel, an Frage und Stelle gebunden; `toString` ohne Inhalt; Ereignisse nur mit Kennungen | `MarkerValueLeakIT.questionMarkersNowhere`, `us70` | erfüllt |
| T-Q7 | Beiträge gehen bei gleichzeitigem Schreiben verloren oder zählen doppelt | Zahl der gesehenen Beiträge als Bedingung der Änderung; Transaktion mit Wiederholung | `QuestionIT.refusesUnseen`, `.survivesConcurrentChange` | erfüllt |
| T-Q8 | Zugriff der Geschäftsstelle ohne Nachweis | Ereignis vor der Ausgabe, sonst 503; Änderung und Ereignis in einer Transaktion | `OfficeQuestionIT.recordsReads`, `.nothingWithoutEvent` | erfüllt |
| T-Q9 | Überlastung mit vielen oder großen Fragen | 20 Fragen und 100 Beiträge je Tag, 300 Abrufe je 10 Minuten, 50 Beiträge je Frage, 64 KB je Anfrage | `UsageLimiterIT`, `QuestionIT.limits`, `.limitsEntries`, `QuestionLoadIT` | erfüllt |
| T-Q10 | Texte überleben das gelöschte Mandat oder ihre Frist | Löschung in der Transaktion von `MandateRemoved`; TTL; nach Rücksicherung gesperrt | `QuestionRemovalIT`, `RestoreIT` | erfüllt, eine Restlücke nach einer Rücksicherung (unten) |
| T-Q11 | Nach einem kompromittierten Schlüssel bleiben Texte lesbar | Wartungslauf verschlüsselt Fragen neu | `QuestionKeyMaintenanceIT` | erfüllt |

## Weitere Punkte

- **Restrisiko R-40** (Namen im Freitext) steht in docs/risk-acceptance.md; Jochen hat es am 2026-12-30 akzeptiert.
- **Restlücke nach einer Rücksicherung** (research R10): Der Abgleich holt nur Löschungen an Mandaten nach. Eine Frage zu einem danach gelöschten Mandat ist
  wieder da und endet erst nach ihrer eigenen Frist (docs/data-retention.md, Feature 050).
- **Restlücke bei gleichzeitiger Löschung**: Stellt jemand genau in dem Augenblick eine Frage, in dem ihr Mandat als Fehlanlage oder nach Widerspruch
  gelöscht wird, kann die Frage übrig bleiben. Sie enthält vom Mandat nur Kennung und Nummer und endet nach ihrer eigenen Frist. Das zu verhindern, hieße das
  Mandat beim Fragen zu ändern.
- **Schreibkraft**: Die neue Regel der Filterkette gilt nur für `POST` unter `/api/office/questions/`. Meldungen und alles Übrige unter `/api/office/` ändert
  sie weiterhin nicht (`AuthorizationMatrixIT`).
- **Verfasser**: Die Vertrauensperson bekommt keinen Namen und keine Kennung der antwortenden Person, nur die Seite „Geschäftsstelle“.
- **Eigene Fragen** zu lesen wird nicht protokolliert, wie bei eigenen Entwürfen (025) und Vorschlägen (048).
- **Neue Rechte in der Datenbank**: `veraApp` auf `office_questions` mit Entfernen, weil Fragen mit ihrem Mandat gelöscht werden (`DatabaseRoleIT`).
- **Keine neuen Abhängigkeiten, Umgebungsvariablen oder ausgehenden Verbindungen.**
