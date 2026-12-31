# Feature Specification: Fragen an die Geschäftsstelle

**Feature Branch**: `050-fragen-geschaeftsstelle`

**Created**: 2026-12-30

**Status**: Umgesetzt

**Issue**: [#68](https://github.com/t08094a/vera-next/issues/68)

**Input**: User description: "Eine Vertrauensperson kann aus VERA heraus direkt eine Frage stellen, optional mit Bezug zu einem Mandat.
Die Geschäftsstelle wird benachrichtigt und sieht die Frage, die fragende Person bekommt eine Bestätigung. Keine schutzwürdigen
Mandatsinhalte in E-Mails."

## Ausgangslage

- Findet eine Vertrauensperson unter „Häufige Fragen“ keine Antwort, verweist VERA sie an die Geschäftsstelle (038 FR-004). Sie muss
  dann anrufen oder eine E-Mail schreiben, in der leicht Angaben zu einem Mitglied stehen.
- Die Geschäftsstelle arbeitet mit den Rollen „Geschäftsführer“ und „Schreibkraft“ in VERA (046). Sie kann zu einer Meldung
  rückfragen; den umgekehrten Weg gibt es nicht (046, „Out of Scope“).
- VERA kann keine E-Mails senden.

## Clarifications

### Session 2026-12-30 (`/speckit-clarify`)

Entschieden von Jochen am 2026-12-30.

- Q: Wie erhält und beantwortet die Geschäftsstelle eine Frage? → A: In VERA, ohne E-Mail (FR-009).
- Q: Wer in der Geschäftsstelle darf antworten? → A: Geschäftsführer und Schreibkraft; an jeder Antwort steht für die
  Geschäftsstelle, wer sie geschrieben hat (FR-007, FR-008).
- Q: Kann man zu einer Frage mehrmals hin und her schreiben? → A: Ja, bis eine Seite sie abschließt (FR-011, FR-013).
- Q: Lassen sich beantwortete Fragen in die „Häufigen Fragen“ übernehmen? → A: Vorerst nicht (Out of Scope).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Eine Frage stellen und die Antwort lesen (Priority: P1)

Eine Vertrauensperson findet unter „Häufige Fragen“ nichts Passendes. Sie wählt „Frage an die Geschäftsstelle“, schreibt Betreff und
Frage und sendet sie. VERA bestätigt den Eingang. Die Geschäftsstelle sieht im Menü, dass eine Frage wartet, öffnet und beantwortet sie.
Die Vertrauensperson sieht nach der nächsten Anmeldung über ihrer Mandatsliste, dass es eine Antwort gibt, und liest sie.

**Why this priority**: Das ist der Zweck des Features.

**Independent Test**: Als Vertrauensperson fragen, als Geschäftsführer antworten, als Vertrauensperson die Antwort lesen.

**Acceptance Scenarios**:

1. **Given** die Seite „Häufige Fragen“ oder „Meine Mandate“, **When** die Vertrauensperson „Frage an die Geschäftsstelle“ wählt, Betreff
   und Frage schreibt und sendet, **Then** bestätigt VERA den Eingang, und die Frage steht mit Zeitpunkt und Stand „wartet auf Antwort“
   unter „Meine Fragen“.
2. **Given** eine gesendete Frage, **When** jemand aus der Geschäftsstelle eine Seite öffnet, **Then** nennt das Menü die Zahl der
   wartenden Fragen, und die Liste zeigt Betreff, Vertrauensperson und Zeitpunkt, die am längsten wartende zuerst.
3. **Given** eine wartende Frage, **When** jemand aus der Geschäftsstelle antwortet, **Then** ist sie „beantwortet“, zählt im Menü nicht mehr, und
   die Vertrauensperson sieht über ihrer Mandatsliste einen Hinweis mit Verweis auf ihre Fragen.
4. **Given** dieser Hinweis, **When** die Vertrauensperson die Frage öffnet, **Then** liest sie die Antwort mit Zeitpunkt und dem
   Absender „Geschäftsstelle“, und der Hinweis verschwindet.
5. **Given** die Schreibkraft, **When** sie eine Frage öffnet, **Then** kann sie wie der Geschäftsführer antworten und abschließen, und die
   Geschäftsstelle sieht an der Antwort ihren Benutzernamen.
6. **Given** eine andere Vertrauensperson, ein Administrator oder ein Konto mit „Export“ oder „Lastschrift“, **Then** sieht keines davon
   die Frage; eine fremde Adresse verhält sich wie eine unbekannte.

---

### User Story 2 - Nachfragen und abschließen (Priority: P2)

Der Geschäftsstelle fehlt eine Angabe. Sie fragt unter derselben Frage zurück, die Vertrauensperson antwortet dort. Ist
alles geklärt, schließt eine der beiden Seiten die Frage ab.

**Why this priority**: Ohne Rückfrage bliebe der Geschäftsstelle nur das Telefon; der einfache Weg aus US1 ist aber schon allein nützlich.

**Independent Test**: Auf eine Antwort hin zweimal hin und her schreiben, dann abschließen.

**Acceptance Scenarios**:

1. **Given** eine beantwortete Frage, **When** die Vertrauensperson noch etwas schreibt, **Then** wartet die Frage wieder auf die
   Geschäftsstelle und zählt dort im Menü.
2. **Given** eine nicht abgeschlossene Frage, **When** die Vertrauensperson sie abschließt, **Then** ist sie „abgeschlossen“, und niemand
   kann mehr etwas dazu schreiben.
3. **Given** eine Frage ohne Antwort der Geschäftsstelle, **When** die Geschäftsstelle sie abschließen will, **Then** gibt es dafür keine
   Aktion, und der Server weist den Versuch ab; nach der ersten Antwort geht es.
4. **Given** beide Seiten schreiben gleichzeitig, **When** die zweite sendet, ohne den Text der ersten gesehen zu haben, **Then** speichert
   VERA ihn nicht, sagt das, zeigt den neuen Text und behält die Eingabe.

---

### User Story 3 - Eine Frage zu einem Mandat stellen (Priority: P2)

Die Frage betrifft ein bestimmtes Mandat. Die Vertrauensperson wählt es im Formular aus. Die Geschäftsstelle sieht die Mandatsnummer und
kann nachschlagen.

**Why this priority**: Erspart Namen und Nummern im Text; Fragen ohne Bezug sind aber schon nützlich.

**Independent Test**: Frage mit Bezug stellen; die Geschäftsstelle sieht die Nummer. Danach das Mandat als Fehlanlage löschen; die Frage
ist weg.

**Acceptance Scenarios**:

1. **Given** eigene Mandate mit mindestens einer abgeschlossenen Version, **When** die Vertrauensperson „Die Frage betrifft ein Mandat“
   wählt, **Then** kann sie genau eines davon suchen und auswählen, erkennbar an Nummer und Versicherungsnehmer.
2. **Given** eine Frage mit Bezug, **When** die Geschäftsstelle sie öffnet, **Then** sieht sie die Mandatsnummer, aber über die Frage keine
   weiteren Angaben aus dem Mandat und keinen Zugang dazu.
3. **Given** ein fremdes, unbekanntes oder nie abgeschlossenes Mandat, **When** es als Bezug gesendet wird, **Then** weist der Server die
   Frage ab, in allen Fällen gleich.
4. **Given** eine Frage mit Bezug, **When** das Mandat nach Widerspruch oder als Fehlanlage gelöscht wird, **Then** ist die Frage mit allen
   Texten in derselben Änderung gelöscht.

### Edge Cases

- Es gibt noch kein Konto der Geschäftsstelle: Fragen lassen sich stellen und warten.
- Zwei Personen der Geschäftsstelle antworten gleichzeitig: Es zählt die erste Antwort; die zweite wird mit Grund abgewiesen, ihr Text bleibt im
  Formular.
- Eine Person ist Vertrauensperson und gehört zur Geschäftsstelle: Sie sieht beide Bereiche und darf auch eigene Fragen beantworten.
- Das Konto der fragenden Person ist gesperrt oder hat die Rolle verloren: Die Frage bleibt für die Geschäftsstelle lesbar und
  beantwortbar.
- Das Mandat geht an eine andere Vertrauensperson über (049): Die Frage bleibt bei der Person, die sie gestellt hat. Die neue sieht sie
  nicht.
- Das Mandat wird nach Ablauf der Fristen gekürzt, eingeschränkt oder gelöscht (004): Die Frage nennt nur die Nummer und endet nach ihrer
  eigenen Frist (FR-019).
- Eine Frage hat 50 Beiträge: Weitere nimmt VERA nicht an; abschließen geht noch.
- Ein Text lässt sich nicht entschlüsseln: Die übrigen Fragen der Liste bleiben sichtbar, diese ist als nicht lesbar gekennzeichnet.
- Die Sitzung endet beim Schreiben: Der Text ist weg. VERA legt ihn nicht im Browser ab.
- Die Datenbank wurde aus einer Sicherung wiederhergestellt: Bis zum Abschluss der Wiederherstellung (004 FR-016) sind Fragen gesperrt wie
  Mandate und Meldungen. Eine Frage zu einem Mandat, das nach der Sicherung nach Widerspruch oder als Fehlanlage gelöscht wurde, ist danach
  wieder da und endet erst nach ihrer eigenen Frist (FR-019); eine wartende, bis sie jemand abschließt.
- Hunderte Fragen: Die Listen blättern; die Zahl im Menü zählt alle wartenden.

## Requirements *(mandatory)*

### Functional Requirements

#### Fragen

- **FR-001**: Eine Vertrauensperson MUSS von „Häufige Fragen“ und von „Meine Mandate“ aus eine Frage an die Geschäftsstelle stellen
  können. Der Verweis unter den häufigen Fragen (038 FR-004) führt dorthin.
- **FR-002**: Eine Frage hat einen Betreff (3 bis 120 Zeichen, einzeilig) und einen Text (1 bis 2.000 Zeichen, mehrzeilig), beide ohne
  Steuerzeichen. Beides MUSS als reiner Text erscheinen.
- **FR-003**: Nach dem Senden MUSS VERA den Eingang bestätigen und die Frage mit Zeitpunkt und Stand zeigen.
- **FR-004**: Eine Vertrauensperson MUSS ihre eigenen Fragen sehen, die mit der letzten Änderung zuerst, seitenweise, mit Betreff,
  Mandatsnummer, Zeitpunkt der letzten Änderung und Stand. Fragen anderer DARF sie nicht sehen und nicht von ihnen erfahren.
- **FR-005**: Eine Frage DARF sich auf höchstens ein Mandat beziehen. Zulässig sind nur eigene Mandate mit mindestens einer
  abgeschlossenen Version, die nicht eingeschränkt sind (004); andere kennt die Geschäftsstelle nicht. Jedes andere MUSS der Server gleich abweisen, ohne den Grund zu nennen.

#### Geschäftsstelle

- **FR-006**: Geschäftsführer und Schreibkraft MÜSSEN alle Fragen sehen, getrennt nach „wartet auf Antwort“ (am längsten wartende
  zuerst), „beantwortet“ und „abgeschlossen“ (neueste zuerst), seitenweise, mit Betreff, Vertrauensperson, Mandatsnummer und Zeitpunkt.
- **FR-007**: Eine geöffnete Frage MUSS der Geschäftsstelle zusätzlich alle Beiträge und die Telefonnummer der Vertrauensperson zeigen,
  bei eigenen Beiträgen auch, wer sie geschrieben hat. Aus dem Mandat DARF sie nur die Nummer zeigen.
- **FR-008**: Geschäftsführer und Schreibkraft DÜRFEN antworten und abschließen, anders als bei Meldungen (046 FR-001), denn eine Antwort
  ändert kein Mandat.
- **FR-009**: Das Menü der Geschäftsstelle MUSS die Zahl der wartenden Fragen zeigen. Andere Benachrichtigungen gibt es nicht, auch keine
  E-Mail.
- **FR-010**: Andere Rollen, auch „Administrator“, DÜRFEN Fragen nicht sehen.

#### Verlauf und Stand

- **FR-011**: Solange eine Frage nicht abgeschlossen ist, MÜSSEN beide Seiten weitere Beiträge schreiben können, mit den Regeln für den
  Text aus FR-002, höchstens 50 je Frage. Gesendete Beiträge sind unveränderlich.
- **FR-012**: Nach einem Beitrag der Vertrauensperson ist die Frage „wartet auf Antwort“, nach einem der Geschäftsstelle „beantwortet“.
- **FR-013**: Die Vertrauensperson DARF ihre Frage jederzeit abschließen, die Geschäftsstelle erst nach mindestens einer Antwort.
  „Abgeschlossen“ ist endgültig; wer noch etwas wissen will, stellt eine neue Frage.
- **FR-014**: Hat die Geschäftsstelle geantwortet oder abgeschlossen, MUSS die Vertrauensperson das über ihrer Mandatsliste und in ihrer
  Fragenliste sehen, bis sie die Frage öffnet.
- **FR-015**: Wer schreibt oder abschließt, MUSS alle bisherigen Beiträge gesehen haben. Ist inzwischen einer dazugekommen, DARF VERA nichts
  speichern und MUSS das sagen. Kein Beitrag DARF verloren gehen oder doppelt zählen.
- **FR-016**: Die Vertrauensperson sieht als Absender nur „Geschäftsstelle“. Beide Formulare MÜSSEN sagen, wer den Text liest, und
  auffordern, Angaben zu Mitgliedern nur zu machen, wenn sie nötig sind.

#### Schutz, Protokoll und Löschung

- **FR-017**: Betreff und Texte MÜSSEN verschlüsselt gespeichert sein wie Mandatsinhalte, auch beim Schlüsselwechsel mitbehandelt. Sie
  DÜRFEN weder in Logs, Adressen und Sicherheitsereignissen noch im Browser-Speicher stehen.
- **FR-018**: Jeder Lesezugriff der Geschäftsstelle MUSS vor der Ausgabe mit Konto, Fragen und betroffenen Mandaten protokolliert werden,
  jede Frage, jeder Beitrag und jeder Abschluss zusammen mit der Änderung. Gelingt das nicht, gibt es keine Daten und keine Änderung.
- **FR-019**: Abgeschlossene Fragen MÜSSEN zwei Jahre nach dem Abschluss gelöscht werden, beantwortete zwei Jahre nach dem letzten
  Beitrag (docs/data-retention.md, D5). Wartende enden nicht von selbst, damit keine unbeantwortet verschwindet.
- **FR-020**: Wird ein Mandat nach Widerspruch oder als Fehlanlage gelöscht, MÜSSEN Fragen mit Bezug dazu in derselben Änderung gelöscht
  werden.
- **FR-021**: Der Server MUSS alle Eingaben prüfen und Zugriffe je Konto begrenzen: 20 neue Fragen und 100 weitere Beiträge oder Abschlüsse
  je Tag, 300 Lesezugriffe je 10 Minuten; für die Geschäftsstelle gelten die Grenzen aus 046 FR-017. Unbekannte, fremde und falsch
  geformte Kennungen MÜSSEN sich gleich verhalten.

### Key Entities

- **Frage**: Betreff, fragende Vertrauensperson, höchstens ein Mandat als Bezug (Verweis und Nummer), Stand (wartet auf Antwort,
  beantwortet, abgeschlossen), Zeitpunkt der letzten Änderung, ob die Vertrauensperson Neues noch nicht gesehen hat.
- **Beitrag**: Text mit Zeitpunkt, Verfasser und Seite (Vertrauensperson oder Geschäftsstelle). Der erste ist die Frage selbst.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Vertrauensperson stellt eine Frage von „Häufige Fragen“ aus in unter zwei Minuten und mit höchstens drei Klicks neben dem
  Schreiben.
- **SC-002**: 100 % der gesendeten Fragen stehen beim nächsten Seitenaufruf in der Liste und in der Zahl der Geschäftsstelle, 100 % der
  Antworten beim nächsten Aufruf der Mandatsliste im Hinweis.
- **SC-003**: 100 % der geprüften Zugriffe ohne passende Rolle und auf fremde Fragen werden abgewiesen.
- **SC-004**: Keine der geprüften Antworten an die Geschäftsstelle enthält aus dem Mandat mehr als die Nummer.
- **SC-005**: Die Liste mit 5.000 Fragen öffnet sich in höchstens 2 Sekunden.
- **SC-006**: Kein Betreff und kein Text einer geprüften Frage steht unverschlüsselt in der Datenbank, in Logs, Adressen,
  Sicherheitsereignissen oder im Browser-Speicher.

## Assumptions

- „Die Geschäftsstelle“ sind die Konten mit den Rollen „Geschäftsführer“ und „Schreibkraft“ aus 046. Ein Postfach braucht es nicht.
- Der Bezug nennt nur die Nummer: Mit ihr findet die Geschäftsstelle ihre Unterlagen und die Meldungen zum Mandat.
- Das Formular nutzt die vorhandene Mandatsliste (028). Sie zeigt auch Mandate, die nie abgeschlossen wurden; wählt jemand ein solches, weist VERA es
  beim Senden ab und sagt, welche möglich sind.
- Eine Frage gehört der Person, die sie stellt, nicht dem Mandat. Deshalb wechselt sie bei einer Übergabe nicht mit.
- Die Rückfragen der Geschäftsstelle zu einer Meldung (046) bleiben, wie sie sind; dort liest die Schreibkraft weiterhin nur.
- Trotz Hinweis können Namen und Angaben zu Mitgliedern im Freitext stehen. Dieses Risiko ist benannt und angenommen (R-40).

## Out of Scope

- E-Mail und andere Kanäle außerhalb von VERA.
- Übernahme beantworteter Fragen in die „Häufigen Fragen“ (038). Sie enthalten oft Angaben zu Mitgliedern und müssten neu formuliert werden.
- Anhänge, Zuweisung an Personen der Geschäftsstelle, Suche, Auswertungen, Fristen und Erinnerungen.
- Fragen von Administratoren und Mitgliedern; Fragen der Geschäftsstelle ohne Anlass.
- Ein Verweis am Mandat selbst; das Mandat wählt man im Formular.
- Fragen im Datenexport (005), wie die Rückfragen aus 046.
