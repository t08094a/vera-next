# Feature Specification: Eingaben als Entwurf auf dem Server sichern

**Feature Branch**: `025-entwuerfe-sitzungsende`

**Created**: 2026-12-23

**Status**: Draft

**Issue**: [#64](https://github.com/t08094a/vera-next/issues/64)

**Input**: User description: "Issue #64 „Eingaben dürfen bei Sitzungsende nicht verloren gehen“.
Heute speichert VERA nur beim Klick auf „Speichern“; endet die Sitzung (15 Minuten Inaktivität
oder harte Grenze 8 Stunden, 001 FR-004), wechselt das Frontend zur Anmeldung und ungespeicherte
Eingaben gehen verloren. Anforderung (Jochen, 2026-12-18): Eingegebene Werte dürfen nicht verloren
gehen; nach erneuter Anmeldung muss man wieder darauf zugreifen können. Entschieden (Jochen,
2026-12-18): Entwurf auf dem Server, laufend gespeichert (entprellt, etwa 2 s nach der letzten
Eingabe), verschlüsselt wie Mandatsinhalte (001 R20); nach erneuter Anmeldung desselben Kontos
Fortsetzen oder Verwerfen, auch nach Browserabsturz, geschlossenem Tab oder auf einem anderen
Gerät; auf dem Endgerät bleibt nichts; ein Entwurf ist kein gespeicherter Stand (nicht im
Änderungsprotokoll, nicht im Export); Entwürfe werden nicht automatisch gelöscht, weder beim
Speichern noch nach einer Frist; der Anwender sieht seine Entwürfe und kann jeden einzeln löschen;
ein anderes Konto sieht den Entwurf nie. Frage 1 (Jochen, 2026-12-23, A): Der Entwurf folgt seinem
Mandat durch die Aufbewahrungsstufen (004). Frage 2 (Jochen, 2026-12-23, A): Entwürfe für alle
Formulare mit Mandatsdaten (Mandat anlegen und bearbeiten, Gebäude, Position, Positionsgruppe),
nicht für Einstellungen. Ergänzend: Warnung vor Ablauf mit „Sitzung verlängern“, ungespeicherte
Änderungen beim Verlassen und Abmelden kenntlich machen, harte Grenze von 8 Stunden abdecken. …"

## Clarifications

### Session 2026-12-23

- Q: Was geschieht mit einem Entwurf, wenn sein Mandat die Aufbewahrungsstufen aus 004
  durchläuft oder das Konto gelöscht wird? → A (Jochen): Der Entwurf folgt seinem Mandat. Nach dem
  Archivieren bleibt er sichtbar, lässt sich aber nur noch verwerfen; wird das Mandat reduziert,
  eingeschränkt oder gelöscht (auch irrtümlich angelegt und gelöscht), wird der Entwurf mit
  gelöscht; wird das Konto gelöscht, gehen alle Entwürfe des Kontos mit; ein Entwurf für ein noch
  nicht angelegtes Mandat gehört nur zum Konto (FR-011, FR-012).
- Beim Planen (2026-12-23):
  - Konten lassen sich heute nicht löschen (003); FR-012 gilt für das Feature, das das Löschen
    einführt. Abgelehnte Konten haben nie Entwürfe (002 FR-014).
  - Sicherungen enthalten Entwürfe wie Mandate bis zu ihrem Ablauf (001 R20); „unlesbar auch in
    Sicherungskopien“ entfällt (FR-015).
  - „Sitzung durch Ablauf beendet“ erkennt der Server daran, dass sich das Konto seit der vorigen
    Anmeldung nicht abgemeldet hat; das gilt auch nach geschlossenem Tab oder Absturz (FR-005,
    research R5).
- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet; Ergänzungen mit
  Zustimmung von Jochen (2026-12-23): Objekt muss zum Mandat gehören, keine Werte in Fehlern, Logs
  und Adressen (FR-016); Sperren und Zurücksetzen lassen Entwürfe unverändert (FR-012); alle Werte
  verschlüsselt, Schlüsselpflege schließt Entwürfe ein (FR-015); Ereignis bei abgewiesener
  Sicherung höchstens einmal je Stunde und Ziel (FR-010); Begründung zur Speicherbegrenzung
  (FR-009); nach dem Speichern eines neuen Objekts wird sein Entwurf daran gebunden (FR-003);
  Annahmen zu Mitgliedernamen und Auskunft (Assumptions).
- Q: Was geschieht mit einem Entwurf für ein neues Mandat, das nie gespeichert wird? →
  A (Jochen): A – kein Löschen nach Frist; „Meine Entwürfe“ zeigt „seit N Tagen nicht geändert“,
  der Hinweis nach der Anmeldung nennt solche Entwürfe eigens (FR-005, FR-006, FR-009).
- Nach `/speckit-analyze` (Jochen 2026-12-23): Grenze je Entwurf 32 KB statt 64 KB, damit sie
  unter der bestehenden Grenze von 64 KB je Anfrage liegt (FR-010); „Geschäftsstelle“ ist keine
  Rolle, gemeint sind Konten mit anderen Rollen (FR-016); der Stand des Mandats im Entwurf bleibt
  bis zum Speichern, damit abweichende Felder bei jedem Fortsetzen markiert sind (FR-008).
- Nach dem Code-Review (Jochen 2026-12-24): Die Drossel von `INPUT_REJECTED` zählt je Konto,
  Formular und Stunde (nicht je Ziel), und auch abgewiesene Sicherungen und Zugriffe zählen zur
  Nutzungsgrenze (FR-010, FR-016); die Bestätigung beim Abmelden nennt die offenen Entwürfe
  (FR-014).
- Nach dem zweiten Code-Review (Jochen 2026-12-24): Nur das Abmelden einer vollständigen Anmeldung
  zählt, und zurück ins Formular führt nur ein Entwurf aus der Zeit zwischen voriger und aktueller
  Anmeldung (FR-005); kann nicht geprüft werden, ob ein Entwurf vorliegt, wird nichts gesichert
  (FR-004); scheitert beim Abmelden die letzte Sicherung, fragt VERA mit Warnung nach (FR-014); ein
  Entwurf, dessen Mandat beim Anlegen gerade gelöscht wurde, wird wieder entfernt (FR-011).
- Q: Für welche Formulare legt VERA Entwürfe an? → A (Jochen): Für alle Formulare mit
  Mandatsdaten: Mandat anlegen und bearbeiten (Stammdaten, Bank), Gebäude, Position und
  Positionsgruppe. Die Formulare der Einstellungen (eigene Angaben der Vertrauensperson,
  Einstellungen der Administratoren) bekommen keinen Entwurf (FR-001).
- Q: Was soll beim Fortsetzen eines Entwurfs geschehen, wenn das Mandat seit dem Anlegen des
  Entwurfs gespeichert wurde? → A (Jochen): B – Hinweis, abweichende Felder sind markiert und
  zeigen den gespeicherten Wert daneben; die Vertrauensperson ändert sie bei Bedarf von Hand
  (FR-008).
- Q: Wie viele Entwürfe für ein neues, noch nicht gespeichertes Mandat darf eine
  Vertrauensperson gleichzeitig haben? → A (Jochen): A – höchstens einen je Formular, bei neuen
  Gebäuden, Positionen und Positionsgruppen je Mandat; ein offener Entwurf wird erst fortgesetzt
  oder verworfen (FR-003).
- Q: Was soll direkt nach der erneuten Anmeldung geschehen, wenn die Sitzung während der Arbeit in
  einem Mandatsformular abgelaufen ist? → A (Jochen): B – VERA öffnet das Formular des zuletzt
  gesicherten Entwurfs mit „Fortsetzen“ oder „Verwerfen“; bei jeder anderen Anmeldung nur der
  Hinweis auf „Meine Entwürfe“ (FR-005).

## Ausgangslage

- Gespeichert wird nur beim Klick auf „Speichern“. Die Sitzung endet nach 15 Minuten ohne
  Eingabe und spätestens 8 Stunden nach der Anmeldung (001 FR-004). Eingaben zählen als
  Aktivität; das Frontend hält die Sitzung dann am Leben und wechselt bei Ablauf ohne Vorwarnung
  zur Anmeldung. Ungespeicherte Formularwerte gehen dabei verloren.
- Auf dem Endgerät dürfen keine Mandatsdaten bleiben: Antworten sind nicht zwischenspeicherbar,
  beim Abmelden löscht der Browser Cache und Speicher der Seite, Eingabefelder für Mandatsdaten
  fordern keine Speicherung zur späteren Vervollständigung an (001 FR-004, FR-032).
- Mandatsinhalte sind je Mandat mit einem eigenen Schlüssel verschlüsselt; wird das Mandat
  gelöscht, wird der Schlüssel entfernt und die Werte sind unlesbar (001 R20, 004).
- Gleichzeitige Änderungen am selben Mandat erkennt VERA beim Speichern und weist die spätere
  Änderung mit dem Hinweis „Das Mandat wurde inzwischen geändert“ ab; die eigenen Eingaben werden
  nicht gespeichert (`STALE_VERSION`).
- Fotos werden sofort beim Hochladen an einer gespeicherten Position abgelegt und sind nicht Teil
  eines Formulars, das mit „Speichern“ abgeschlossen wird.
- Ein archiviertes Mandat durchläuft nach 004 die Stufen reduziert, eingeschränkt (für
  Vertrauenspersonen nicht mehr vorhanden) und gelöscht.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Eingaben überstehen das Sitzungsende (Priority: P1)

Die Vertrauensperson erfasst beim Hofbesuch ein Mandat und mehrere Positionen. Sie wird
unterbrochen, die Sitzung endet nach 15 Minuten. Nach erneuter Anmeldung öffnet sie das Mandat
wieder, und VERA bietet an, die zuletzt eingegebenen, noch nicht gespeicherten Werte fortzusetzen
oder zu verwerfen. Sie setzt fort, ergänzt und speichert.

**Why this priority**: Das ist die Anforderung aus #64. Ohne sie verliert die Vertrauensperson bei
jeder Unterbrechung ihre Eingaben.

**Independent Test**: Mit einem Konto einer Vertrauensperson ein Mandatsformular ausfüllen, ohne zu
speichern; die Sitzung ablaufen lassen (oder den Tab schließen), neu anmelden, das Formular öffnen,
„Fortsetzen“ wählen und prüfen, dass alle Werte wieder im Formular stehen.

**Acceptance Scenarios**:

1. **Given** ein geöffnetes Formular mit Mandatsdaten, **When** die Vertrauensperson einen Wert
   ändert und etwa 2 Sekunden keine weitere Eingabe macht, **Then** ist der aktuelle Stand des
   Formulars als Entwurf gesichert, und das Formular zeigt dezent „Entwurf gesichert“ mit Uhrzeit.
2. **Given** ein gesicherter Entwurf und eine wegen Inaktivität beendete Sitzung, **When** sich
   dasselbe Konto erneut anmeldet, **Then** öffnet VERA dasselbe Formular und bietet „Entwurf
   fortsetzen“ und „Entwurf verwerfen“ an (FR-005); nach „Fortsetzen“ stehen alle bis zur letzten Sicherung
   eingegebenen Werte im Formular, nach „Verwerfen“ ist der Entwurf gelöscht und das Formular
   zeigt den gespeicherten Stand.
3. **Given** ein Entwurf, angelegt in einem Browser, **When** sich dasselbe Konto auf einem anderen
   Gerät oder nach einem Browserabsturz anmeldet, **Then** steht derselbe Entwurf dort zur
   Verfügung.
4. **Given** das Ende der Sitzung, **When** die Anmeldeseite erscheint, **Then** sind keine
   Mandatsdaten mehr sichtbar, und auf dem Gerät sind weder Formularwerte noch Entwürfe
   gespeichert.
5. **Given** eine Eingabe in einem Formular der Einstellungen, **When** die Sitzung endet,
   **Then** entsteht kein Entwurf (FR-001); die Warnung vor dem Ablauf (US3) gilt trotzdem.

---

### User Story 2 - Meine Entwürfe sehen und löschen (Priority: P1)

Nach der Anmeldung weist VERA darauf hin, dass offene Entwürfe vorliegen. Auf der Seite „Meine
Entwürfe“ sieht die Vertrauensperson alle ihre Entwürfe mit Mandat, Formular und Zeitpunkt der
letzten Sicherung, öffnet einen davon zum Fortsetzen oder löscht ihn einzeln.

**Why this priority**: Ohne Übersicht findet die Vertrauensperson einen Entwurf nur, wenn sie
genau das Formular wieder öffnet. Da VERA Entwürfe nicht selbst löscht, braucht sie diesen Ort
zum Aufräumen.

**Independent Test**: Mit zwei Entwürfen zu verschiedenen Mandaten anmelden, den Hinweis prüfen,
„Meine Entwürfe“ öffnen, einen Entwurf fortsetzen und den anderen löschen; danach zeigt die Liste
nur noch den fortgesetzten.

**Acceptance Scenarios**:

1. **Given** mindestens ein Entwurf des Kontos und keine durch Ablauf beendete vorige Sitzung mit
   Sicherung (sonst US1 Szenario 2), **When** sich das Konto anmeldet, **Then** zeigt VERA einen
   Hinweis mit der Anzahl der Entwürfe und einem Link zu „Meine Entwürfe“.
2. **Given** die Seite „Meine Entwürfe“, **When** sie geöffnet wird, **Then** zeigt jede Zeile
   das Formular (z. B. „Position bearbeiten“), Mandatsnummer und Name des Mitglieds (bei einem
   neuen Mandat die bisher eingegebenen Angaben), den Zeitpunkt der letzten Sicherung und den
   Zustand (FR-007), die neuesten zuerst.
3. **Given** ein Entwurf in der Liste, **When** die Vertrauensperson „Fortsetzen“ wählt, **Then**
   öffnet sich das zugehörige Formular mit den Werten des Entwurfs.
4. **Given** ein Entwurf in der Liste, **When** sie „Löschen“ wählt und bestätigt, **Then** ist
   genau dieser Entwurf gelöscht; alle anderen bleiben.
5. **Given** ein Entwurf, dessen Formular inzwischen gespeichert wurde, **When** die Liste
   erscheint, **Then** steht er dort mit dem Zustand „gespeichert“, bis sie ihn löscht oder im
   selben Formular weiterarbeitet.

---

### User Story 3 - Warnung vor dem Sitzungsende (Priority: P2)

Zwei Minuten vor Ablauf der Sitzung zeigt VERA einen Hinweis mit verbleibender Zeit und der
Schaltfläche „Sitzung verlängern“. Vor der harten Grenze von 8 Stunden zeigt VERA einen Hinweis
ohne Verlängerung und sichert offene Eingaben sofort als Entwurf.

**Why this priority**: Die Warnung vermeidet die meisten unfreiwilligen Abmeldungen; der Entwurf
sichert die Eingaben ohnehin, deshalb P2.

**Independent Test**: Eine Sitzung bis 2 Minuten vor Ablauf ohne Eingabe stehen lassen, den Hinweis
prüfen, „Sitzung verlängern“ wählen und prüfen, dass die Sitzung weitere 15 Minuten gilt; für die
harte Grenze mit verkürzter Testkonfiguration dasselbe ohne Verlängerungsmöglichkeit.

**Acceptance Scenarios**:

1. **Given** 2 Minuten ohne Eingabe vor Ablauf der Sitzung, **When** die Zeit erreicht ist,
   **Then** erscheint ein Hinweis mit sekundengenau herunterzählender Restzeit und „Sitzung
   verlängern“; der Hinweis ist für Bildschirmleser angekündigt und per Tastatur erreichbar.
2. **Given** dieser Hinweis, **When** die Vertrauensperson „Sitzung verlängern“ wählt oder etwas
   eingibt, **Then** verschwindet der Hinweis, und die Sitzung gilt wieder 15 Minuten ab jetzt.
3. **Given** der Hinweis und keine Reaktion, **When** die Restzeit abläuft, **Then** wechselt VERA
   zur Anmeldung mit dem Hinweis, dass die Sitzung abgelaufen ist und offene Eingaben als Entwurf
   gesichert sind.
4. **Given** 2 Minuten vor der harten Grenze von 8 Stunden, **When** die Zeit erreicht ist,
   **Then** erscheint ein Hinweis, dass die Sitzung endet und nicht verlängert werden kann; offene
   Eingaben werden sofort als Entwurf gesichert, auch ohne Pause in der Eingabe.

---

### User Story 4 - Ungespeicherte Änderungen kenntlich machen (Priority: P3)

Wer ein Formular mit ungespeicherten Änderungen verlassen oder sich abmelden will, sieht, was mit
den Eingaben geschieht: Bei Mandatsformularen bleiben sie als Entwurf erhalten, bei Formularen der
Einstellungen gehen sie verloren.

**Why this priority**: Verhindert Überraschungen, ändert aber nichts an der Sicherung selbst.

**Independent Test**: In einem Mandatsformular etwas ändern und das Formular verlassen; dann in den
Einstellungen etwas ändern und abmelden; jeweils den Hinweis prüfen.

**Acceptance Scenarios**:

1. **Given** ungespeicherte Änderungen in einem Mandatsformular, **When** die Vertrauensperson das
   Formular über die Navigation verlässt, **Then** sichert VERA den Entwurf sofort und sagt, dass
   die Eingaben als Entwurf erhalten bleiben; sie verlässt das Formular ohne weitere Rückfrage.
2. **Given** ungespeicherte Änderungen in einem Formular der Einstellungen, **When** sie das
   Formular verlässt oder sich abmeldet, **Then** fragt VERA nach, ob die Änderungen verworfen
   werden sollen.
3. **Given** offene Entwürfe des Kontos, **When** sie sich abmeldet, **Then** nennt die
   Bestätigung die Anzahl der Entwürfe, die auf dem Server erhalten bleiben.
4. **Given** ungespeicherte Änderungen, **When** sie den Tab schließt oder neu lädt, **Then**
   zeigt der Browser seine Rückfrage zum Verlassen der Seite, solange eine Sicherung noch aussteht.

---

### User Story 5 - Kein Zugriff anderer, Aufbewahrung wie das Mandat (Priority: P2)

Ein Entwurf ist nur für das Konto sichtbar, das ihn angelegt hat. Er wird nach den Regeln des
Mandats gelöscht, zu dem er gehört.

**Why this priority**: Entwürfe enthalten dieselben Daten wie Mandate (IBAN, Kontoinhaber,
Versicherungswerte) und dürfen weder anderen zugänglich werden noch die Löschfristen unterlaufen.

**Independent Test**: Mit Konto A einen Entwurf anlegen, mit Konto B (auch Administrator) jeden
Zugriff versuchen; das Mandat archivieren und die Stufen aus 004 durchlaufen lassen; den Zustand
des Entwurfs nach jeder Stufe prüfen.

**Acceptance Scenarios**:

1. **Given** ein Entwurf von Konto A, **When** Konto B ihn auflisten, lesen, ändern oder löschen
   will, **Then** wird jeder Versuch abgewiesen, als sei der Entwurf nicht vorhanden, und als
   Sicherheitsereignis protokolliert.
2. **Given** ein Entwurf zu einem Mandat, **When** das Mandat archiviert wird, **Then** bleibt der
   Entwurf in „Meine Entwürfe“ mit dem Zustand „Mandat archiviert“ und lässt sich nur noch
   verwerfen, nicht fortsetzen.
3. **Given** ein Entwurf zu einem Mandat, **When** das Mandat reduziert, eingeschränkt oder
   gelöscht wird (auch als irrtümlich angelegt), **Then** ist der Entwurf im selben Vorgang
   gelöscht.
4. **Given** Entwürfe eines Kontos, **When** das Konto gelöscht wird, **Then** sind alle seine
   Entwürfe gelöscht.
5. **Given** ein Entwurf, **When** das Änderungsprotokoll oder ein Export erstellt wird, **Then**
   kommt der Entwurf darin nicht vor.

---

### Edge Cases

- **Mandat zwischenzeitlich geändert**: Wurde das Mandat oder das Objekt des Formulars nach dem
  Anlegen des Entwurfs gespeichert (z. B. in einem anderen Tab oder auf einem anderen Gerät desselben
  Kontos; Mandate bearbeitet nur die zuständige Vertrauensperson), zeigt VERA beim Fortsetzen einen Hinweis darauf und markiert jedes
  abweichende Feld mit dem gespeicherten Wert daneben. Speichern geschieht gegen den aktuellen
  Stand: Die Werte des Entwurfs ersetzen nur die Felder dieses Formulars. Verwerfen bleibt
  möglich (FR-008).
- **Objekt inzwischen gelöscht**: Wurde die Position, das Gebäude oder die Positionsgruppe des
  Entwurfs inzwischen gelöscht, lässt sich der Entwurf nur noch verwerfen (Zustand „Objekt
  gelöscht“).
- **Kein Zugriff mehr auf das Mandat**: Verliert das Konto den Zugriff auf das Mandat (z. B. künftig
  bei Übergabe an eine andere Vertrauensperson, #75), werden seine Entwürfe zu diesem Mandat im selben
  Vorgang gelöscht.
- **Neues Mandat**: Ein Entwurf für ein noch nicht angelegtes Mandat gehört nur zum Konto. Wird
  das Mandat gespeichert, gilt der Entwurf als „gespeichert“ (FR-007). Öffnet die
  Vertrauensperson „Mandat anlegen“ erneut, während ein offener Entwurf für ein neues Mandat
  besteht, bietet VERA Fortsetzen oder Verwerfen an, bevor ein leeres Formular erscheint. Ein
  zweites neues Mandat lässt sich erst danach beginnen (FR-003).
- **Zwei Tabs mit demselben Formular**: Es gibt je Konto und Formularziel genau einen Entwurf;
  die zuletzt gesicherte Eingabe gilt. Beim Fortsetzen zeigt VERA immer den zuletzt gesicherten
  Stand.
- **Sicherung schlägt fehl** (Netz weg, Server nicht erreichbar): Das Formular zeigt „Entwurf
  nicht gesichert“ und versucht es bei der nächsten Eingabe und spätestens nach 30 Sekunden
  erneut. Die Eingaben bleiben im geöffneten Formular erhalten, solange die Seite offen ist.
- **Sitzung bereits abgelaufen, Sicherung kommt zu spät**: Eine Sicherung nach Sitzungsende wird
  abgewiesen; da Eingaben als Aktivität zählen, liegt die letzte Sicherung bei Ablauf wegen
  Inaktivität mindestens 13 Minuten zurück. Vor der harten Grenze sichert VERA sofort (US3).
- **Archiviertes Mandat wieder aktiv**: Wird ein archiviertes Mandat wieder aktiv, bevor es
  reduziert wird, lässt sich sein Entwurf wieder fortsetzen.
- **Ungültige Werte im Entwurf**: Ein Entwurf darf unvollständige und fachlich ungültige Werte
  enthalten (z. B. halbe IBAN). Die fachliche Prüfung geschieht erst beim Speichern; die
  technische Prüfung (bekannte Felder, Längen, Zeichen) gilt immer (FR-010).
- **Sehr viele oder große Entwürfe**: Je Konto höchstens 500 Entwürfe und je Entwurf höchstens
  32 KB; darüber weist VERA die Sicherung mit einer verständlichen Meldung ab (FR-010).
- **Formular ohne Änderung**: Öffnen und Schließen ohne Änderung legt keinen Entwurf an. Macht die
  Vertrauensperson ihre Änderungen von Hand rückgängig, bleibt der Entwurf bestehen.
- **Version abgeschlossen**: Wird die offene Version eines Mandats abgeschlossen (020), bleibt ein
  Entwurf zu diesem Mandat bestehen; Fortsetzen öffnet das Formular wie üblich für eine neue
  offene Version.

## Requirements *(mandatory)*

### Functional Requirements

- <a id="fr-001"></a>**FR-001**: VERA MUSS für folgende Formulare Entwürfe anlegen: Mandat anlegen,
  Mandat bearbeiten (Stammdaten, Bankverbindung), Gebäude anlegen und bearbeiten, Position anlegen
  und bearbeiten, Positionsgruppe anlegen und bearbeiten. Formulare der Einstellungen (eigene
  Angaben der Vertrauensperson, Einstellungen der Administratoren) und Dialoge mit eigener
  Bestätigung (z. B. Kündigung, Löschung, Abschluss einer Version, Altsystem-Übernahme) bekommen
  keinen Entwurf (Jochen 2026-12-23).
- <a id="fr-002"></a>**FR-002**: Nach jeder Änderung in einem solchen Formular MUSS VERA den
  vollständigen aktuellen Stand des Formulars etwa 2 Sekunden nach der letzten Eingabe als Entwurf
  auf dem Server sichern; sofort beim Verlassen des Formulars und vor der harten Sitzungsgrenze
  (FR-013). Das Formular MUSS den Zustand der Sicherung zeigen („Entwurf gesichert hh:mm“,
  „Entwurf wird gesichert“, „Entwurf nicht gesichert“) und eine fehlgeschlagene Sicherung bei der
  nächsten Eingabe, spätestens nach 30 Sekunden, wiederholen.
- <a id="fr-003"></a>**FR-003**: Es MUSS je Konto und Formularziel höchstens einen Entwurf geben.
  Formularziel ist das bearbeitete Objekt (Mandat, Gebäude, Position, Positionsgruppe) oder, für
  ein noch nicht vorhandenes Objekt, die Kombination aus Formular und übergeordnetem Mandat
  (z. B. „neue Position in Mandat 30012“, „neues Mandat“). Eine neue Sicherung ersetzt den Stand
  des Entwurfs. Für ein neues Objekt gibt es damit höchstens einen Entwurf je Formular, bei
  Gebäude, Position und Positionsgruppe je Mandat: Besteht er, bietet das Formular erst Fortsetzen
  oder Verwerfen an; ein zweites neues Objekt lässt sich erst danach beginnen (Jochen
  2026-12-23). Wird ein neues Objekt erfolgreich gespeichert, MUSS sein Entwurf an das neu
  angelegte Mandat bzw. Objekt gebunden werden (Formularziel wie beim Bearbeiten, Zustand
  „gespeichert“); damit gilt FR-011 auch für ihn, und der Platz für ein weiteres neues Objekt ist
  frei.
- <a id="fr-004"></a>**FR-004**: Öffnet ein Konto ein Formular, zu dessen Ziel ein fortsetzbarer
  Entwurf besteht, MUSS VERA vor der Bearbeitung „Entwurf fortsetzen“ und „Entwurf verwerfen“
  anbieten, mit dem Zeitpunkt der letzten Sicherung. „Fortsetzen“ füllt das Formular mit den
  Werten des Entwurfs; „Verwerfen“ löscht den Entwurf und zeigt den gespeicherten Stand.
- <a id="fr-005"></a>**FR-005**: Meldet sich ein Konto an, nachdem seine vorige Sitzung durch
  Inaktivität oder die harte Grenze geendet hat, und hat es in dieser Sitzung einen Entwurf
  gesichert, MUSS VERA nach der Anmeldung das Formular des zuletzt gesicherten Entwurfs öffnen
  und „Entwurf fortsetzen“ oder „Entwurf verwerfen“ anbieten (Jochen 2026-12-23). Welches Formular
  das ist, weiß der Server aus dem Entwurf; auf dem Endgerät wird dafür nichts gespeichert, und
  ein Ziel außerhalb von VERA ist ausgeschlossen. In allen anderen Fällen MUSS VERA nach der
  Anmeldung, wenn das Konto Entwürfe hat, einen Hinweis mit deren Anzahl und einem Link zur Seite
  „Meine Entwürfe“ zeigen; Entwürfe für nie gespeicherte neue Mandate nennt der Hinweis eigens
  (Jochen 2026-12-23). Die Seite ist über das Menü jederzeit erreichbar.
- <a id="fr-006"></a>**FR-006**: Die Seite „Meine Entwürfe“ MUSS alle Entwürfe des angemeldeten
  Kontos zeigen, die neuesten zuerst, mit Formular, Mandatsnummer und Name des Mitglieds (bei
  einem neuen Mandat den bisher eingegebenen Namen, sonst „Neues Mandat“), Zeitpunkt der letzten
  Sicherung und Zustand, bei einem Entwurf für ein nie gespeichertes neues Mandat zusätzlich „seit
  N Tagen nicht geändert“ (Jochen 2026-12-23), und je Entwurf „Fortsetzen“ (nur im Zustand „offen“ oder „gespeichert“)
  und „Löschen“ mit Bestätigung anbieten. Löschen entfernt genau diesen Entwurf endgültig.
- <a id="fr-007"></a>**FR-007**: Ein Entwurf MUSS einen der Zustände haben: „offen“; „gespeichert“
  (das Formular wurde nach der letzten Sicherung erfolgreich gespeichert); „Mandat archiviert“;
  „Objekt gelöscht“. In den Zuständen „Mandat archiviert“ und „Objekt gelöscht“ DARF er nur
  verworfen werden. Eine neue Eingabe im selben Formular setzt den Zustand wieder auf „offen“.
- <a id="fr-008"></a>**FR-008**: Ein Entwurf MUSS den Stand des Mandats festhalten, auf dem er
  beruht. Wurde das Mandat seither gespeichert, MUSS VERA beim Fortsetzen darauf hinweisen und
  jedes Feld des Formulars, in dem Entwurf und gespeicherter Stand verschieden sind, markieren und
  den gespeicherten Wert daneben zeigen; die Vertrauensperson ändert solche Felder bei Bedarf von
  Hand (Jochen 2026-12-23). Speichern nach dem Fortsetzen geschieht gegen den aktuellen Stand und
  ändert nur die Felder des jeweiligen Formulars; alle fachlichen Prüfungen und die Erkennung
  gleichzeitiger Änderungen beim Speichern gelten unverändert.
- <a id="fr-009"></a>**FR-009**: VERA DARF Entwürfe nicht automatisch löschen, weder beim
  erfolgreichen Speichern des Formulars noch nach einer Frist (Jochen 2026-12-18), auch nicht bei
  Entwürfen für nie gespeicherte neue Mandate (Jochen 2026-12-23). Ausnahmen sind nur die
  Löschungen nach FR-011 und FR-012. Begründung zur Speicherbegrenzung (Art. 5 Abs. 1 lit. e
  DSGVO): Ein Entwurf zu einem Mandat lebt nie länger als das Mandat (FR-011); jeder Entwurf ist für
  die Vertrauensperson jederzeit sichtbar und löschbar (FR-006), und lange unveränderte Entwürfe
  für neue Mandate werden hervorgehoben (FR-005, FR-006).
- <a id="fr-010"></a>**FR-010**: Der Server MUSS jede Sicherung technisch prüfen: bekanntes Formular
  und nur dessen Felder, Längen höchstens wie beim Speichern des Formulars, keine Steuerzeichen
  außer Zeilenumbrüchen in mehrzeiligen Feldern, je Entwurf höchstens 32 KB, je Konto höchstens
  500 Entwürfe. Fachliche Regeln (Pflichtfelder, IBAN-Prüfziffer, Wertgrenzen) gelten für Entwürfe
  nicht. Werte aus Entwürfen werden nie als Markup ausgegeben. Je Konto sind höchstens 1.200
  Sicherungen je Stunde zulässig; darüber weist VERA weitere Sicherungen ab, das Formular zeigt
  „Entwurf nicht gesichert“, und es entsteht ein Sicherheitsereignis. Eine wegen der Prüfung
  abgewiesene Sicherung erzeugt höchstens ein Ereignis `INPUT_REJECTED` je Konto, Formularziel und
  Stunde; das Formular zeigt „Entwurf nicht gesichert“ beim betroffenen Feld. Diese Grenzen sind
  technische Schutzgrenzen und bleiben fest.
- <a id="fr-011"></a>**FR-011**: Ein Entwurf zu einem bestehenden Mandat MUSS dessen Aufbewahrung
  folgen (004, Jochen 2026-12-23): Wird das Mandat archiviert, wechselt der Entwurf in den Zustand
  „Mandat archiviert“; wird es wieder aktiv, wieder in den vorherigen Zustand. Wird das Mandat
  reduziert, eingeschränkt oder gelöscht, auch als irrtümlich angelegt, MUSS der Entwurf im selben
  Vorgang gelöscht werden. Dasselbe gilt, wenn das Konto den Zugriff auf das Mandat verliert.
  Wird das Objekt eines Entwurfs (Gebäude, Position, Positionsgruppe) gelöscht, wechselt der
  Entwurf in den Zustand „Objekt gelöscht“.
- <a id="fr-012"></a>**FR-012**: Wird ein Konto gelöscht, MÜSSEN alle seine Entwürfe im selben
  Vorgang gelöscht werden, auch die zu neuen Mandaten. Heute lassen sich Konten nicht löschen
  (003, „Nicht Teil“); die Regel gilt für das Feature, das das Löschen einführt. Ein noch nicht
  freigeschaltetes oder abgelehntes Konto kann keine Entwürfe anlegen, weil es keine
  Mandatsfunktion nutzen darf (002 FR-014). Sperren und Zurücksetzen eines Kontos (003) lassen
  seine Entwürfe unverändert, wie seine Mandate.
- <a id="fr-013"></a>**FR-013**: 2 Minuten vor dem Ende der Sitzung wegen Inaktivität MUSS VERA
  einen Hinweis mit herunterzählender Restzeit und „Sitzung verlängern“ zeigen; „Sitzung
  verlängern“ oder eine Eingabe hält die Sitzung am Leben. 2 Minuten vor der harten Grenze von 8
  Stunden MUSS VERA einen Hinweis ohne Verlängerung zeigen und offene Eingaben sofort sichern.
  Endet die Sitzung, MUSS VERA zur Anmeldung wechseln und dort sagen, dass die Sitzung abgelaufen
  ist und offene Eingaben in Mandatsformularen als Entwurf gesichert sind. Beide Hinweise MÜSSEN
  für Bildschirmleser angekündigt und per Tastatur bedienbar sein. Die Vorlaufzeit von 2 Minuten
  gilt für alle Seiten, auch die Einstellungen.
- <a id="fr-014"></a>**FR-014**: Verlässt ein Konto ein Mandatsformular mit ungespeicherten
  Änderungen über die Navigation, MUSS VERA den Entwurf sofort sichern und ohne Rückfrage sagen,
  dass die Eingaben als Entwurf erhalten bleiben. Bei Formularen der Einstellungen MUSS VERA vor
  dem Verlassen und vor dem Abmelden nachfragen, ob die Änderungen verworfen werden sollen. Die
  Bestätigung des Abmeldens MUSS die Anzahl der offenen Entwürfe nennen. Steht beim Schließen oder
  Neuladen des Tabs eine Sicherung noch aus, MUSS VERA die Rückfrage des Browsers auslösen.
- <a id="fr-015"></a>**FR-015**: Entwürfe MÜSSEN auf dem Server verschlüsselt gespeichert werden wie
  Mandatsinhalte (001 R20) und mit dem Mandat gelöscht werden (FR-011); Sicherungen enthalten
  Entwürfe wie Mandate, bis sie selbst ablaufen (001 R20, 004). Verschlüsselt sind alle Werte
  eines Entwurfs, auch der Name, den „Meine Entwürfe“ für ein neues Mandat zeigt. Die
  Schlüsselpflege nach einem kompromittierten Schlüssel (001 FR-046) MUSS auch alle Entwürfe neu
  verschlüsseln. Auf dem Endgerät DÜRFEN weder Entwürfe noch
  Formularwerte gespeichert werden; 001 FR-004 und FR-032 gelten unverändert. Nach Sitzungsende
  DÜRFEN keine Werte eines Entwurfs sichtbar sein.
- <a id="fr-016"></a>**FR-016**: Nur das Konto, das einen Entwurf angelegt hat, DARF ihn auflisten,
  lesen, ändern oder löschen; das gilt auch gegenüber Konten mit anderen Rollen (Administrator, Export, Lastschrift).
  Ein Konto DARF nur Entwürfe zu Mandaten anlegen, die es bearbeiten darf, und das Objekt eines
  Entwurfs (Gebäude, Position, Positionsgruppe) MUSS zu diesem Mandat gehören; die Prüfung
  geschieht bei jeder Sicherung. Ein fremder oder nicht vorhandener Entwurf MUSS dieselbe Antwort ergeben
  (nicht gefunden). Abgewiesene Zugriffe MÜSSEN als Sicherheitsereignis ohne Werte des Entwurfs
  protokolliert werden. Werte eines Entwurfs DÜRFEN nie in Fehlermeldungen, Logs,
  Sicherheitsereignissen oder Adressen erscheinen; in einer Adresse steht höchstens die Kennung des
  Entwurfs.
- <a id="fr-017"></a>**FR-017**: Ein Entwurf ist kein gespeicherter Stand: Er DARF weder im
  Änderungsprotokoll noch in Versionen, Dokumenten, Summen, Auswertungen oder Exporten (005)
  vorkommen und ändert das Mandat nicht. Sicherungen und Fortsetzen werden nicht protokolliert;
  das Löschen eines Entwurfs durch das Konto ebenfalls nicht.
- <a id="fr-018"></a>**FR-018**: Sicherheitsinventar, Datenschutzdokumentation (Verzeichnis der
  Verarbeitungstätigkeiten, Aufbewahrung 004) und Release-Hinweise MÜSSEN die Entwürfe beschreiben:
  Inhalt, Zweck, Verschlüsselung, Löschung nach FR-009, FR-011 und FR-012.

### Key Entities

- **Entwurf**: gehört genau zu einem Konto; Formular, Formularziel (Mandat und gegebenenfalls
  Gebäude, Position oder Positionsgruppe, oder „neu“), verschlüsselte Formularwerte, Stand des
  Mandats bei der ersten Sicherung, Zeitpunkt der letzten Sicherung, Zustand (offen, gespeichert,
  Mandat archiviert, Objekt gelöscht). Höchstens einer je Konto und Formularziel.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Nach einem Sitzungsende wegen Inaktivität sind 100 % der Eingaben in
  Mandatsformularen, die mindestens 3 Sekunden vor dem Ende gemacht wurden, nach erneuter
  Anmeldung desselben Kontos wieder verfügbar, auch auf einem anderen Gerät.
- <a id="sc-002"></a>**SC-002**: Beim Ende nach 8 Stunden sind 100 % der Eingaben verfügbar, die bis
  zum Erscheinen des Hinweises vor der harten Grenze gemacht wurden.
- <a id="sc-003"></a>**SC-003**: Nach Sitzungsende oder Abmeldung findet eine Untersuchung des
  Geräts (Browser-Speicher, Cache) keine Formularwerte und keine Entwürfe.
- <a id="sc-004"></a>**SC-004**: 100 % der Zugriffsversuche auf fremde Entwürfe, auch durch
  Administratoren, werden abgewiesen und protokolliert.
- <a id="sc-005"></a>**SC-005**: Nach jeder Aufbewahrungsstufe aus FR-011 und nach Löschung eines
  Kontos ist kein zugehöriger Entwurf mehr vorhanden oder lesbar.
- <a id="sc-006"></a>**SC-006**: Eine Vertrauensperson findet und setzt einen Entwurf nach der
  Anmeldung in höchstens 30 Sekunden fort.
- <a id="sc-007"></a>**SC-007**: Die Sicherung behindert die Eingabe nicht: Tippen bleibt während
  der Sicherung ohne spürbare Verzögerung, und der Zustand der Sicherung ist nach spätestens 5
  Sekunden aktuell.

## Assumptions

- Entwürfe sind Formularwerte, keine Fotos: Fotos werden weiterhin sofort an gespeicherten
  Positionen abgelegt.
- Mandate bearbeitet nur die zuständige Vertrauensperson; Entwürfe gibt es deshalb nur für sie.
  Die Rechte zum Bearbeiten bleiben unverändert.
- Die Pause von 2 Sekunden, die Wiederholung nach 30 Sekunden, die Vorlaufzeit der Warnung von 2
  Minuten und die Grenzen aus FR-010 sind technische Werte und keine fachlichen Regeln; sie stehen
  deshalb nicht in den Einstellungen.
- „Kein automatisches Löschen beim Speichern“ (Jochen 2026-12-18) bleibt bestehen; damit die Liste
  nicht unbegrenzt wächst, gibt es je Formularziel nur einen Entwurf (FR-003), und gespeicherte
  Entwürfe sind als solche erkennbar (FR-007).
- Der Server kennt Beginn und letzte Aktivität der Sitzung; das Frontend erfährt daraus, wann die
  Sitzung endet, sodass die Warnung auch nach dem Neuladen der Seite stimmt.
- Die Auskunft über eigene Entwürfe (Art. 15 DSGVO) gibt die Seite „Meine Entwürfe“; eine
  Auskunft für Mitglieder ist #85. Sie muss Daten in Entwürfen einbeziehen, auch in solchen für
  noch nicht angelegte Mandate.
- Hinweis nach der Anmeldung und „Meine Entwürfe“ zeigen Mitgliedernamen wie die Mandatsliste;
  es gelten dieselben Schutzannahmen (nur eigenes Konto, Sitzungsende, nichts auf dem Gerät).

## Nicht Teil dieses Features

- Speichern ohne Verbindung beim Hofbesuch (#86).
- Benachrichtigung des Frontends über Änderungen anderer (#63).
- Entwürfe für Formulare der Einstellungen und für Dialoge mit eigener Bestätigung.
- Automatisches Zusammenführen und Auswahl je Feld zwischen Entwurf und zwischenzeitlich
  gespeichertem Stand; VERA zeigt Abweichungen nur an (FR-008).
