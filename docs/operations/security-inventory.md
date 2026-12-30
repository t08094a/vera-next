# Sicherheitsinventar nach FR-060

**Stand**: 2026-12-08 · **Feature**: 001-mandatsverwaltung, ergänzt um 002 bis 004 · **Verantwortlich**: Geschäftsführer
(Freigabe), Betrieb (Pflege)

Dieses Dokument erfüllt die Dokumentationspflichten aus FR-060 für den Stand dieses Features.
Es ist bei jeder Änderung an Daten, Schlüsseln, Protokollen, Rechten oder Schnittstellen
mitzupflegen (Constitution V).

## 1. Datenklassen mit Schutz- und Aufbewahrungsregeln

| Daten | Ort | Schutzbedarf | Schutz | Aufbewahrung |
|-------|-----|--------------|--------|--------------|
| Mandatsinhalt (Versicherungsnehmer, Kontakt, Adresse, Bankverbindung, Bemerkungen, Summen; seit 042 Wechsel mit Grund und den Angaben des bisherigen Versicherungsnehmers) | `mandates.content` | sehr hoch (personenbezogen, Bankdaten) | anwendungsseitig AES-256-GCM mit Schlüssel je Mandat (ADR 0005), Zugriff nur für Zuständige (FR-010 bis FR-015) | nicht pflichtige Angaben bis 1.1. X+4, übrige bis 1.1. X+11, dann durch den Löschlauf entfernt (004 FR-003, FR-006; docs/data-retention.md); Fehlanlage und Widerspruch: sofort unlesbar (FR-067) |
| Verwaltungsdaten der Mandate (Nummer, Zuständige, Status, Kündigung, Aushändigung, Tag der Überprüfung der Summen (040), Zeitpunkte) | `mandates` | mittel | Speicherverschlüsselung, Zugriffsprüfung | wie Mandat; nach Fehlanlage oder Widerspruch bis 1.1. des 4. Jahres nach der Löschung, danach nur Grabstein mit Nummer (004 FR-007, FR-012) |
| Werte des Änderungsprotokolls | `change_log.changes` | sehr hoch | wie Mandatsinhalt, mit dessen Datenschlüssel | solange das Mandat aufbewahrt wird (FR-035); Werte nicht pflichtiger Felder ab 1.1. X+4 entfernt, alle Einträge ab 1.1. X+11 (004 FR-004, FR-006) |
| Metadaten des Änderungsprotokolls (Vorgang, Benutzer, Zeitpunkt, Feldnamen, Widerspruchsdaten) | `change_log` | mittel | Speicherverschlüsselung; nur Einfügen und Lesen (R9) | wie Mandat |
| Sicherheitsereignisse | `security_events` | mittel | Speicherverschlüsselung; nur Einfügen und Lesen; ohne Passwörter, Codes, Feldinhalte | 731 Tage (TTL auf `occurredAt`, 004 FR-013); kürzere Fristen über `expiresAt` |
| Konten (Benutzerkennung, Passwort-Hash, Ersatzcode-Hashes, WebAuthn-Handle, letzte Anmeldung) | `accounts` | hoch | Argon2id bzw. SHA-256 mit Salz; Speicherverschlüsselung | bis zur Kontolöschung (Feature Aufbewahrung und Löschung; 003 löscht keine Konten) |
| Passkeys (öffentlicher Schlüssel, Zähler, Name) | `passkeys` | mittel | nur öffentliche Schlüssel | bis zum Entfernen durch die Vertrauensperson |
| Sitzungen (Berechtigungen, Anmeldeschritt, Gerät, Browserkennung, Quelladresse) | `sessions` | hoch | 256-Bit-ID, Cookie `__Host-VERA_SESSION` (HttpOnly, Secure, SameSite=Strict), nur freigegebene Typen (ADR 0004) | 15 Minuten Inaktivität (TTL), höchstens 8 Stunden nach der Anmeldung (`SessionPolicyFilter`) |
| Bekannte Geräte (Hash des Gerätetokens) | `known_devices` | mittel | SHA-256 eines 256-Bit-Tokens | 180 Tage nach letzter Anmeldung (TTL), höchstens 10 je Konto |
| Wartezeiten, Mengenzähler | `login_throttles`, `usage_limits` | niedrig | keine Inhalte | TTL (24 Stunden bzw. Zeitfenster plus 1 Tag) |
| Schlüsselsatz der Organisation | Secret-Dienst (`VERA_ENCRYPTION_KEYSET`) | sehr hoch | getrennt von den Daten, getrennt gesichert | solange Daten mit seinen Schlüsseln existieren |
| Einladungs- und Einrichtungscodes (002) | `invitations` | hoch (schafft Zugang) | nur HMAC-SHA-256 mit `VERA_INVITATION_KEY`, nie der Wert; einmalig, 7 Tage bzw. 24 Stunden | beendete Codes ohne Vermerk 2 Jahre (TTL `retainUntil`) |
| Vermerk des Administrators (002) | `invitations.note` | mittel (oft ein Name) | nur für Administratoren sichtbar, nie in Ereignissen | bis zur Entscheidung, zum Widerruf oder Ablauf |
| Vorläufige Konten der Kontoanlage (002) | `accounts` (`REGISTERING`), `passkeys.pendingUntil` | hoch | keine Anmeldung möglich | 15 Minuten Inaktivität, höchstens 60 Minuten (TTL) |
| Reste abgelehnter Konten (002) | `accounts` (`REJECTED`) | niedrig | Zugangsdaten sofort entfernt | Angaben 1 Monat, danach nur gesperrte Benutzerkennung |
| Zähler der Code-Eingabe (002) | `login_throttles` (Schlüssel `invitation`), `invitation_attempts` | niedrig | keine Inhalte | 24 Stunden nach dem letzten Versuch (TTL) |
| Ereignisse anonymer Versuche der Kontoanlage (002) | `security_events` mit `expiresAt` | mittel (Quelladresse) | ohne Code, Passwort, Vermerk, Kennung | 1 Monat (TTL) |
| Schlüssel der Einladungscodes (002) | Secret-Dienst (`VERA_INVITATION_KEY`) | hoch | getrennt von der Datenbank; ohne ihn kein Start | solange Codes offen sind; Verlust macht offene Codes unbrauchbar, nicht die Daten |
| Schlüssel der Prüfcodes (047) | Secret-Dienst (`VERA_CHECK_CODE_KEY`, `VERA_CHECK_CODE_PREVIOUS_KEYS`) | hoch (wer ihn kennt, fälscht Versicherungsscheine) | getrennt von der Datenbank; ohne ihn kein Start; nie in Log oder Fehler | solange Ausdrucke geprüft werden; Verlust macht gedruckte QR-Codes unprüfbar, nicht die Daten |
| Geheimnis der alten Prüfcodes (047) | Secret-Dienst (`VERA_LEGACY_CHECK_SECRET`) | mittel (Verfahren ist ohnehin schwach, R-37) | nie im Repository, Log oder Fehler | bis keine alten Versicherungsscheine mehr vorgelegt werden |
| Vermerk zur Sperre (003) | `accounts.lock.note` | mittel (Grund, ohne Mandats- oder Gesundheitsangaben) | Zeichenliste, höchstens 200 Zeichen; nur Administratoren in der Kontenübersicht; nie in Ereignissen, nie für die Person | bis zum Entsperren, dann gelöscht samt handelndem Administrator (FR-005) |
| Letzter Sperrzeitraum, letzte Neueinrichtung, offener Hinweis (003) | `accounts.lastLock`, `accounts.lastResetAt`, `accounts.unlockNoticePending` | niedrig | ohne Vermerk und Administrator; nur für die Person selbst | jeweils bis zum nächsten Sperren/Entsperren bzw. Zurücksetzen; Hinweis bis zur Quittung (FR-017) |
| Rücksetzcodes (003) | `invitations` (Art `RESET`), Zähler `open_resets` | hoch (schafft Zugang) | nur HMAC-SHA-256 mit `VERA_INVITATION_KEY`, nie der Wert; 24 Stunden; ein neuer ersetzt den offenen; höchstens 20 offen | beendete Codes ohne Wert 2 Jahre (TTL `retainUntil`, FR-017) |
| Vorläufige Angaben der Neueinrichtung (003) | `accounts.reset` (Argon2id-Hash des neuen Passworts, Ersatzcode-Hashes, Frist), `passkeys.pendingUntil` | hoch | gelten nie für eine Anmeldung; ersetzen die alten Faktoren erst beim Abschluss | höchstens 60 Minuten, 15 Minuten ohne Eingabe; entfernt bei Abbruch, Sperre, Widerruf, neuem Code oder durch den Ablaufjob |
| Ereignisse abgewiesener Rücksetzcodes (003) | `security_events` mit `expiresAt` | mittel (Quelladresse) | ohne Code, eingegebene Kennung | 1 Monat (TTL, FR-017) |
| Löschsperren (004) | `deletion_holds` (Umfang, Mandatsnummer, Art des Grundes, Vermerk, Administratoren, Zeitpunkte) | mittel (Vermerk) | Vermerk mit Zeichenliste, höchstens 200 Zeichen, nur in der Liste der Administratoren; nie in Ereignissen, Logs, `status` (SC-004, `HoldNoteLeakIT`) | bis die Aufhebung wirksam ist (7 Tage nach dem Antrag und eigener Beobachtung des Laufs) |
| Freigaben von Löschläufen (004) | `retention_approvals` (Zahlen, Mandats-IDs, Administrator) | mittel | Mandats-IDs nie ausgegeben, nur Zahlen | 400 Tage |
| Laufberichte, Beobachtungen, Zustand (004) | `retention_runs`, `retention_observations`, `retention_state` | niedrig | nur Zahlen, Zeitpunkte, Konstanten; `retention_observations` nur für den Löschlauf | Laufberichte 400 Tage; übrige solange nötig |
| Löschnachweise (004) | `deletion_records` (Mandatsnummer, Art, Regel, Zeitpunkt) | niedrig | ohne Vertrauensperson und Inhalte; keine Schnittstelle in der Webanwendung | bis 1.1. des 4. Jahres nach der Löschung, außer bei Löschsperre (FR-008) |
| Grabstein gelöschter Mandate (004) | `mandates` mit `erased` | niedrig | nur ID, Nummer, Status, Version, zufällige Anlage-ID | dauerhaft (hält die Nummer belegt, FR-007) |
| Exportdatei (005) | Exportverzeichnis `vera.export.directory` (`<UUID>.zip`, während der Erzeugung `.part` und verschlüsselte Zwischendatei `.history`) | sehr hoch (alle pflichtigen bzw. beim Vollexport alle Mandatsdaten) | ZIP mit AES-256 (WinZip-AES), Passwort nur einmal angezeigt; Verzeichnis außerhalb jeder Sicherung (`tmpfs`/`emptyDir`); Pfad nur aus der UUID; Download nur für die auslösende Person (`ExportAccessIT`) | höchstens 24 Stunden nach Fertigstellung, beim Neustart gelöscht (005 FR-013, FR-015) |
| Aufträge des Exports (005) | `exports` (Art, Umfang, auslösende Person, Status, Zeitpunkte, Kontrollsummen, Prüfwert, Ausnahmeklasse) | mittel | keine Inhalte, kein Passwort (`ExportMarkerLeakIT`); `veraApp` ohne Entfernen | Ablauf plus 24 Stunden (TTL `removeAt`) |
| Passwort der Exportdatei (005) | nur Antwort von `POST /api/exports` und Zustand der Seite | sehr hoch | 24 Zeichen aus 32 (≈ 120 Bit), `SecureRandom`; nie gespeichert, protokolliert oder in URL/Speicher des Browsers | – |
| Angaben der Organisation (006) | `organisation` (ein Dokument: Name, Kurzname, Kontakt für Fragen zum Zugang mit Bezeichnung, E-Mail, Telefon; Version, Anlage und letzte Änderung mit Administrator) | niedrig bis mittel (Kontakt kann eine Person nennen) | öffentlich über `GET /api/organisation` nur Name, Kurzname, Kontakt (`OrganisationIT`); Positivliste ohne `<` `>` und Steuerzeichen, Ausgabe nur als Text; `veraApp` ohne Entfernen | solange die Instanz besteht |
| Bestätigte Prüfungen der Organisation (006, R-19) | `organisation_reviews` (Konto-ID, zuletzt bestätigte Version, Zeitpunkt) | niedrig | nur für den Hinweis an Administratoren; `veraApp` ohne Entfernen | solange die Instanz besteht |
| Hinweise zum Bankleitzahlenverzeichnis (007, R-20) | `bank_directory_notices` (öffentliche Bankangaben, Grund), `bank_directory_reviews` (Konto-ID, Zeitpunkt) | niedrig | nur Administratoren mit beiden Faktoren (`/api/admin/bank-directory/notices`); Anzeige nur als Text; `veraApp` ohne Entfernen | Hinweise 100 Tage (TTL), Bestätigungen solange die Instanz besteht |
| Logos der Organisation (022) | `organisation` (`logo_program`, `logo_certificate`: Typ, Inhalt, Abmessungen, Größe, SHA-256, Version, letzte Änderung; `logo_settings`: Höchstgröße) | niedrig (Vereinszeichen, keine personenbezogenen Daten) | Prüfung am Inhalt, PNG neu geschrieben, SVG nur nach Positivliste ohne Text, Skripte, externe Verweise (ADR 0022); Programm-Logo öffentlich nur als Bild mit `nosniff` und CSP `sandbox`; Logo des Versicherungsscheins nur für Administratoren; Inhalt nie in Logs, Ereignissen oder Verlauf (`LogoIT`) | bis zum Ersetzen oder Entfernen; frühere Logos werden nicht aufbewahrt |
| Angaben der Vertrauensperson (023): Name, Telefon, Mobil, E-Mail, Anschrift, Bankverbindung | `trusted_person_details.content` (eigener Datenschlüssel je Konto), Verlauf in `change_log` | hoch (personenbezogen; Bankverbindung als Zahlungsziel) | Tink AES-256-GCM wie Mandate; nur die Person selbst liest und ändert, Administratoren sehen nur Name und Telefon; Änderung der Bankverbindung nur mit erneuter Anmeldung und Sicherheitsereignis ohne IBAN; IBAN im Verlauf gekürzt; keine Werte in Logs (`TrustedPersonDetailsIT`, `StoredDataEncryptionIT`) | solange das Konto besteht; das Löschen von Konten muss sie mitlöschen |
| Druck- und PDF-Profile (036): Namen, Abfolgen, Favoriten | `trusted_person_output_profiles` | niedrig (Einstellungen; das Formular bittet, keine Namen von Mitgliedern einzutragen) | nur die Person selbst liest und ändert, keine Konto-ID in Adressen (`OutputProfilesIT`, `AuthorizationMatrixIT`); Positivliste für Kennungen, Dokumente und Zeichen; unverschlüsselt, weil ohne Mandatsdaten (ADR 0033); `veraApp` ohne Entfernen | solange das Konto besteht; das Löschen von Konten muss sie mitlöschen |
| Dateien und Pakete des Altsystems (024): Mitgliederdaten im Klartext nach dem Entschlüsseln | nur Arbeitsspeicher während der Anfrage; die übernommenen Mandate wie alle Mandate | sehr hoch | nie auf Platte (Multipart unter der Schwelle im Speicher, kein temporäres Verzeichnis, eigener SQLite-Leser), Klartext nach der Abbildung überschrieben; keine Inhalte oder Dateinamen in Log, Ereignis oder Fehler (`LegacyImportIT`, `MarkerValueLeakIT`); Import nur mit Schalter und Schlüssel | keine Aufbewahrung |
| Entwürfe der Mandatsformulare (025): rohe Eingaben (Stammdaten, Bankverbindung, Positionen, Gebäude, Gruppen) | `mandate_drafts.values` und `.label` (eigener Datenschlüssel je Entwurf, Kontext Sammlung und ID) | sehr hoch (wie Mandate, auch halbe IBAN) | Tink AES-256-GCM wie Mandate; nur das anlegende Konto, fremd = nicht vorhanden (`DraftAccessIT`); Positivliste, keine Werte in Logs, Ereignissen, Fehlern oder Adressen (`MarkerValueLeakIT`); nichts auf dem Endgerät | kein Löschen nach Frist; gelöscht mit dem Mandat (Reduzieren, Einschränken, Löschen, Fehlanlage, Widerspruch) oder durch das Konto (025 FR-009, FR-011) |
| Kündigungs- und Rücknahmeschreiben (030): eingescannte PDFs und Bilder | `mandate_letters.content` (Datenschlüssel des Mandats, Kontext Sammlung und ID); Verweis in `mandates` mit Format, Größe, Zeitpunkt | sehr hoch (Name, Anschrift, Unterschrift, freier Text) | Tink AES-256-GCM wie Mandate; nur die zuständige Vertrauensperson, fremd = nicht vorhanden (`ForeignMandateAccessIT`); Prüfung am Inhalt (`PdfLetterCheckTest`), Ausgabe nur als Download mit `nosniff` und `no-store`; Dateiname nie gespeichert, keine Inhalte in Logs, Ereignissen oder Fehlern (`MarkerValueLeakIT`); kein Virenscanner (R-25) | mit dem Mandat: X+11, Fehlanlage, Widerspruch (`LetterRetentionIT`); vorher durch die Vertrauensperson nach 030 FR-013, FR-014 |
| Unterschriebene Dokumente (044): eingescannte PDFs und Bilder, bei „Sonstiges“ eine Bezeichnung | `signed_documents.content` und `.label` (Datenschlüssel des Mandats, Kontext Feld und ID); Art, Version, Format, Größe und Zeitpunkt unverschlüsselt | sehr hoch (Name, Anschrift, IBAN, Unterschrift) | Tink AES-256-GCM wie Mandate; nur die zuständige Vertrauensperson, fremd = nicht vorhanden (`ForeignMandateAccessIT`); Prüfung am Inhalt (`UploadedFileCheckTest`); Auslieferung nur als Download mit Eintrag im Zugriffsprotokoll (`SignedDocumentsIT`); Bezeichnung und Dateiname nie in Logs, Ereignissen oder Adressen (`MarkerValueLeakIT`) | Versicherungsschein und SEPA-Lastschriftmandat bis 1.1. X+11, übrige bis 1.1. X+4 (`SignedDocumentRetentionIT`); sofort bei Fehlanlage, Widerspruch und Entfernen |
| Änderungsverlauf der Organisation (006) | `organisation_history` (alte und neue Werte, Administrator, Zeitpunkt) | niedrig bis mittel | nur für Administratoren; `veraApp` nur anhängen; Werte nie in Sicherheitsereignissen oder Logs (`OrganisationIT`) | 731 Tage (TTL `expiresAt`, 006 FR-016) |
| Zulassungsnummer des Versicherers (043) | `organisation/licence`, Verlauf in `organisation_history` | niedrig (steht auf jedem Informationsblatt) | Pflege nur Administratoren mit erneuter Anmeldung, Positivliste der Zeichen (`LicenceNumberIT`, `AuthorizationMatrixIT`); nie in Ereignissen oder Logs | solange die Instanz besteht, Verlauf 731 Tage |
| Vorlagen für Versicherungspositionen (037) | `position_templates` (Summe, Gruppe, Titel, Art, Eigenschaften), `position_template_history` (alte und neue Werte, Administrator, Zeitpunkt) | niedrig (keine Mandatsdaten; Titel für alle Vertrauenspersonen sichtbar) | Pflege nur Administratoren mit beiden Faktoren, Rolle im Dienst erneut geprüft, 500 Änderungen je Tag (`TemplateAdministrationIT`, `AuthorizationMatrixIT`); `veraApp` ohne Entfernen (`DatabaseRoleIT`); Titel nie in Ereignissen oder Logs | Vorlagen solange die Instanz besteht, Verlauf 731 Tage (TTL) |
| Texte der Anlagen zum Antrag (041, 043) | `annex_texts` (Art, Nummer, Text oder 14 Felder des Informationsblatts, Zeitpunkt) | niedrig (gehen an alle Mitglieder), Unversehrtheit mittel (Nachweis der Fassung) | Pflege nur Administratoren mit beiden Faktoren und erneuter Anmeldung, 50 Veröffentlichungen je Tag (`AnnexTextsIT`, `AuthorizationMatrixIT`); `veraApp` nur lesen und einfügen (`DatabaseRoleIT`); nur druckbare Zeichen, keine aktiven Inhalte (`AnnexTextValidationTest`, `AnnexDocumentTest`, `ProductSheetValidationTest`, `SheetDocumentTest`); Text nie in Ereignissen oder Logs | solange die Instanz besteht |
| Meldungen an die Geschäftsstelle (046) | `office_notices` (Verweis auf Mandat und Version, Art, Zeitpunkt, Stand mit Konto; bei gelöschten Mandaten die Nummer) | mittel | ohne Mandatsinhalte, deshalb unverschlüsselt (`OfficeNoticeCreationIT.noContents`); nur die Rollen der Geschäftsstelle, Kennung des Mandats nie in Antworten (`OfficeNoticesIT`) | 731 Tage nach dem Erledigen (TTL `expiresAt`, 046 FR-019) |
| Rückfragen und Antworten (046) | `mandate_queries.question` und `.answer` (Datenschlüssel des Mandats, Kontext Sammlung, ID und Feld) | sehr hoch (freier Text zu einem Mitglied) | Tink AES-256-GCM wie Mandate; nur Geschäftsstelle und zuständige Vertrauensperson, fremd = nicht vorhanden (`OfficeQueriesIT`); nur als Text ausgegeben | mit der Meldung, längstens bis zur Kürzung des Mandats (046 FR-024) |
| Angaben und Seite „Versicherungsschein“ für die Geschäftsstelle (046): Name, Anschrift, IBAN, Summen | nur Arbeitsspeicher während der Anfrage | sehr hoch | feste Felder, Seite vom Server abgetrennt (`OfficeCertificateIT`); `no-store`, Lesezugriff vor der Ausgabe, 600 Abrufe je 10 Minuten | keine Aufbewahrung |
| Vorschläge für Vorlagen (048) | `position_template_proposals` (Titel, Summe, Gruppe, Art, Eigenschaften, Personen, Begründung, Kennung von Mandat und Position) | mittel (Titel frei eingetragen, R-38) | ohne Betrag und Bemerkungen, unverschlüsselt wie der Katalog; eigene sieht die Vertrauensperson, alle nur Geschäftsführer und Administratoren (`PositionProposalsIT`, `AuthorizationMatrixIT`); Kennungen nie in Antworten; 50 je Tag | 731 Tage nach Entscheidung oder Vorschlag (TTL), zurückgezogene sofort (048 FR-026) |
| Zuordnungen von Positionen (048) | `position_assignments` (Kennungen von Position, Mandat und Vorlage) | niedrig | keine Mandatsinhalte; kein Schreibweg ins Mandat (`OtherPositionsIT.mandatesUnchanged`) | bis zur Kürzung oder Löschung des Mandats (`AssignmentCleanupIT`) |
| Auswertung freier Positionen (048): Titel, Häufigkeit, Beträge | nur Arbeitsspeicher während der Anfrage | hoch (Titel und Beträge aller Mandate, R-38) | feste Felder ohne Bezug zum Mandat (`OtherPositionsIT.withoutReferences`), nur Geschäftsführer und Administratoren, `no-store`, Ereignis vor der Ausgabe, 60 je 10 Minuten | keine Aufbewahrung |
| Übergaben von Mandaten (049) | `mandate_transfers` (Konten der Beteiligten, Grund, Stand, Kennung und Nummer der Mandate) | mittel | ohne Mandatsinhalte, deshalb unverschlüsselt (`MarkerValueLeakIT.transferMarkersNowhere`); nur die Beteiligten, bei gesperrtem Konto Geschäftsführer und Administrator (`TransferIT`, `AbsenceTransferIT`); `veraApp` ohne Entfernen (`DatabaseRoleIT`) | 731 Tage nach dem Ende (TTL `expiresAt`, 049 FR-023) |
| Fragen an die Geschäftsstelle (050) | `office_questions.subject` und `.entries.text` (Datenschlüssel der Frage, Kontext Sammlung, Feld, Kennung und Stelle) | sehr hoch (freier Text, möglich mit Angaben zu einem Mitglied, R-40) | Tink AES-256-GCM wie Mandate; nur fragende Person und Geschäftsstelle, fremd = nicht vorhanden (`QuestionIT.hidesForeignQuestions`, `OfficeQuestionIT.checksRoles`); nur als Text ausgegeben; nirgends im Klartext (`MarkerValueLeakIT.questionMarkersNowhere`) | 731 Tage nach dem letzten Beitrag oder Abschluss (TTL `expiresAt`, 050 FR-019) |
| Ausgegebene Anlagen (041): Name, Anschrift, Mandatsnummer, beim SEPA-Lastschriftmandat Konto | nur Arbeitsspeicher während der Anfrage | sehr hoch (IBAN) | nur die zuständige Vertrauensperson, fremd = nicht vorhanden (`VersionAnnexesIT`, `ForeignMandateAccessIT`); `no-store`, ein Lesezugriff je Ausgabe | keine Aufbewahrung |
| Messwerte (035) | Arbeitsspeicher von VERA, Prometheus | niedrig | nur Zahlen und feste Bezeichnungen nach Positivliste, nie Benutzer, Adressen, Mandate oder Eingaben (`MetricsEndpointIT`); eigener Anschluss mit Token, ohne Einstellung aus | Prometheus 90 Tage |
| Technisches Log in Loki (035, nur lokaler Aufbau) | Volume `loki-data` | niedrig | Inhalt wie „Technisches Log“ unten; kein Anschluss nach außen, Lesen nur über Grafana mit Kennwort | 90 Tage |
| Token der Messwerte (035) | Secret-Dienst (`VERA_MONITORING_TOKEN`) | mittel (öffnet nur Messwerte) | mindestens 32 Zeichen, nie in Log oder Fehlertext; ohne Token kein Start mit eingeschaltetem Anschluss | bis zum Wechsel (docs/operations/monitoring.md) |
| Token für Splunk (035) | Umgebung der Plattform (`SPLUNK_HEC_TOKEN`), nicht in VERA | mittel (schreibt nur in den Index `vera`) | Übertragung nur mit TLS und geprüftem Zertifikat | bis zum Wechsel |
| Sicherungen der Datenbank (004) | Sicherungsdienst | sehr hoch | wie Datenbank; Mandatsinhalte anwendungsseitig verschlüsselt | mindestens und höchstens 35 Tage (FR-015, backup-restore.md) |

## 2. Schlüsselverwaltung und Kryptoinventar

| Zweck | Verfahren | Schlüssel bzw. Parameter | Ort |
|-------|-----------|--------------------------|-----|
| Mandatsinhalt, Protokollwerte | Tink AEAD AES-256-GCM, Zusatzdaten Datentyp und Dokument-ID | Datenschlüssel je Mandat, mit Schlüsselsatz der Organisation verschlüsselt | `protection` (ADR 0005) |
| Wechsel des Organisationsschlüssels | neuer Primärschlüssel im Tink-Schlüsselsatz; alte nur zum Lesen | – | Betrieb |
| Kompromittierter Schlüssel | Neuverschlüsselung mit neuen Datenschlüsseln, Gleichheitsprüfung, Ereignis `KEY_MAINTENANCE_PERFORMED` | – | `MaintenanceApplication reencrypt` (docs/operations/maintenance.md) |
| Passwörter | Argon2id, 19 MiB, 2 Durchläufe, Parallelität 1, Salz je Passwort | – | `identity` (R4) |
| Ersatzcodes | 128 Bit Zufall, Base32; SHA-256 mit Salz je Konto | – | `identity` |
| Gerätetoken | 256 Bit Zufall; SHA-256 gespeichert | – | `identity` |
| Sitzungs-ID | 256 Bit Zufall | – | Spring Session |
| CSRF-Token | 128 Bit Zufall, Cookie `__Host-XSRF-TOKEN` | – | `identity` |
| Mandats-ID | 128 Bit Zufall, Base64url | – | `mandate` |
| Referenz in der Sitzungsübersicht | SHA-256 über Präfix und Sitzungs-ID, 128 Bit | – | `identity` |
| Passkeys | WebAuthn, Benutzerprüfung verlangt; Signaturverfahren des Authentifikators | öffentliche Schlüssel | `identity` (webauthn4j über Spring Security) |
| Exportdatei (005) | ZIP nach WinZip-AES, AES-256 (AE-2), Deflate; zip4j | Passwort 24 Zeichen aus `23456789ABCDEFGHJKLMNPQRSTUVWXYZ`, `SecureRandom` | `export` (005 research R4) |
| Zwischendatei des Verlaufs (005) | AES-256-CTR mit Schlüssel und Zähler nur im Speicher; nach dem Export gelöscht | – | `export` (`ExportWriter`) |
| Prüfwert der Exportdatei (005) | SHA-256 über die ZIP-Datei, in `EXPORT_CREATED` und in der Statusantwort | – | `export` (005 FR-011) |
| Prüfung kompromittierter Passwörter | k-Anonymität: SHA-1-Präfix (5 Zeichen) an Pwned Passwords, mit Auffüllung | – | `identity` (Auslegung zu ASVS 11.4.1) |
| Transport | TLS 1.2/1.3 vor der Anwendung; TLS zur Datenbank Pflicht | Zertifikate der Plattform | Betrieb, `StartupSafetyChecks` |
| Einladungs- und Einrichtungscodes (002) | 12 Zeichen aus 31 (≈ 59 Bit), `SecureRandom`; gespeichert HMAC-SHA-256 | `VERA_INVITATION_KEY`, mindestens 256 Bit | `identity` (002 research R5) |
| Browserkennung der Code-Eingabe (002) | 128 Bit Zufall, Cookie `__Host-VERA_REG` (HttpOnly, Secure, SameSite=Strict, 24 h); SHA-256 als Zählweg | – | `identity` (002 research R6) |
| Benutzerkennung der Kontoanlage (002) | `vp-` und 8 Zeichen aus 32 (≈ 40 Bit), `SecureRandom` | – | `identity` (002 research R11) |
| Rücksetzcodes (003) | wie Einladungscodes: 12 Zeichen aus 31 (≈ 59 Bit), `SecureRandom`; gespeichert HMAC-SHA-256; Eingabe ohne Groß-/Kleinschreibung und Bindestriche | `VERA_INVITATION_KEY` | `identity` (003 research R4) |
| Vorläufiges Passwort der Neueinrichtung (003) | Argon2id wie `passwordHash` | – | `identity` |
| Dateien des Altsystems (024) | AES-128 im OFB-Modus je Seite, Seitennummer als IV (Format des Altsystems, nur gelesen); Prüfung des SQLite-Kopfs | `VERA_LEGACY_IMPORT_KEY`, genau 16 Zeichen, Betriebsgeheimnis; nie im Repository, Log oder Fehler; nach der Umstellung entfernen | `mandate.internal.legacy` (024 research R1) |
| Bezeichnung der Dateien einer Übernahme (024) | SHA-256 der verschlüsselten Datei | – | `mandate.internal.legacy` |
| Entwürfe der Mandatsformulare (025) | Tink AES-256-GCM, eigener Datenschlüssel je Entwurf, mit dem Schlüssel der Organisation verschlüsselt; Kontext `mandate_drafts` und Entwurfs-ID | Schlüssel der Organisation; `reencrypt` verschlüsselt auch Entwürfe neu | `mandate.internal.draft` (025 research R2) |
| Kündigungs- und Rücknahmeschreiben (030) | Tink AES-256-GCM mit dem Datenschlüssel des Mandats; Kontext `mandate_letters` und Kennung der Datei | Schlüssel des Mandats; `reencrypt` verschlüsselt auch Schreiben neu (`LetterKeyMaintenanceIT`) | `mandate.internal` (030 research R1) |
| Unterschriebene Dokumente und ihre Bezeichnung (044) | Tink AES-256-GCM mit dem Datenschlüssel des Mandats; Kontext `signed_documents.content` oder `signed_documents.label` und Kennung | Schlüssel des Mandats; `reencrypt` verschlüsselt beides neu (`SignedDocumentKeyMaintenanceIT`) | `mandate.internal` (044 research R1) |
| Rückfragen und Antworten (046) | Tink AES-256-GCM mit dem Datenschlüssel des Mandats; Kontext `mandate_queries`, Kennung und Feld | Schlüssel des Mandats; `reencrypt` verschlüsselt auch Rückfragen neu (`QueryKeyMaintenanceIT`) | `mandate.internal` (046 research R10) |
| Fragen an die Geschäftsstelle (050) | Tink AES-256-GCM mit einem Datenschlüssel je Frage; Kontext `office_questions`, Feld, Kennung und Stelle im Verlauf | verpackt mit dem Schlüssel der Organisation; `reencrypt` verschlüsselt auch Fragen neu (`QuestionKeyMaintenanceIT`) | `question.internal` (050 research R2) |
| Kennung einer Meldung oder Rückfrage (046), einer Übergabe (049) und einer Frage (050) | 128 Bit Zufall, `SecureRandom` | – | `office`, `mandate.internal`, `shared.RandomIds` |
| QR-Prüfcode des Versicherungsscheins (047) | HMAC-SHA-256 über Zweck, Mandatsnummer, Version, Gesamtsumme, Anzahl der Positionen, „gültig ab“ und Abschluss, gekürzt auf 128 Bit; Vergleich in gleichbleibender Zeit; nicht gespeichert | `VERA_CHECK_CODE_KEY`, mindestens 256 Bit; frühere Schlüssel prüfen nur | `mandate.internal` (047 research R1, R4) |
| Prüfcode des Altsystems (047) | PBKDF2 mit HMAC-SHA-512, 80 Bit, Durchläufe = Anzahl der Positionen (Verfahren des Altsystems, nur geprüft, nie gebildet) | `VERA_LEGACY_CHECK_SECRET` als Salz | `office` (047 research R9, Risiko R-37) |
| Kennung eines Vorschlags (048) | 128 Bit Zufall, `SecureRandom` | – | `catalog` |
| Token der Messwerte (035) | Vergleich der SHA-256-Werte in gleicher Zeit | `VERA_MONITORING_TOKEN`, mindestens 32 Zeichen | `monitoring` (035 research R3) |
| Zufall | `SecureRandom` | – | alle Module |

## 3. Protokollinventar

| Protokoll | Inhalt | Nie enthalten | Ziel |
|-----------|--------|---------------|------|
| Änderungsprotokoll `change_log` | Anlage, Änderung, Kündigung, Ausschluss, Rücknahme, Archivierung, Löschung, Widerspruch mit Benutzer (oder „System“), Zeitpunkt, Feldnamen, verschlüsselte alte und neue Werte | Klartextwerte | Datenbank (geschützter Fachdatenbestand, FR-036) |
| Sicherheitsereignisse `security_events` | Typen aus data-model.md (Anmeldung, Faktoren, Wartezeiten, Änderungen am Zugang, Sitzungen, verweigerte Zugriffe, abgewiesene Eingaben, Mengengrenzen, Lesezugriffe, Wartung) mit Zeitpunkt in UTC, Benutzer, Quelladresse, Korrelations-ID, Mandats-IDs | Passwörter, Codes, Feldinhalte, eingegebene Kennungen | Datenbank; im Produktivbetrieb zusätzlich getrenntes System (FR-061) |
| Änderungsverlauf der Organisation `organisation_history` (006) | Anlage und Änderung mit Feld, altem und neuem Wert, Administrator, Zeitpunkt | Passwörter, Codes | Datenbank, 731 Tage |
| Verlauf der Positionsvorlagen `position_template_history` (037, 048) | Anlegen, Ändern, Zurückziehen, Wiederaufnehmen und Übernahme der Liste mit altem und neuem Wert, entscheidende Person, Zeitpunkt; Entscheidungen über Vorschläge und Zuordnungen mit Vorlage und Anzahl | Mandatsdaten | Datenbank, 731 Tage |
| Technisches Log | Ereignisnamen, Ausnahmeklasse, Korrelations-ID, Zähler; Mandats-ID nur bei einem technischen Fehler an diesem Mandat | Anfrage- und Antwortinhalte, Mandatsdaten (`MarkerValueLeakIT`); Konto-ID, Quelladresse, Sitzungs-ID (035 FR-017, `StructuredLogIT`) | Standardausgabe; im Produktivbetrieb getrenntes System (FR-061), Vorlage für Splunk mit 90 Tagen (docs/operations/monitoring.md) |

## 4. Berechtigungsregeln

- Messwerte (035): `/actuator/prometheus` nur am eigenen Anschluss und nur mit `VERA_MONITORING_TOKEN`; keine Sitzung und keine Rolle
  öffnet sie, der Anschluss der Anwendung kennt sie nicht (`MetricsEndpointIT`, `MonitoringDisabledIT`, `HttpSurfaceIT`).
- Jede `/api/**`-Anfrage außer Anmeldung verlangt beide Faktoren und die Rolle
  `TRUSTED_PERSON`; Seiten und Endpunkte je Anmeldeschritt nach contracts/modules.md; alles
  nicht ausdrücklich Erlaubte wird verweigert (`AuthorizationMatrixIT`).
- Jede Mandatsoperation prüft Rolle und Faktoren zusätzlich im Service und arbeitet nur auf
  Mandaten der angemeldeten Person; fremde Mandate wirken wie nicht vorhanden
  (`ForeignMandateAccessIT`).
- Änderungen an Passwort, Passkeys und Ersatzcodes verlangen eine erneute Anmeldung mit beiden
  Faktoren (5 Minuten), das Beenden von Sitzungen das erneute Passwort (5 Minuten).
- Administratoren verwalten Codes, Freigaben, Rollen und Konten (002, 003), sehen aber weder
  Mandatsinhalte noch Faktoren, solange ihnen niemand eine Rolle der Geschäftsstelle gibt (FR-015; 046 FR-004; 002 FR-020; 003 FR-003; `AccountOverviewIT`,
  `ModuleStructureTest`).
- Sperren, Entsperren und Rücksetzcodes (003) verlangen die erneute Anmeldung (5 Minuten), nie
  für das eigene Konto; immer bleibt ein handlungsfähiger Administrator (FR-001, FR-008).
  Gesperrte und auf ein Zurücksetzen wartende Konten werden erst nach beiden Faktoren
  abgewiesen; vorher gilt die neutrale Antwort (FR-007, FR-011).
- Die Neueinrichtung mit Rücksetzcode erlaubt nur die Schritte `RESET_PASSWORD` und
  `RESET_PASSKEY` (Faktor `FACTOR_RESET_CODE`), keine fachlichen Endpunkte
  (`AuthorizationMatrixIT`).
- Aufbewahrung (004): Löschsperren setzen, aufheben und zurücknehmen, Löschläufe freigeben und
  die Löschsperren nach einer Wiederherstellung bestätigen dürfen nur Administratoren mit
  erneuter Anmeldung (5 Minuten); jede gültige Mandatsnummer wird ohne Lesen der Mandate gleich
  beantwortet (FR-011a; `DeletionHoldIT`, `RetentionAdministrationIT`, `RestoreIT`,
  `AuthorizationMatrixIT`). Eingeschränkte Mandate gelten für Vertrauenspersonen als nicht
  vorhanden (`RestrictedMandateIT`). Nach einer Wiederherstellung antworten alle
  `/api/mandates/**` mit 503, bis der Lauf nachgeholt hat (`RestoreFilter`, FR-016).
- Export (005): Rolle `EXPORT`, vergeben von Administratoren, auch an sich selbst (am eigenen
  Konto nur diese Rolle, `RoleManagementIT`). `/api/exports/**` nur mit beiden Faktoren und der
  Rolle (`AuthorizationMatrixIT`); Erzeugen mit erneuter Anmeldung (5 Minuten), höchstens ein
  laufender Export je Instanz und 10 je Person und Tag (`ExportRequestIT`); Status und Download
  nur für die auslösende Person, fremde, unbekannte, abgelaufene und ungültige IDs gleich 404
  (`ExportAccessIT`); Vollexport nur mit Schalter des Betreibers und Zweckbestätigung
  (`FullExportIT`). Das Modul liest Mandate nur über `MandateExport`, ohne Schlüssel und
  Feldklassen (`ModuleStructureTest`). Während einer Wiederherstellung 503 (`RestoreIT`).
- Suche nach Positionen (026): nur eigene Mandate, die Zuständigkeit steht im Datenbankfilter; ein
  fremdes, unbekanntes, eingeschränktes oder falsch geformtes Mandat ergibt dieselbe 404 und
  `MANDATE_NOT_ACCESSIBLE` (`PositionSearchAccessIT`). Je Suche ein Ereignis `POSITION_SEARCHED` vor
  der Antwort, ohne Suchbegriff (`MarkerValueLeakIT`); der Text interner Bemerkungen verlässt den
  Server nicht (`PositionSearchIT`).
- Beitragseinzug (009, 027): `/api/contribution/**` nur mit beiden Faktoren und der Rolle „Lastschrift“,
  `/api/admin/contribution/**` nur Administratoren (`AuthorizationMatrixIT`); Erzeugen einer Datei und
  Ändern der Einstellungen mit erneuter Anmeldung (5 Minuten). Die Ereignisse nennen seit 027 Bezugstag,
  Stichtag und die Zahl der abweichenden und der archivierten Mandate, nie Namen, Nummern oder Summen
  je Mandat (`SecurityEventLogIT`, `ContributionMarkerLeakIT`). Während einer Wiederherstellung 503
  (`RestoreIT`).
- Untergrenzen (027): `GET /api/mandates/{id}/versions/open/contribution-floors` nur für die zuständige
  Vertrauensperson; fremd, unbekannt, gelöscht und eingeschränkt gleich 404; vor der Antwort
  `MANDATE_READ`, ohne Protokoll keine Antwort (`ContributionFloorsIT`).
- Widerruf der Einzugsermächtigung (027): `POST /api/mandates/{id}/direct-debit/revocation`, nur eigenes
  archiviertes Mandat, nur mit ausdrücklicher Bestätigung und Versionsbedingung, die einzige Änderung an
  einem archivierten Mandat; im Änderungsprotokoll und im Tageslimit (`DirectDebitRevocationIT`). Seit 042 mit `versionNumber`
  auch für den bisherigen Versicherungsnehmer eines Wechsels, bei aktivem Mandat (`AcquirerTerminationIT`).
- Gekündigtes Mandat auf 0,00 € setzen (045): `GET` und `POST /api/mandates/{id}/zero-version`, nur für die zuständige
  Vertrauensperson; fremd, unbekannt, gelöscht und eingeschränkt gleich 404. Der Server prüft Kündigung, offene Version und den Tag;
  Setzen nur mit ausdrücklicher Bestätigung und Versionsbedingung, in einer Transaktion mit Änderungsprotokoll und Tageslimit
  (`ZeroVersionIT`, `ForeignMandateAccessIT`, `AuthorizationMatrixIT`).
- Organisation (006): `GET /api/organisation` ohne Anmeldung, nur öffentliche Angaben,
  `Cache-Control: no-cache`; `/api/admin/organisation/**` nur Administratoren mit beiden Faktoren
  (`AuthorizationMatrixIT`); Anlage und Änderung mit erneuter Anmeldung (5 Minuten) und
  Versionsbedingung (`STALE_VERSION`); Einladungscodes erst nach der Anlage
  (`ORGANISATION_MISSING`, `OrganisationIT`). Keine Konfiguration setzt die Organisation; die
  Testorganisation gibt es nur im Quellsatz `localDev`.
- Positionsvorlagen (037): `GET /api/position-templates` nur Vertrauenspersonen;
  `/api/admin/position-templates/**` nur Administratoren mit beiden Faktoren, mit Versionsbedingung, aber
  bewusst ohne erneute Anmeldung (ADR 0034), weil eine Vorlage keinen Betrag und keine bestehende Position
  ändert (`AuthorizationMatrixIT`, `TemplateAdministrationIT`).
- „Sonstige“ Positionen (048): `/api/position-proposals/**` nur Vertrauenspersonen, nur eigene Vorschläge;
  `/api/office/position-proposals/**` und `/api/office/other-positions/**` auch lesend nur „Geschäftsführer“ und „Administrator“ mit beiden
  Faktoren, nicht „Schreibkraft“; der Dienst prüft die Rolle erneut (`AuthorizationMatrixIT`, `PositionProposalsIT.onlyDeciders`,
  `OtherPositionsIT.onlyDeciders`). Ohne erneute Anmeldung wie bei den Vorlagen (R-29).
- Geschäftsstelle (046): `/api/office/**` nur mit beiden Faktoren und der Rolle „Geschäftsführer“ oder „Schreibkraft“, ändernd nur
  „Geschäftsführer“; der Dienst prüft die Rolle erneut (`AuthorizationMatrixIT`, `OfficeNoticesIT.roles`). Die Rollen öffnen weder
  Mandate noch Inhalt, Fotos, Schreiben, Verwaltung, Export und Beitragseinzug. Sie sind mit jeder anderen verbindbar, auch mit
  „Administrator“; niemand gibt sie sich selbst (`RoleManagementIT`). Rückfragen liest und beantwortet am Mandat nur die zuständige
  Vertrauensperson (`OfficeQueriesIT.foreign`). Während einer Wiederherstellung 503 (`RestoreIT`).
- Mandate übergeben (049): `/api/mandates/transfers/**` nur Vertrauenspersonen, Angebote nur für eigene Mandate und mit erneuter Anmeldung (5
  Minuten), Annahme nur durch die genannte Person; davor sieht sie nur Nummern. `/api/absence-transfers/**` nur „Geschäftsführer“ und
  „Administrator“, nur für gesperrte Konten, geprüft beim Anbieten und bei der Annahme; niemand wählt sich selbst, und der Administrator
  bekommt keine Namen. Fremd, unbekannt und falsch geformt gleich 404. Nach der Annahme hat die bisherige Person keinen Zugriff mehr
  (`TransferIT`, `TransferAccessIT`, `AbsenceTransferIT`, `AuthorizationMatrixIT`). Während einer Wiederherstellung 503 (`RestoreIT`).
- Fragen an die Geschäftsstelle (050): `/api/questions/**` nur Vertrauenspersonen und nur eigene Fragen; `/api/office/questions/**` beide Rollen der
  Geschäftsstelle, die auch antworten und abschließen. Der Dienst prüft Rolle und Faktoren erneut. Fremd, unbekannt und falsch geformt gleich 404. Die
  Geschäftsstelle bekommt vom Mandat nur die Nummer, die Vertrauensperson nie den Namen der antwortenden Person (`QuestionIT`, `OfficeQuestionIT`,
  `AuthorizationMatrixIT`). Während einer Wiederherstellung 503 (`RestoreIT`).
- Datenbankrollen: `veraApp`, `veraMaintenance` und `veraRetention` (ADR 0006,
  deploy/mongodb/README.md). Nur `veraRetention` darf Mandate, Änderungsprotokolle und
  Löschnachweise entfernen; die Webanwendung kennt ihre Zugangsdaten nicht (004 research R1, R2;
  `DatabaseRoleIT`, `RetentionProcessIT`).

## 5. Kommunikationsbeziehungen

| Von | Nach | Zweck | Schutz |
|-----|------|-------|--------|
| Browser | Anwendung (HTTPS) | Oberfläche und API | TLS, HSTS, CSP, CSRF-Token, SameSite=Strict |
| Anwendung | MongoDB | Daten | TLS, X.509 (Produktivbetrieb) |
| Anwendung | `api.pwnedpasswords.com` | Prüfung kompromittierter Passwörter | TLS, k-Anonymität, keine Weiterleitungen |
| Anwendung | `www.bundesbank.de:443` (007) | täglicher Abruf des Bankleitzahlenverzeichnisses (öffentliche Daten; es werden keine Daten aus VERA gesendet) | nur GET, TLS mit JVM-Vertrauensbasis, nur Ursprung `https://www.bundesbank.de`, keine Weiterleitungen, Größen- und Zeitgrenzen, Satzregeln und Plausibilität, abschaltbar (`VERA_BANK_DIRECTORY_DOWNLOAD=false`); Restrisiko R-20 |
| Anwendung | Secret-Dienst | Schlüsselsatz beim Start | Plattform |
| Wartungswerkzeug | MongoDB | Wartung | eigene Rolle und eigenes Zertifikat |
| Anwendung | Log-System | Protokolle | Plattform (FR-061) |
| Anwendung | Exportverzeichnis (005) | verschlüsselte Exportdateien schreiben, lesen, löschen | nur die Anwendung; nicht gesichert (`tmpfs`/`emptyDir`); Dateien `rw-------`; bei mehreren Instanzen gemeinsam, sonst eine Instanz (P-21) |
| Löschlauf (`RetentionApplication`, 004) | MongoDB | Löschung, Einschränkung, Löschnachweise | eigene Rolle `veraRetention`, eigenes Zertifikat; täglicher Zeitplaner (maintenance.md) |

Keine weiteren ausgehenden Verbindungen; keine externen Skripte, Schriften oder Analysedienste.

## 6. Ressourcenintensive Funktionen

| Funktion | Aufwand | Begrenzung |
|----------|---------|------------|
| Passwortprüfung (Argon2id, 19 MiB) | Speicher und CPU je Versuch | begrenzte Parallelität (`PasswordHashing`), Wartezeiten, Plattformbegrenzung (FR-047) |
| Prüfung kompromittierter Passwörter | externer Aufruf | nur bei Passwortvergabe; ohne Dienst sicheres Scheitern |
| Mandatsliste (001, 028) | Entschlüsselung aller eigenen Mandate des gewählten Status; Textvergleich ohne reguläre Ausdrücke, Sortierung im Speicher | feste Schutzgrenzen, nicht von Administratoren änderbar: 300 Abrufe je 10 Minuten und Konto (`MANDATE_LIST`, auch abgewiesene und unlesbare Anfragen), 100 Zeichen, 100 Einträge je Seite, Gruppen zu 50 Mandaten; 1.000 Mandate im Leistungstest (`MandateListPerformanceTest`) |
| Öffnen eines Mandats | Entschlüsselung eines Mandats | 300 Abrufe je 10 Minuten (`MANDATE_READ`, FR-056) |
| Anlage, Änderungen | Transaktion | 10 Anlagen und 20 Änderungen je Tag (FR-056) |
| Anfragegröße | – | höchstens 64 KB; Foto einer Position 10 MB (010); Schreiben zu einer Kündigung oder Rücknahme 10 MB (030); unterschriebenes Dokument 10 MB und 64 KB für die Angaben (044); Logo prüfen und speichern 2.000.000 Byte, Probedokument 3 MB (022) |
| Prüfung und Zeichnen von Logos (022) | Lesen des Bildes, Zeichnen des SVG mit JSVG, Probedokument | feste Schutzgrenzen, nicht von Administratoren änderbar: 16 bis 5.000 Bildpunkte je Seite, Abmessungen vor dem Einlesen geprüft; 60 Prüfungen, Probedokumente mit Datei und Speicherungen je Stunde und Konto (`LOGO_UPLOAD`); Höchstgröße 0,1 bis 2,0 MB in den Einstellungen |
| Größe eines Mandats (024) | Verschlüsseln und Speichern als ein Dokument; eine Version speichert Inhalt und Zusammenfassung zusammen | feste Schutzgrenze, nicht von Administratoren änderbar: Inhalt höchstens 7 MB vor dem Verschlüsseln, sonst 422 `CONTENT_TOO_LARGE` an `positions` statt eines Fehlers der Datenbank (16 MB je Dokument; `ContentSizeLimitTest`) |
| Übernahme aus dem Altsystem (024) | Entpacken, Entschlüsseln und Lesen je Datei, Transaktion je Mandat | feste Schutzgrenzen, nicht von Administratoren änderbar: Anfrage 25 MB (nur diese zwei Pfade, Multipart nur im Speicher), 2 MB je Datei, 500 Einträge, 200 MB entpackt, Verhältnis 100, eine Datei nach der anderen, 30 Vorschauen oder Übernahmen je Stunde und Konto (`LEGACY_IMPORT`); 100 Dateien in unter 60 s je Schritt (`LegacyImportLoadIT`) |
| Sichern von Entwürfen (025) | Prüfung, Verschlüsselung, Ersetzen je Formularziel | feste Schutzgrenzen, nicht von Administratoren änderbar: 32 KB und 80 Felder je Entwurf, 500 Entwürfe je Konto, 1.200 Sicherungen je Stunde und Konto (`DRAFT_SAVE`), ein Ereignis `INPUT_REJECTED` je Formular und Stunde; 100 Sicherungen und Liste mit 500 Entwürfen im Lasttest (`DraftLoadIT`) |
| Prüfen und Speichern von Schreiben (030) | Lesen aller Objekte eines PDFs, Dekodieren eines Bildes, Verschlüsselung | feste Schutzgrenzen, nicht von Administratoren änderbar: 10 MB (nur dieser Pfad), 20 Seiten, 50.000 Objekte, 20 MB entpackte Objektströme, 40 Megapixel, zwei Prüfungen zugleich, 100 Änderungen je Kalendertag und Konto (`LETTER_CHANGE`, auch abgewiesene Dateien); Öffnen zählt als Lesezugriff; 10 MB im Leistungstest (`LetterPerformanceTest`) |
| Prüfen und Speichern unterschriebener Dokumente (044) | wie bei Schreiben | dieselben festen Schutzgrenzen und dieselben zwei gleichzeitigen Prüfungen wie bei Schreiben; Anfrage höchstens 10 MB und 64 KB, Multipart nur im Speicher; höchstens 200 Dokumente und zusammen 200 MB je Mandat, damit der Schlüsselwechsel in eine Transaktion passt; 100 Vorgänge je Kalendertag und Konto (`SIGNED_DOCUMENT_CHANGE`, auch abgewiesene Dateien); Liste und Öffnen zählen als Lesezugriff; 10 MB und der Schlüsselwechsel mit 200 MB im Leistungstest (`SignedDocumentPerformanceTest`, `SignedDocumentKeyChangePerformanceTest`) |
| Suche nach Positionen (026) | Entschlüsselung aller eigenen Mandate, auf Wunsch mit allen Versionen; Textvergleich ohne reguläre Ausdrücke | feste Schutzgrenzen, nicht von Administratoren änderbar: 60 Suchen je 10 Minuten und Konto (`POSITION_SEARCH`, auch abgewiesene und unlesbare Anfragen), 100 Zeichen, 200 Treffer, Gruppen zu 10 Mandaten, Versionen nur des Mandats, das an der Reihe ist, immer nur ein Mandat (mit seinen nötigen Versionen) entschlüsselt im Speicher, 15 Sekunden je Suche; 1.000 Mandate mit 5 Versionen im Leistungstest (`PositionSearchPerformanceTest`) |
| Vorschau und Datei des Beitragseinzugs (009, 027) | Entschlüsselung aller laufenden Mandate mit höchstens zwei Versionen je Mandat | nur Rolle „Lastschrift“; Mandate einzeln über einen Cursor in Gruppen zu 100; 1.000 Mandate mit 5 Versionen im Leistungstest (`ContributionPreviewPerformanceTest`) |
| Speichern der Angaben der Vertrauensperson (023) | Verschlüsselung, Verlauf | feste Schutzgrenze, nicht von Administratoren änderbar: 60 Speichervorgänge je Stunde und Konto (`TRUSTED_PERSON_DETAILS_SAVE`) |
| Speichern der Druck- und PDF-Profile (036) | Prüfung, Ersetzen eines Dokuments | feste Schutzgrenzen, nicht von Administratoren änderbar: 60 Speichervorgänge je Stunde und Konto (`OUTPUT_PROFILES_SAVE`), 20 eigene Profile je Liste, 10 Einträge und 20 Exemplare je Profil |
| Ausgabe nach Profil (036) | Entschlüsselung und Zusammenstellung eines PDFs im Speicher | zählt als Lesezugriff (`MANDATE_READ`); höchstens 20 Exemplare, im Test unter 2 Sekunden (`OutputComposerTest`) |
| Neuverschlüsselung | alle Mandate | nur im Wartungsfenster durch den Betreiber |
| Löschlauf (004) | Entschlüsselung und Neuverschlüsselung je reduziertem Mandat und Protokolleintrag, Transaktion je Mandat | täglich einmal, Pause nach je 100 Mandaten, Freigabe ab 101 Mandaten; 10.000 Mandate unter 15 Minuten (SC-005, `RetentionPerformanceTest`) |
| Export (005) | Entschlüsselung aller Mandate und ihres Verlaufs, Verschlüsselung der ZIP-Datei | ein laufender Export je Instanz, 10 je Person und Tag, Pause nach je 100 Mandaten; 10.000 Mandate mit je 20 Verlaufseinträgen unter 10 Minuten (SC-001, `ExportPerformanceTest`) |
| Eingabe von Rücksetzcodes (003) | HMAC und Kontosuche je Versuch, immer gleich | Wartezeit je Browser und Obergrenze je Instanz gemeinsam mit den Einladungscodes (FR-012) |
| Sperren, Rücksetzcodes (003) | Transaktion, Ende der Sitzungen | je Administrator 10 je Kalendertag, höchstens 20 offene Rücksetzcodes (FR-015) |

## 7. Fristen zur Behebung von Schwachstellen

Vorschlag, vom Geschäftsführer zu bestätigen:

| Einstufung (CVSS) | Frist bis zur Behebung im Produktivbetrieb |
|-------------------|--------------------------------------------|
| kritisch (9,0–10,0) | 3 Tage; vorher Ausgleichsmaßnahme oder Abschaltung |
| hoch (7,0–8,9) | 14 Tage |
| mittel (4,0–6,9) | 90 Tage |
| niedrig | mit dem nächsten geplanten Release |

Für pdf.js gelten kürzere Fristen (032 FR-028), wenn sich die Lücke über eine angezeigte Datei ausnutzen lässt: **kritisch
3 Tage, hoch 7 Tage** ab Erscheinen der Korrektur. Gibt es noch keine Korrektur, erscheint innerhalb derselben Frist ab
Bekanntwerden ein Release, das Schreiben nur zum Herunterladen anbietet. Ablauf: docs/operations/dependency-updates.md.

Bekannte hohe oder kritische Schwachstellen blockieren jedes Release (Constitution I).

## 8. Stückliste der Fremdkomponenten

Die Stückliste im CycloneDX-Format erzeugt `./gradlew -p backend cyclonedxBom`
(`backend/build/reports/cyclonedx/application.cdx.json`; im Artefakt unter `META-INF/sbom/application.cdx.json`); die Abhängigkeiten des Frontends stehen in
`frontend/package-lock.json`. Versionen und Begründungen: docs/adr/0002-technology-stack.md.

## 9. Fremde PDFs in der Vorschau (032)

Der Baustein ist ab Feature 032 enthalten, aber noch an keiner Stelle eingebaut. Diese Bewertung gilt, sobald Schreiben in der
Vorschau erscheinen.

**Bedrohung**: Schreiben zu Kündigung und Rücknahme und unterschriebene Dokumente (044) sind fremde Dateien. Ein präpariertes PDF könnte versuchen, über eine Lücke in
pdf.js Code auf der Seite von VERA auszuführen, Daten nach außen zu senden, zum Klick auf einen Link zu verleiten oder den
Browser zu überlasten.

| Schutz | Wirkung | Nachweis |
|---|---|---|
| Prüfung beim Hochladen (030 FR-012) | keine Skripte, Aktionen, Formulare und eingebetteten Dateien | Tests von 030 |
| nur ein Bild je Seite, keine Ebene für Links, Formulare und Text | nichts ist anklickbar; keine Angabe der Datei erscheint in VERA | `previewDocument.test.ts` |
| Content-Security-Policy unverändert, ohne `unsafe-eval`, `wasm-unsafe-eval` und `blob:` | eingeschleuster Code läuft nicht, Daten gehen nur an VERA | `WebHardeningIT` |
| Schriften und Dekoder von VERA | keine Anfrage an fremde Adressen | `pdfjs-assets.test.mjs` |
| Lesen der Datei in einem Worker, der spätestens 1 Sekunde nach dem Schließen endet; Schriften der Datei werden entfernt | die Oberfläche bleibt bedienbar, die Datei bleibt nicht im Speicher | `previewDocument.test.ts` |
| Meldungen von pdf.js nur als Zeichen ohne Text | kein Inhalt in Konsole, Logs oder Meldungen | `pdf.worker.test.ts` |

**Feste Schutzgrenzen**, nicht von Administratoren änderbar: 40 Megapixel je Bild im PDF, 16 Megapixel je gezeichneter Seite,
15 Sekunden für das Öffnen und je Seite; beim Zeichnen zählt nur die Zeit, in der der Tab sichtbar ist. Danach endet der Worker, und VERA bietet nur noch das Herunterladen an. Ein
Sicherheitsereignis entsteht nicht, weil der Server eine Meldung des Browsers nicht prüfen könnte (032 FR-023).

**Überwachung**: `pdfjs-dist` steht in fester Version in `frontend/package-lock.json`. Dependabot und der OSV-Scan der CI
melden bekannte Lücken; die Fristen stehen in Abschnitt 7.

**Neubewertung für #60 (044, 2026-12-29)**: Unterschriebene Dokumente öffnet nur die Vertrauensperson, die sie abgelegt hat, mit derselben
Prüfung und Vorschau wie Schreiben. Die Bewertung ändert sich nicht.

**Neu zu bewerten**, sobald Dateien angezeigt werden, die andere als die angemeldete Person hochgeladen haben (#75, #78, #80).
