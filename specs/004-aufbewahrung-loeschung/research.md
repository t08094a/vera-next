# Research: Aufbewahrung und Löschung

**Stand**: 2026-12-07 · **Spec**: [spec.md](spec.md) · Grundlage: ADR 0001, 0005, 0006, 0007,
[docs/data-retention.md](../../docs/data-retention.md),
[docs/operations/backup-restore.md](../../docs/operations/backup-restore.md)

Ausgangslage im Code (Stand `main` ab43f7c):

- `mandates` hat die Status `ACTIVE | ARCHIVED | DELETED`. `termination.endsOn` ist das
  Vertragsende. `ArchivingJob` archiviert ab dem 1.1. nach dem Vertragsende.
- Fehlanlage und Widerspruch (001 FR-066 bis FR-068) setzen `DELETED` und entfernen `content`
  und `dataKey` (`MandateRepository.markDeleted`). Die Einträge in `change_log` bleiben mit
  unlesbaren Werten und Feldnamen erhalten.
- `change_log` speichert die Werte je Eintrag als JSON, verschlüsselt mit dem Datenschlüssel des
  Mandats (`MongoChangeLog`). `security_events` enthält auch die Lesezugriffe (`MANDATE_READ`,
  `MANDATE_LIST_READ`, ADR 0007). Einen TTL-Index gibt es nur auf `expiresAt` (Fristen von 1 Monat
  aus 002/003).
- Die Datenbankrolle `veraApp` darf `mandates` und `accounts` nicht entfernen und `change_log`
  sowie `security_events` nur lesen und ergänzen (ADR 0006, R9). ADR 0006 hält ausdrücklich fest:
  „Das künftige Feature zur Aufbewahrung und Löschung braucht eine eigene Regelung der Rechte.“
- Das Wartungswerkzeug (`maintenance`) ist ein eigener Prozess ohne Web-Server mit eigener Rolle
  `veraMaintenance`.

## R1 Ausführung der Löschung: eigener Prozess mit eigener Datenbankrolle

**Decision**: Den Löschlauf übernimmt ein eigener Prozess ohne Web-Server: Einstieg
`RetentionApplication` mit dem Befehl `run`, aus demselben Artefakt wie Anwendung und
Wartungswerkzeug. Er läuft mit dem eigenen Datenbankbenutzer `vera_retention` (Rolle
`veraRetention`, eigenes X.509-Zertifikat). Der Zeitplaner der Plattform startet ihn täglich um
02:30 Europe/Berlin, z. B. als Kubernetes-CronJob, systemd-Timer oder geplante Aufgabe der
Hosting-Plattform. Die Webanwendung behält die Rolle `veraApp` ohne Rechte zum Entfernen. Für die
neuen Sammlungen bekommt sie nur die Rechte, die Oberfläche und Überwachung brauchen (R2).

**Rationale**: Die Zusicherung aus ADR 0006 gilt so weiter: Auch ein Programmfehler oder eine
übernommene Webanwendung kann weder Mandate noch Protokolle entfernen. Die Zugangsdaten zum
Entfernen liegen nie im Prozess, der Anfragen aus dem Internet annimmt. Fällt der Zeitplaner
aus, erkennt die Webanwendung das (R13). Ein nachgeholter Lauf ist ein normaler Lauf (FR-005).

**Alternatives considered**:
- `@Scheduled` in der Webanwendung mit Entfernrechten für `veraApp`: verworfen, weil das R9 und
  ADR 0006 aufhebt (Programmfehler oder Übernahme könnten Protokolle löschen).
- `@Scheduled` in der Webanwendung mit zweiter Verbindung als `vera_retention`: verworfen, weil
  die Zugangsdaten dann im angreifbaren Prozess lägen und die Trennung nur scheinbar wäre.
- Befehl im Wartungswerkzeug: verworfen, weil das Wartungswerkzeug nur von Hand für den
  Betreiber gedacht ist (`veraMaintenance`). Die Löschung braucht andere Rechte und läuft
  automatisch.
- Nur TTL-Indizes: Sie reichen für die Sicherheitsereignisse (R9). Für Mandate scheitern sie an
  Löschsperren, Freigabe, Teil-Löschung und Löschnachweis.

## R2 Datenbankrechte

**Decision**:

| Sammlung | `veraApp` (Webanwendung) | `veraRetention` (Löschlauf) |
|----------|--------------------------|-----------------------------|
| `mandates` | wie bisher `find, insert, update` | `find, update` (kein `remove`: Grabstein, R6) |
| `change_log` | wie bisher `find, insert` | `find, update, remove` |
| `security_events` | wie bisher `find, insert` | `find, insert` (Entfernen nur per TTL, R9) |
| `deletion_holds` (neu) | `find, insert, update` | `find, update, remove` |
| `retention_approvals` (neu) | `find, update` | `find, insert, update, remove` |
| `retention_state` (neu) | `find, insert, update` (Wächter, Bestätigung nach Wiederherstellung, Meldung ausgebliebener Läufe) | `find, insert, update` |
| `retention_observations` (neu) | – | `find, insert, update, remove` |
| `retention_runs` (neu) | `find` | `find, insert, update, remove` |
| `deletion_records` (neu) | – | `find, insert, remove` |
| `sequences` | wie bisher | `find` |

Dazu kommen für alle Rollen wie bisher `createIndex`, `listIndexes` und `createCollection`. Der
Löschprozess startet denselben Anwendungskontext ohne Web-Server; für die Sammlungen von
`identity` und `web` (Konten, Sitzungen, Passkeys usw.) erhält `veraRetention` deshalb nur diese
Indexrechte, kein Lesen oder Ändern, und die Migrationen der Konten laufen im Löschprozess nicht
(`vera.identity.migrations.enabled=false`; Korrektur bei der Umsetzung, T018). Neues
Skript `deploy/mongodb/retention-role.js`. `app-role.js` wird um die neuen Sammlungen ergänzt.
`DatabaseRoleIT` prüft beide Rollen.

MongoDB kann Rechte nicht auf einzelne Felder eines Dokuments beschränken. Alles, was die
Webanwendung nicht verändern darf, liegt deshalb in eigenen Sammlungen: die Beobachtungen der
Aufhebungen, `firstApprovalAt` und `restrictionEnabledAt` in `retention_observations` (Korrektur
bei der Umsetzung, T006: zuvor in `retention_state`, wo `veraApp` sie hätte schreiben können).

**Rationale**: Jede Rolle bekommt nur, was sie braucht. Die Webanwendung kann Sperren setzen und
eine Aufhebung beantragen, aber keine Sperre entfernen. Sie kann eine Freigabe erteilen, aber
keine Freigabe erzeugen. Die tatsächliche Wirkung steht im Löschlauf (R10, R11).

**Alternatives considered**: `veraRetention` erbt `veraApp`. Verworfen, weil der Löschlauf weder
Konten noch Sitzungen braucht.

## R3 Fristberechnung

**Decision**: Das Jahr X ist das Kalenderjahr von `termination.endsOn`. Bei einer Kündigung ist
das der 31.12., bei einem Ausschluss der Tag, an dem er wirksam wird (001 FR-063, FR-069). Fällig
sind:

| Regel | fällig ab (Europe/Berlin) | Auswahl |
|-------|---------------------------|---------|
| `REDUCE` (nicht pflichtige Angaben, FR-003) | 1.1. X+4 | `status = ARCHIVED`, `endsOn < 1.1.(J−3)`, `retention.reducedAt` fehlt |
| `RESTRICT` (FR-010, nur mit Export, R14) | 1.1. X+4 | `status = ARCHIVED`, `endsOn < 1.1.(J−3)`, `retention.restrictedAt` fehlt |
| `ERASE` (vollständige Löschung, FR-002/FR-006) | 1.1. X+11 | `status = ARCHIVED`, `endsOn < 1.1.(J−10)` |
| `ERASE_RESIDUE` (Fehlanlage/Widerspruch, FR-012) | 1.1. des 4. Jahres nach der Löschung | `status = DELETED`, `deletedAt < 1.1.(J−3)`, `erased` fehlt |
| `RECORD_EXPIRY` (Löschnachweis, FR-008) | 1.1. des 4. Jahres nach Entstehung | `deleteFrom ≤ heute` |

J ist das laufende Jahr in Europe/Berlin. Gespeichert wird keine Frist, sie wird jedes Mal aus den
Daten berechnet (FR-001: nicht von Hand setzbar). Der Index (`status`, `termination.endsOn`)
besteht bereits. Neu dazu kommen (`status`, `deletedAt`) und `retention.reducedAt`.

**Rationale**: Ohne gespeicherte Frist gibt es nichts, was veralten oder manipuliert werden
könnte. Ein wiederhergestellter Datenbestand ergibt dieselben Fälligkeiten (US5). Weil Mandate
ab dem 1.1. nach dem Vertragsende archiviert werden, ist jedes `ACTIVE`-Mandat jünger als X+1. Es
kann also nie fällig sein (FR-004), auch wenn der Archivierungslauf ausfällt.

## R4 Einteilung der Felder

**Decision**:

| pflichtig (bis X+10) | nicht pflichtig (Löschung ab X+4) |
|----------------------|-----------------------------------|
| `policyholder.name`, `address.*`, `insuredSums.*`, `mandateNumber`, `bankAccount.*` | `policyholder.contact.*` (Telefon, Mobil, E-Mail) |
| Auslegung: `directDebit`, `validFrom`, `termination.*`, `status`; seit 018 FR-008 `vatDeductible` („optierend“, Wertansatz der Summen) | `publicNote`, `internalNote`, `memberSince`, `documentsHandedOverOn` |

**Rationale**: Die Spec nennt `directDebit`, `validFrom` und `termination` nicht ausdrücklich.
Sie bestimmen Beitrag und Einzug, gehören also zu Buchungsbelegen und Beitragsberechnung, und
`termination.endsOn` ist der Fristbeginn selbst. Sie werden deshalb wie pflichtige Angaben
behandelt. Diese Auslegung ist mit der Bestätigung nach P-12 zu prüfen; sie ist in
`data-retention.md` nachzutragen. Die Einteilung steht als eine Konstante im Modul `mandate`
(`RetentionFields`). Ein Test prüft, dass jedes Feld aus `MandateContent.values()` genau einer
Klasse angehört, damit neue Felder nicht unbemerkt unbehandelt bleiben.

## R5 Löschung nicht pflichtiger Angaben (X+4)

**Decision**: Eine Transaktion je Mandat (`MandateRetention.reduce`):

1. Mandat mit Status `ARCHIVED` und unveränderter Version lesen.
2. Inhalt entschlüsseln, die nicht pflichtigen Felder auf `null` setzen und mit demselben
   Datenschlüssel neu verschlüsseln. `documentsHandedOverOn` entfernen, `retention.reducedAt`
   setzen, `version + 1`.
3. Je Eintrag in `change_log` des Mandats die Werte entschlüsseln, die Änderungen nicht
   pflichtiger Felder entfernen und den Rest neu verschlüsseln (`ChangeLogRetention.stripValues`,
   mit Gleichheitsprüfung wie `reencryptValues`). Bleibt keine Änderung übrig, wird `changes`
   entfernt. Die Feldnamen bleiben (wie 001 FR-067).
4. Löschnachweis `REDUCED` schreiben, Wächterdokument erhöhen (R5a).

Neu verschlüsselt wird mit demselben Datenschlüssel. Ein neuer Schlüssel wäre nur nötig, wenn
alte Chiffretexte weiterleben könnten; das gilt nur für Sicherungen, und dafür gibt es FR-015.

Die Vertrauensperson sieht im archivierten Mandat danach den Hinweis „Kontaktdaten, Bemerkungen
und weitere Angaben wurden nach Ablauf der Frist gelöscht“ (`MandateResponse.retentionReduced`).
Die Felder fehlen einfach. Einen Eintrag im Änderungsprotokoll gibt es dafür nicht; der Nachweis
ist der Löschnachweis.

**Alternatives considered**: Einen Eintrag `REDUCED` ins Änderungsprotokoll schreiben. Verworfen,
weil er bei X+11 ohnehin entfällt und dem Löschnachweis nichts hinzufügt.

### R5a Löschsperre gegen gleichzeitige Löschung absichern

**Decision**: Jede ändernde Transaktion des Löschlaufs prüft in der Transaktion die
Löschsperren (Instanz und Mandatsnummer). Außerdem erhöht sie einen Zähler im Wächterdokument
`retention_state` (`_id = "guard"`). Auch Setzen einer Sperre, Freigabe und Bestätigung erhöhen
diesen Zähler in ihrer Transaktion. Zwei Transaktionen, die beide den Zähler schreiben, geraten
in einen Schreibkonflikt; die unterlegene wird mit `TransactionRetries` wiederholt und liest
dann den neuen Stand.

**Rationale**: MongoDB-Transaktionen sehen einen Schnappschuss. Ohne gemeinsamen Schreibpunkt
könnte eine Sperre, die während einer Löschung gesetzt wird, übersehen werden (Write Skew,
SC-002). Der Löschlauf arbeitet nacheinander, daher entsteht kein Engpass; Sperren sind selten.

## R6 Vollständige Löschung (X+11)

**Decision**: Eine Transaktion je Mandat (`MandateRetention.erase`):

- Das Mandat wird zum Grabstein: Es bleiben `_id`, `mandateNumber`, `status = DELETED`,
  `erased = true`, `version` und die zufällige `creationRequestId`. Letztere hat keinen
  Personenbezug; der eindeutige Index (`ownerId`, `creationRequestId`) ließe sonst nur einen
  Grabstein zu (Korrektur bei der Umsetzung, T015). Alles andere wird entfernt, auch Zeitpunkte wie
  `deletedAt` (FR-007: nur das Kennzeichen „gelöscht“), `ownerId`, `termination`,
  `content`, `dataKey` und `retention`.
- Alle Einträge in `change_log` mit `subjectId` des Mandats werden entfernt
  (`ChangeLogRetention.removeAll`).
- Ein Löschnachweis `ERASED` wird geschrieben und das Wächterdokument erhöht.

Die Mandatsnummer bleibt durch den Grabstein mit eindeutigem Index und den nur aufsteigenden
Zähler `sequences` belegt (FR-007). Für alle Abfragen der Anwendung verhält sich der Grabstein
wie ein gelöschtes Mandat (001 FR-013), denn er hat weder `ownerId` noch `status ≠ DELETED`.

**Rationale**: Mandat und Protokoll verschwinden zusammen oder gar nicht (FR-006). Der Grabstein
enthält nichts außer der Nummer. Weil der Datenschlüssel entfernt wird, bleiben auch Reste
unlesbar, etwa ein abgebrochener Lauf auf einer anderen Datenbankkopie (Crypto-Shredding,
ADR 0005).

**Alternatives considered**: Mandat entfernen und die Nummer in einer eigenen Sammlung
reservieren. Verworfen, weil das eine zweite Wahrheit neben `sequences` und dem eindeutigen
Index schafft und `veraRetention` `remove` auf `mandates` bräuchte.

## R7 Reste nach Fehlanlage und Widerspruch (FR-012)

**Decision**: `MandateRetention.eraseResidue` entfernt alle `change_log`-Einträge des Mandats
und reduziert den Grabstein wie in R6, also ohne `ownerId`. Es schreibt den Löschnachweis
`RESIDUE_ERASED`. Löschsperren gelten auch hier.

## R8 Löschnachweise

**Decision**: Sammlung `deletion_records`, die nur der Löschlauf schreibt. Felder:
`mandateNumber`, `kind` (`REDUCED | RESTRICTED | ERASED | RESIDUE_ERASED`), `rule`
(`X_PLUS_4 | X_PLUS_11 | RESIDUE_PLUS_4`), `occurredAt`, `deleteFrom`. Nach einer Wiederherstellung
kommen außerdem `holdsAtRun` dazu (R12). Es gibt keinen Bezug zur Vertrauensperson und keinen
Inhalt. Entfernt werden sie ab `deleteFrom` durch den Löschlauf (`RECORD_EXPIRY`), sofern keine
Sperre ihres Umfangs besteht. Für die Oberfläche gibt es keinen Zugang; der Betreiber sieht nur
Zahlen (FR-009).

**Alternatives considered**: TTL-Index auf `deleteFrom`. Verworfen, weil er Löschsperren nicht
beachtet.

## R9 Sicherheitsereignisse und Lesezugriffe (FR-013)

**Decision**: Ein TTL-Index auf `security_events.occurredAt` mit 731 Tagen. Ihn legt die
Webanwendung beim Start an (`AuditIndexes`), wie den bestehenden Index auf `expiresAt`. Den
Index auf `expiresAt` für die kürzeren Fristen behält sie. Der Löschlauf hat hierfür nichts zu
tun.

**Rationale**: Für diese Bestände gelten keine Löschsperren (Spec, Annahme). Der Server entfernt
die Einträge selbst und braucht dafür kein Recht einer Rolle; das passt zu R9 und ADR 0006. Der
TTL-Monitor läuft etwa minütlich, also weit innerhalb von 24 Stunden. Auch nach einer
Wiederherstellung greift er sofort (FR-016). 731 Tage decken ein Schaltjahr ab („2 Jahre“, nie
früher).

**Alternatives considered**: Entfernen durch den Löschlauf. Verworfen, weil das ein unnötiges
`remove` auf `security_events` für `veraRetention` bedeutet.

## R10 Löschsperren

**Decision**: Sammlung `deletion_holds` mit `_id` gleich dem Umfang: `INSTANCE` oder
`M-<Mandatsnummer>`. Dadurch gibt es höchstens eine Sperre je Umfang, und ein doppeltes Setzen
ergibt `409 HOLD_EXISTS`. Das verrät nichts über Mandate, denn die Liste der Sperren sieht der
Administrator ohnehin.

- Setzen nimmt jede Nummer aus `10000–99999` an, ohne `mandates` zu lesen (Klärung 1). Antwort
  und Laufzeit hängen also nicht vom Mandatsbestand ab. Architekturtest: Das Modul `retention`
  greift im Webteil nicht auf `MandateRetention` zu.
- Aufheben setzt `liftRequestedAt`, `liftRequestedBy` und `liftEffectiveAt = liftRequestedAt + 7 Tage`.
  Zurücknehmen entfernt diese Felder.
- Wirksam wird die Aufhebung nur durch den Löschlauf: Er entfernt die Sperre, wenn
  `liftEffectiveAt ≤ jetzt` gilt **und** er die Aufhebung selbst vor mindestens 7 Tagen zum ersten
  Mal gesehen hat. Diese Beobachtung hält er in `retention_observations.liftObservations` fest, das die
  Webanwendung weder lesen noch schreiben kann (R2). Er protokolliert `DELETION_HOLD_LIFTED`.
- Vermerk: 1–200 Zeichen, Allowlist wie 003 (`[\p{L}0-9 .,\-/()]`), im Klartext. Er erscheint
  nur in der Liste für Administratoren, nie in Ereignissen, Logs oder Übersichten.
- Ereignisse: `DELETION_HOLD_SET`, `DELETION_HOLD_LIFT_REQUESTED`,
  `DELETION_HOLD_LIFT_REVOKED`, `DELETION_HOLD_LIFTED` mit `scope` und gegebenenfalls
  `mandateNumber` und `kind`.

**Rationale**: Die eigene Beobachtung des Löschlaufs macht die 7 Tage auch dann wirksam, wenn
die Webanwendung übernommen ist und Zeitpunkte fälscht. Eine gefälschte Aufhebung bleibt
mindestens 7 Tage in der Liste sichtbar und kann zurückgenommen werden. Aus Sicht des
Administrators wird eine Aufhebung dadurch höchstens einen Lauf später wirksam als angezeigt;
die Oberfläche sagt deshalb „frühestens am …“.

## R11 Freigabe großer Läufe (FR-005a)

**Decision**: Der Löschlauf ermittelt zuerst alle fälligen Mandate nach `REDUCE`, `RESTRICT` (nur mit
eingeschalteter Einschränkung, R14), `ERASE` und `ERASE_RESIDUE`, ohne gesperrte. Jedes Mandat
zählt einmal (`counts.mandates`), auch wenn mehrere Regeln fällig sind. Ist es der erste Lauf
(`retention_observations.firstApprovalAt` fehlt) oder sind es mehr als 100 Mandate, führt er für Mandate nichts aus. Stattdessen legt er
`retention_approvals` mit Status `PENDING`, den Zahlen je Art und der Liste der Mandats-IDs an.
Die IDs liefert die Schnittstelle nie aus. Besteht schon eine offene Freigabe, wird sie durch die
neue ersetzt (`SUPERSEDED`). Ein Administrator gibt nach erneuter Anmeldung frei (`APPROVED`).
Der nächste Lauf führt dann genau die freigegebenen IDs aus, die noch fällig und nicht gesperrt
sind. Erst wenn er erfolgreich endet, wird die Freigabe `EXECUTED`; bricht er ab, bleibt sie
`APPROVED`, und der nächste Lauf setzt fort (FR-005). Weder `RetentionApplication` noch das
Wartungswerkzeug haben einen Befehl, der eine Freigabe erteilt oder übergeht. Neu fällige Mandate zählen für die Schwelle erneut.

`RECORD_EXPIRY` braucht keine Freigabe. Gleiches gilt für Sicherheitsereignisse (TTL) und das
Wirksamwerden von Aufhebungen. Eine Freigabe, die länger als 7 Tage offen ist, erscheint im
Status für den Betreiber. Ereignisse: `RETENTION_APPROVAL_REQUESTED`, `RETENTION_APPROVED`.

**Rationale**: Ein Fehler in Fristberechnung, Übernahme oder Uhr löscht so nie unbemerkt viele
Mandate. Der Regelbetrieb mit wenigen Fälligkeiten im Jahr läuft ohne Zutun. Die jährliche
Freigabe am 1.1. ist zugleich Teil der jährlichen Prüfung (FR-017).

## R12 Wiederherstellung (FR-016, US5)

**Decision**: Schritte im Verfahren (`backup-restore.md`):

1. Nach dem Einspielen und vor dem Start der Webanwendung führt der Betreiber
   `RetentionApplication restored` aus. Das setzt `retention_state.restore = {startedAt}` und
   protokolliert `RETENTION_RESTORE_STARTED`.
2. Solange `restore` besteht, antwortet die Webanwendung auf `/api/mandates/**` mit
   `503 RESTORE_IN_PROGRESS`. Den Filter stellt das Modul `retention` bereit; der Zustand wird
   höchstens 10 Sekunden zwischengespeichert. Anmeldung und Verwaltung bleiben erreichbar.
3. Ein Administrator prüft die Löschsperren, setzt fehlende neu und bestätigt nach erneuter
   Anmeldung (`RETENTION_HOLDS_CONFIRMED`).
4. Der Betreiber startet den Löschlauf von Hand oder wartet auf den nächtlichen. Ohne Bestätigung
   führt der Lauf keine Mandatslöschungen aus. Mit Bestätigung führt er alle fälligen aus, bei
   mehr als 100 nach Freigabe (R11). Erst wenn nach dem Lauf keine fällige, nicht gesperrte
   Mandatslöschung mehr aussteht, entfernt er `restore`; danach antwortet die Webanwendung wieder.

Ausgesetzt sind bis zur Bestätigung alle Regeln, für die Löschsperren gelten (`REDUCE`,
`ERASE`, `ERASE_RESIDUE`, `RECORD_EXPIRY`), und das Wirksamwerden von Aufhebungen; `RESTRICT`
läuft weiter (FR-016). Freigaben nach dem Sicherungszeitpunkt sind verloren; R11 gilt neu.
Erneut ausgeführte Löschungen schreiben neue Löschnachweise. Die Verwaltung zeigt den Abschnitt
„Wiederherstellung“ und den Hinweispunkt; eine Höchstdauer gibt es nicht. `backup-restore.md`
bekommt eine Prüfliste mit dem Schritt `restored`, dem Abgleich der Löschsperren mit der Liste des
Verantwortlichen und dem Hinweis an die Vertrauenspersonen, dass nach dem Sicherungszeitpunkt
angelegte Mandate neu zu erfassen sind und ihre Nummern neu vergeben werden können.

Sicherheitsereignisse verschwinden unabhängig davon per TTL. Die Fälligkeiten ergeben sich aus
den Daten (R3), also werden alle Löschungen, die nach dem Sicherungszeitpunkt schon einmal
liefen, wieder fällig. Was nicht nachgeholt wird: Fehlanlagen und Widersprüche, die
Vertrauenspersonen nach dem Sicherungszeitpunkt gelöscht haben. Sie gehen wie jede andere
Änderung seit der Sicherung verloren und müssen neu erfasst werden. Das ergänzt
`backup-restore.md`.

**Alternatives considered**: Die Webanwendung blendet fällige Mandate beim Lesen aus. Verworfen,
weil `mandate` dafür die Löschsperren kennen müsste (Zyklus `mandate` → `retention` → `mandate`)
und das zweite Fälligkeitsregeln im Lesepfad wären.

## R13 Überwachung (FR-009)

**Decision**: Jeder Lauf schreibt `retention_runs` mit Beginn, Ende, Ergebnis
(`SUCCEEDED | FAILED | WAITING_FOR_APPROVAL | WAITING_FOR_HOLD_CONFIRMATION`), Zahlen je Art,
zurückgestellten Mandaten (wegen Sperre), ausstehenden Einschränkungen (R14) und Fehlercode ohne
Inhalte. Ein Fehler wird als `RETENTION_RUN_FAILED` protokolliert und als ERROR geloggt
(Log-System, 001 FR-061); der Prozess endet mit Code 1. Läufe älter als 400 Tage entfernt der
Lauf selbst.

Die Webanwendung prüft stündlich: Liegt der letzte erfolgreiche oder wartende Lauf länger als
36 Stunden zurück, protokolliert sie höchstens einmal je Kalendertag `RETENTION_RUN_MISSED` und
loggt ERROR. Der Betreiber ruft `RetentionApplication status` auf: letzter Lauf, Zahlen, offene
Freigabe mit Alter, Sperren (Instanzsperre ja/nein, Zahl der Einzelsperren je Art des Grundes,
Alter der ältesten, Zahl angesetzter Aufhebungen), ausstehende Einschränkungen,
Wiederherstellungszustand,
alles ohne Mandatsnummern und Vermerke (FR-009, FR-017).

## R14 Einschränkung (FR-010, FR-010a)

**Decision**: Umgesetzt wird sie hinter dem Schalter `vera.retention.restriction-enabled`, im
Standard `false`. Den Schalter setzt erst das Export-Feature. Ist er eingeschaltet, setzt der Lauf
`retention.restrictedAt`, und `mandate` behandelt solche Mandate in Liste und Detail wie nicht
vorhanden (`EffectiveStatus`). Ist er aus, zählt der Lauf die fälligen Einschränkungen nur
(`retention_runs.pendingRestrictions`). Die Tests laufen mit beiden Einstellungen.

**Rationale**: FR-010a verbietet die Einschränkung ohne Export, FR-010 legt ihr Verhalten fest.
Der Schalter hält beides testbar, ohne den Export vorwegzunehmen. Er wirkt nur in eine Richtung;
der Export-Feature dokumentiert das Einschalten. Der erste Lauf mit eingeschaltetem Schalter
setzt `retention_observations.restrictionEnabledAt` und protokolliert `RETENTION_RESTRICTION_ENABLED`;
jeder Lauf hält in `retention_runs` fest, ob er eingeschaltet war (FR-010a).

**Alternatives considered**: Die Einschränkung erst mit dem Export-Feature bauen. Verworfen,
weil dann FR-010 hier ohne Umsetzung bliebe und das Export-Feature Regeln ändern müsste, die
diesem Feature gehören.

## R15 Erneute Anmeldung und Zugriff

**Decision**: `identity` veröffentlicht `RecentReauthentication` mit der Methode
`boolean bothFactorsWithin5Minutes(HttpServletRequest)`, die auf der bestehenden
`Reauthentication` beruht. Die Endpunkte liegen unter `/api/admin/retention/**`; die
Filterkette verlangt dort wie überall unter `/api/admin/**` die Rolle `ADMINISTRATOR` und beide
Faktoren. Ohne erneute Anmeldung antworten sie mit `403 REAUTHENTICATION_REQUIRED` (wie 002/003).
Die Wartungsanwendung bekommt keinen Befehl für Sperren (FR-011a).

**Grenzen je Tag**: keine. Sperren schützen, Aufhebungen wirken erst nach 7 Tagen, und die
Freigabe gibt es höchstens einmal je Lauf. Geklärt als geringes Restthema (clarify:
Outstanding).

## R16 Leistung (SC-005)

**Decision**: Der Lauf arbeitet nacheinander, mit einer kurzen Transaktion je Mandat. Mit einem
Index auf `change_log.subjectId` (besteht) liegen 10.000 Mandate mit je etwa 20
Protokolleinträgen bei geschätzt unter 15 Minuten. Der Lauf ist ein eigener Prozess, belastet
also nur die Datenbank. Zwischen Gruppen von 100 Mandaten pausiert er 200 ms, damit die
Antwortzeiten der Anwendung stabil bleiben. Nachweis: `RetentionPerformanceTest` mit 10.000
Mandaten auf Testcontainers, dazu der Leistungstest aus 001 SC-004 während eines Laufs.

## R17 Sicherungen höchstens 35 Tage (FR-015)

**Decision**: Das ist eine Einstellung der Sicherung, Atlas Backup Policy bzw. gleichwertig.
`backup-restore.md` legt „mindestens und höchstens 35 Tage“ fest. Ein neuer Punkt in
`production-readiness.md` verlangt den Nachweis der eingestellten Policy. Code gibt es dafür
nicht.

## R18 Datenschutzhinweise

**Decision**: Die Entwürfe der Datenschutzhinweise aus 002 (`datenschutzhinweise-vera-konto`)
und 003 bekommen keine neuen Daten. Ergänzt wird aber die Tabelle der Speicherdauer um die Fristen
der Mandate (X+4, X+11), der Löschnachweise und der Lesezugriffe. Das geschieht als Entwurf unter
`specs/004-aufbewahrung-loeschung/drafts/`, und die Freigabe läuft wie P-16.

## R19 Sicherheitsereignisse: neue Typen

`DELETION_HOLD_SET`, `DELETION_HOLD_LIFT_REQUESTED`, `DELETION_HOLD_LIFT_REVOKED`,
`DELETION_HOLD_LIFTED`, `RETENTION_ACTION_REJECTED` (mit `action` und `reason`, für Sperren,
Freigabe und Bestätigung: ungültige Eingabe, bestehende Sperre oder fehlende erneute Anmeldung,
wie `INPUT_REJECTED`; fehlende Rolle protokolliert die Filterkette als `ACCESS_DENIED`), `RETENTION_APPROVAL_REQUESTED`, `RETENTION_APPROVED`,
`RETENTION_RUN_FAILED`, `RETENTION_RUN_MISSED`, `RETENTION_RESTRICTION_ENABLED`, `RETENTION_RESTORE_STARTED`,
`RETENTION_HOLDS_CONFIRMED`, `RETENTION_RESTORE_COMPLETED`. Details nur nach dem bestehenden
Muster (`[A-Z_]` oder Ziffern): `scope`, `mandateNumber`, `kind`, `count`. Nie mit Vermerk.
