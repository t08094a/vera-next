# Feature Specification: Datum der Aushändigung berichtigen

**Feature Branch**: `039-aushaendigung-berichtigen`

**Created**: 2026-12-28

**Status**: Draft

**Issue**: [#176](https://github.com/t08094a/vera-next/issues/176)

**Input**: User description: "Ein falsch erfasstes Datum ‚Unterlagen ausgehändigt am‘ lässt sich nachvollziehbar
berichtigen (Art. 16 DSGVO). Danach rechnet der Widerspruch mit dem richtigen Datum."

## Clarifications

### Session 2026-12-28 (Antworten von Jochen auf die offenen Fragen im Issue)

- Q: Wer darf berichtigen, die zuständige Vertrauensperson allein oder nur mit Freigabe? → A: Die Vertrauensperson,
  also ohne Freigabe (FR-001).
- Q: Ist die Berichtigung auch nach Ablauf der Widerspruchsfrist und bei gekündigten oder archivierten Mandaten
  möglich? → A: Ja (FR-009).
- Q: Gilt das ebenso für das Datum beim Wechsel des Versicherungsnehmers (#83)? → A: Ja (FR-014).

`/speckit-clarify` fand danach keine Frage mehr, die den Umfang ändert. Festgelegt statt gefragt: Die Berichtigung zählt
zu den Änderungen des Tages (FR-015); weitere Festlegungen stehen unter „Assumptions“.

## Ausgangslage

- Seit #163 wird das Datum beim Abschließen von Version 1 erfasst und ist danach unveränderlich (033 FR-006 bis
  FR-009).
- Am Datum hängt die Widerspruchsfrist (001 FR-068). Ist es falsch, lässt sich ein berechtigter Widerspruch
  womöglich nicht erfassen, oder ein verspäteter erscheint noch möglich.
- Der Dialog „Version abschließen“ weist nur darauf hin, dass das Datum nicht mehr änderbar ist.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Falsches Datum berichtigen (Priority: P1)

Die Vertrauensperson bemerkt, dass sie beim Abschließen von Version 1 ein falsches Datum eingetragen hat. Sie
wählt auf der Mandatsseite „Aushändigung berichtigen“, trägt das richtige Datum und eine Begründung ein, liest, was
sich dadurch für den Widerspruch ändert, und bestätigt.

**Why this priority**: Das ist der Kern des Rechts auf Berichtigung; ohne ihn bleibt die Widerspruchsfrist falsch.

**Independent Test**: Version 1 mit einem falschen Datum abschließen, das Datum berichtigen und danach einen
Widerspruch erfassen, der nur mit dem richtigen Datum möglich ist.

**Acceptance Scenarios**:

1. **Given** ein aktives Mandat mit erfasstem Datum, **When** die Vertrauensperson ein anderes gültiges Datum mit
   Begründung eingibt und bestätigt, **Then** zeigt die Mandatsseite das neue Datum, und der Widerspruch lässt sich
   bis zum 20. Tag nach dem neuen Datum erfassen.
2. **Given** der Dialog mit einem eingetragenen Datum, **Then** nennt er vor der Bestätigung, bis wann sich ein
   Widerspruch bisher und künftig erfassen lässt oder dass er nicht mehr möglich ist.
3. **Given** kein Datum, keine Begründung, dasselbe Datum wie bisher, ein Datum nach dem Tag des Abschlusses von
   Version 1 oder eines vor dem erlaubten Zeitraum, **When** die Berichtigung übermittelt wird, **Then** weist der
   Server sie ab und nichts ändert sich.
4. **Given** eine gespeicherte Berichtigung, **Then** stehen altes und neues Datum, Begründung, Benutzer und
   Zeitpunkt im Änderungsprotokoll.

---

### User Story 2 - Auch nach Fristablauf, Kündigung und Archivierung berichtigen (Priority: P2)

Das Recht auf Berichtigung endet nicht mit der Widerspruchsfrist. Die Vertrauensperson berichtigt das Datum auch
dann, wenn sich dadurch am Widerspruch nichts mehr ändert.

**Why this priority**: Betroffen sind weniger Fälle, die Richtigkeit der Daten ist aber geschuldet, solange sie
gespeichert sind.

**Independent Test**: Das Datum an einem gekündigten und an einem archivierten Mandat berichtigen; alle übrigen
Angaben des archivierten Mandats bleiben unveränderbar.

**Acceptance Scenarios**:

1. **Given** ein Mandat, dessen Widerspruchsfrist abgelaufen ist, **When** ein späteres gültiges Datum die Frist
   wieder öffnet, **Then** lässt sich ein Widerspruch wieder erfassen.
2. **Given** ein gekündigtes oder archiviertes Mandat mit erfasstem Datum, **When** die Vertrauensperson es
   berichtigt, **Then** gelingt es, Kündigung und Status bleiben, und der Dialog sagt vorher, dass weiterhin kein
   Widerspruch möglich ist.
3. **Given** ein Mandat ohne erfasstes Datum, auch ein aus dem Altsystem übernommenes oder ein nach der
   Aufbewahrungsfrist gekürztes, **Then** bietet die Mandatsseite keine Berichtigung an, und der Server weist sie ab.

### Edge Cases

- Grenztage: Der Tag des Abschlusses und der früheste erlaubte Tag davor sind gültig, je ein Tag daneben nicht
  (Kalendertage in Europe/Berlin).
- Version 1 liegt lange zurück: Es zählen der Tag ihres Abschlusses und die für diesen Tag eingestellte Höchstzahl der
  Tage, nicht der heutige Tag.
- Eine spätere Version ist in Bearbeitung: Die Berichtigung ist möglich und verändert diese Version nicht; Verwerfen
  der Version stellt das alte Datum nicht wieder her.
- Mehrere Berichtigungen nacheinander sind möglich; jede steht im Änderungsprotokoll.
- Zwei Fenster ändern dasselbe Mandat: Nur die erste Änderung gelingt, die zweite wird als veraltet abgewiesen.
- Der Zeitraum lässt sich nicht laden: Der Dialog zeigt eine Meldung und lässt keine Berichtigung zu. Lässt sich die
  Höchstzahl der Tage beim Speichern nicht lesen, scheitert die Berichtigung ganz; die Voreinstellung springt nicht
  still ein.
- Wird das Mandat während des Dialogs archiviert, gekürzt, eingeschränkt oder gelöscht, entscheidet der Stand beim
  Speichern.
- Jemand verschiebt die Frist absichtlich: VERA verhindert das innerhalb des erlaubten Zeitraums nicht, macht es aber
  durch Begründung und Änderungsprotokoll nachvollziehbar. Das verbleibende Risiko steht in `docs/risk-acceptance.md`.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Die zuständige Vertrauensperson MUSS ein erfasstes Datum „Unterlagen ausgehändigt am“ mit einer eigenen
  Funktion berichtigen können, ohne Freigabe durch andere. Das Mandatsformular und der Abschluss späterer Versionen
  DÜRFEN es weiterhin nicht ändern. Ändert 033 FR-007 bis FR-009 und SC-003.
- **FR-002**: Das neue Datum MUSS denselben Regeln genügen wie beim Abschluss (033 FR-007): nicht nach dem Tag, an dem
  Version 1 abgeschlossen wurde, und höchstens so viele Tage davor, wie die Einstellung für diesen Tag festlegt; beide
  Grenztage sind eingeschlossen (Europe/Berlin). Es MUSS sich vom gespeicherten Datum unterscheiden.
- **FR-003**: Die Berichtigung MUSS eine Begründung von 1 bis 500 Zeichen (ohne Leerraum am Rand) und eine ausdrückliche
  Bestätigung verlangen. Für die Begründung gelten die zulässigen Zeichen mehrzeiliger Angaben eines Mandats; sie wird nur
  als Text angezeigt und ausgegeben. Der Dialog weist darauf hin, dass keine Angaben hineingehören, die für die
  Berichtigung nicht nötig sind.
- **FR-004**: Vor der Bestätigung MUSS der Dialog bisheriges und neues Datum, den erlaubten Zeitraum und die Folge für
  den Widerspruch nennen: bis wann er sich bisher und künftig erfassen lässt, oder dass er nicht mehr möglich ist.
- **FR-005**: Der Server MUSS alle Angaben prüfen und eine ungültige Berichtigung ganz abweisen. Abgewiesene Eingaben
  hält er wie bisher als Sicherheitsereignis ohne die eingegebenen Werte fest.
- **FR-006**: Neues Datum und Eintrag im Änderungsprotokoll MÜSSEN zusammen gespeichert werden, ganz oder gar nicht. Der
  Eintrag MUSS als Berichtigung erkennbar sein und altes Datum, neues Datum, Begründung, Benutzer und Zeitpunkt enthalten.
- **FR-007**: Datum und Begründung DÜRFEN weder in Logs noch in Adressen, Sicherheitsereignissen oder im
  Browser-Speicher stehen.
- **FR-008**: Der Widerspruch (001 FR-068) MUSS nach der Berichtigung ausschließlich mit dem neuen Datum arbeiten. Seine
  Regeln und Fristen ändern sich nicht.
- **FR-009**: Die Berichtigung MUSS auch nach Ablauf der Widerspruchsfrist und bei gekündigten oder archivierten
  Mandaten möglich sein, solange das Datum gespeichert und das Mandat nicht in der Verarbeitung eingeschränkt ist. Sie
  ist damit eine weitere Ausnahme zu 001 FR-028; alle übrigen Angaben archivierter Mandate bleiben unveränderbar.
- **FR-010**: Ein Mandat ohne erfasstes Datum DARF über diesen Weg keines bekommen, auch kein aus dem Altsystem
  übernommenes (033 FR-013) und keines, dessen nicht pflichtige Angaben nach der Aufbewahrungsfrist gelöscht sind (004
  FR-003). Ein Datum DARF nicht entfernt werden können.
- **FR-011**: Fremde, gelöschte und unbekannte Mandate MÜSSEN sich wie überall gleich verhalten (001 FR-013).
- **FR-012**: Der Dialog „Version abschließen“ MUSS statt „nicht mehr änderbar“ darauf hinweisen, dass sich das Datum
  später nur mit Begründung berichtigen lässt. Ebenso sind die mitgelieferten Häufigen Fragen (038) anzupassen.
- **FR-013**: Der Vollexport (005) MUSS Berichtigungen mit Begründung im Verlauf enthalten, der Export für die
  Finanzbehörde nicht. Die Begründung wird zusammen mit dem Datum gelöscht (004 FR-003).
- **FR-014**: Dieselbe Funktion MUSS für das Datum gelten, das der Wechsel des Versicherungsnehmers (#83) erfasst,
  bezogen auf den Tag des Abschlusses der Version mit dem Wechsel. Umgesetzt wird das mit #83; bis dahin gibt es nur das
  Datum von Version 1.
  *(umgesetzt mit [042 FR-010](../042-versicherungsnehmer-wechsel/spec.md).)*
- **FR-015**: Eine Berichtigung MUSS zu den 20 Änderungen je Vertrauensperson und Tag zählen (001 FR-056).

### Key Entities

- **Aushändigung der Unterlagen**: Datum am Mandat, beim Abschluss von Version 1 gesetzt (033), danach nur durch eine
  Berichtigung änderbar; Bezug für den Widerspruch.
- **Berichtigung**: Eintrag im Änderungsprotokoll mit altem und neuem Datum, Begründung, Benutzer und Zeitpunkt;
  unveränderlich.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Vertrauensperson berichtigt ein falsches Datum ohne fremde Hilfe in unter 2 Minuten.
- **SC-002**: 100 % der Berichtigungen stehen mit altem und neuem Datum, Begründung, Benutzer und Zeitpunkt im
  Änderungsprotokoll.
- **SC-003**: Nach jeder Berichtigung stimmt der letzte Tag für den Widerspruch mit dem neuen Datum überein.
- **SC-004**: Außer dem Abschluss von Version 1 und der Berichtigung setzt oder ändert kein Weg das Datum.
- **SC-005**: Kein Datum und keine Begründung erscheint in Logs, Adressen, Sicherheitsereignissen oder im Browser-Speicher.

## Assumptions

- „Berichtigung auch nach Ablauf: ja“ (Jochen, 2026-12-28) gilt für die ganze Frage im Issue, also auch für gekündigte
  und archivierte Mandate.
- Berichtigt wird nur das Datum selbst. Ein schon erfasster Widerspruch hat das Mandat gelöscht (001 FR-068) und lässt
  sich nicht berichtigen.
- Die Mandatsseite zeigt nur das aktuelle Datum. Frühere Werte stehen im Änderungsprotokoll, das wie bisher über den
  Vollexport lesbar ist.
- Es genügt die normale Anmeldung, wie bei Kündigung und Widerspruch.
- Es zählt der Eintrag der Höchstzahl der Tage, der beim Berichtigen für den Tag des Abschlusses hinterlegt ist.
- Version 1 von Testmandaten aus der Zeit vor 020 gilt als am Tag der Anlage abgeschlossen; der Zeitraum rechnet sich ab
  diesem Tag.
- Zweck, Empfänger und Speicherdauer des Datums ändern sich nicht. Die Begründung ist neu, freiwillig im Wortlaut, und
  folgt dem Datum (docs/data-retention.md).

## Out of Scope

- Wechsel des Versicherungsnehmers (#83); er übernimmt FR-014.
- Nachträgliches Erfassen eines fehlenden Datums.
- Benachrichtigung des Mitglieds oder der Geschäftsstelle über die Berichtigung.
- Freigabe durch eine zweite Person.
