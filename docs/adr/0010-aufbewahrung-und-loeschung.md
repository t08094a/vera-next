# ADR 0010: Aufbewahrung und Löschung

**Status**: Angenommen (Feature 004-aufbewahrung-loeschung; Grundlage research R1–R14, R17)

## Kontext

Bisher bewahrte VERA Mandate, Änderungsprotokoll, Sicherheitsereignisse und Lesezugriffe
unbegrenzt auf. Feature 004 löscht sie nach festen Fristen (Spec FR-001 bis FR-016). Die
Anwendungsrolle `veraApp` darf nach ADR 0006 nichts aus Mandaten und Protokollen entfernen;
diese Zusicherung soll bleiben.

## Entscheidung

- **Eigener Prozess, eigene Rolle**: Den Löschlauf führt `RetentionApplication run` aus,
  derselbe Artefakt wie Anwendung und Wartungswerkzeug, ohne Web-Server. Der Zeitplaner der
  Plattform startet ihn täglich (02:30 Europe/Berlin). Er verbindet sich mit dem Benutzer
  `vera_retention` (Rolle `veraRetention`, `deploy/mongodb/retention-role.js`). Die Webanwendung
  hat diese Zugangsdaten nie und bleibt ohne Rechte zum Entfernen (research R1, R2).
- **Fristen werden berechnet, nicht gespeichert**: aus Vertragsende bzw. Löschzeitpunkt; der
  1.1. gilt in Europe/Berlin (R3). Eine wiederhergestellte Sicherung ergibt dieselben
  Fälligkeiten.
- **Gestaffelt**: ab 1.1. X+4 entfallen die nicht pflichtigen Angaben aus Mandat und
  Protokollwerten (`REDUCE`, mit demselben Datenschlüssel neu verschlüsselt); ab 1.1. X+11 wird
  das Mandat zum Grabstein (nur Nummer, Kennzeichen „gelöscht“, Version) und sein Protokoll
  entfernt (`ERASE`); Reste von Fehlanlagen und Widersprüchen nach drei vollen Jahren
  (`ERASE_RESIDUE`). Je Mandat eine Transaktion (R4 bis R7).
- **Löschnachweise** ohne Inhalt und ohne Vertrauensperson, gelöscht ab 1.1. des vierten
  Folgejahres (R8).
- **Sicherheitsereignisse und Lesezugriffe**: TTL-Index auf `occurredAt` mit 731 Tagen, ohne
  Löschlauf und ohne Recht einer Rolle (R9).
- **Löschsperren** setzen nur Administratoren, je Mandatsnummer ohne Prüfung auf Existenz oder
  für die Instanz. Eine Aufhebung wirkt frühestens nach 7 Tagen und erst, wenn der Löschlauf sie
  selbst so lange kennt (`retention_observations.liftObservations`, auf das die Webanwendung
  keinen Zugriff hat; MongoDB vergibt Rechte nicht je Feld). Ein Wächterdokument (`retention_state/guard`) macht Sperre und Löschung gegeneinander
  sicher (R5a, R10).
- **Freigabe**: der erste Lauf und Läufe mit mehr als 100 Mandaten warten auf die Freigabe eines
  Administrators mit erneuter Anmeldung; angezeigt werden nur Zahlen (R11).
- **Wiederherstellung**: `RetentionApplication restored` sperrt `/api/mandates/**` mit
  `503 RESTORE_IN_PROGRESS`, bis ein Administrator die Löschsperren bestätigt hat und der Lauf
  alle fälligen Löschungen nachgeholt hat (R12). Sicherungen höchstens 35 Tage (R17).
- **Überwachung**: die Webanwendung meldet einen seit 36 Stunden ausgebliebenen Lauf (R13).
- **Einschränkung** ist umgesetzt, aber hinter `vera.retention.restriction-enabled` (Standard
  aus), bis der Export an die Finanzbehörde in Betrieb ist (R14).

## Folgen

- Die Plattform braucht einen täglichen Zeitplaner (production-readiness P-19) und eine
  Backup-Policy von höchstens 35 Tagen (P-20).
- Beim ersten Anlegen des TTL-Index entfernt die Datenbank einmalig alle Sicherheitsereignisse
  und Lesezugriffe, die älter als 731 Tage sind. Das ist gewollt und in den Release-Hinweisen
  genannt (docs/release-notes.md).
- Eine übernommene Webanwendung kann eine Freigabe oder die Bestätigung nach einer
  Wiederherstellung vortäuschen und so fällige, nicht gesperrte Daten früher löschen lassen
  (Risikoakzeptanz R-17, Spec FR-020).
- Der Löschlauf schreibt keine Einträge ins Änderungsprotokoll; den Nachweis bildet der
  Löschnachweis (Spec FR-019).

## Verworfen

`@Scheduled` in der Webanwendung mit Entfernrechten oder mit zweiter Verbindung (hebt ADR 0006
auf), Befehl im Wartungswerkzeug (andere Rechte, nicht automatisch), nur TTL-Indizes (keine
Sperren, Freigabe oder Teil-Löschung), gespeicherte Fristen (veralten, manipulierbar), eigene
Sammlung zur Reservierung der Nummern (zweite Wahrheit neben `sequences`), TTL für
Löschnachweise (beachtet keine Sperren), Ausblenden fälliger Mandate beim Lesen nach einer
Wiederherstellung (Modulzyklus).
