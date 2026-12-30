# Modul `audit`

Änderungsprotokoll und Sicherheitsereignisse (FR-033 bis FR-037, FR-045; ADR 0001, ADR 0007).

**Veröffentlicht**: `ChangeLog` (`record`, nur in laufender Transaktion), `ChangeRecord`,
`ChangeActor`, `ChangeAction`, `FieldChange`; `SecurityEventLog` (`record`, eigene
Schreiboperation), `SecurityEvent`, `SecurityEventType`, `SecurityFactor`,
`SecurityEventNotRecordedException`; `ChangeLogMaintenance` (nur Wartungswerkzeug).

**Daten**: `change_log` (Werte mit dem Datenschlüssel des Mandats verschlüsselt), `security_events`.
Die Datenbankrolle der Anwendung erlaubt nur Einfügen und Lesen (R9).

**Regeln**: Ohne Protokolleintrag keine Änderung; Sicherheitsereignisse ohne Passwörter, Codes
und Feldinhalte; Lesezugriffe werden vor der Ausgabe protokolliert.

**Tests**: `ChangeLogIT`, `SecurityEventLogIT`, `DatabaseRoleIT`, `AuditModuleTest`.

## Ergänzung Feature 004

**Veröffentlicht zusätzlich**: `ChangeLogRetention` (`stripValues` mit Gleichheitsprüfung,
`removeAll`), nur für das Modul `mandate` im Auftrag des Löschlaufs; neue Ereignistypen der
Aufbewahrung (004 data-model.md).

**Daten zusätzlich**: TTL-Index auf `security_events.occurredAt` (731 Tage) für alle Ereignisse
einschließlich Lesezugriffen. Entfernen darf nur die Rolle `veraRetention`.

**Tests zusätzlich**: `ChangeLogRetentionIT`, `SecurityEventTtlIT`.

## Ergänzung Feature 005

**Veröffentlicht zusätzlich**: `ChangeLogExport` (`entries`) mit `ChangeLogEntryValues`, nur für
das Modul `mandate`: Einträge eines Mandats bis zu einem Zeitpunkt, mit dem übergebenen
Datenschlüssel entschlüsselt; Einträge ohne Werte sind gekennzeichnet. Neue Ereignistypen
`EXPORT_CREATED`, `EXPORT_DOWNLOADED`, `EXPORT_FAILED`, `EXPORT_REJECTED`,
`ROLE_CHANGE_REJECTED` und Detailschlüssel `historyCount`, `from`, `to`, `sha256` (nur
SHA-256 in Hexadezimal).

**Tests zusätzlich**: `ChangeLogExportIT`, `SecurityEventLogIT`.

## Ergänzung Feature 023

**Veröffentlicht zusätzlich**: `ChangeLogExport.newest` (neueste Einträge vor einem Zeitpunkt,
seitenweise) und die Nutzung von `ChangeLogExport` durch `trustedperson` für den Verlauf der
eigenen Angaben. Neue Ereignistypen `TRUSTED_PERSON_BANK_ACCOUNT_CHANGED` (Detail `action`) und
`TRUSTED_PERSON_DETAILS_UNREADABLE`, beide ohne Werte.

**Tests zusätzlich**: `SecurityEventLogIT`, `TrustedPersonDetailsIT`.

## Ergänzung Feature 024

**Veröffentlicht zusätzlich**: `ChangeAction.IMPORTED` (Anlage aus dem Altsystem, alle Felder wie
`CREATED`; im Export `UEBERNOMMEN`), Ereignistypen `LEGACY_IMPORT_PERFORMED` (Details `action`,
`files`, `imported`, `replaced`, `skipped`, `rejected`, nur Zahlen) und `LEGACY_IMPORT_REJECTED`
(Detail `reason`). Neue zulässige Detailschlüssel in `SecurityEvent`: `files`, `imported`,
`replaced`, `skipped`, `rejected`.

**Tests zusätzlich**: `SecurityEventLogIT`, `LegacyImportIT`.

## Ergänzung Feature 033

**Veröffentlicht zusätzlich**: `ChangeLogExport.subjectsWith` (welche der genannten Mandate einen Eintrag einer
Art haben, ohne Werte und Schlüssel), nur für das Modul `mandate`.

**Tests zusätzlich**: `ChangeLogExportIT.subjectsWith`.

## Ergänzung Feature 035

`SecurityEventMetrics` zählt jedes gespeicherte Ereignis je Art (`vera.security.events`, in einer Transaktion erst nach dem
Commit) und Ereignisse, die die Datenbank nicht annahm (`vera.security.events.unrecorded`). Die Logzeile nennt Art,
Korrelations-ID und Zahl der Mandate, nicht mehr das Konto (035 FR-017).

**Tests zusätzlich**: `SecurityEventMetricsTest`, `StructuredLogIT`.

## Ergänzung Feature 037

Neuer Ereignistyp `POSITION_TEMPLATES_CHANGED` für Änderungen am Katalog der Positionsvorlagen, nur mit
Aktion und Anzahl, nie mit Titeln (`TemplateAdministrationIT`).

## Ergänzung Feature 039

**Veröffentlicht zusätzlich**: `ChangeAction.HANDOVER_CORRECTED` (Berichtigung der Aushändigung mit altem und neuem Datum
und Begründung; im Export `AUSHAENDIGUNG_BERICHTIGT`). Kein neuer Ereignistyp.

**Tests zusätzlich**: `HandoverCorrectionIT`.

## Ergänzung Feature 040

**Veröffentlicht zusätzlich**: `ChangeAction.SUMS_REVIEWED` (Überprüfung der Summen ohne Änderung, mit altem und neuem Tag und
Vermerk; im Export `SUMMEN_UEBERPRUEFT`). Kein neuer Ereignistyp: Die Liste der fälligen Mandate steht als
`MANDATE_LIST_READ` mit `scope` = `REVIEW_DUE` im Protokoll.

**Tests zusätzlich**: `SumReviewIT`.

## Ergänzung Feature 041

Neuer Ereignistyp `ANNEX_TEXT_PUBLISHED` für eine neue Fassung einer Anlage zum Antrag, nur mit Art und Nummer, nie mit
dem Text (`AnnexTextsIT`).

## Ergänzung Feature 042

**Veröffentlicht zusätzlich**: `ChangeAction.POLICYHOLDER_CHANGED` (Wechsel erfasst oder geändert) und
`POLICYHOLDER_CHANGE_WITHDRAWN` (zurückgenommen), mit altem und neuem Wert je Feld; im Export
`VERSICHERUNGSNEHMER_GEWECHSELT` und `WECHSEL_ZURUECKGENOMMEN`. Kein neuer Ereignistyp.

**Tests zusätzlich**: `PolicyholderChangeIT`.

## Ergänzung Feature 045

**Veröffentlicht zusätzlich**: `ChangeAction.MANDATE_ZEROED` (gekündigtes Mandat auf 0,00 € gesetzt) mit Nummer, „gültig ab“ und allen
geänderten Werten. Rücknahme und Berichtigungen der Kündigung nennen in `versionLifted` die aufgehobene oder wieder geltende Version. Kein
neuer Ereignistyp.

**Tests zusätzlich**: `ZeroVersionIT`, `ZeroVersionRevocationIT`.

## Ergänzung Feature 046

Neue Ereignistypen `OFFICE_NOTICES_READ`, `OFFICE_NOTICE_READ`, `OFFICE_CERTIFICATE_READ`, `OFFICE_NOTICE_CHANGED` (mit `action`
`DONE`, `REOPENED` oder `QUERY_ASKED`), `OFFICE_QUERIES_READ` und `OFFICE_QUERY_ANSWERED`, nur mit Kennungen, nie mit Namen, Summen
oder Texten (`SecurityEventLogIT`, `OfficeNoticesIT`, `OfficeQueriesIT`).

## Ergänzung Feature 047

Neuer Ereignistyp `OFFICE_CERTIFICATE_CHECKED` mit `kind` (`QR_CODE` oder `LEGACY`) und `result` (`GENUINE` oder `NOT_GENUINE`). Das Mandat steht
nur bei einem echten Code dabei, Code, Summe und Name nie (`SecurityEventLogIT`, `CertificateCheckIT`, `LegacyCheckIT`).

## Ergänzung Feature 049

**Veröffentlicht zusätzlich**: `ChangeAction.TRANSFERRED` (Mandat übergegangen) mit alter und neuer `ownerId`, `transferReason` und
`transferredBy`; im Export `UEBERGEBEN`. Neue Ereignistypen `MANDATE_TRANSFERS_READ` und `MANDATE_TRANSFER_CHANGED` (mit `action` `OFFERED`, `ACCEPTED`,
`REFUSED` oder `WITHDRAWN` und `count`), nur mit Kennungen.

**Tests zusätzlich**: `SecurityEventLogIT`, `TransferIT`, `AbsenceTransferIT`.

## Ergänzung Feature 050

Neue Ereignistypen `QUESTIONS_READ` (Geschäftsstelle liest Fragen) und `QUESTION_CHANGED` (mit `action` `ASKED`, `REPLIED`, `ANSWERED` oder `CLOSED`), nur
mit Kennungen von Fragen und Mandaten, nie mit Betreff oder Text (`SecurityEventLogIT`, `QuestionIT`, `OfficeQuestionIT`).
