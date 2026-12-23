# Feature Specification: Angaben der Vertrauensperson in ihren Einstellungen

**Feature Branch**: `023-vertrauensperson-daten`

**Created**: 2026-12-23

**Status**: Draft

**Issue**: [#74](https://github.com/t08094a/vera-next/issues/74)

**Input**: User description: "Issue #74 „Vertrauensperson pflegt ihre Daten in den
Einstellungen“. Die Vertrauensperson pflegt ihre eigenen Kontaktdaten in ihren Einstellungen; sie
erscheinen auf dem Versicherungsschein (021/#70), der heute nur die Benutzerkennung zeigt und
„Telefon Vertrauensperson“ leer lässt (021 FR-009). Daten: Name und Telefon (Pflicht), Anschrift,
Mobil, E-Mail (freiwillig), dazu die Bankverbindung für die Einhebegebühr (#88): Kontoinhaber und
IBAN (freiwillig). Pflege nur durch die Vertrauensperson selbst, nicht durch den Administrator.
Solange Name oder Telefon fehlen, kann diese Vertrauensperson keine Mandate anlegen und keine
Versionen abschließen, mit Hinweis auf die Einstellungen. Änderungen wirken auf neu erzeugte
Dokumente, abgeschlossene Versionen behalten die Daten von damals; Änderungen werden protokolliert.
Die IBAN wird wie beim Mandat geprüft. Nicht Teil: Druck- und PDF-Profile (#71),
SEPA-Überweisungsdatei (#88). …"

## Clarifications

### Session 2026-12-23

- Q: Welche Angaben der Vertrauensperson sind Pflicht? → A (Jochen): Name und Telefon; Anschrift,
  Mobil und E-Mail sind freiwillig. Solange eine Pflichtangabe fehlt, kann diese Vertrauensperson
  keine Mandate anlegen und keine Versionen abschließen (FR-002, FR-007).
- Q: Darf der Administrator die Angaben einer Vertrauensperson pflegen? → A (Jochen): Nein, nur die
  Vertrauensperson selbst (FR-005).
- Q: Gehört die Bankverbindung der Vertrauensperson aus #88 schon in dieses Feature? → A (Jochen):
  Ja, Kontoinhaber und IBAN als freiwillige Angaben (FR-001, FR-004).
- Nach der Spec (Jochen 2026-12-23): Auf den Versicherungsschein kommen zusätzlich Mobil und
  E-Mail der Vertrauensperson, wenn sie gefüllt sind (US2, FR-003).
- Q: Soll der Administrator in Kontenübersicht und Freigaben den Namen der Vertrauensperson
  sehen? → A (Jochen): Name und Telefon, nur lesend, damit er die Person bei Sperre oder
  Rücksetzcode anrufen kann (US4, FR-005).
- Q: Bei welchen Änderungen ihrer Angaben muss sich die Vertrauensperson erneut anmelden? →
  A (Jochen): Nur beim Ändern oder Entfernen der Bankverbindung (US1, FR-006).
- Q: Wie erfährt eine Vertrauensperson nach dem Einspielen, dass sie Name und Telefon eintragen
  muss? → A (Jochen): Hinweis oben auf jeder Seite mit Link zu den Einstellungen, solange Name
  oder Telefon fehlen (US3, FR-012).
- Beim Planen (2026-12-23):
  - Die Seite „Freigaben“ zeigt nur Konten, die noch nicht freigeschaltet sind. Sie haben noch
    keine Rolle Vertrauensperson und damit keine Angaben. Name und Telefon stehen deshalb nur in
    der Kontenübersicht (FR-005, research R6).
  - Die Version hält die Angaben über ihr beim Abschluss gespeichertes Dokument fest. Ein Dokument,
    das nach 021 FR-015a erst nachträglich entsteht, zeigt die Angaben zum Zeitpunkt seiner
    Erzeugung und wartet, bis sie vollständig sind (FR-008, research R5).
  - Die Auskunft über die eigenen Angaben gibt die Seite „Einstellungen“ mit dem Verlauf; eine
    eigene Auskunftsfunktion gibt es nicht (FR-011, research R11).
- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet; Ergänzungen mit
  Zustimmung von Jochen (2026-12-23): erneute Anmeldung bei jeder Änderung der Bankverbindung,
  auch beim ersten Hinzufügen, Ereignis ohne IBAN und Kontoinhaber, keine eigene Benachrichtigung
  (FR-006); Leserecht des Administrators ohne eigenes Protokoll (FR-005); IBAN-Eingabeformat
  (FR-004); kein Zwischenspeichern (FR-009); höchstens 60 Speichervorgänge je Stunde (FR-010);
  Schlüsselpflege mit Verlauf, nicht lesbare Angaben, Aufbewahrung, Export, Auskunft (FR-011).
- Bei der Umsetzung (2026-12-23): Mit den längsten zulässigen Eingaben passte Seite 1 mit der
  zusätzlichen Zeile nicht mehr auf eine Seite. Q: Wie sollen Mobil und E-Mail der
  Vertrauensperson stehen? → A (Jochen): B – eigene Zeile wie vorgesehen, dafür wird der Feldblock
  auf Seite 1 enger gesetzt (Zeilenabstand 1,15 statt 1,5, Innenabstand der Felder 2 statt 3 Punkt,
  Schriftgröße unverändert); die E-Mail bleibt bei 254 Zeichen (FR-003).

## Ausgangslage

- Konten haben nur eine Benutzerkennung und Rollen (002, 003); Name, Telefon oder andere Angaben
  der Person gibt es nicht. Die Seite „Zugang verwalten“ betrifft nur Passwort, Passkeys und
  Ersatzcodes.
- 001 hat das Pflichtfeld „Vertrauensperson mit Kontaktdaten“ je Mandat gestrichen: Die
  Vertrauensperson pflegt ihre Kontaktdaten selbst in einem eigenen Feature, und sie erscheinen im
  Versicherungsschein.
- Der Versicherungsschein (021) zeigt auf Seite 1 unter „Vertrauensperson“ bisher die
  Benutzerkennung und lässt „Telefon Vertrauensperson“ leer (021 FR-009). Die Angaben werden beim
  Abschluss der Version festgehalten.
- Mandate anlegen und Versionen abschließen sind gesperrt, solange der Briefkopf unvollständig ist
  (021 FR-021, `SETTINGS_INCOMPLETE`).
- Die IBAN-Prüfung (007) gilt für Mandate und den Briefkopf.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Eigene Angaben pflegen (Priority: P1)

Die Vertrauensperson öffnet ihre Einstellungen und trägt Name und Telefon ein, bei Bedarf auch
Anschrift, Mobil, E-Mail und ihre Bankverbindung. Sie speichert und sieht ihre Angaben beim
nächsten Öffnen wieder.

**Why this priority**: Ohne Name und Telefon bleibt der Versicherungsschein unvollständig, und
nach FR-007 kann die Vertrauensperson ohne sie nicht arbeiten.

**Independent Test**: Mit einem Konto einer Vertrauensperson die Einstellungen öffnen, alle
Angaben eintragen, speichern, Seite neu laden und die gespeicherten Werte prüfen; ungültige
Eingaben werden mit Feldfehlern abgewiesen.

**Acceptance Scenarios**:

1. **Given** eine Vertrauensperson ohne gespeicherte Angaben, **When** sie die Einstellungen
   öffnet, **Then** sieht sie leere Felder, die Pflichtangaben Name und Telefon sind markiert, und
   ein Hinweis sagt, dass sie ohne diese keine Mandate anlegen und keine Versionen abschließen
   kann.
2. **Given** gültige Angaben, **When** sie speichert, **Then** sind sie gespeichert, die Seite
   bestätigt das, der Hinweis auf fehlende Pflichtangaben verschwindet, und die Änderung ist
   protokolliert (FR-009).
3. **Given** eine ungültige Eingabe (z. B. Buchstaben im Telefon, IBAN mit falscher Prüfziffer,
   PLZ mit vier Ziffern, Anschrift ohne Ort), **When** sie speichert, **Then** wird nichts
   gespeichert, und das betroffene Feld zeigt einen Fehler; nichts wird still korrigiert.
4. **Given** gespeicherte freiwillige Angaben, **When** sie diese leert und speichert, **Then**
   sind sie entfernt; Name und Telefon lassen sich nicht leeren.
5. **Given** eine Bankverbindung, die geändert oder entfernt werden soll, **When** die letzte
   Anmeldung mit beiden Faktoren länger als 5 Minuten zurückliegt, **Then** verlangt VERA eine
   erneute Anmeldung, bevor gespeichert wird (FR-006).

---

### User Story 2 - Angaben auf dem Versicherungsschein (Priority: P1)

Die Vertrauensperson schließt eine Version ab. Auf Seite 1 des Versicherungsscheins stehen ihr
Name unter „Vertrauensperson“, ihr Telefon unter „Telefon Vertrauensperson“ und, wenn gefüllt,
Mobil und E-Mail, mit dem Stand beim Abschluss.

**Why this priority**: Das ist der fachliche Zweck des Features; 021 hat die Felder dafür
vorgesehen.

**Independent Test**: Angaben pflegen, eine Version abschließen, Dokument laden und Seite 1
prüfen, auch mit und ohne Mobil und E-Mail; danach Angaben ändern und prüfen, dass das
Dokument der alten Version unverändert ist und eine neue Version die neuen Angaben zeigt.

**Acceptance Scenarios**:

1. **Given** eine Vertrauensperson mit Name und Telefon, **When** sie eine Version abschließt,
   **Then** zeigt Seite 1 ihren Namen unter „Vertrauensperson“ und ihr Telefon unter „Telefon
   Vertrauensperson“.
2. **Given** eine Vertrauensperson mit Mobil und E-Mail, **When** sie eine Version abschließt,
   **Then** zeigt Seite 1 darunter „Mobil Vertrauensperson“ und „E-Mail Vertrauensperson“; ist
   nur eine der beiden gefüllt, erscheint nur diese; ist keine gefüllt, entfällt die Zeile.
3. **Given** eine abgeschlossene Version, **When** die Vertrauensperson später Name oder Telefon
   ändert, **Then** liefert das Dokument dieser Version weiter die Angaben vom Abschluss.
4. **Given** Versionen, die vor diesem Feature abgeschlossen wurden und schon ein Dokument
   haben, **When** ihr Dokument abgerufen wird, **Then** zeigt es weiter die Benutzerkennung und
   kein Telefon (FR-008).
5. **Given** Anschrift und Bankverbindung der Vertrauensperson, **When** ein Dokument erzeugt
   wird, **Then** erscheinen diese Angaben nicht darin (FR-003).

---

### User Story 3 - Sperre bei fehlenden Pflichtangaben (Priority: P2)

Eine Vertrauensperson ohne Name oder Telefon will ein Mandat anlegen oder eine Version
abschließen. VERA lehnt ab und führt sie zu ihren Einstellungen.

**Why this priority**: Sonst entstünden Versicherungsscheine mit dauerhaft leeren Feldern
(Regel „Einstellungen vor Mandaten“, 021 FR-021).

**Independent Test**: Mit einer Vertrauensperson ohne Angaben „Neues Mandat“ und „Version
abschließen“ aufrufen, auch direkt über die Schnittstelle; beides wird abgelehnt. Nach dem
Speichern von Name und Telefon gelingt beides.

**Acceptance Scenarios**:

1. **Given** eine Vertrauensperson ohne Telefon, **When** sie ein Mandat anlegen will, **Then**
   wird abgelehnt, nichts angelegt, und der Hinweis führt zu ihren Einstellungen.
2. **Given** dieselbe Vertrauensperson mit einer offenen Version, **When** sie die Version
   abschließen will, **Then** wird abgelehnt, die Version bleibt offen, und der Hinweis führt zu
   ihren Einstellungen.
3. **Given** eine Vertrauensperson A ohne Angaben und eine Vertrauensperson B mit vollständigen
   Angaben, **When** B ein Mandat anlegt, **Then** gelingt das; die Sperre gilt nur für A.
4. **Given** eine Vertrauensperson ohne Angaben, **When** sie ihre Mandate ansieht, bearbeitet
   oder offene Versionen ändert, **Then** ist das weiter möglich; gesperrt sind nur Anlegen und
   Abschließen.
5. **Given** ein unvollständiger Briefkopf und fehlende eigene Angaben, **When** sie ein Mandat
   anlegen will, **Then** nennt der Hinweis beides.
6. **Given** eine angemeldete Vertrauensperson ohne Name oder Telefon, **When** sie eine
   beliebige Seite öffnet, **Then** steht oben ein Hinweis mit Link zu ihren Einstellungen;
   nach dem Speichern von Name und Telefon verschwindet er ohne erneute Anmeldung.

---

### User Story 4 - Kein Zugriff anderer (Priority: P2)

Nur die Vertrauensperson selbst ändert ihre Angaben. Administratoren sehen Name und Telefon in
der Kontenübersicht, nur lesend; alle übrigen Angaben sehen sie nicht. Andere
Vertrauenspersonen und die übrigen Rollen sehen nichts davon, weder über die Oberfläche noch über
direkte Aufrufe.

**Why this priority**: Die Angaben sind personenbezogen, die Bankverbindung besonders
schutzwürdig (Jochen 2026-12-23: Pflege nur durch die Vertrauensperson).

**Independent Test**: Mit Konten verschiedener Rollen die Angaben einer Vertrauensperson abrufen
oder ändern wollen, auch mit geratener Kontokennung; alles wird verweigert und protokolliert.

**Acceptance Scenarios**:

1. **Given** ein Administrator, **When** er die Kontenübersicht öffnet, **Then** sieht
   er je Vertrauensperson Name und Telefon neben der Benutzerkennung (oder „nicht gepflegt“),
   aber weder Anschrift, Mobil, E-Mail noch Bankverbindung, und er kann nichts davon ändern; auch
   direkte Aufrufe zum Ändern werden verweigert und protokolliert.
2. **Given** ein Konto ohne die Rolle Vertrauensperson, **When** es die Einstellungsseite oder die
   Schnittstelle aufruft, **Then** wird der Zugriff verweigert und protokolliert.
3. **Given** eine Vertrauensperson, **When** sie versucht, die Angaben eines anderen Kontos zu
   lesen oder zu ändern, **Then** ist das nicht möglich; die Schnittstelle kennt nur „die eigenen
   Angaben“ des angemeldeten Kontos.

---

### Edge Cases

- Eine Vertrauensperson ändert ihre Angaben, während sie gleichzeitig eine Version abschließt: Die
  Version hält die Angaben fest, die beim Abschluss gespeichert waren; ein Dokument mit halb
  geänderten Angaben gibt es nicht.
- Zwei Fenster derselben Vertrauensperson speichern nacheinander verschiedene Angaben: Das zweite
  Speichern wird mit „Die Angaben wurden inzwischen geändert, bitte neu laden“ abgelehnt, nichts
  wird überschrieben.
- Name oder Anschrift enthalten Zeichen, die die Schrift des Dokuments nicht darstellen kann: Sie
  erscheinen als „?“ (021 FR-008); gespeichert wird der eingegebene Wert.
- Der längste zulässige Name (200 Zeichen), Telefon und Mobil (je 30 Zeichen) und die längste
  E-Mail (254 Zeichen) passen auf Seite 1, ohne Kürzung; Seite 1 bleibt genau eine Seite, auch
  zusammen mit den längsten Angaben des Mandats (021 FR-003).
- Ein Administrator, der zugleich Vertrauensperson ist, pflegt seine eigenen Angaben als
  Vertrauensperson; Angaben anderer sieht er auch dann nicht.
- Das Konto wird gesperrt oder zurückgesetzt (003): Die Angaben bleiben unverändert.
- Nach dem Einspielen haben alle Vertrauenspersonen noch keine Angaben: Sie sehen nach der
  Anmeldung den Hinweis (FR-012) und können bis zum Pflegen keine Mandate anlegen und keine
  Versionen abschließen; die Release-Hinweise nennen das.
- Versionen vor 021, die ihr Dokument erst später erhalten (021 FR-015a), warten auf die Angaben
  der Vertrauensperson und zeigen dann die Angaben zum Zeitpunkt der Erzeugung (FR-008).
- Die Datenhaltung ist beim Speichern nicht erreichbar: Nichts wird gespeichert, die Seite meldet
  einen Fehler, die eingegebenen Werte bleiben im Formular.
- Gespeicherte Angaben lassen sich nicht entschlüsseln (beschädigt oder falscher Schlüssel): Die
  Seite meldet „Ihre Angaben können nicht gelesen werden, bitte wenden Sie sich an den
  Administrator“, ein Sicherheitsereignis entsteht, Anlegen und Abschließen bleiben gesperrt
  (FR-011).
- Eine Vertrauensperson speichert mehr als 60-mal in einer Stunde: Weitere Speichervorgänge werden
  bis zum Ende der Stunde abgelehnt (FR-010).

## Requirements *(mandatory)*

### Functional Requirements

- <a id="fr-001"></a>**FR-001**: Jede Vertrauensperson MUSS in ihren Einstellungen ihre Angaben
  sehen und pflegen können: Name, Telefon, Anschrift (Straße, Hausnummer, PLZ, Ort), Mobil,
  E-Mail und Bankverbindung (Kontoinhaber, IBAN). Die Einstellungen sind ein eigener Punkt im
  Menü der Vertrauensperson; spätere Einstellungen (z. B. Druck- und PDF-Profile, #71) kommen
  dort hinzu.
- <a id="fr-002"></a>**FR-002**: Name und Telefon MÜSSEN Pflichtangaben sein; Anschrift, Mobil,
  E-Mail und Bankverbindung sind freiwillig. Die Seite MUSS die Pflichtangaben markieren und auf
  fehlende Pflichtangaben und ihre Folge (FR-007) hinweisen.
- <a id="fr-003"></a>**FR-003**: Beim Abschluss einer Version MÜSSEN Name, Telefon, Mobil und
  E-Mail der Vertrauensperson mit der Version festgehalten werden. Seite 1 des
  Versicherungsscheins MUSS den Namen unter „Vertrauensperson“ und das Telefon unter „Telefon
  Vertrauensperson“ zeigen (ersetzt für neue Versionen die Benutzerkennung aus 021 FR-009) und,
  wenn gefüllt, in einer Zeile direkt darunter „Mobil Vertrauensperson“ und „E-Mail
  Vertrauensperson“ (Jochen 2026-12-23); eine leere Angabe erscheint nicht, sind beide leer,
  entfällt die Zeile. Dafür wird der Feldblock auf Seite 1 enger gesetzt als in 021 (Zeilenabstand
  1,15, Innenabstand 2 Punkt, Schriftgröße unverändert; Jochen 2026-12-23). Alle Angaben erscheinen
  vollständig, ohne Kürzung, und Seite 1 bleibt genau eine Seite (021 FR-003). Anschrift und Bankverbindung der Vertrauensperson DÜRFEN nicht im
  Dokument erscheinen.
- <a id="fr-004"></a>**FR-004**: Alle Eingaben MÜSSEN serverseitig geprüft und bei Fehlern mit
  einem Feldfehler abgelehnt werden, ohne stille Korrektur; führende und nachfolgende Leerzeichen
  werden entfernt, leer gilt als fehlend, Steuerzeichen und Zeilenumbrüche sind verboten.
  Regeln wie für die entsprechenden Felder des Mandats (001, 007):
  - Name: höchstens 200 Zeichen
  - Telefon, Mobil: höchstens 30 Zeichen, nur Ziffern, Leerzeichen und `+ - / ( )`
  - E-Mail: gültiges Format, höchstens 254 Zeichen
  - Anschrift: ganz oder gar nicht; Straße und Ort höchstens 200 Zeichen, Hausnummer höchstens
    20, PLZ genau 5 Ziffern
  - Bankverbindung: Kontoinhaber und IBAN nur gemeinsam; Kontoinhaber höchstens 200 Zeichen; IBAN
    aus Großbuchstaben und Ziffern, geprüft wie in 007. Leerzeichen zwischen den Zeichen sind ein
    erlaubtes Eingabeformat (Vierergruppen) und werden beim Speichern weggelassen; das ist keine
    Korrektur. Kleinbuchstaben und andere Zeichen werden abgelehnt.
- <a id="fr-005"></a>**FR-005**: Nur die angemeldete Vertrauensperson selbst DARF ihre Angaben
  ändern und alle ihre Angaben sehen; die Schnittstelle zum Pflegen MUSS sich immer auf das
  angemeldete Konto beziehen und darf keine Kontokennung annehmen. Administratoren MÜSSEN in
  der Kontenübersicht (003) je Vertrauensperson Name und Telefon nur lesend sehen
  (Jochen 2026-12-23), damit sie die Person z. B. bei Sperre oder Rücksetzcode erreichen; die
  Seite „Freigaben“ zeigt sie nicht, weil Konten dort noch keine Angaben haben; fehlen
  sie, steht dort „nicht gepflegt“. Anschrift, Mobil, E-Mail und Bankverbindung DÜRFEN
  Administratoren nicht sehen. Andere Vertrauenspersonen und die übrigen Rollen DÜRFEN keine der
  Angaben sehen oder ändern. Konten ohne die Rolle Vertrauensperson erhalten keinen Zugriff auf
  die Pflege; verweigerte Zugriffe werden protokolliert. Das Lesen von Name und Telefon in der
  Kontenübersicht wird nicht eigens protokolliert: Es sind Kontaktdaten zur Erreichbarkeit wie
  die Benutzerkennung, keine Mandatsinhalte.
- <a id="fr-006"></a>**FR-006**: Jede Änderung der Bankverbindung MUSS eine erneute Anmeldung mit
  beiden Faktoren innerhalb der letzten 5 Minuten verlangen (wie 001 FR-051): das erstmalige
  Hinzufügen, das Ändern von Kontoinhaber oder IBAN und das Entfernen, denn jede legt das
  Zahlungsziel der Einhebegebühr fest. Jede solche Änderung MUSS ein Sicherheitsereignis
  „Bankverbindung der Vertrauensperson geändert“ erzeugen, das nur die Art nennt (hinzugefügt,
  geändert, entfernt), weder IBAN noch Kontoinhaber. Eine eigene Benachrichtigung gibt es nicht
  (VERA versendet keine E-Mails, und die Änderung verlangt beide Faktoren); die Vertrauensperson
  sieht jede Änderung in ihrem Verlauf (FR-009). Die übrigen Angaben lassen sich ohne erneute
  Anmeldung ändern.
- <a id="fr-007"></a>**FR-007**: Solange Name oder Telefon fehlen, DARF diese Vertrauensperson
  keine Mandate anlegen und keine Versionen abschließen; die Prüfung MUSS serverseitig bei jedem
  Anlegen und Abschließen erfolgen. Die Ablehnung MUSS sich vom unvollständigen Briefkopf (021
  FR-021) unterscheiden lassen und auf die Einstellungen der Vertrauensperson verweisen; fehlt
  beides, nennt der Hinweis beides. Andere Vertrauenspersonen und alle übrigen Funktionen
  (Mandate ansehen und bearbeiten, offene Versionen ändern, Dokumente abrufen) sind nicht
  betroffen.
- <a id="fr-008"></a>**FR-008**: Gespeicherte Dokumente MÜSSEN unverändert bleiben, auch die von
  Versionen vor diesem Feature; spätere Änderungen der Angaben ändern kein gespeichertes Dokument.
  Ein Dokument, das nach 021 FR-015a erst nachträglich entsteht, zeigt die Angaben zum Zeitpunkt
  seiner Erzeugung und entsteht erst, wenn Name und Telefon der zuständigen Vertrauensperson
  vorhanden sind (beim Start oder, ohne Neustart, nach deren Speichern).
- <a id="fr-009"></a>**FR-009**: Jede Änderung der Angaben MUSS mit Konto, Zeitpunkt und den
  geänderten Feldern protokolliert werden; für Name, Telefon, Anschrift, Mobil und E-Mail mit
  altem und neuem Wert, für die Bankverbindung nur mit gekürzter IBAN (Länderkennung und letzte
  vier Stellen). Die Vertrauensperson MUSS den Verlauf ihrer eigenen Angaben in den Einstellungen
  sehen können. Die Angaben DÜRFEN nicht in technischen Logs, Fehlermeldungen oder URLs
  erscheinen, auch nicht in Antworten mit Konflikt- oder Sperrcodes. Antworten mit Angaben oder
  Verlauf DÜRFEN weder im Browser noch in einem Proxy zwischengespeichert werden.
- <a id="fr-010"></a>**FR-010**: Zwei Änderungen, die vom selben Stand ausgehen, DÜRFEN sich nicht
  gegenseitig überschreiben: Die spätere wird abgelehnt mit dem Hinweis, neu zu laden. Eine
  Vertrauensperson DARF höchstens 60-mal je Stunde speichern; danach wird bis zum Ende der Stunde
  mit einem Hinweis abgelehnt. Die Grenze ist eine feste technische Schutzgrenze, keine
  Einstellung (wie 022), damit eine übernommene Sitzung den Verlauf nicht flutet.
- <a id="fr-011"></a>**FR-011**: Die Angaben, insbesondere die Bankverbindung, und die Werte ihres
  Verlaufs MÜSSEN wie die Inhalte eines Mandats geschützt gespeichert werden (verschlüsselt); die
  Schlüsselpflege des Betriebs MUSS beide neu verschlüsseln. Lassen sich gespeicherte Angaben
  nicht entschlüsseln, MUSS die Seite das melden, ohne Inhalte zu zeigen, ein Sicherheitsereignis
  entstehen, und Anlegen und Abschließen bleiben gesperrt; die Wiederherstellung erfolgt über den
  Betrieb (Sicherung). Die Auskunft nach Art. 15 DSGVO über diese Daten gibt die Seite
  „Einstellungen“: Sie zeigt der Vertrauensperson alle ihre Angaben und deren vollständigen
  Verlauf; für Sicherheitsereignisse zum eigenen Konto gilt der bisherige Weg über den Betrieb.
  Die Angaben gehören nicht in den Export aus 005, der nur Mandate und deren Protokoll umfasst.
  Angaben und Verlauf bleiben bestehen, solange das Konto besteht; das Löschen von Konten ist ein
  eigenes Feature und MUSS beides mitlöschen. `docs/data-retention.md` und das
  Sicherheitsinventar nennen die neue Datenart.
- <a id="fr-012"></a>**FR-012**: Solange Name oder Telefon fehlen, MUSS oben auf jeder Seite der
  angemeldeten Vertrauensperson ein Hinweis stehen, dass sie ohne diese Angaben keine Mandate
  anlegen und keine Versionen abschließen kann, mit Link zu ihren Einstellungen (wie der Hinweis
  zur Kontosperre, Jochen 2026-12-23); er verschwindet, sobald beide gespeichert sind. Auch die
  Seite der Mandatsanlage und das Abschließen einer Version MÜSSEN vor dem Absenden erkennen
  lassen, dass Pflichtangaben fehlen; die serverseitige Sperre (FR-007) gilt unabhängig davon.
  Konten ohne die Rolle Vertrauensperson erhalten den Hinweis nicht.

### Key Entities

- **Angaben der Vertrauensperson**: gehören genau zu einem Konto mit der Rolle Vertrauensperson;
  Name und Telefon (Pflicht), Anschrift, Mobil, E-Mail, Bankverbindung (freiwillig); mit Stand
  für gleichzeitige Änderungen und Verlauf der Änderungen.
- **Festgehaltene Angaben einer Version**: Name, Telefon, Mobil und E-Mail der Vertrauensperson
  zum Abschluss,
  Teil des unveränderlichen Schnappschusses der Version (020, 021).
- **Verlauf der Angaben**: Konto, Zeitpunkt, geänderte Felder mit alten und neuen Werten, die IBAN
  gekürzt.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Eine Vertrauensperson trägt Name und Telefon in höchstens 2 Minuten ein und kann
  danach sofort ein Mandat anlegen.
- <a id="sc-002"></a>**SC-002**: 100 % der nach dem Einspielen abgeschlossenen Versionen zeigen auf Seite 1 Name und
  Telefon der Vertrauensperson und genau die gefüllten Angaben Mobil und E-Mail; kein solches
  Dokument hat ein leeres Feld der Vertrauensperson.
- <a id="sc-003"></a>**SC-003**: 0 Dokumente ändern sich durch spätere Änderungen der Angaben (Prüfsumme vor und
  nach der Änderung gleich).
- <a id="sc-004"></a>**SC-004**: 100 % der Versuche, Angaben eines anderen Kontos zu ändern, als Administrator mehr
  als Name und Telefon zu lesen oder als andere Rolle etwas davon zu lesen, werden abgewiesen und
  protokolliert.
- <a id="sc-005"></a>**SC-005**: Jede ungültige Eingabe aus den Testfällen (Grenzwerte, Sonderzeichen,
  Einschleusungsversuche, falsche IBAN) wird mit einem Feldfehler abgewiesen; keine wird
  gespeichert.

## Assumptions

- Auf dem Versicherungsschein erscheinen Name, Telefon und, wenn gefüllt, Mobil und E-Mail. Die
  Anschrift ist für spätere Features gedacht (z. B. Geschäftsstelle #78), die Bankverbindung für
  die Einhebegebühr (#88).
- „Einstellungen“ ist eine neue Seite für Vertrauenspersonen, getrennt von „Zugang verwalten“, das
  weiter nur Passwort, Passkeys und Ersatzcodes betrifft.
- Der Name ist ein einziges Feld (z. B. „Max Mustermann“), nicht nach Vor- und Nachname getrennt,
  wie beim Versicherungsnehmer.
- Name und Telefon sind Pflicht, weil Jochen das entschieden hat; das ist keine fachliche Grenze,
  die in die Einstellungen gehört. Die Längen und Formate folgen den Feldern des Mandats.
- Die erneute Anmeldung beim Ändern der Bankverbindung folgt der Regel der übrigen Funktionen, die
  Geldflüsse betreffen (Briefkopf in 021, Mandatsbankverbindung); die Einhebegebühr (#88) wird an
  diese IBAN überwiesen.
- Konten anderer Rollen (Administrator, Export, Beitragseinzug) ohne Rolle Vertrauensperson haben
  keine solchen Angaben.
- Die E-Mail-Adresse wird nicht bestätigt. Sie steht so auf dem Versicherungsschein, wie die
  Vertrauensperson sie einträgt; dafür ist sie selbst verantwortlich.
- Ein eigenes Verzeichnis der Verarbeitungstätigkeiten gibt es im Repository nicht; die neue
  Datenart steht in `docs/data-retention.md` und `docs/operations/security-inventory.md`.

## Nicht Teil dieses Features

- Druck- und PDF-Profile (#71)
- SEPA-Überweisungsdatei für die Einhebegebühr (#88)
- Pflege der Angaben durch den Administrator (Jochen 2026-12-23); er sieht nur Name und Telefon
- Anzeige der Angaben für die Geschäftsstelle (#78)
- Löschen von Konten
