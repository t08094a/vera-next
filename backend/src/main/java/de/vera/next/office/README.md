# Modul `office`

Meldungen an die Geschäftsstelle: neue und aktualisierte Mandate, Kündigungen und Löschungen, mit gemeinsamem
Bearbeitungsstand (Feature 046; ADR 0041; specs/046-geschaeftsstelle-meldungen).

**Nutzt**: `mandate` (Ereignisse `VersionClosed`, `TerminationChanged`, `MandateRemoved`, `QueryAnswered`, `MandatesTransferred`; lesend
`ReportedMandates` und `SignedCertificates`; Rückfragen über `OfficeQueries`), `identity.AccountDirectory` und
`trustedperson.TrustedPersonContact` für Namen, `audit.SecurityEventLog`, `shared`. `mandate` kennt dieses Modul nicht.

**Veröffentlicht**: nichts.

**Eigene Daten**: `office_notices` (Verweis auf Mandat und Version, Art, Zeitpunkt, Stand mit Person und Zeitpunkt; TTL 731
Tage nach dem Erledigen). Eine Meldung speichert keine Mandatsinhalte; nur „Mandat gelöscht“ und „Übergabe“ (049) nennen Mandatsnummern. Texte der
Rückfragen liegen verschlüsselt bei `mandate`.

**Pakete**:

- `internal`: `NoticeRecorder` (legt aus den Ereignissen Meldungen an), `NoticeStore`, `NoticeIndexes`, `Notice`, `NoticeKind`,
  `NoticeStatus`, `NoticeFilter`, `OfficeMembers` (angemeldetes Konto und seine Rolle), `OfficeNotices` (Liste, Öffnen, Erledigen,
  Rückfrage, Versicherungsschein), `NoticeViews` und `NoticeView` (ergänzen Namen, Summen und Änderungen beim Anzeigen).
- `internal.web`: `OfficeNoticeController` (`/api/office/notices/**`).

**Regeln**:

- Eine Meldung entsteht in der Transaktion ihrer Ursache; beide gibt es nur zusammen.
- Lesen dürfen „Geschäftsführer“ und „Schreibkraft“, ändern nur „Geschäftsführer“; `OfficeMembers` prüft das zusätzlich zur
  Filterkette.
- Nur ein Geschäftsführer macht eine Meldung durch Öffnen „gesehen“. Nach einer Antwort ist sie wieder „neu“ und lässt sich erst nach
  dem Lesen erledigen (`NOTICE_UNREAD`).
- Vor jeder Ausgabe steht das Sicherheitsereignis; ohne Protokoll keine Daten. Nur die Zahl für das Menü nennt kein Mandat und wird
  nicht protokolliert.
- `SignedCertificates` prüft keine Person: `OfficeNotices` prüft vorher Rolle und Grenze und ob das Blatt zur gemeldeten Version gehört.
- Unbekannte und falsch geformte Kennungen antworten gleich. Die Kennung des Mandats verlässt den Server nie.
- Die Meldung „Übergabe“ (049) steht für alle Mandate einer angenommenen Übergabe. Sie nennt Personen, Grund und Nummern; Rückfrage und
  Versicherungsschein gibt es zu ihr nicht (`OfficeTransferIT`).
- Ein nicht lesbares Mandat verdeckt die übrigen Zeilen der Liste nicht (`UNREADABLE`).

**Tests**: `OfficeNoticeCreationIT`, `OfficeNoticesIT`, `OfficeCertificateIT`, `OfficeRemovalIT`, `OfficeQueriesIT`,
`OfficeTransferIT`, `QueryKeyMaintenanceIT`, `OfficeNoticesLoadIT`, `OfficeModuleTest`; außerdem `RoleManagementIT`, `AuthorizationMatrixIT`,
`HttpSurfaceIT`, `RestoreIT`, `ReduceIT`, `DatabaseRoleIT`, `UsageLimiterIT`, `MarkerValueLeakIT`.
