# Research: Export an die Finanzbehörde

**Feature**: [spec.md](spec.md) · **Datum**: 2026-12-08

Grundlage sind die Entscheidungen aus 001 bis 004, insbesondere ADR 0005 (Verschlüsselung je
Mandat), ADR 0006 (Datenbankrollen), ADR 0010 (Aufbewahrung) und die Kontenverwaltung aus
002/003.

## R1 Ort der Erzeugung

**Decision**: Der Export entsteht in der Webanwendung, in einem neuen Modul `export`, als
Hintergrundauftrag. `POST /api/exports` prüft Rolle, erneute Anmeldung, Umfang und Zweck, legt
den Auftrag an, erzeugt das Passwort und antwortet sofort mit `202`. Ein eigener Thread erzeugt
die Datei; die Oberfläche fragt den Status ab.

**Rationale**: Die Webanwendung hält bereits den Schlüsselsatz und entschlüsselt Mandate; ein
Export braucht keine neuen Datenbankrechte (nur Lesen). Ein eigener Prozess wie in 004 wäre nur
nötig, wenn neue Rechte zum Entfernen gebraucht würden. Ein synchroner Aufruf würde bei 10.000
Mandaten die Zeitgrenzen von Proxy und Browser überschreiten.

**Alternatives considered**: Befehl im Wartungswerkzeug (Spec verlangt die Rolle „Export“ in der
Oberfläche, FR-001); synchroner Download (Zeitgrenzen, kein mehrfacher Download desselben
Stands).

## R2 Ablage der Datei

**Decision**: Die verschlüsselte ZIP-Datei liegt in einem Verzeichnis des Dateisystems
(`vera.export.directory`, Standard `${java.io.tmpdir}/vera-exports`), das nicht gesichert wird
(z. B. `emptyDir`/`tmpfs`). Dateiname ist nur die Export-ID. Ein Auftrag alle 15 Minuten löscht abgelaufene
Dateien; beim Start der Anwendung werden alle Dateien gelöscht (R9). Bei mehreren Instanzen muss das
Verzeichnis gemeinsam sein oder der Export an eine Instanz gebunden werden (neuer Punkt P-21 in
production-readiness).

**Rationale**: FR-013 verlangt, dass Sicherungen den Export nicht enthalten; jede Sammlung der
Datenbank wird gesichert. Der mehrfache Download (Klärung) braucht genau dieselbe Datei; sie
muss also bis zum Ablauf liegen bleiben. Die Datei ist ohnehin mit AES-256 verschlüsselt (R4).

**Alternatives considered**: GridFS bzw. Sammlung in MongoDB (in jeder Sicherung bis zu 35 Tage,
widerspricht FR-013); Erzeugung bei jedem Download (anderer Stand je Download, Passwort müsste
gespeichert werden); Objektspeicher (zusätzlicher Dienst, für einen Verein unverhältnismäßig).

## R3 Format

**Decision**: Ein ZIP-Archiv mit drei Dateien:
- `export.json`: Kopf (Format, Version, Art, Umfang, Zeitpunkt, Kontrollsummen), Liste
  `mandate`, Liste `verlauf`; UTF-8, ohne BOM.
- `schema.json`: JSON Schema (Draft 2020-12) mit Name, Typ, Pflicht und Beschreibung je Feld
  (FR-009).
- `LIESMICH.txt`: Öffnen mit 7-Zip, Zeichensatz, Aufbau, Kontrollsummen prüfen.

Beträge als JSON-Zeichenkette mit zwei Nachkommastellen und Punkt (`"12500.00"`), damit keine
Gleitkommarundung entsteht; Datumsangaben `JJJJ-MM-TT`, Zeitpunkte ISO 8601 mit `Z` (FR-010).
Feldnamen deutsch, wie in der Oberfläche. Einzelheiten: [contracts/export-format.md](contracts/export-format.md).

**Rationale**: Ein JSON-Dokument mit Schema ist maschinell auswertbar und selbstbeschreibend;
Zeichenketten für Beträge vermeiden die bekannte Rundungsfalle von JSON-Zahlen in
Tabellenprogrammen.

**Alternatives considered**: JSON Lines (schwerer mit Standardwerkzeugen zu lesen, kein Kopf);
Beträge als Zahl (Rundung beim Einlesen); CSV mit `index.xml` (Auftraggeber hat JSON gewählt).

## R4 Verschlüsselung und Passwort

**Decision**: zip4j schreibt das Archiv als Datenstrom mit `EncryptionMethod.AES` und
`AesKeyStrength.KEY_STRENGTH_256` (WinZip-AES). Ein Test liest das Archiv zurück, prüft das
Verfahren je Eintrag und dass es ohne Passwort nicht lesbar ist. Das Passwort hat 24 Zeichen aus
einem Alphabet von 32 gut unterscheidbaren Zeichen (`SecureRandom`, 120 Bit). Es wird in der
Antwort von `POST /api/exports` einmal ausgeliefert (`Cache-Control: no-store`), bis zum Ende der
Verschlüsselung nur im Speicher des Auftrags gehalten und nie gespeichert oder protokolliert.

**Rationale**: Klärung 2026-12-08 (WinZip-AES, mit 7-Zip zu öffnen). Eigene Umsetzung von
WinZip-AES (PBKDF2, AES-CTR, HMAC) wäre selbstgebaute Kryptografie; Apache Commons Compress
schreibt keine verschlüsselten Archive.

**Alternatives considered**: ZipCrypto (gebrochen, durch FR-012 ausgeschlossen); 7z-Format
(keine gepflegte Java-Bibliothek zum Schreiben mit AES); vom Benutzer gewähltes Passwort
(Klärung: VERA erzeugt es).

**Durchstich (2026-12-08)**: `EncryptedArchiveTest` grün; ein mit zip4j 2.11.6 geschriebenes
Archiv öffnet 7-Zip 26.00 mit dem Passwort (`Method = AES-256 Deflate`) und lehnt ein falsches
Passwort ab.

**Neue Abhängigkeit**: `net.lingala.zip4j:zip4j` (Apache-2.0, reine Java-Bibliothek ohne weitere
Abhängigkeiten). Aktuelle Version und offene Schwachstellen werden bei der Aufnahme geprüft
(OWASP Dependency-Check, Dependabot); Begründung in ADR 0011.

## R5 Rolle „Export“

**Decision**: `AccountRole.EXPORT` mit Authority `ROLE_EXPORT`. `/api/exports/**` verlangt beide
Faktoren und `ROLE_EXPORT`; die Regel steht vor der allgemeinen Regel für `/api/**`. Rollen
werden ohnehin je Anfrage aus dem Konto gelesen (`SessionPolicyFilter.useCurrentRoles`), damit
wirkt ein Entzug ab der nächsten Anfrage (FR-020). Die Rollenverwaltung aus 002
(`PUT /api/admin/accounts/{id}/roles`) erlaubt bis zu drei Rollen. Die bisherige Regel
`OWN_ACCOUNT` gilt weiter, mit einer Ausnahme: Am eigenen Konto darf ein Administrator nur die
Rolle „Export“ hinzufügen oder entfernen (Klärung FR-001). Die Kontenübersicht zeigt die neue
Rolle (FR-019).

**Rationale**: Wiederverwendung der geprüften Rollenverwaltung mit erneuter Anmeldung und
Ereignissen `ROLE_GRANTED`/`ROLE_REVOKED`.

**Alternatives considered**: eigener Endpunkt nur für „Export“ (doppelte Logik); Export für
Administratoren (widerspricht 003 FR-003, Klärung).

## R6 Lesen der Daten über Modulgrenzen

**Decision**:
- `mandate` veröffentlicht `MandateExport` mit `void forEach(ExportScope scope, ExportKind kind,
  Consumer<ExportedMandate> sink)`. Es liest die Mandate des Umfangs, entschlüsselt je Mandat,
  wählt die Felder nach `RetentionFields` (nur pflichtige bei `TAX_AUDIT`, alle vorhandenen bei
  `FULL`) und liefert den Verlauf mit.
- `audit` veröffentlicht `ChangeLogExport` (nur für `mandate`): liefert die Einträge eines
  Mandats mit entschlüsselten Werten, mit dem Datenschlüssel, den `mandate` übergibt.
- `identity` veröffentlicht `AccountDirectory`: Konten mit der Rolle Vertrauensperson
  (ID, Benutzerkennung) und Benutzerkennungen zu IDs.

`export` kennt weder Feldklassen noch Schlüssel; die Datenminimierung geschieht an der Quelle.

**Rationale**: Constitution III (Zugriff nur über veröffentlichte Schnittstellen); wie
`MandateRetention`/`ChangeLogRetention` in 004.

**Alternatives considered**: `export` liest Sammlungen direkt (verletzt Modulgrenzen und
ADR 0005).

## R7 Umfang

**Decision**:
- `ALL`: alle Mandate außer Grabsteinen, Fehlanlagen und widersprochenen (Status `DELETED`).
- `TRUSTED_PERSON`: dasselbe, gefiltert nach `ownerId`; wählbar sind alle Konten mit der Rolle
  Vertrauensperson aus `AccountDirectory`, auch gesperrte.
- `PERIOD` (`from`, `to`, beide Pflicht, `from ≤ to`, höchstens 30 Jahre): Mandate mit
  „gültig ab“ ≤ `to` und (kein Vertragsende oder Vertragsende ≥ `from`). „gültig ab“ liegt im
  verschlüsselten Inhalt; gefiltert wird nach dem Entschlüsseln. Der Verlauf endet am Ende von
  `to` (Europe/Berlin).

Der Vollexport kennt nur `ALL` (FR-021).

## R8 Stimmiger Stand

**Decision**: Jedes Mandat wird mit einem Lesezugriff als Ganzes gelesen; sein Verlauf umfasst
die Einträge bis zum Zeitpunkt dieses Lesens. Der Export als Ganzes ist kein Schnappschuss;
das genügt der Spec (Randfall „während des Exports geändert“).

**Alternatives considered**: Snapshot-Transaktion über alle Mandate (MongoDB begrenzt
Transaktionen auf 60 s, bei 10.000 Mandaten zu knapp).

## R9 Gleichzeitigkeit, Mengen und Wiederherstellung

**Decision**: Sammlung `exports` mit eindeutigem Teilindex auf `status = RUNNING`; ein zweiter
Auftrag erhält `409 EXPORT_RUNNING` (FR-015). Zusätzlich höchstens 10 Exporte je Person und
Kalendertag über den bestehenden `UsageLimiter` (`UsageKind.EXPORT`), Schutz vor Missbrauch und
Last. Der `RestoreFilter` aus 004 sperrt auch `/api/exports/**` mit `503 RESTORE_IN_PROGRESS`.
Beim Start der Anwendung werden alle Exporte beendet: `RUNNING` → `FAILED`, `READY` → `EXPIRED`, alle Dateien im Exportverzeichnis gelöscht (FR-015). Das deckt die Wiederherstellung ab, für die die Anwendung angehalten wird; ein normaler Neustart verwirft ebenfalls bereitliegende Exporte, die dann neu zu erzeugen sind.

## R10 Leistung

**Decision**: Lesen über einen Cursor in Gruppen zu 100 Mandaten, Schreiben als Datenstrom
(Jackson `JsonGenerator` → zip4j → Datei), danach kurze Pause wie im Löschlauf (`vera.export.pause`,
Standard 50 ms). Speicherbedarf unabhängig von der Zahl der Mandate. Ziel: 10.000 Mandate mit je
20 Einträgen unter 10 Minuten, 001 SC-004 eingehalten (SC-001); Leistungstest im Quellsatz
`performanceTest`.

## R11 Prüfwert, Ereignisse und Ablauf

**Decision**:
- Prüfwert: SHA-256 der ZIP-Datei, im Ereignis `EXPORT_CREATED` und in der Antwort des Status.
- Neue Ereignistypen: `EXPORT_CREATED` (Art, Umfangstyp, Benutzerkennung bei Umfang
  Vertrauensperson, Zeitraum, Zahl der Datensätze und Verlaufseinträge, Prüfwert),
  `EXPORT_DOWNLOADED` (Export-ID), `EXPORT_FAILED` (Grund ohne Inhalt), `EXPORT_REJECTED`
  (Aktion, Grund). Rollenänderungen bleiben `ROLE_GRANTED`/`ROLE_REVOKED` mit Rolle `EXPORT`.
- Reihenfolge (seit #133): `READY` und `EXPORT_CREATED` entstehen in einer Transaktion. Ein Export ist
  damit nie abrufbar, bevor sein Ereignis geschrieben ist; scheitert das Schreiben, endet er als
  `FAILED` ohne Datei. `EXPORT_FAILED` wird vor dem Status `FAILED` geschrieben; der Status wird auch
  gesetzt, wenn das Ereignis nicht gespeichert werden kann, weil ein laufender Export jeden weiteren
  sperrt.
- Ablauf: `expiresAt` = Fertigstellung + 24 h. Danach liefert der Download `404`, der Auftrag
  alle 15 Minuten löscht die Datei, ein TTL-Index entfernt das Dokument in `exports` nach
  weiteren 24 h. Nachvollziehbar bleibt der Export über die Ereignisse (731 Tage, 004).

## R12 Zweck des Vollexports

**Decision**: Der Vollexport ist nur möglich, wenn `vera.export.full-enabled` (`VERA_EXPORT_FULL_ENABLED`, Standard `false`) gesetzt ist (FR-025); sonst `403 FULL_EXPORT_DISABLED` und `EXPORT_REJECTED`. `GET /api/exports/options` meldet der Oberfläche, ob er angeboten wird. `POST /api/exports` mit `kind = FULL` verlangt außerdem `purposeConfirmed = true`; die
Oberfläche zeigt dazu den Text „Der Vollexport enthält alle Angaben aller Mandate einschließlich
Kontaktdaten und Bemerkungen. Er darf nur für den Wechsel in ein anderes System verwendet
werden.“ (FR-024). Ohne Bestätigung `422`.

## R13 Datenbankrechte

**Decision**: `veraApp` erhält `find`, `insert`, `update` auf `exports` (kein `remove`; der
TTL-Index entfernt Dokumente). Lesend nutzt der Export die bestehenden Rechte auf `mandates`,
`change_log` und `accounts`. Keine neue Rolle.

## R14 Datenschutz und Hinweise

**Decision**: Die Datenschutzhinweise der Vertrauenspersonen bekommen keine neue Speicherdauer
(der Export bleibt 24 Stunden). Der Vollexport ist eine neue Verarbeitung; Rechtsgrundlage und
Verzeichnis klärt der Verantwortliche (Spec, Annahmen). `docs/data-retention.md` und das
Sicherheitsinventar werden ergänzt; Restrisiko „Übernahme eines Kontos mit Rolle Export“ wird als
R-18 vorgelegt.
