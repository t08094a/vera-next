# Freigabeliste vor dem Produktivstart

**Feature**: 001-mandatsverwaltung · **Verantwortlich**: Geschäftsführer (Freigabe), Betrieb

Der Produktivbetrieb beginnt erst, wenn jeder Punkt erledigt und abgezeichnet ist. Automatische
Prüfungen ersetzen diese Punkte nicht; sie betreffen Plattform, Organisation und Unterschriften.

| Nr. | Punkt | Grundlage | Nachweis | Erledigt (Name, Datum) |
|-----|-------|-----------|----------|------------------------|
| P-01 | Ratenbegrenzung der Anmeldeversuche je Quelladresse durch die Plattform (z. B. WAF oder Gateway) eingerichtet und getestet | FR-047 | Konfiguration und Testprotokoll | |
| P-02 | Speicherverschlüsselung der Datenbank aktiv (Atlas immer; Eigenbetrieb nachweisen) | FR-030 | Bildschirmfoto bzw. Konfiguration | |
| P-03 | Technische Protokolle und Sicherheitsereignisse werden an ein getrenntes System übertragen; Prüfung mit Markerwerten ohne Mandatsdaten | FR-061, SC-008 | Konfiguration, Stichprobe | |
| P-04 | Erprobte Probe-Wiederherstellung einschließlich Schlüssel aus der Offline-Kopie, Datenverlust höchstens 24 h, Protokoll unterschrieben (manuelle Abnahme) | FR-041, SC-014 | docs/operations/backup-restore.md | |
| P-05 | Risikoakzeptanzen R-01 bis R-17 vom Geschäftsführer unterschrieben | FR-048 | docs/risk-acceptance.md | |
| P-06 | ASVS-Nachweis für 100 % der zutreffenden Anforderungen der Stufen 1 und 2 oder akzeptierte Abweichung | FR-048, SC-015 | specs/001-mandatsverwaltung/asvs-level2.md | |
| P-07 | Datenbankbenutzer `vera_app` und `vera_maintenance` mit X.509, ohne Passwort; Rollen nach deploy/mongodb/README.md | FR-058 | Atlas-Konfiguration | |
| P-08 | Schlüsselsatz aus dem Secret-Dienst, Offline-Kopie verwahrt, Zugriffe protokolliert, wenige benannte Personen | FR-040, R-04, R-10 | Betriebsbuch | |
| P-09 | TLS 1.2/1.3, HSTS, eigener Hostname je Instanz, `VERA_PUBLIC_ORIGIN` gesetzt | FR-030, ASVS 3.4.1, 3.5.4, 12.x | Prüfbericht (z. B. SSL Labs) | |
| P-10 | Übung des Wartungsverfahrens (Sitzungen beenden, Neuverschlüsselung) mit Testdaten | FR-046, FR-055, plan.md T18 | docs/operations/maintenance.md, Betriebsbuch | |
| P-11 | Fristen zur Behebung von Schwachstellen bestätigt; keine bekannten hohen oder kritischen Schwachstellen | FR-060, Constitution I | docs/operations/security-inventory.md, Prüfbericht der Abhängigkeiten | |
| P-12 | Vorabprüfung der Aufbewahrungsfristen durch Datenschutzbeauftragte oder Kanzlei bestätigt, einschließlich der Feldklassen aus 004 FR-002/FR-003 (Auslegung „gültig ab“, Lastschrift, Angaben zur Beendigung), der Frist von 2 Jahren für Sicherheitsereignisse und Lesezugriffe und der Lücke beim Löschverlangen nach Art. 17 DSGVO vor X+4 (004, Annahmen) | FR-029, 004 FR-002, FR-003, FR-013 | docs/data-retention.md | |
| P-13 | Folgefeatures bereit: Kontoverwaltung, Organisation, Export, Aufbewahrung und Löschung | spec.md (Assumptions), plan.md (Risiken) | Release-Notizen; Kontoverwaltung mit Feature 003 umgesetzt (`specs/003-kontoverwaltung`), Aufbewahrung und Löschung mit Feature 004 (`specs/004-aufbewahrung-loeschung`); Organisation und Export offen | |
| P-14 | Leistungstest mit 1.000 Mandaten je Vertrauensperson auf der Zielplattform wiederholt | SC-004 | `./gradlew -p backend performanceTest`, Messung im Browser | |
| P-15 | Quickstart mit allen Schritten 1 bis 19 auf der Zielumgebung durchlaufen | quickstart.md | Abnahmeprotokoll | |
| P-16 | Datenschutzhinweise der Kontoanlage vollständig nach FR-025: allgemeiner Text (Stand 05.2018, freigegeben 2026-12-01, übernommen) **und** Ergänzung zum Benutzerkonto in VERA (Entwurf `specs/002-kontofreigabe/drafts/datenschutzhinweise-vera-konto.entwurf.md`, offene Punkte geklärt, freigegeben) in `frontend/src/features/registration/privacyNotice.md`; für die Seite „Zugang zurücksetzen“ zusätzlich die Ergänzung zum Zurücksetzen (Quelladresse abgewiesener Versuche, Löschung nach 1 Monat; Entwurf `specs/003-kontoverwaltung/drafts/datenschutzhinweise-zuruecksetzen.entwurf.md`, offene Punkte geklärt) in `frontend/src/features/reset/privacyNoticeReset.md`, freigegeben; außerdem die Tabelle der Speicherdauer um die Fristen aus Feature 004 ergänzt (Mandate X+4/X+11, Einschränkung, Löschnachweise, Lesezugriffe; Entwurf `specs/004-aufbewahrung-loeschung/drafts/datenschutzhinweise-speicherdauer.entwurf.md`) (bis dahin Platzhalter, den `npm run check:privacy -- --production` ablehnt; die Seite zeigt ihn nicht) | 002 FR-025, 003 FR-021, 004 FR-021 | Freigaben des Geschäftsführers, Datei im Repository, `check:privacy -- --production` grün | |
| P-17 | Verfahren zur Protokollauswertung mit Meldefrist eingerichtet; Ereignis `INVITATION_ATTACK_REPORTABLE` (ab 10.000 Abweisungen je Stunde) ist als meldepflichtig aufgenommen | 001 Assumptions, 002 FR-022 | Verfahrensbeschreibung (laut Geschäftsführer eingerichtet 2026-12-01) | |
| P-18 | Ersteinrichtung der Produktivinstanz mit `setup-code` zeitnah nach der Bereitstellung durchgeführt; zweiter Administrator ernannt | 002 FR-026, FR-027, plan 002 Risiken | Betriebsbuch | |
| P-19 | Täglicher Zeitplaner der Plattform startet `RetentionApplication run` um 02:30 Europe/Berlin mit dem Benutzer `vera_retention` (X.509); Ausfall wird nach 36 Stunden gemeldet (`RETENTION_RUN_MISSED`) | 004 FR-005, FR-009, research R1, R13 | Konfiguration des Zeitplaners, Protokoll eines Laufs | |
| P-20 | Sicherungen werden mindestens und höchstens 35 Tage aufbewahrt (Backup-Policy der Plattform) | 004 FR-015, research R17 | Bildschirmfoto bzw. Konfiguration der Policy | |
