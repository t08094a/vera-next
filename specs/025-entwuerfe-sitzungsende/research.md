# Research: Eingaben als Entwurf auf dem Server sichern (025)

## R1 – Ort der Entwürfe: Modul `mandate`, eigene Sammlung

**Entscheidung**: Entwürfe liegen in einer neuen Sammlung `mandate_drafts` des Moduls `mandate`,
Paket `mandate.internal.draft` mit Controller unter `mandate.internal.draft.web`.

**Begründung**: Ein Entwurf hängt am Mandat: Zugriffsrecht (zuständige Vertrauensperson),
Aufbewahrung (FR-011) und Verschlüsselung (R2) folgen dem Mandat. Im selben Modul lässt sich das
Löschen in derselben Transaktion wie Reduzieren, Einschränken und Löschen erledigen, ohne neue
Ports oder Ereignisse zwischen Modulen. Der Inhalt des Mandats selbst bleibt unberührt (FR-017).

**Verworfen**: Eigenes Modul `draft`: bräuchte einen Port in `mandate` für Zugriff, Status und
jede Aufbewahrungsstufe und Ereignisse in beide Richtungen, ohne Gewinn. Entwurf als Feld im
Mandatsdokument: würde das Mandat bei jeder Sicherung ändern, seinen Stand (`version`) erhöhen
und gleichzeitige Änderungen falsch melden.

## R2 – Verschlüsselung: eigener Datenschlüssel je Entwurf

**Entscheidung**: Jeder Entwurf bekommt beim ersten Sichern einen eigenen Datenschlüssel
(`DataProtector.newDataKey()`, wie Mandate), verschlüsselt mit dem Schlüssel der Organisation.
Die Formularwerte werden mit `ProtectionContext("mandate_drafts", draftId)` verschlüsselt. Damit
lässt sich der Chiffretext nicht in einen anderen Entwurf oder ein Mandat verschieben.

**Begründung**: „Verschlüsselt wie Mandatsinhalte“ (FR-015). Den Datenschlüssel des Mandats zu
nehmen, ginge nur für bestehende Mandate. Er würde außerdem den Wechsel des Schlüssels
(`MandateKeyMaintenance`) an die Entwürfe koppeln, denn der Wechsel gibt jedem Mandat einen neuen
Datenschlüssel. Ein eigener Schlüssel gilt auch für neue Mandate. Gelöscht wird der Entwurf mit
seinem Schlüssel, im selben Vorgang wie das Mandat (FR-011).

**Folge**: Die Schlüsselpflege verschlüsselt auch alle Entwürfe neu (eigener Zähler im Bericht).
Die Wartungsrolle bekommt `find` und `update` auf `mandate_drafts`.

**Verworfen**: Klartext; Verschlüsselung im Browser (siehe Issue #64, verworfen).

## R3 – Form der Formularwerte: flaches Objekt je Formular mit Positivliste

**Entscheidung**: Ein Entwurf speichert die Werte des Formulars als flaches JSON-Objekt. Schlüssel
sind die Feldnamen des Formulars, verschachtelte Werte als Pfad mit Punkt (`sums.buildings`).
Werte sind Text oder Wahrheitswert. Der Server prüft die Werte vor dem Verschlüsseln gegen eine
Positivliste je Formular (`DraftForm`, Aufzählung) mit Feldname, Typ und Höchstlänge:

- Höchstlängen wie beim Speichern des Formulars, aus den vorhandenen Eingabeprüfungen.
- Felder ohne eigene Grenze (Beträge, Zahlen und Datumsangaben in Rohform): höchstens 40 Zeichen.
- Mehrzeilige Felder (Bemerkungen, Beschreibung) dürfen Zeilenumbrüche enthalten. Andere
  Steuerzeichen sind verboten, wie in 001.
- Unbekannte Felder werden abgewiesen (`422`, `INPUT_REJECTED`).
- Fehlende Felder sind leer.
- Fachliche Regeln (Pflicht, Prüfziffer, Bereich) gelten nicht (FR-010).

Höchstens 32 KB Klartext je Entwurf: sicher unter der bestehenden Größengrenze von 64 KB je JSON-Anfrage (`RequestSizeLimitFilter`), sodass die eigene Prüfung `DRAFT_TOO_LARGE` vor der Anfragegrenze greift, und weit über dem größten zulässigen Formular (Position, rund 10 KB).

**Begründung**: Die Formulare halten ihre Werte schon als Texte (rohe Eingabe, z. B. „1.234,5“),
damit lassen sie sich unverändert wiederherstellen, auch halbfertig. Eine Positivliste erfüllt
Prinzip II ohne eigenes Schema je Feld in OpenAPI. Ein Test gleicht die Feldlisten von Frontend und
Backend ab (gleiche Namen, Grenzen im Frontend nicht größer).

**Verworfen**: Typisierte Eingabe wie beim Speichern: Halbfertige Eingaben (halbe IBAN,
„12,“) wären nicht darstellbar. Beliebiges JSON ohne Positivliste: verstößt gegen Prinzip II.

## R4 – Formularziel und Zustand

**Entscheidung**:

- **Formularziel** `targetKey` = Formular + Mandat + Objekt. Bei einem neuen Objekt steht statt
  des Objekts `new`, beim neuen Mandat auch statt des Mandats.
- Eindeutiger Index (`accountId`, `targetKey`). So gibt es höchstens einen Entwurf je Konto und
  Ziel (FR-003).
- Gesichert wird mit `PUT` auf das Ziel: Ein vorhandener Entwurf wird ersetzt, sonst entsteht ein
  neuer. Zwei Tabs: Es gilt die zuletzt gesicherte Eingabe.
- **Gespeicherter Zustand** nur `OPEN` oder `SAVED`. Nach erfolgreichem Speichern des Formulars
  meldet das Frontend `POST …/saved`; die nächste Sicherung setzt wieder `OPEN`.
- **Bindung nach dem Speichern eines neuen Objekts** (FR-003, Checkliste): `POST …/saved` trägt dann
  Mandat bzw. Objekt des angelegten Stands. Der Server prüft die Zugehörigkeit, setzt `mandateId`,
  `objectId` und ein neues `targetKey` (Formular wie beim Bearbeiten) und `boundAt`. Ab dann gilt
  die Aufbewahrung des Mandats (R10).
- **Abgeleitete Zustände** `MANDATE_ARCHIVED` und `OBJECT_DELETED` berechnet der Server beim Lesen
  aus dem Mandat (Status, vorhandene Objekte). Damit stimmen sie auch nach Archivieren und
  Wiederaufleben ohne zusätzliche Schreibvorgänge im Archivierungslauf.

**Begründung**: Abgeleitete Zustände können nicht veralten. Der Archivierungslauf (`ArchivingJob`)
und das Löschen einzelner Objekte bleiben unverändert.

**Verworfen**: Gespeicherter Zustand für alle Fälle: bräuchte Schreibvorgänge an jeder Stelle, die
Status oder Objekte ändert.

## R5 – Erkennen „Sitzung durch Ablauf beendet“ und Rückkehr ins Formular

**Entscheidung**:

- **Abmelden merken:** Beim ausdrücklichen Abmelden einer vollständigen Anmeldung speichert
  `identity` den Zeitpunkt am Konto (`lastLogoutAt`); ein Abmelden mitten in den Anmeldeschritten
  zählt nicht (Code-Review).
- **Beim Anmelden bestimmen:** Bei jeder Anmeldung kennt `AuthFlow` schon die vorige Anmeldung
  (`previousLogin.at`). Liegt keine Abmeldung danach, gilt die vorige Sitzung als durch Ablauf
  beendet. Das gilt auch nach Absturz oder geschlossenem Tab.
- **Ergebnis an das Frontend:** Der Wert wird in der neuen Sitzung festgehalten und kommt im
  `AuthState` als `previousSessionExpired` an.
- **Formular öffnen:** Ist der Wert gesetzt, holt das Frontend den neuesten Entwurf im Zustand
  `OPEN`, der nach `previousLogin.at` und vor Beginn der aktuellen Anmeldung gesichert wurde, und öffnet sein Formular mit Fortsetzen oder
  Verwerfen (FR-005). Sonst zeigt es den Hinweis auf „Meine Entwürfe“.
- **Grund auf der Anmeldeseite:** Beendet das Frontend die Sitzung selbst, hängt es nur
  `?grund=abgelaufen` an die Anmeldeseite (FR-013). Mandatsdaten oder Ziele stehen nicht in der
  Adresse.

**Begründung**: Kein Speicher auf dem Endgerät (FR-015), kein Ziel aus der Adresse, also keine
offene Weiterleitung. Der Server kennt die Entwürfe ohnehin.

**Grenzen**: Bei parallelen Sitzungen auf mehreren Geräten ist „vorige Sitzung“ nicht eindeutig.
Dann entscheidet die letzte Abmeldung und die neueste Sicherung, im schlimmsten Fall öffnet sich
ein Formular, das man verwirft. Das ist vertretbar.

**Verworfen**:

- Ziel im `sessionStorage`: wäre Speicher auf dem Gerät und wird durch `Clear-Site-Data`
  gelöscht.
- Ziel als Rücksprungadresse: Gefahr einer offenen Weiterleitung, und es gilt nicht nach Absturz.

## R6 – Warnung vor dem Ende der Sitzung

**Entscheidung**:

- **Ende nach 8 Stunden:** `AuthState` liefert in `AUTHENTICATED` neu `sessionEndsAt`, die
  Anmeldung plus 8 Stunden (`LoginSession.startedAt`). Das Ende wegen Inaktivität rechnet das
  Frontend wie bisher ab der letzten eigenen Anfrage, mit einem Prüfintervall Sicherheitsabstand.
- **Anzeige:** Neue Komponente `SessionExpiryWarning` in `SessionContext`. 2 Minuten vor dem
  früheren der beiden Enden erscheint ein `alertdialog` mit Live-Region, zählt sekundengenau
  herunter und bekommt den Fokus.
- **„Sitzung verlängern“** sendet `GET /api/auth/session`. Das zählt als Aktivität, wie
  Tastatureingaben heute auch (001 FR-004).
- **Vor der harten Grenze** gibt es keine Verlängerung. Ein Ereignis veranlasst alle offenen
  Mandatsformulare, sofort zu sichern.
- **Nach Ablauf** geht es zur Anmeldung mit `?grund=abgelaufen`, und die Seite zeigt den Text aus
  FR-013.

**Begründung**: Die bestehende Logik bleibt, und das Frontend erfährt die harte Grenze auch nach
dem Neuladen. Das Prüfintervall `CHECK_MS` bleibt, die Warnung stützt sich darauf.

**Verworfen**: Zeitgeber vom Server per Push (#63, nicht Teil).

## R7 – Sichern im Frontend: gemeinsamer Hook

**Entscheidung**: Ein Hook `useDraft(target, values, baseVersion)` in
`frontend/src/features/drafts/`.

- **Zeitpunkt:** sichert 2 s nach der letzten Änderung, sofort bei `flush()` (Verlassen,
  Ereignis der harten Grenze) und wiederholt nach Fehler bei der nächsten Änderung, spätestens
  nach 30 s.
- **Rückgabe:** Zustand der Sicherung, `markSaved()` und `discard()`.
- **Keine Überholung:** Höchstens eine Anfrage läuft zugleich. Kommt während einer laufenden
  Anfrage eine Änderung, wird danach mit dem neuesten Stand gesichert.
- **Leere Eingabe:** Werte gleich dem Ausgangsstand erzeugen keinen Entwurf.
- **Vergleich:** Werte werden als JSON mit sortierten Schlüsseln verglichen, weil der Server die
  Reihenfolge nicht garantiert (Code-Review).
- **Unbekannter Entwurf:** Scheitert die Suche nach einem vorhandenen Entwurf, sichert das Formular
  nichts, bis „Erneut prüfen“ klappt; eine veraltete `?entwurf=`-Adresse fällt auf die Liste
  zurück (Code-Review).
- **Verlassen der Seite:** `beforeunload` nur, solange eine Sicherung aussteht (FR-014).
- **Fortsetzen:** Eine gemeinsame Komponente `DraftOffer` zeigt „Entwurf fortsetzen“ oder
  „Entwurf verwerfen“. Sie markiert beim Fortsetzen abweichende Felder mit dem gespeicherten Wert
  (FR-008, Komponente `DraftDifference` neben dem Feld).
- **Einbau:** in `MandateForm` (Anlegen und Bearbeiten), `BuildingForm`, `PositionForm` und
  `PositionGroupForm`, jeweils mit einer Abbildung `toDraftValues` und `fromDraftValues`.

**Begründung**: Ein einziger Ort für Zeitsteuerung und Fehlerfälle; die Formulare liefern nur
ihre Werte.

## R8 – Fortsetzen von Formularen in Dialogen

**Entscheidung**: Gebäude, Position und Positionsgruppe öffnen sich als Dialog auf der Seite des
Mandats (`PositionsSection`). „Fortsetzen“ aus „Meine Entwürfe“ oder nach der Anmeldung führt auf
`/mandate/:id?entwurf=<draftId>`. Die Seite öffnet den passenden Dialog mit den Werten des
Entwurfs und entfernt den Parameter aus der Adresse. Mandat anlegen geht auf
`/mandate/neu?entwurf=<id>`, Bearbeiten auf `/mandate/:id/bearbeiten?entwurf=<id>`.

**Begründung**: Die Kennung des Entwurfs ist kein Mandatsdatum und nur für das eigene Konto
lesbar.

## R9 – Grenzen, Ereignisse, Zugriff

**Entscheidung**:

- **Nutzungsgrenze:** neue Art `DRAFT_SAVE`, 1.200 je Stunde und Konto, fest. Darüber `429` und
  `USAGE_LIMIT_EXCEEDED` (FR-010). Auch abgewiesene Sicherungen und abgewiesene Zugriffe zählen,
  damit sie das Ereignisprotokoll nicht fluten; die Drossel von `INPUT_REJECTED` zählt je Konto und
  Formular, nicht je Ziel, weil das Ziel Kennungen aus der Anfrage enthält (Code-Review).
- **Schlüsselpflege und gleichzeitiges Sichern:** Ein Entwurf wird nur ersetzt, wenn noch derselbe
  Datenschlüssel gespeichert ist; sonst liest der Dienst ihn neu und versucht es bis zu dreimal
  (Code-Review).
- **Zugriff:** nur Rolle Vertrauensperson mit vollständiger Anmeldung. Entwürfe zu einem Mandat
  nur, wenn das Mandat für das Konto lesbar ist (zuständige Vertrauensperson, nicht
  eingeschränkt). Das wird bei jeder Sicherung geprüft.
- **Fremde Entwürfe:** Ein fremder Entwurf ergibt dieselbe `404` wie ein nicht vorhandener.
  Abgewiesene Zugriffe erzeugen das neue Ereignis `DRAFT_NOT_ACCESSIBLE`, nur mit Konto und
  Kennung des Entwurfs, ohne Werte (FR-016).
- **Archiviertes Mandat:** Sichern auf ein archiviertes Mandat ergibt `409 ARCHIVED` wie Änderungen
  am Mandat. Das Formular lässt sich dann ohnehin nicht öffnen.
- **Höchstzahl:** mehr als 500 Entwürfe ergeben `422 TOO_MANY_DRAFTS`.
- **Nicht protokolliert:** Sicherung, Fortsetzen und Löschen kommen weder ins Änderungsprotokoll
  noch in die Sicherheitsereignisse (FR-017).

**Begründung**: Dieselben Muster wie bei Mandaten (`MANDATE_NOT_ACCESSIBLE`, `UsageKind`).

## R10 – Aufbewahrung

**Entscheidung**:

- **Löschen mit dem Mandat:** `MandateRetentionService.reduce`, `restrict` und `erase` sowie
  `MandateService.deleteErroneous` rufen in ihrer Transaktion `DraftStore.removeAllOf(mandateId)`
  auf. Die Aufbewahrungsrolle bekommt `find` und `remove` auf `mandate_drafts`.
- **Archiviert:** wird beim Lesen abgeleitet (R4).
- **Konten:** Für das spätere Löschen von Konten gibt es nur den Hinweis in Datenmodell und Doku
  (FR-012). Ein Port entsteht erst mit dem Feature, das Konten löscht.

**Begründung**: Dieselbe Transaktion wie bei Inhalt, Versionen und Dokumenten (004, 020, 021).

## R11 – Abmelden und ungespeicherte Änderungen

**Entscheidung**:

- **Abmelden:** Die Schaltfläche fragt `GET /api/drafts/count` ab. Bei offenen Entwürfen nennt
  die Bestätigung deren Anzahl. Bei ungespeicherten Änderungen in den Einstellungen fragt sie, ob
  sie verworfen werden sollen.
- **Einstellungen verlassen:** Die Routentabelle legt um die Seiten mit Einstellungsformularen
  einen gemeinsamen Wächter (`UnsavedChanges`, Kennzeichen `guarded`). Ein Formular gilt als
  „ungespeichert“ ab einer Eingabe (`input`, `change`), bis es abgesendet wurde und danach eine
  ändernde Anfrage erfolgreich war (Ereignis des API-Clients); ein abgewiesenes Speichern (422)
  lässt es ungespeichert (Code-Review). Er fängt die Navigation mit dem Blocker des Daten-Routers ab.
  So bleiben die sechs Seiten unverändert.
- **Kein Aufhalten durch den Browser:** Öffnet die App selbst die Anmeldeseite (Sitzungsende,
  Abmelden), fragt kein Formular den Browser nach dem Verlassen (`isLeavingApp`, Code-Review).
- **Mandatsformulare verlassen:** `useDraft` sichert beim Aushängen des Formulars (Seite verlassen,
  Dialog abbrechen) eine ausstehende Sicherung sofort und meldet das Ereignis `vera:draft-kept`; das
  Layout zeigt dann 5 Sekunden „Eingaben als Entwurf gesichert“ (FR-014).
- **Abmelden:** Vorher sichern alle offenen Mandatsformulare (`requestDraftFlush`, wartet auf alle
  Sicherungen).

**Begründung**: Die vorhandene Navigation (React Router) bietet dafür einen Blocker; ein eigener
Wächter hält die Regel an einer Stelle.
