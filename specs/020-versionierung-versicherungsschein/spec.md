# Feature Specification: Versionierung des Versicherungsscheins

**Feature Branch**: `020-versionierung-versicherungsschein`

**Created**: 2026-12-21

**Status**: Draft

**Issue**: [#54](https://github.com/t08094a/vera-next/issues/54) mit
[#55](https://github.com/t08094a/vera-next/issues/55) und
[#56](https://github.com/t08094a/vera-next/issues/56)

**Input**: User description: "Issue #54 „Versionierung des Versicherungsscheins (Epic)“ mit den
Teilaufgaben #55 (Position auf den Stand zu Beginn der Version zurücksetzen) und #56
(Änderungszusammenfassung je Version). Eine neue Version entsteht nur bei neuer Mandatsanlage (V1)
oder Aktualisierung des Versicherungsscheins; außerhalb davon ist der Versicherungsschein nur
lesbar. Netto-Vergleich gegen den Stand zu Beginn der Version; abgeschlossene Versionen
unveränderlich; Historie je Position; Stammdaten jederzeit änderbar ohne Version, aber je Version
fest gespeichert; Art des Vertrages abgeleitet; „gültig ab“ je Version; Sonderfall Rücknahme einer
Kündigung (#94) muss abbildbar sein. …"

## Clarifications

### Session 2026-12-21

- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet; Ergänzungen mit
  Zustimmung von Jochen: Aufhebung (#94) als eigener Eintrag (FR-006), Berichtigung alter
  Stammdaten nicht in 020 (Assumptions), Vollexport mit Entwürfen (FR-015), FR-021, FR-022.
- Q: Darf eine offene Version verworfen werden? → A (Jochen): Ja; „Version verwerfen“ nimmt alle
  Änderungen seit ihrem Beginn zurück, es entsteht keine Version. Eine offene Version 1 lässt sich
  nicht verwerfen; dafür gibt es die Löschung als Fehlanlage (001 FR-067) (FR-017).
- Q: Was gehört zum versionierten Versicherungsschein, was sind Stammdaten? → A (Jochen): Zum
  Versicherungsschein gehören Positionen, Gruppen, Räume, Gebäude, Einzelwerte 5 bis 7,
  „optierend“, „gewerblich“, der Name des Versicherungsnehmers und die Bemerkung für den
  Versicherungsnehmer (öffentlich). Jede Version speichert zusätzlich alle Stammdaten so, wie sie
  bei ihrem Abschluss galten (FR-003, FR-004).
- Q: Was hält das Änderungsprotokoll während einer offenen Version fest? → A (Jochen): Weiter jede
  gespeicherte Änderung, auch Zwischenstände (ADR 0001 unverändert); netto sind nur die sichtbare
  Historie und die Zusammenfassung (FR-013).
- Q: Welcher Stand gilt für Beitragseinzug, Export, Prüfgrenzen und Abschreibungswerte, solange
  eine Version offen ist? → A (Jochen): Die letzte abgeschlossene Version; die offene Version ist
  ein Entwurf, den nur die Vertrauensperson auf der Mandatsseite sieht. Ein neues Mandat ohne
  abgeschlossene Version 1 zählt weder für den Beitragseinzug noch für den Export als
  bestehender Vertrag (FR-012, FR-018).
- Q: Welcher Stand der Stammdaten wird mit einer Version gespeichert, wenn sie sich während der
  offenen Version ändern? → A (Jochen): Der Stand beim Abschluss (FR-004).
- Q: Darf „gültig ab“ einer Version ab Version 2 in der Vergangenheit oder fern in der Zukunft
  liegen? → A (Jochen): Frühestens heute (Europe/Berlin), höchstens so weit in der Zukunft wie in
  den Einstellungen festgelegt (Voreinstellung 12 Monate), nie vor dem „gültig ab“ der vorigen
  Version; Version 1 behält das „gültig ab“ des Mandats nach 001 (FR-005, FR-019).
- Q: Sollen Zusammenfassung und Historie auch Änderungen an Gruppen, Räumen und Gebäuden selbst
  nennen? → A (Jochen): Ja, als eigene Einträge (neu, umbenannt, entfernt), zusätzlich zu den
  Positionen (FR-008, FR-011).
- Q: Was passiert mit einer offenen Version, wenn das Mandat archiviert wird? → A (Jochen): Sie
  bleibt unverändert stehen, nur lesbar und ohne Wirkung; die Archivierung schließt und verwirft
  nichts (FR-020).

## Ausgangslage

- Heute ist ein Mandat ein einziger Stand: Positionen (010, 011, 014), Gruppen, Räume und Gebäude
  (012, 015, 016), Summen 1 bis 4 aus den Positionen (017), Einzelwerte 5 bis 7, „optierend“
  (008), „gewerblich“ und Einzelstücke (019). Jede Änderung ist sofort wirksam und steht im
  Änderungsprotokoll (001, ADR 0001), das keine Oberfläche hat.
- Es gibt keine Versionen, keinen Abschluss und keine Historie je Position, die die
  Vertrauensperson sehen kann.
- Unterschrift (#59), Versicherungsschein als Dokument (#70), Benachrichtigungen (#62, #78),
  Beitrag nach „gültig ab“ (#93) und „auf 0,00 € setzen“ (#94) bauen auf den Versionen auf und
  sind eigene Features.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Version erstellen und abschließen (Priority: P1)

Die Vertrauensperson legt ein Mandat an: Damit beginnt Version 1 „in Bearbeitung“. Sie erfasst
Positionen und Einzelwerte und schließt die Version mit einem „gültig ab“ ab. Später startet sie
„Versicherungsschein aktualisieren“: Eine neue Version beginnt mit dem Stand der letzten
abgeschlossenen Version; nur jetzt kann sie Positionen anlegen, ändern oder entfernen. Mit dem
Abschluss ist die Version unveränderlich.

**Why this priority**: Ohne Versionen gibt es weder Historie noch Zusammenfassung; alle
Folge-Features (#59, #70, #93, #94) brauchen sie.

**Independent Test**: Mandat anlegen, eine Position erfassen, Version 1 abschließen: Positionen
und Einzelwerte sind danach nicht mehr änderbar. „Versicherungsschein aktualisieren“ starten,
eine Position ändern, abschließen: Version 2 ist abgeschlossen, Version 1 zeigt weiter den alten
Stand.

**Acceptance Scenarios**:

1. **Given** ein neu angelegtes Mandat, **Then** hat es Version 1 mit Status „in Bearbeitung“,
   und Positionen und Einzelwerte sind bearbeitbar.
2. **Given** eine Version „in Bearbeitung“, **When** die Vertrauensperson sie mit einem „gültig ab“
   abschließt, **Then** ist sie „abgeschlossen“ und weder über die Oberfläche noch über die
   Schnittstelle änderbar.
3. **Given** ein Mandat ohne offene Version, **Then** sind Positionen, Gruppen, Räume, Gebäude
   und Einzelwerte nur lesbar; erst „Versicherungsschein aktualisieren“ öffnet eine neue Version
   mit dem Stand der letzten abgeschlossenen Version.
4. **Given** ein Mandat mit offener Version, **Then** kann keine zweite Version geöffnet werden.
5. **Given** eine Änderung an Positionen außerhalb einer offenen Version per Schnittstelle,
   **Then** weist der Server sie ab.
6. **Given** archivierte Mandate (004), **Then** lässt sich keine Version öffnen.
7. **Given** eine offene Version 2 oder später, **When** die Vertrauensperson sie nach Bestätigung
   verwirft, **Then** gilt wieder der Stand der letzten abgeschlossenen Version und es entsteht
   keine Version; eine offene Version 1 lässt sich nicht verwerfen.

---

### User Story 2 - Stammdaten ohne Version ändern (Priority: P1)

Die Vertrauensperson ändert Anschrift, Kontaktdaten oder Bankverbindung jederzeit, ohne eine
Version zu öffnen. Eine neue Version übernimmt die aktuellen Stammdaten; jede abgeschlossene
Version behält die Stammdaten, die bei ihrem Abschluss galten.

**Why this priority**: Stammdaten ändern sich oft (Umzug, neue Bank) und dürfen den
Versicherungsschein nicht verändern (Jochen 2026-12-18).

**Independent Test**: Nach Abschluss von Version 1 die Anschrift ändern: keine neue Version.
Version 1 zeigt die alte Anschrift, die Mandatsseite die neue; eine danach abgeschlossene
Version 2 trägt die neue.

**Acceptance Scenarios**:

1. **Given** ein Mandat ohne offene Version, **When** Name des Versicherungsnehmers oder Bemerkung
   für den Versicherungsnehmer geändert werden sollen, **Then** geht das nur in einer offenen
   Version, weil beides zum Versicherungsschein gehört.
2. **Given** ein Mandat ohne offene Version, **When** die Vertrauensperson Stammdaten ändert,
   **Then** entsteht keine Version; die Änderung steht im Änderungsprotokoll.
3. **Given** eine abgeschlossene Version und danach geänderte Stammdaten, **Then** zeigt die
   Version die Stammdaten zu ihrem Abschluss.
4. **Given** Beitragsermittlung und SEPA-Einzug (009), **Then** verwenden sie die aktuellen
   Stammdaten, nicht die einer Version.
5. **Given** eine offene Version, **When** die Anschrift geändert und die Version danach
   abgeschlossen wird, **Then** trägt die abgeschlossene Version die neue Anschrift.

---

### User Story 3 - Historie je Position und Versionsliste (Priority: P2)

Am Mandat sieht die Vertrauensperson alle Versionen mit Nummer, Status, „gültig ab“, Datum des
Abschlusses und Art (Neuaufnahme, Erhöhung, Reduzierung, Datenänderung) und je Position, in
welcher Version sie hinzukam, geändert oder entfernt wurde (jeweils mit Datum), auch für
entfernte Positionen.

**Why this priority**: Nachvollziehbarkeit ist das Ziel von #54; sie setzt US1 voraus.

**Independent Test**: Das Beispiel aus #54 (V1 neu Pos1–Pos4; V2 entfernt Pos1, ändert Pos3,
neu Pos5; V3 entfernt Pos5, ändert Pos2) durchspielen: Die Historie zeigt genau die Ergebnisse
aus dem Issue.

**Acceptance Scenarios**:

1. **Given** das Beispiel aus #54, **Then** zeigt die Historie: Pos1 hinzugekommen V1, entfernt V2;
   Pos2 hinzugekommen V1, geändert V3; Pos3 hinzugekommen V1, geändert V2; Pos4 hinzugekommen V1;
   Pos5 hinzugekommen V2, entfernt V3; jeweils mit Datum des Abschlusses.
2. **Given** eine Version, **Then** ergibt sich ihre Art aus dem Vergleich der Gesamtsumme mit
   der Vorversion: V1 Neuaufnahme, höher Erhöhung, niedriger Reduzierung, gleich Datenänderung.
3. **Given** eine abgeschlossene Version, **Then** lässt sie sich mit ihren Positionen, Summen und
   Stammdaten zu ihrem Abschluss ansehen.

---

### User Story 4 - Position auf den Stand zu Beginn der Version zurücksetzen (Priority: P2)

Ändert die Vertrauensperson in einer offenen Version eine Position versehentlich, setzt sie sie
mit „Zurücksetzen“ auf den Stand zu Beginn der Version zurück (#55).

**Why this priority**: Fehlerkorrektur ohne Nachbauen; nützlich, aber nicht grundlegend.

**Independent Test**: In einer offenen Version eine Position zweimal ändern, „Zurücksetzen“: Sie
hat wieder den Stand zu Beginn der Version und erscheint nicht in der Zusammenfassung.

**Acceptance Scenarios**:

1. **Given** eine in der offenen Version geänderte Position, **Then** gibt es „Zurücksetzen“; es
   stellt den Stand zu Beginn der Version her, nicht einen Zwischenstand.
2. **Given** eine in der offenen Version entfernte Position, **Then** lässt sie sich
   wiederherstellen.
3. **Given** eine in der offenen Version neu angelegte Position, **Then** entfernt „Zurücksetzen“
   sie.
4. **Given** eine zurückgesetzte Position, **Then** gilt sie als unverändert und erscheint nicht
   in der Zusammenfassung.
5. **Given** eine abgeschlossene Version, **Then** gibt es „Zurücksetzen“ nicht.

---

### User Story 5 - Änderungszusammenfassung je Version (Priority: P2)

Vor dem Abschluss sieht die Vertrauensperson eine Vorschau, welche Positionen neu, entfernt oder
geändert sind, bei geänderten mit den Feldern alt und neu. Beim Abschluss wird die
Zusammenfassung mit der Version gespeichert; die Zusammenfassungen früherer Versionen sind am
Mandat abrufbar (#56).

**Why this priority**: Grundlage für Unterschrift, Benachrichtigung und Versicherungsschein-
Dokument (#59, #62, #70); setzt US1 voraus.

**Independent Test**: In einer offenen Version eine Position anlegen und wieder entfernen, eine
andere ändern und zurückändern, eine dritte ändern: Die Vorschau nennt nur die dritte; nach dem
Abschluss ist die Zusammenfassung unverändert abrufbar.

**Acceptance Scenarios**:

1. **Given** eine offene Version, **Then** zeigt die Vorschau neue, entfernte und geänderte
   Positionen aus dem Vergleich mit dem Stand zu Beginn der Version; angelegt und wieder entfernt
   oder zurückgeändert erscheint nicht.
2. **Given** eine geänderte Position, **Then** nennt die Zusammenfassung jedes geänderte Feld mit
   altem und neuem Wert.
3. **Given** der Abschluss, **Then** wird die Zusammenfassung gespeichert und ist danach
   unveränderlich.
4. **Given** die Zusammenfassung, **Then** nennt sie auch geänderte Einzelwerte 5 bis 7,
   „optierend“, „gewerblich“, Name, Bemerkung für den Versicherungsnehmer und die Gesamtsummen alt
   und neu.
5. **Given** in der Version ein neuer Raum, ein umbenanntes Gebäude und eine entfernte Gruppe,
   **Then** erscheinen sie als eigene Einträge; ein angelegter und wieder entfernter Raum erscheint
   nicht.

---

### Edge Cases

- Eine Version ohne Änderung gegenüber ihrem Beginn kann nicht abgeschlossen werden; VERA weist
  darauf hin.
- „gültig ab“ einer Version ab Version 2 vor heute, nach der Grenze der Einstellungen oder vor dem
  „gültig ab“ der vorigen abgeschlossenen Version: Feldfehler, keine stille Korrektur.
- Bestandsmandate gibt es noch nicht (Entwicklung); ein beim Einspielen vorhandenes Mandat
  erhält eine abgeschlossene Version 1 mit seinem aktuellen Stand.
- Kündigung, Ausschluss, Archivierung (001, 004) bleiben wie bisher; eine offene Version eines
  gekündigten, noch nicht archivierten Mandats darf abgeschlossen oder verworfen werden. Wird das
  Mandat archiviert, bleibt eine offene Version unverändert, nur lesbar und ohne Wirkung (FR-020).
- Einzelstücke (019): „Erste Abschreibung zum“ ist für ein in einer Version neu erfasstes
  Einzelstück mit dem 01.01. nach „gültig ab“ dieser Version vorbelegt.
- Die Rücknahme einer Kündigung nach einer 0-€-Version (#94) muss eine abgeschlossene Version als
  „aufgehoben“ kennzeichnen können; die Funktion selbst gehört zu #94.
- Zwei Browserfenster bearbeiten dieselbe offene Version: Die Versionsprüfung des Mandats
  (`STALE_VERSION`) bleibt.
- Eine offene Version lässt sich verwerfen (FR-017); eine offene Version 1 nicht, ein falsch
  angelegtes Mandat wird als Fehlanlage gelöscht (001 FR-067).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Jedes Mandat MUSS eine Folge von Versionen haben (V1, V2, …), jede mit Status „in
  Bearbeitung“ oder „abgeschlossen“ (und künftig „aufgehoben“, #94). Je Mandat DARF höchstens
  eine Version „in Bearbeitung“ sein. Die Nummern sind je Mandat lückenlos und eindeutig;
  schließen zwei Fenster dieselbe Version gleichzeitig ab, gelingt nur einer, der andere erhält
  „inzwischen geändert“.
- **FR-002**: Die Anlage eines Mandats MUSS Version 1 „in Bearbeitung“ beginnen. „Versicherungs-
  schein aktualisieren“ MUSS eine neue Version „in Bearbeitung“ mit dem Stand der letzten
  abgeschlossenen Version beginnen.
- **FR-003**: Zum Versicherungsschein gehören Positionen, Gruppen, Räume, Gebäude, die
  Einzelwerte 5 bis 7, „optierend“, „gewerblich“, der Name des Versicherungsnehmers und die
  Bemerkung für den Versicherungsnehmer (öffentlich). Änderungen daran MÜSSEN nur in einer
  Version „in Bearbeitung“ möglich sein; der Server MUSS sie sonst abweisen.
- **FR-004**: Stammdaten (alle übrigen Angaben des Mandats: Anschrift, Kontaktdaten, Lastschrift und
  Bankverbindung, „Mitglied seit“, interne Bemerkung, Aushändigung der Unterlagen) MÜSSEN jederzeit
  änderbar sein, ohne eine Version zu erzeugen. Beim Abschluss MÜSSEN alle Stammdaten so, wie sie
  in diesem Moment gelten, mit der Version fest gespeichert werden. Beitragsermittlung und
  SEPA-Einzug (009) verwenden die aktuellen Stammdaten. Stammdaten werden nie deshalb abgewiesen,
  weil keine Version offen ist. Ausnahme: Das „gültig ab“ des Mandats ist nur änderbar, solange
  Version 1 offen ist; danach steht es als „gültig ab“ von Version 1 fest. *(Geändert durch
  [033 FR-005](../033-mandatsanlage-aushaendigung/spec.md): Die Aushändigung der
  Unterlagen ist nicht änderbar und entsteht nur beim Abschluss von Version 1.)*
- **FR-005**: Der Abschluss MUSS ein „gültig ab“ verlangen. Ab Version 2 liegt es frühestens heute
  (Europe/Berlin), höchstens so weit in der Zukunft wie in den Einstellungen festgelegt (FR-019)
  und nie vor dem „gültig ab“ der vorigen abgeschlossenen Version; heute und der letzte erlaubte
  Tag (heute plus N Monate) sind eingeschlossen; sonst Feldfehler `DATE_RANGE`. Bei Version 1 ist
  es das „gültig ab“ des Mandats nach den Regeln aus 001. Eine Version ohne Änderung gegenüber
  ihrem Beginn DARF nicht abgeschlossen werden. Abschluss und Verwerfen verlangen eine
  ausdrückliche Bestätigung und arbeiten mit der gelesenen Version des Mandats. *(Ergänzt durch
  [033 FR-006 bis FR-008, FR-013](../033-mandatsanlage-aushaendigung/spec.md): Der Abschluss
  von Version 1 verlangt das Datum der Aushändigung, außer bei Mandaten aus dem Altsystem.)*
- **FR-006**: Eine abgeschlossene Version MUSS unveränderlich sein; der Server erzwingt das für
  Inhalt, Stammdaten-Stand, Zusammenfassung, „gültig ab“ und Abschlusszeitpunkt, auch technisch in
  der Datenbank: Die Anwendung kann abgeschlossene Versionen nur anlegen und lesen. Ändern oder
  löschen dürfen sie nur Kürzung und Löschung nach 004. Eine Aufhebung (#94) wird als eigener,
  unveränderlicher Eintrag zur Version gespeichert (Zeitpunkt, Grund, Bezug); die Version selbst
  ändert sich nicht und wird dann als „aufgehoben“ angezeigt.
  *(umgesetzt mit [045 FR-014 und FR-016](../045-mandat-auf-null-setzen/spec.md): Der Eintrag steht am Mandat; er
  entfällt nur, wenn eine irrtümlich erfasste Rücknahme die Version wieder gelten lässt.)*
- **FR-007**: Änderungen in einer offenen Version MÜSSEN netto gegen den Stand zu Beginn der
  Version bewertet werden: eine in derselben Version angelegte und wieder entfernte Position
  erscheint in keiner Historie und keiner Zusammenfassung; eine auf den Stand zu Beginn
  zurückgebrachte Position gilt als unverändert.
- **FR-008**: Je Position sowie je Gruppe, Raum und Gebäude MUSS die Historie über alle
  abgeschlossenen Versionen abrufbar sein: hinzugekommen, geändert (bei Gruppen, Räumen und
  Gebäuden: umbenannt), entfernt, jeweils mit Version und Datum des Abschlusses; auch für entfernte.
- **FR-009**: Die Art einer Version MUSS sich ableiten: V1 Neuaufnahme; sonst Vergleich der
  Gesamtsumme neu mit der der Vorversion: höher Erhöhung, niedriger Reduzierung, gleich
  Datenänderung. Die Art wird nicht erfasst.
  *(ergänzt durch [042 FR-007](../042-versicherungsnehmer-wechsel/spec.md): zusätzlich der Hinweis „Wechsel des Versicherungsnehmers“.)*
- **FR-010**: In einer offenen Version MUSS es je geänderter, entfernter oder neu angelegter
  Position, Gruppe, jedem solchen Raum und Gebäude „Zurücksetzen“ geben, das den Stand zu Beginn der
  Version herstellt (entfernte wiederherstellen, neue entfernen); in abgeschlossenen Versionen
  nicht (#55). Zurücksetzen eines unbekannten, fremden oder unveränderten Elements wird mit
  Feldfehler abgewiesen.
- **FR-011**: Die Zusammenfassung einer Version MUSS neue, entfernte und geänderte Positionen
  (geänderte Felder mit alt und neu, auch die Gruppe bzw. der Raum), neue, umbenannte und
  entfernte Gruppen, Räume und Gebäude, geänderte Einzelwerte 5 bis 7, „optierend“, „gewerblich“,
  Name des Versicherungsnehmers, Bemerkung für den Versicherungsnehmer und die Gesamtsumme alt und
  neu nennen; vor dem Abschluss als Vorschau, beim Abschluss
  gespeichert und unveränderlich; Zusammenfassungen früherer Versionen sind am Mandat abrufbar
  (#56).
- **FR-012**: Eine abgeschlossene Version MUSS mit ihren Positionen, Summen und Stammdaten zu
  ihrem Abschluss ansehbar sein. Die Mandatsseite zeigt bei offener Version deren Stand, deutlich
  als Entwurf gekennzeichnet, und daneben erreichbar den Stand der letzten abgeschlossenen
  Version; ohne offene Version den Stand der letzten abgeschlossenen Version. Eine abgeschlossene
  Version, deren „gültig ab“ in der Zukunft liegt, zeigt die Mandatsseite als „gilt ab …“; bis
  dahin gilt die vorige Version weiter.
- **FR-013**: Das Änderungsprotokoll (ADR 0001) MUSS weiter jede gespeicherte Änderung festhalten,
  auch Zwischenstände in einer offenen Version; netto sind nur die sichtbare Historie und die
  Zusammenfassung. Öffnen, Abschließen, Zurücksetzen und Verwerfen stehen im Änderungsprotokoll
  mit Versionsnummer und Vorgang, das Zurücksetzen zusätzlich mit Art und ID des Elements; die
  geänderten Werte wie bei jeder Inhaltsänderung. Diese Vorgänge sind fachlich und keine
  Sicherheitsereignisse; abgewiesene Zugriffe auf fremde Mandate bleiben Sicherheitsereignisse.
- **FR-014**: Versionen, Zusammenfassungen und die gespeicherten Stammdaten gehören zum Mandat
  und folgen dessen Aufbewahrung und Löschung (004): Angaben mit Aufbewahrungspflicht bis X+10,
  Angaben ohne Aufbewahrungspflicht werden ab X+4 auch in Schnappschüssen und in den Einträgen der
  Zusammenfassungen (z. B. Bemerkung für den Versicherungsnehmer, Beschreibungen) gelöscht. Bei
  Löschung als Fehlanlage oder nach Widerspruch (001) werden die Versionen sofort mitgelöscht; aus
  einer Sicherung wiederhergestellte fällige Versionen werden erneut gelöscht (004). Die
  eingeschränkte Verarbeitung nach 004 gilt auch für Versionen: Sie sind dann nur noch für den
  Export zugänglich.
- **FR-015**: Der Export an die Finanzbehörde (005) MUSS die abgeschlossenen Versionen mit
  „gültig ab“, Gesamtsummen und Zusammenfassung enthalten, von der Zusammenfassung nur Einträge
  aufbewahrungspflichtiger Felder; der Vollexport enthält alle Einträge. Mandate ohne
  abgeschlossene Version 1 fehlen im Export an die Finanzbehörde (es gibt noch keinen
  Versicherungsschein); der Vollexport enthält sie mit der offenen Version, als Entwurf
  gekennzeichnet.
- **FR-016**: Summen 1 bis 4 ergeben sich weiter aus den Positionen der jeweiligen Version (017);
  Kennzeichnung netto/brutto (018), Prüfgrenzen (013) und Abschreibungspläne (019) gelten je
  Version.
- **FR-017**: Eine offene Version außer Version 1 MUSS sich nach Bestätigung verwerfen lassen:
  Der Versicherungsschein kehrt zum Stand ihres Beginns zurück, es entsteht keine Version, und
  danach ist der Versicherungsschein wieder nur lesbar.
- **FR-018**: Beitragseinzug (009), Export an die Finanzbehörde (005), Abschreibungswerte zum
  Stichtag (019) und alle Auswertungen MÜSSEN den Versicherungsschein der letzten abgeschlossenen
  Version verwenden, deren „gültig ab“ am oder vor dem jeweiligen Stichtag liegt (Europe/Berlin;
  Beitrag: Tag der Erzeugung, seit 027 der gewählte Bezugstag (027 FR-001), Export: Tag des Exports, Abschreibung: heute), nie eine offene
  Version. Gibt es keine solche Version, zählt das Mandat für diesen Stichtag nicht als bestehender
  Vertrag; das gilt auch für ein Mandat ohne abgeschlossene Version 1.
  *(ergänzt durch [045 FR-013 und FR-014](../045-mandat-auf-null-setzen/spec.md): Eine aufgehobene Version zählt für
  keinen Stichtag.)*
- **FR-019**: Administratoren MÜSSEN in den Einstellungen festlegen können, wie weit „gültig ab“
  einer Version höchstens in der Zukunft liegen darf (in Monaten, 1 bis 36, Voreinstellung 12),
  mit Änderungsverlauf, erneuter Anmeldung und Sicherheitsereignis wie die übrigen Einstellungen
  (013, 019).
- **FR-020**: Die Archivierung eines Mandats (001, 004) DARF eine offene Version weder abschließen
  noch verwerfen. Sie bleibt als Entwurf am archivierten Mandat, nur lesbar und ohne Wirkung
  (FR-018); die Mandatsseite kennzeichnet sie so.
- **FR-021**: Schnappschüsse und Zusammenfassungen MÜSSEN wie der Mandatsinhalt verschlüsselt
  gespeichert werden, gebunden an Mandat und Versionsnummer, sodass ein vertauschter oder
  veränderter Schnappschuss beim Lesen abgewiesen wird. Inhalte von Versionen erscheinen nie in
  technischen Logs, Fehlermeldungen oder Sicherheitsereignissen.
- **FR-022**: Versionen, Zusammenfassungen und Historie MÜSSEN nur für die zuständige
  Vertrauensperson lesbar sein; Administratoren haben keinen Zugriff (001), die Geschäftsstelle
  erhält ihn mit einem eigenen Feature. Öffnen, Abschließen, Verwerfen und Zurücksetzen haben
  dieselbe Besitz- und Statusprüfung wie andere Änderungen am Mandat (fremd: nicht vorhanden;
  archiviert: abgewiesen) und zählen zur bestehenden Änderungsgrenze je Mandat. Das Lesen einer
  Version, Zusammenfassung oder Historie steht im Lesezugriffsprotokoll wie das Lesen des Mandats
  (001, ADR 0007). Eine Auskunft über ein Mandat umfasst auch seine Versionen.

### Key Entities

- **Version**: Nummer, Status (in Bearbeitung, abgeschlossen, aufgehoben), Beginn (Zeitpunkt),
  Abschluss (Zeitpunkt), „gültig ab“, Art (abgeleitet), Stand des Versicherungsscheins zu Beginn
  und am Ende, Stammdaten zum Abschluss, Zusammenfassung.
- **Zusammenfassung**: neue, entfernte, geänderte Positionen (Felder alt/neu); neue, umbenannte,
  entfernte Gruppen, Räume und Gebäude; geänderte Einzelwerte und Angaben; Gesamtsumme alt/neu.
- **Historie**: je Position, Gruppe, Raum und Gebäude die Ereignisse hinzugekommen, geändert bzw.
  umbenannt, entfernt mit Version und Datum, abgeleitet aus den Zusammenfassungen.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Das Beispiel aus #54 ergibt in 100 % der Fälle genau die im Issue genannte Historie.
- **SC-002**: Keine abgeschlossene Version lässt sich über Oberfläche oder Schnittstelle ändern
  (0 erfolgreiche Änderungen in den Tests).
- **SC-003**: In derselben Version angelegt und wieder entfernt oder zurückgeändert erscheint in
  0 Zusammenfassungen und 0 Historien.
- **SC-004**: Eine ältere Version zeigt in 100 % der Fälle die Stammdaten zu ihrem Abschluss,
  auch nachdem sie geändert wurden.
- **SC-005**: Die Vertrauensperson aktualisiert einen Versicherungsschein mit einer geänderten
  Position in unter 3 Minuten bis zum Abschluss.

## Assumptions

- Beitrag (009) nutzt bis #93 weiter die Gesamtsumme am Erzeugungstag, und zwar aus der Version,
  die an diesem Tag gilt (FR-018).
- Die Grenze für „gültig ab“ in der Zukunft wird in den Einstellungen gepflegt (FR-019), nicht fest
  im Code.
- Es gibt noch keine Bestandsmandate; vorhandene Mandate erhalten beim Einspielen eine
  abgeschlossene Version 1. Der Startschritt dafür ist wiederholbar; eine Version mit gleicher
  Nummer für dasselbe Mandat gibt es nur einmal, auch bei mehreren Instanzen.
- Rechtsgrundlage für die Stammdaten in Versionen ist Art. 6 Abs. 1 lit. b und c DSGVO: Die
  Version belegt den vereinbarten Versicherungsschein mit den Angaben zum Abschluss; pflichtige
  Teile werden 10 Jahre aufbewahrt (§ 147 AO, § 9 FeuerschStG; `docs/data-retention.md`).
- Berichtigung (Art. 16 DSGVO): Eine Version gibt den damals dokumentierten Stand wieder und wird
  nicht berichtigt; berichtigt werden die aktuellen Stammdaten. Ein Berichtigungsvermerk des
  Verantwortlichen, der bei der alten Version angezeigt wird, ist ein eigenes Feature.
- Die Größe einer Version ist durch die bestehenden Obergrenzen begrenzt (200 Positionen, 90
  Gruppen, 20 Gebäude), und jede Version braucht eine Änderung; eine eigene Obergrenze für die Zahl
  der Versionen gibt es nicht.

## Out of Scope

- Unterschrift (#59), Versicherungsschein-Dokument und Druck-/PDF-Profile (#70, #71),
  Abschreibungsdokument je Version (019, #70).
- Benachrichtigung der Geschäftsführung (#62) und Meldung an die Geschäftsstelle (#78).
- Beitrag nach „gültig ab“ (#93), „auf 0,00 € setzen“ und Rücknahme der Kündigung (#94) – nur das
  Datenmodell sieht „aufgehoben“ vor.
  *(„Auf 0,00 € setzen“ gibt es seit [045](../045-mandat-auf-null-setzen/spec.md).)*
- Suche (#57), Prüfcode (#73), Übergabe (#75), Import aus dem Altsystem (#76).
