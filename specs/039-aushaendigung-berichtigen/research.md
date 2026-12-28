# Research: Datum der Aushändigung berichtigen

Grundlage: Issue #176 mit den Antworten von Jochen, Stand `main` 2026-12-28 (`7c5654f`): `MandateVersions.close`,
`MandateService.revokeDirectDebit/recordObjection`, `MandateRepository.storeRevokedDirectDebit`, `RetentionFields`,
`ExportFormat`, Frontend `ObjectionDialog.tsx`, `HandoverField.tsx`, `MandateDetailPage.tsx`.

## R1 Tag des Abschlusses von Version 1

- **Decision**: Der Bezugstag ist `closedAt` der gespeicherten Version 1 in Europe/Berlin
  (`MandateVersionStore.find(mandateId, 1)`). Die Höchstzahl der Tage liefert `HandoverRules.maxDaysBeforeClosing` für
  diesen Tag.
- **Rationale**: Beide Werte sind schon gespeichert, Versionen sind unveränderlich. Es braucht kein neues Feld und keine
  Migration.
- **Alternatives considered**: Die Grenzen beim Abschluss am Mandat speichern: doppelte Daten und eine Migration.
  Rechnen ab heute: ließe Tage nach dem Abschluss zu und widerspricht dem Issue.

## R2 Eine Regel für Abschluss und Berichtigung

- **Decision**: Die Prüfung des Datums (`REQUIRED`, `FORMAT`, `DATE_RANGE`) wird aus `MandateVersions` in eine kleine Klasse
  `HandoverDates` ausgelagert. Abschluss und Berichtigung rufen sie mit ihrem Tag des Abschlusses auf.
- **Rationale**: „Dieselben Regeln“ (FR-002) gelten nur sicher, wenn es eine Stelle ist.
- **Alternatives considered**: Die Prüfung kopieren: läuft auseinander, sobald eine Stelle geändert wird.

## R3 Schnittstelle

- **Decision**: `GET` und `POST /api/mandates/{mandateId}/handover/correction`. `GET` liefert frühesten und spätesten
  erlaubten Tag, den heutigen Tag und die Dauer der Widerspruchsfrist in Tagen. `POST` verlangt Version, Bestätigung,
  Datum und Begründung und antwortet mit dem Mandat.
- **Rationale**: Der Dialog zeigt den Zeitraum und die Folge vor der Bestätigung (FR-004), ohne Regeln und Fristen im
  Browser zu wiederholen. Der heutige Tag kommt vom Server, damit die Uhr des Geräts nichts verfälscht. Datum und
  Begründung stehen im Body, nicht in der Adresse (FR-007). `GET` liest nichts Verschlüsseltes.
- **Alternatives considered**: Den Zeitraum in jede Antwort `Mandate` aufnehmen: ein Lesezugriff mehr bei jedem Öffnen für
  eine seltene Funktion. Eine Vorschau per `POST` je eingegebenem Datum wie bei der Kündigung: unnötige Aufrufe, weil
  die Folge nur eine Addition ist.

## R4 Speichern

- **Decision**: Ein eigener Schritt in `MandateService` nach dem Muster von `revokeDirectDebit`: zulässig für aktive und
  archivierte Mandate; Zähler `MANDATE_CHANGE`, Datum, Version, Zeitpunkt und Eintrag im Änderungsprotokoll in einer
  Transaktion. Das Repository setzt nur diese drei Felder und nur, wenn Version, Status und Schlüssel passen, ein Datum
  gespeichert ist und der Löschlauf nichts markiert hat.
- **Rationale**: Status, Kündigung, Inhalt und offene Version können sich dabei nicht ändern (FR-009).
- **Alternatives considered**: `replaceIfCurrent` für das ganze Dokument: schreibt mehr als nötig und kennt die Ausnahme
  für archivierte Mandate nicht.

## R5 Nachweis im Änderungsprotokoll

- **Decision**: Neue Vorgangsart `HANDOVER_CORRECTED` mit zwei Feldern: `documentsHandedOverOn` (alt, neu) und
  `documentsHandoverReason` (leer, Begründung). Beide Werte sind wie alle Werte mit dem Schlüssel des Mandats
  verschlüsselt. Das neue Feld gehört zur Klasse „nicht aufbewahrungspflichtig“.
- **Rationale**: Die Berichtigung ist von einer Änderung unterscheidbar (FR-006). Löschlauf und Export für die
  Finanzbehörde behandeln das Feld über die Klasse von selbst richtig (FR-013).
- **Alternatives considered**: `UPDATED` mit Begründung: nicht als Berichtigung erkennbar. Eigene Sammlung: neue Rechte und
  Löschregeln ohne Nutzen. Begründung in `details`: dort stehen Werte unverschlüsselt.

## R6 Export

- **Decision**: Vorgang `AUSHAENDIGUNG_BERICHTIGT`, Feld `unterlagenAusgehaendigtBegruendung` nur im Verlauf des
  Vollexports. Felder, die nur im Verlauf vorkommen, beachten künftig die Kennzeichnung „nur Vollexport“.
- **Rationale**: Ohne diese Kennzeichnung stünde der Feldname im Schema des Exports für die Finanzbehörde.

## R7 Begründung

- **Decision**: 1 bis 500 Zeichen ohne Rand-Leerraum, mehrzeilig, mit der vorhandenen Positivliste der Zeichen
  (`MandateInputValidator`). Die 500 ist eine technische Grenze und bleibt fest.
- **Rationale**: Dieselbe Regel wie bei Bemerkungen; keine zweite Positivliste.

## R8 Oberfläche

- **Decision**: Schaltfläche „Aushändigung berichtigen“ auf der Mandatsseite, wenn ein Datum gespeichert und Version 1
  abgeschlossen ist. Der Dialog hat zwei Schritte wie der Widerspruch: erst Datum und Begründung, dann eine Nachfrage mit
  altem und neuem Datum und der Folge.
- **Rationale**: Die Folge hängt vom eingegebenen Datum ab und wird erst dadurch lesbar; die Nachfrage ist die
  ausdrückliche Bestätigung (001 FR-072).

Eine eigene ADR ist nicht nötig: Die Entscheidungen folgen bestehenden Mustern (027, 030, 033) und stehen hier.
