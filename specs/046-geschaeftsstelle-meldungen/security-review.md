# Sicherheitsprüfung 046: Meldungen an die Geschäftsstelle

**Stand**: 2026-12-29, nach der Umsetzung (tasks.md T027). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-G1 bis T-G15),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-G1 | Konto ohne Rolle liest Meldungen, oder die Schreibkraft ändert sie | Filterkette: `GET` mit einer der Rollen, alles andere nur `OFFICE_MANAGER`; `OfficeMembers` prüft Rolle und Faktoren erneut | `AuthorizationMatrixIT`, `OfficeNoticesIT.roles`, `OfficeQueriesIT.roles` | erfüllt |
| T-G2 | Die Rolle öffnet mehr als gedacht | eigener Pfad; `ReportedVersion` hat feste Felder ohne Positionen; der Server gibt nur die erste Seite aus | `AuthorizationMatrixIT`, `OfficeNoticesIT.withoutDetails`, `OfficeCertificateIT.onlyTheCertificate` | erfüllt |
| T-G3 | Ein Administrator verschafft sich allein Mandatsinhalte | Rollen nicht in `SELF_GRANTABLE`, geprüft in der Transaktion | `RoleManagementIT` | erfüllt, Restrisiko R-36 |
| T-G4 | Übernommenes Konto zieht alle Versicherungsscheine ab | beide Faktoren, 600 Abrufe je 10 Minuten, jeder Abruf protokolliert, keine Sammelausgabe | `OfficeNoticesIT.limits`, `OfficeNoticesIT.recordsReads` | gemindert, Restrisiko R-36 |
| T-G5 | Version ohne Meldung oder umgekehrt | Ereignis und Meldung in derselben Transaktion | `OfficeNoticeCreationIT.noNoticeWithoutVersion`, `.noVersionWithoutNotice` | erfüllt |
| T-G6 | Meldung verrät Inhalte gelöschter oder eingeschränkter Mandate | keine Inhalte in der Meldung; Ersatz in der Transaktion der Löschung; `UNAVAILABLE` | `OfficeRemovalIT` | erfüllt |
| T-G7 | Kennung erraten | 128 Bit Zufall, gleiche 404, Kennung des Mandats nie ausgegeben | `OfficeNoticesIT.unknownNotice`, `MarkerValueLeakIT.officeMarkersNowhere` | erfüllt |
| T-G8 | Gleichzeitiges Erledigen überschreibt Person und Zeit | bedingte Änderung in der Transaktion | `OfficeNoticesIT.simultaneousCompletion` | erfüllt |
| T-G9 | Lesezugriff ohne Nachweis | Ereignis vor der Ausgabe | `OfficeNoticesIT.noDataWithoutReadEvent` | erfüllt |
| T-G10 | Mandatsinhalte in Logs, Adressen, Ereignissen oder Browser-Speicher | nur zufällige Kennungen, `no-store`, `toString` ohne Inhalt | `MarkerValueLeakIT.officeMarkersNowhere`, `us66` | erfüllt |
| T-G11 | Beschädigtes oder vertauschtes Dokument | Prüfsumme und Bindung wie 021 | `OfficeCertificateIT.damaged` | erfüllt |
| T-G12 | Andere Vertrauensperson liest oder beantwortet Rückfragen | Zuständigkeit im Datenbankfilter | `OfficeQueriesIT.foreign` | erfüllt |
| T-G13 | Text führt Code oder fälscht die Anzeige | React gibt Text als Text aus; Länge, Steuer- und Richtungszeichen geprüft | `OfficeQueriesIT.textRules`, `NoticeQueries.test.tsx` | erfüllt |
| T-G14 | Rückfragen überleben ihr Mandat | Datenschlüssel des Mandats, entfernt bei Löschung und Kürzung, neu verschlüsselt; `queryAskedAt` erzwingt den Konflikt | `OfficeQueriesIT.removedWithMandate`, `ReduceIT.removesQueries`, `QueryKeyMaintenanceIT` | erfüllt |
| T-G15 | Antwort geht beim Erledigen verloren | beides in Transaktionen auf derselben Meldung; `NOTICE_UNREAD` | `OfficeQueriesIT.simultaneousAnswer` | erfüllt |

## Weitere Punkte

- **Restrisiko R-36** steht in docs/risk-acceptance.md. Jochen hat es am 2026-12-29 mit Auflage akzeptiert.
- **R-26 und R-28** (Dateien anderer Personen öffnen): Mit den unterschriebenen Versicherungsscheinen (FR-026) öffnet die Geschäftsstelle
  erstmals Dateien, die eine andere Person hochgeladen hat. ADR 0031 und beide Risiken sind dafür neu bewertet: Prüfung beim Ablegen,
  Auslieferung als Anhang und Vorschau als bloßes Bild gelten unverändert; größer ist, was in der Sitzung der Geschäftsstelle auf dem
  Spiel steht. Jochen hat beide am 2026-12-29 mit Auflage akzeptiert.
- **Unterschriebene Versicherungsscheine** gibt nur die Meldung ihrer Version heraus; `OfficeNotices.signedCertificate` prüft das vor dem
  Lesen (`OfficeCertificateIT.signedCertificates`, `.signedImageAndRestricted`). Was die Vertrauensperson eingescannt hat, kann VERA
  nicht prüfen; scannt sie alle Seiten, sieht die Geschäftsstelle auch die Positionen.
- **Offene Meldungen enden nicht von selbst** (FR-019). Sie enthalten keine Mandatsinhalte.
- **Neue Rechte in der Datenbank**: `veraApp` auf `office_notices` und `mandate_queries`, `veraRetention` auf `mandate_queries`
  (`DatabaseRoleIT`). Der Löschlauf hat keine Rechte auf Meldungen.
- **Keine neuen Abhängigkeiten, Umgebungsvariablen oder ausgehenden Verbindungen.**
