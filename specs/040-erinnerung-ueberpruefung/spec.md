# Feature Specification: Erinnerung an die Überprüfung der Versicherungssummen

**Feature Branch**: `040-erinnerung-ueberpruefung`

**Created**: 2026-12-28

**Status**: Draft

**Issue**: [#82](https://github.com/t08094a/vera-next/issues/82)

**Input**: User description: "VERA erinnert die Vertrauensperson, die Versicherungssummen eines Mandats zu prüfen. So lässt
sich eine Unterversicherung vermeiden."

## Clarifications

### Session 2026-12-28

- Q: Ab wann soll VERA erinnern (Frist und Abweichung beim Erntewert)? → A (Jochen): 5 Jahre oder 20 % beim
  Erntewert, als Startwerte, die Administratoren ändern können (FR-010).
- Q: Wie lange ruht ein Hinweis nach „besprochen, keine Änderung“? → A (Jochen): Immer 1 Jahr. VERA erinnert nach
  einem Jahr wieder, unabhängig von der Frist nach einer Version (FR-002, FR-007). Als fachliche Frist steht auch dieses Jahr mit
  Gültigkeitsdatum in den Einstellungen (FR-010, Konstitution). Verändern sich die Getreidepreise seit diesem Tag erneut
  deutlich, erscheint der Hinweis früher (FR-003).

## Ausgangslage

- Versicherungssummen veralten: Preise steigen, der Betrieb verändert sich. Bei einem Schaden führt eine Unterversicherung zu
  einer geringeren Entschädigung (008).
- Seit 020 hat jedes Mandat abgeschlossene Versionen. Der Tag des letzten Abschlusses sagt, wann die Summen zuletzt
  festgelegt wurden. VERA wertet ihn bisher nicht aus.
- Seit 014 übernimmt VERA Preise für Getreide aus dem LfL-Preistelegramm als Orientierung. Der Abruf ist ausgeschaltet, bis
  die Einwilligung der LfL vorliegt (R-21).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Fällige Mandate sehen (Priority: P1)

Die Vertrauensperson sieht auf „Meine Mandate“, wie viele ihrer Mandate zur Überprüfung fällig sind. Sie öffnet die Liste,
liest zu jedem Mandat den Grund und springt von dort in das Mandat. Dort steht derselbe Hinweis, und sie legt daraus direkt
eine neue Version an.

**Why this priority**: Das ist die Erinnerung selbst; ohne sie veralten Summen unbemerkt.

**Independent Test**: Ein Mandat, dessen letzte Version älter als die Frist ist, steht mit Grund in der Liste; ein jüngeres
nicht. Aus dem Hinweis am Mandat entsteht eine neue Version, nach deren Abschluss das Mandat nicht mehr in der Liste steht.

**Acceptance Scenarios**:

1. **Given** eine Frist von 5 Jahren und ein laufendes Mandat, dessen letzte Version vor genau 5 Jahren abgeschlossen wurde,
   **When** die Vertrauensperson „Meine Mandate“ öffnet, **Then** nennt ein Hinweis die Zahl der fälligen Mandate und führt zur
   Liste „Zur Überprüfung fällig“ mit Mandatsnummer, Versicherungsnehmer, Tag der letzten Überprüfung und Grund.
2. **Given** ein Mandat, dessen letzte Version einen Tag jünger als die Frist ist, **Then** steht es nicht in der Liste und
   trägt keinen Hinweis.
3. **Given** ein fälliges Mandat, **When** die Vertrauensperson es öffnet und im Hinweis „Neue Version anlegen“ wählt,
   **Then** ist eine neue Version in Bearbeitung, ohne weiteren Zwischenschritt.
4. **Given** ein fälliges Mandat mit offener Version, **Then** bleibt es in der Liste, gekennzeichnet mit der Nummer der
   Version in Bearbeitung; erst der Abschluss erledigt den Hinweis.
5. **Given** kein fälliges Mandat, **Then** sagt die Liste das ausdrücklich.

---

### User Story 2 - Hinweis zurückstellen (Priority: P1)

Die Vertrauensperson bespricht die Summen mit dem Mitglied, und es bleibt alles, wie es ist. Sie hält das am Mandat mit einem
kurzen Vermerk fest. Der Hinweis ruht ein Jahr.

**Why this priority**: Ohne diese Möglichkeit müsste sie eine Version ohne Änderung anlegen, was VERA ablehnt (020), und der
Hinweis bliebe für immer stehen.

**Independent Test**: An einem fälligen Mandat „Überprüft, keine Änderung“ mit Vermerk bestätigen; das Mandat verschwindet
aus der Liste, und Vermerk, Benutzer und Zeitpunkt stehen im Änderungsprotokoll.

**Acceptance Scenarios**:

1. **Given** ein fälliges Mandat ohne offene Version, **When** die Vertrauensperson „Überprüft, keine Änderung“ mit dem Vermerk
   „Mit dem Mitglied besprochen“ bestätigt, **Then** verschwindet der Hinweis, die Mandatsseite nennt den Tag der letzten
   Überprüfung, und nach genau einem Jahr ist das Mandat wieder fällig, einen Tag vorher noch nicht.
2. **Given** kein Vermerk oder einer mit mehr als 500 Zeichen, **When** sie bestätigt, **Then** weist der Server ihn ab, und der
   Hinweis bleibt.
3. **Given** ein nicht fälliges Mandat, eines mit offener Version oder ein archiviertes, **Then** bietet VERA das
   Zurückstellen nicht an, und der Server weist es ab.

---

### User Story 3 - Hinweis bei veränderten Getreidepreisen (Priority: P2)

Die Preise für Getreide haben sich seit der letzten Überprüfung deutlich verändert. VERA nennt die Mandate, deren Erntewert
dadurch spürbar abweicht, auch wenn die Frist noch nicht abgelaufen ist.

**Why this priority**: Der Erntewert veraltet schneller als andere Summen. Der Auslöser wirkt aber erst, wenn der Abruf der
Preise eingeschaltet ist.

**Independent Test**: Mit einem Preisstand vom Tag der letzten Überprüfung und einem neuen, um 25 % höheren erscheint ein
Mandat mit reinem Getreide-Erntewert in der Liste; eines ohne Erntewert nicht.

**Acceptance Scenarios**:

1. **Given** eine Abweichung ab 20 % und Getreidepreise, die seit der letzten Überprüfung um 25 % gestiegen sind, **When** ein
   Mandat nur Getreide im Erntewert hat, **Then** steht es mit dem Grund „Erntewert“ samt Richtung, Prozentzahl und beiden
   Preisständen in der Liste.
2. **Given** dieselben Preise und ein Mandat, dessen Erntewert nur zu einem Drittel aus Getreide besteht, **Then** weicht der
   gesamte Erntewert um weniger als 20 % ab, und es erscheint kein Hinweis.
3. **Given** kein übernommener Preisstand vom Tag der letzten Überprüfung oder kein neuerer, **Then** gibt es keinen Hinweis
   aus diesem Grund.

---

### User Story 4 - Frist und Schwellwert festlegen (Priority: P2)

Der Administrator legt fest, nach wie vielen Jahren VERA erinnert und ab welcher Abweichung des Erntewerts.

**Why this priority**: Fachliche Grenzwerte gehören in die Einstellungen; mit den Startwerten funktioniert VERA schon vorher.

**Independent Test**: Die Frist auf 2 Jahre ändern; ein Mandat mit einer 2 Jahre alten Version wird fällig, und die Änderung
steht im Verlauf der Organisation.

**Acceptance Scenarios**:

1. **Given** keine gespeicherte Einstellung, **Then** gelten 5 Jahre, 1 Jahr nach dem Zurückstellen und 20 %.
2. **Given** ein Eintrag mit 2 Jahren ab heute, **When** der Administrator nach erneuter Anmeldung speichert, **Then** gilt er
   sofort für alle Vertrauenspersonen; ein Eintrag ab einem späteren Tag erst ab diesem Tag.
3. **Given** 0 oder 11 Jahre, 4 oder 101 Prozent, ein doppelter Tag oder kein Eintrag ab dem 01.01.1900, **When** er speichert,
   **Then** weist der Server die Änderung mit einer Meldung am Feld ab.

### Edge Cases

- Letzte Version am 29.02. abgeschlossen: Fällig ist das Mandat in Jahren ohne diesen Tag am 28.02.
- Mandat ohne abgeschlossene Version (neu angelegt oder aus dem Altsystem übernommen, Version 1 offen): kein Hinweis, die
  Summen werden gerade festgelegt.
- Gekündigte und archivierte Mandate: kein Hinweis, auch vor dem Vertragsende.
- Die offene Version wird verworfen: Das Mandat bleibt fällig. Ein vorher gespeicherter Tag der Überprüfung bleibt erhalten.
- Frist und Erntewert treffen zugleich zu: ein Listeneintrag mit beiden Gründen.
- Der Erntewert ist 0,00 € oder ohne Getreide und Futterzukauf: kein Hinweis aus diesem Grund.
- Ein Preisstand enthält nicht alle Getreidearten: Verglichen werden nur Arten, die in beiden Ständen stehen.
- Zwei Fenster: Eine zweite Bestätigung auf veraltetem Stand wird abgewiesen.
- Ein Mandat lässt sich nicht entschlüsseln: Die übrigen erscheinen, und die Liste nennt die Zahl der nicht lesbaren.
- Lassen sich Einstellung oder Preise nicht lesen, zeigt VERA eine Fehlermeldung statt einer scheinbar leeren Liste. Die
  Mandatsseite bleibt benutzbar.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Ein Mandat MUSS als „zur Überprüfung fällig“ gelten, wenn es aktiv und nicht gekündigt ist, mindestens eine
  abgeschlossene Version hat und mindestens ein Grund nach FR-002 oder FR-003 zutrifft. Fälligkeiten werden bei jedem Abruf
  berechnet, nicht gespeichert.
- **FR-002**: Grund „Frist“: Seit dem Tag der letzten Überprüfung ist die eingestellte Zahl von Jahren vergangen, der Tag des
  Ablaufs eingeschlossen. Letzte Überprüfung ist der spätere Tag aus dem Abschluss der letzten Version und dem letzten
  Zurückstellen (Kalendertage in Europe/Berlin). Nach einem Zurückstellen gilt statt der Frist nach einer Version die eigene,
  kürzere Frist nach FR-010.
- **FR-003**: Grund „Erntewert“: Rechnet man den Erntewert der letzten abgeschlossenen Version mit der Veränderung der Preise
  seit dem Tag der letzten Überprüfung um, weicht er um mindestens den eingestellten Prozentsatz nach oben oder unten ab. Dabei
  gilt:
  - Verglichen werden der am Tag der letzten Überprüfung zuletzt übernommene und der jetzt neueste Preisstand.
  - Positionen „Getreide“ ändern sich um den Mittelwert der Veränderung von B-Weizen, Braugerste, Futtergerste und
    Körnermais, Positionen „Futterzukauf“ um die von Futtergerste. Alle übrigen Positionen bleiben unverändert, weil es für sie
    keine Preise gibt.
  - Bezug ist die ganze Versicherungssumme 1.
- **FR-004**: Die Vertrauensperson MUSS eine Liste ihrer fälligen Mandate öffnen können, mit Mandatsnummer,
  Versicherungsnehmer, Tag der letzten Überprüfung, jedem Grund und einer offenen Version. Am längsten nicht überprüfte stehen
  zuerst.
- **FR-005**: „Meine Mandate“ MUSS zur Liste führen und die Zahl der fälligen Mandate nennen, wenn es welche gibt.
- **FR-006**: Die Mandatsseite MUSS bei einem fälligen Mandat einen Hinweis mit den Gründen zeigen. Ohne offene Version lässt
  sich daraus direkt eine neue Version anlegen (020 FR-002) oder der Hinweis zurückstellen; mit offener Version sagt er, dass
  der Abschluss die Überprüfung erledigt.
- **FR-007**: Das Zurückstellen („Überprüft, keine Änderung“) MUSS einen Vermerk von 1 bis 500 Zeichen (ohne Leerraum am Rand,
  zulässige Zeichen wie bei mehrzeiligen Angaben eines Mandats) verlangen und nur bei einem fälligen, aktiven, nicht
  gekündigten Mandat ohne offene Version möglich sein. Danach ruht der Hinweis ab diesem Tag für die Frist nach dem
  Zurückstellen (FR-010), und Preise werden ab diesem Tag verglichen. Der Dialog nennt diese Frist und weist darauf hin, dass nur hineingehört, was für die Überprüfung nötig ist; der Vermerk wird nur
  als Text ausgegeben.
- **FR-008**: Tag der Überprüfung und Eintrag im Änderungsprotokoll MÜSSEN zusammen gespeichert werden, ganz oder gar nicht. Der
  Eintrag MUSS als Überprüfung erkennbar sein und Tag, Vermerk, Benutzer und Zeitpunkt enthalten. Summen, Versionen, Beitrag
  und Dokumente bleiben unberührt.
- **FR-009**: Die Mandatsseite MUSS den Tag des letzten Zurückstellens nennen, solange keine spätere Version abgeschlossen ist.
- **FR-010**: Administratoren MÜSSEN Jahre nach einer Version (1 bis 10, ganze Zahl), Jahre nach dem Zurückstellen (1 bis 10,
  ganze Zahl) und Abweichung des Erntewerts (5 bis 100 Prozent, ganze Zahl)
  als Einträge mit Gültigkeitsdatum festlegen können, mit erneuter Anmeldung und Verlauf wie bei den übrigen Regeln (033
  FR-010). Voreinstellung: 5 Jahre, 1 Jahr nach dem Zurückstellen und 20 %. Es zählt der Eintrag, der heute gilt.
- **FR-011**: Vertrauenspersonen DÜRFEN nur eigene Mandate sehen und zurückstellen; fremde, gelöschte und unbekannte Mandate
  MÜSSEN sich gleich verhalten (001 FR-013). Administratoren sehen keine fälligen Mandate.
- **FR-012**: Liste und Hinweis am Mandat MÜSSEN als Lesezugriff protokolliert werden, bevor etwas ausgegeben wird (001
  FR-045). Die bloße Zahl der fälligen Mandate nennt kein Mandat und wird nicht als Lesezugriff protokolliert.
- **FR-013**: Abrufe von Liste und Zahl MÜSSEN zu den 300 Abrufen der Mandatsliste in 10 Minuten zählen (028 FR-018), der
  Hinweis am Mandat zu den 300 Lesezugriffen in 10 Minuten (001 FR-056); das Zurückstellen MUSS zu den 20 Änderungen je
  Vertrauensperson und Tag zählen (001 FR-056).
- **FR-014**: Vermerk, Namen und Beträge DÜRFEN weder in Logs noch in Adressen, Sicherheitsereignissen oder im
  Browser-Speicher stehen.
- **FR-015**: Tag und Vermerk sind nicht aufbewahrungspflichtig und MÜSSEN nach 004 FR-003 gelöscht werden. Der Vollexport (005)
  MUSS sie enthalten, der Export für die Finanzbehörde nicht.
- **FR-016**: Jeder Hinweis zum Erntewert MUSS die Quelle der Preise nennen und dass er nur der Orientierung dient. VERA ändert
  nie selbst einen Betrag.

### Key Entities

- **Letzte Überprüfung**: Tag des letzten Zurückstellens am Mandat; zusammen mit dem Abschluss der letzten Version Beginn der
  Frist.
- **Vermerk der Überprüfung**: Eintrag im Änderungsprotokoll mit Tag, Text, Benutzer und Zeitpunkt; unveränderlich.
- **Regel für die Überprüfung**: Einträge „ab Tag“ mit Jahren nach einer Version, Jahren nach dem Zurückstellen und Abweichung in Prozent, gepflegt vom Administrator.
- **Preisstand**: übernommene Ausgabe des LfL-Preistelegramms (014), unverändert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100 % der laufenden Mandate, deren letzte Überprüfung die Frist erreicht hat, stehen am selben Tag in der Liste
  ihrer Vertrauensperson, und kein anderes.
- **SC-002**: Von „Meine Mandate“ bis zur neuen Version eines fälligen Mandats sind es höchstens 3 Klicks.
- **SC-003**: Ein Hinweis ist in unter einer Minute mit Vermerk zurückgestellt.
- **SC-004**: 100 % der Zurückstellungen stehen mit Tag, Vermerk, Benutzer und Zeitpunkt im Änderungsprotokoll.
- **SC-005**: Die Liste erscheint bei 1.000 eigenen Mandaten in höchstens 2 Sekunden.
- **SC-006**: Kein Vermerk, Name oder Betrag erscheint in Logs, Adressen, Sicherheitsereignissen oder im Browser-Speicher.

## Assumptions

- „Letzte Version“ meint den Tag des Abschlusses, nicht „gültig ab“: An diesem Tag wurden die Summen zuletzt festgelegt.
- Jeder Abschluss einer Version gilt als Überprüfung, auch wenn sie nur Daten ändert: Vor dem Abschluss zeigt VERA alle Summen.
- Die Frist zählt ab dem Einspielen auch für alte Versionen; dadurch können anfangs viele Mandate zugleich fällig sein.
- Der Vermerk steht wie die Begründung bei 039 nur im Änderungsprotokoll und im Vollexport; am Mandat steht der Tag.
- Ein Preisstand gilt ab dem Tag, an dem VERA ihn übernommen hat. Erträge je Hektar bleiben außen vor, weil VERA nur den
  jeweils neuesten Stand speichert und Schwankungen einer Ernte kein Grund für neue Summen sind.
- Es genügt die normale Anmeldung, wie bei Kündigung und Berichtigung.

## Out of Scope

- Übersicht überfälliger Mandate für die Geschäftsstelle: Sie braucht die Rolle aus #78.
- Auslöser aus den Prüfwerten der Summen 5 bis 7 (im Issue als optional genannt): Diese Hinweise stehen schon heute an der
  Summe (013) und wären nach jedem Abschluss sofort wieder fällig.
- Benachrichtigung per E-Mail oder Brief.
- Filter „zur Überprüfung fällig“ in der Mandatsliste (#77) und KI-Hinweise auf Unterversicherung (#96).
- Vorschläge für neue Beträge.
- Nachweis, dass die Vertrauensperson die Summen wirklich besprochen hat: VERA hält nur fest, wer es wann mit welchem Vermerk
  bestätigt hat.
