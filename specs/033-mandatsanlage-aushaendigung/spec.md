# Feature Specification: Mandatsanlage mit Entwurf und Aushändigung

**Feature Branch**: `033-mandatsanlage-aushaendigung`

**Created**: 2026-12-27

**Status**: Implemented

**Issue**: [#163](https://github.com/t08094a/vera-next/issues/163)

**Input**: User description: "Mandatsanlage: Versicherungssummen erst im Entwurf, Aushändigung der
Unterlagen beim Abschließen, Name im Titel. Bei der Anlage eines Mandats werden nur die Angaben
erfasst, die zu diesem Zeitpunkt vorliegen. Versicherungssummen und die Aushändigung der Unterlagen
folgen dort, wo sie im Ablauf anfallen: die Summen im Entwurf, die Aushändigung beim Abschließen der
Version. Außerdem ist auf der Mandatsseite sofort erkennbar, um wen es geht."

## Clarifications

### Session 2026-12-27 (Entscheidungen von Jochen im Issue)

- Q: Ist das Datum der Aushändigung beim Abschließen Pflicht? → A: Ja.
- Q: Bei welchen Versionen? → A: Bei der ersten Version und beim Wechsel des Versicherungsnehmers
  (Wechsel: #83, nicht Teil dieses Features).
- Q: Werden bestehende Versionen übernommen? → A: Nicht nötig, es gibt nur Testversionen.
- Q: Darf Version 1 mit 0,00 € in den Summen 5 bis 7 abgeschlossen werden? → A: Ja.
- Q: In welchem Zeitraum darf das Datum liegen? → A: Höchstens 20 Tage vor dem Abschluss, nicht in der
  Zukunft; die Frist ab der Anlage (001 FR-071) entfällt. Die 20 Tage sind eine Voreinstellung und
  werden mit Gültigkeitsdatum in den Einstellungen gepflegt.

### Session 2026-12-27 (nachgeholtes `/speckit-clarify` und Checkliste `security.md`)

- Q: Welcher Tag zählt, wenn der Dialog über Mitternacht offen steht? → A: Der Tag, an dem der Server den
  Abschluss speichert (FR-007).
- Q: Was gilt, wenn die Höchstzahl der Tage nicht gelesen werden kann? → A: Der Abschluss scheitert ganz;
  die Voreinstellung springt nicht still ein (Edge Cases).
- Q: Wirkt eine geänderte Höchstzahl auf bereits erfasste Daten? → A: Nein (FR-010).
- Q: Wird das Datum auch bei Mandaten aus dem Altsystem verlangt, wenn Version 1 abgeschlossen wird? → A
  (Jochen, Rückfrage vom 2026-12-27): Gar nicht abfragen; ein Widerspruch ist dort nie erfassbar (FR-013).

## Ausgangslage

- „Neues Mandat“ zeigt alle Versicherungssummen: 1 bis 4 zur Anzeige mit 0,00 € (017 FR-005), 5 bis 7
  als Pflichtfelder (001 FR-016).
- An den Summen 5 bis 7 steht der Hinweis „nur ein Betrag, keine Positionen“ (012, 017).
- „Unterlagen ausgehändigt am“ ist ein freiwilliges Feld des Mandatsformulars (001 FR-017) und nur bis
  20 × 24 Stunden nach der Anlage erfassbar (001 FR-071). Ausgehändigt wird aber erst kurz vor der
  Unterschrift.
- Der Widerspruch (001 FR-068) setzt eine erfasste Aushändigung voraus.
- Die Überschrift der Mandatsseite lautet nur „Mandat 123“.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Mandat ohne Versicherungssummen anlegen (Priority: P1)

Die Vertrauensperson legt ein Mandat an und trägt nur ein, was sie schon weiß. Versicherungssummen
kommen dort nicht vor. Sie erfasst sie danach im Entwurf von Version 1.

**Why this priority**: Jede Anlage ist betroffen; heute muss die Vertrauensperson Beträge eintragen, die
sie noch nicht kennt.

**Independent Test**: Ein Mandat anlegen, ohne Beträge zu sehen; danach zeigt das Mandat alle neun Summen
mit 0,00 €, und im Entwurf lassen sich 5 bis 7 eintragen.

**Acceptance Scenarios**:

1. **Given** das Formular „Neues Mandat“, **Then** enthält es keine Versicherungssumme, weder als Eingabe
   noch als Anzeige.
2. **Given** alle übrigen Pflichtangaben, **When** die Vertrauensperson das Mandat anlegt, **Then** stehen
   alle neun Summen und beide Gesamtsummen auf 0,00 €.
3. **Given** ein Mandat mit Version 1 in Bearbeitung, **When** die Vertrauensperson es bearbeitet, **Then**
   kann sie die Summen 5 bis 7 eintragen; 1 bis 4 ergeben sich weiter aus den Positionen.
4. **Given** das Formular zum Bearbeiten, **Then** steht an den Summen 5 bis 7 kein Hinweis „nur ein
   Betrag, keine Positionen“.

---

### User Story 2 - Aushändigung beim Abschließen von Version 1 erfassen (Priority: P1)

Kurz vor der Unterschrift händigt die Vertrauensperson Versicherungsschein und Satzung aus. Beim
Abschließen von Version 1 trägt sie das Datum ein; es wird zusammen mit dem Abschluss gespeichert.

**Why this priority**: An der Aushändigung hängt die Widerspruchsfrist. Heute lässt sich das Datum nur in
den ersten 20 Tagen nach der Anlage erfassen und fehlt sonst dauerhaft.

**Independent Test**: Version 1 eines Mandats ohne Datum, mit einem zu alten, einem künftigen und einem
gültigen Datum abschließen; nur das gültige gelingt, danach lässt sich ein Widerspruch erfassen.

**Acceptance Scenarios**:

1. **Given** das Mandatsformular beim Anlegen oder Bearbeiten, **Then** enthält es „Unterlagen
   ausgehändigt am“ nicht.
2. **Given** Version 1 in Bearbeitung, **When** die Vertrauensperson „Version abschließen“ wählt, **Then**
   verlangt der Dialog „Unterlagen ausgehändigt am“ als Pflichtfeld und weist darauf hin, dass sich das Datum
   danach nur noch mit Begründung berichtigen lässt.
3. **Given** ein gültiges Datum, **When** sie abschließt, **Then** sind Abschluss und Datum gemeinsam
   gespeichert und protokolliert; scheitert der Abschluss, ist auch das Datum nicht gespeichert.
4. **Given** kein Datum, ein künftiges oder eines vor dem erlaubten Zeitraum, **When** der Abschluss von
   Version 1 übermittelt wird, **Then** weist der Server ihn ab und nichts ändert sich.
5. **Given** ein vor mehr als 20 Tagen angelegtes Mandat mit Version 1 in Bearbeitung, **When** die
   Vertrauensperson mit gültigem Datum abschließt, **Then** gelingt es.
6. **Given** Version 2 oder später, **When** die Vertrauensperson abschließt, **Then** wird kein Datum
   verlangt, und das gespeicherte bleibt unverändert.
7. **Given** Version 1 mit 0,00 € in den Summen 5 bis 7, **When** sie mit gültigem Datum abgeschlossen
   wird, **Then** gelingt es.
8. **Given** Version 1 eines aus dem Altsystem übernommenen Mandats, **When** die Vertrauensperson
   abschließt, **Then** fragt der Dialog nicht nach der Aushändigung, und der Abschluss gelingt ohne Datum.

---

### User Story 3 - Mandatsnummer und Name im Titel (Priority: P2)

Auf der Mandatsseite steht in der Überschrift neben der Nummer der Name oder die Firma des
Versicherungsnehmers.

**Why this priority**: Vermeidet Verwechslungen beim Wechsel zwischen Mandaten, ändert aber keine Daten.

**Independent Test**: Ein Mandat anlegen; die geöffnete Mandatsseite nennt Nummer und Namen, Adresszeile
und Fenstertitel nennen den Namen nicht.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit Person oder Firma, **When** die Mandatsseite geöffnet wird, auch direkt nach
   der Anlage, **Then** zeigt die Überschrift Mandatsnummer und Name.
2. **Given** die geöffnete Mandatsseite, **Then** steht der Name weder in der Adresse noch im Titel des
   Browserfensters.

---

### User Story 4 - Zeitraum der Aushändigung pflegen (Priority: P3)

Ein Administrator legt fest, wie viele Tage die Aushändigung höchstens vor dem Abschluss liegen darf, und
ab wann eine geänderte Zahl gilt.

**Why this priority**: Die Voreinstellung genügt zum Start; eine geänderte Satzung oder Rechtslage soll
aber keine neue Programmversion brauchen.

**Independent Test**: Ab einem Tag eine andere Zahl eintragen; vor diesem Tag gilt die alte, ab dann die
neue Grenze.

**Acceptance Scenarios**:

1. **Given** noch keine Änderung, **Then** gelten 20 Tage.
2. **Given** eine erneute Anmeldung, **When** der Administrator ab einem Datum eine andere Zahl speichert,
   **Then** gilt sie für Abschlüsse ab diesem Tag, und der Änderungsverlauf nennt alten und neuen Stand.
3. **Given** eine ungültige Eingabe oder ein veralteter Stand, **When** gespeichert wird, **Then** weist
   der Server sie ab und nichts ändert sich.

### Edge Cases

- Grenztage: Ein Datum genau am Tag des Abschlusses und eines genau 20 Tage davor sind gültig (Kalendertage
  in Europe/Berlin), 21 Tage davor und morgen nicht.
- Ein Mandat aus dem Altsystem beginnt mit Version 1 in Bearbeitung; beim Abschließen wird die Aushändigung
  nicht abgefragt (FR-013). Dasselbe gilt für ein in VERA angelegtes Mandat, das eine Datei aus dem Altsystem
  ersetzt (024 FR-010).
- Vor dem Abschluss von Version 1 gibt es keine erfasste Aushändigung und damit keinen Widerspruch; ein
  falsch angelegtes Mandat wird als Fehlanlage gelöscht (001 FR-066).
- Ein vor der Umstellung gesicherter Entwurf des Formulars kann noch Summen oder ein Datum enthalten. Beim
  Fortsetzen der Anlage werden sie weder gezeigt noch übermittelt. Beim Fortsetzen einer Bearbeitung entfällt nur
  das Datum; die Summen 5 bis 7 bleiben.
- Wird bei der Anlage oder einer Änderung über die Schnittstelle ein Datum der Aushändigung mitgeschickt, weist
  der Server die Anfrage ab. Versicherungssummen dürfen bei der Anlage fehlen, werden sonst aber wie bisher geprüft.
- Wird bei Version 2 oder später oder bei einem übernommenen Mandat ein Datum mitgeschickt, weist der Server den Abschluss ab, statt es still
  zu übergehen.
- Zwei Fenster schließen dieselbe Version ab: Nur eines gelingt (020 FR-001); das Datum des anderen wird
  nicht gespeichert.
- Lässt sich die Höchstzahl der Tage beim Abschluss nicht lesen, scheitert der Abschluss ganz; die
  Voreinstellung gilt nur, solange nie etwas gespeichert wurde. Fehlt sie nur dem Dialog, nennt er keine Zahl;
  der Server entscheidet.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: „Neues Mandat“ DARF keine Versicherungssumme enthalten, weder als Eingabe noch als Anzeige.
  Ändert 001 FR-016 und 017 FR-005.
- **FR-002**: Ein Mandat MUSS sich ohne Versicherungssummen anlegen lassen, auch über die Schnittstelle;
  danach stehen alle neun Summen auf 0,00 €. Bei einer Änderung bleiben die Summen Pflicht, damit eine
  fehlende Angabe nie gespeicherte Beträge löscht.
- **FR-003**: Die Summen 5 bis 7 MÜSSEN in einer Version „in Bearbeitung“ erfassbar sein; 1 bis 4 ergeben
  sich weiter aus den Positionen (017 FR-001). Version 1 MUSS sich auch mit 0,00 € abschließen lassen.
- **FR-004**: Der Hinweis „nur ein Betrag, keine Positionen“ MUSS überall entfallen.
- **FR-005**: „Unterlagen ausgehändigt am“ DARF weder beim Anlegen noch beim Bearbeiten eines Mandats
  erfassbar sein, auch nicht über die Schnittstelle. Ändert 001 FR-017 und 020 FR-004.
- **FR-006**: Der Abschluss von Version 1 MUSS, außer bei übernommenen Mandaten (FR-013), das Datum der Aushändigung verlangen und es zusammen mit dem
  Abschluss speichern und protokollieren, ganz oder gar nicht. Abschließen darf wie in 020 nur die
  zuständige Vertrauensperson.
  Ändert 020 FR-005.
- **FR-007**: Das Datum DARF nicht in der Zukunft und höchstens so viele Tage vor dem Tag des Abschlusses
  liegen, wie die Einstellung für diesen Tag festlegt; beide Grenztage sind eingeschlossen (Europe/Berlin).
  Es zählt der Tag, an dem der Server den Abschluss speichert. Der Server MUSS den Abschluss sonst abweisen und
  das wie jede abgewiesene Eingabe als Sicherheitsereignis ohne den eingegebenen Wert festhalten. Die Frist ab der Anlage entfällt. Ersetzt 001 FR-071.
  Dieselbe Regel gilt für eine spätere Berichtigung ([039 FR-002](../039-aushaendigung-berichtigen/spec.md)).
  *(ergänzt durch [042 FR-008](../042-versicherungsnehmer-wechsel/spec.md): ebenso bei einer Version mit Wechsel des Versicherungsnehmers.)*
- **FR-008**: Beim Abschluss späterer Versionen DARF kein Datum verlangt oder angenommen werden; ein
  gespeichertes bleibt unverändert. Ausnahme ist der Wechsel des Versicherungsnehmers (#83).
- **FR-009**: Der Dialog MUSS darauf hinweisen, dass sich das Datum nach dem Speichern nur noch mit Begründung
  berichtigen lässt, und den erlaubten Zeitraum nennen. *(geändert durch [039 FR-012](../039-aushaendigung-berichtigen/spec.md))*
- **FR-010**: Administratoren MÜSSEN die Höchstzahl der Tage mit Gültigkeitsdatum pflegen können, mit
  Änderungsverlauf, erneuter Anmeldung und Sicherheitsereignis wie die übrigen Einstellungen (013, 019).
  Voreinstellung: 20 Tage. Eine Änderung wirkt nur auf Abschlüsse danach, nie auf ein erfasstes Datum.
- **FR-011**: Der Widerspruch (001 FR-068) MUSS unverändert mit dem erfassten Datum arbeiten.
- **FR-012**: Die Überschrift der Mandatsseite MUSS Mandatsnummer und Name bzw. Firma des
  Versicherungsnehmers zeigen. Der Name DARF weder in der Adresse noch im Titel des Browserfensters stehen.
- **FR-013**: Beim Abschluss von Version 1 eines aus dem Altsystem übernommenen Mandats (024) DARF kein Datum
  der Aushändigung verlangt oder angenommen werden; der Dialog zeigt das Feld nicht. Damit ist dort kein
  Widerspruch erfassbar. Ob ein Mandat übernommen ist, DARF nur die Übernahme selbst festlegen. Das gilt auch
  für Mandate, die vor der Einführung übernommen wurden und deren Version 1 noch offen ist.

### Key Entities

- **Aushändigung der Unterlagen**: Datum am Mandat, einmal beim Abschluss von Version 1 gesetzt, danach
  nur mit Begründung berichtigt (039); Bezug für den Widerspruch.
- **Zeitraum der Aushändigung**: Einstellung aus Einträgen „ab Tag X höchstens N Tage“; ein Eintrag gilt,
  bis der nächste beginnt.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ein Mandat lässt sich in 100 % der Fälle ohne Angabe eines Betrags anlegen.
- **SC-002**: Jede ab der Einführung abgeschlossene Version 1 eines in VERA angelegten Mandats hat ein gültiges
  Datum der Aushändigung, keine eines übernommenen Mandats.
- **SC-003**: Kein Weg außer dem Abschluss von Version 1 setzt das Datum, und kein Weg außer der Berichtigung mit
  Begründung ([039 FR-001](../039-aushaendigung-berichtigen/spec.md)) ändert ein gespeichertes.
- **SC-004**: Auf jeder Mandatsseite stehen Nummer und Name in der Überschrift, in keiner Adresse und
  keinem Fenstertitel der Name.
- **SC-005**: Eine geänderte Höchstzahl der Tage wirkt ab ihrem Gültigkeitsdatum ohne neue Programmversion.

## Assumptions

- Es gibt nur Testversionen; bereits abgeschlossene Versionen ohne Datum bleiben, wie sie sind.
- Vor der Umstellung übernommene Testmandate mit offener Version 1 werden an ihrer Anlage aus dem Altsystem
  erkannt (024 FR-013). Ein dort schon eingetragenes Datum der Aushändigung bleibt stehen; nur dann ist auch dort ein
  Widerspruch erfassbar (Ausnahme zu FR-013 und SC-002).
- Nicht erkennbar sind Testmandate, die in VERA angelegt und vor der Umstellung durch eine Datei ersetzt wurden:
  Das Änderungsprotokoll zeigt nur eine Änderung. Für sie gilt FR-006.
- Hat ein Testmandat mit offener Version 1 schon ein Datum aus der Zeit vor der Umstellung, ersetzt es das
  Datum des Abschlusses.
- Ein falsch erfasstes Datum berichtigt eine eigene Funktion (Art. 16 DSGVO,
  [#176](https://github.com/t08094a/vera-next/issues/176), Entscheidung von Jochen, 2026-12-27); sie folgte mit
  [039](../039-aushaendigung-berichtigen/spec.md).
- Neu gespeichert wird nur das technische Kennzeichen „übernommen“ an der offenen Version, ohne Personenbezug und
  nur bis zum Abschluss von Version 1 (docs/data-retention.md).
- Zweck, Empfänger und Speicherdauer des Datums ändern sich nicht (docs/data-retention.md); das Verzeichnis der
  Verarbeitungstätigkeiten und die Datenschutzhinweise bleiben, wie sie sind.
- Die Höchstzahl der Tage liegt zwischen 1 und 365; das ist eine technische Schutzgrenze.

## Out of Scope

- Wechsel des Versicherungsnehmers mit eigener Aushändigung (#83).
- Berichtigung eines falsch erfassten Datums der Aushändigung (#176, umgesetzt mit 039).
- Anlagen zum Antrag (#72).
- Fristen des Widerspruchs (14 und 20 Tage, 001 FR-068).
