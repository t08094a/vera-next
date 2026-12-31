# Research: Fragen an die Geschäftsstelle

## R1 Eigenes Modul

**Entscheidung**: Modul `question` mit der Sammlung `office_questions`. Es veröffentlicht nur `QuestionKeyMaintenance` für das Wartungswerkzeug.

**Begründung**: Eine Frage braucht kein Mandat und gehört der Person, die sie stellt. `office` besitzt Meldungen ohne Inhalte und veröffentlicht
nichts; die Rückfragen in `mandate` hängen am Schlüssel eines Mandats.

**Verworfen**: Rückfragen aus 046 erweitern. Sie setzen Meldung und Mandat voraus und enden mit der Meldung.

## R2 Speicherung und Verschlüsselung

**Entscheidung**: Ein Dokument je Frage mit eingebetteten Beiträgen und eigenem Datenschlüssel (`DataProtector.newDataKey`). Betreff und jeder Text sind
einzeln verschlüsselt und an Frage, Feld und Stelle im Verlauf gebunden.

**Begründung**: Alle Änderungen an einer Frage sind ein bedingtes Update. 50 Beiträge zu 2.000 Zeichen bleiben weit unter der Grenze von 16 MB. Die
Listen lesen nur den Betreff, nicht die Beiträge. Der Schlüssel des Mandats kommt nicht in Frage: Fragen ohne Bezug haben keines, und
`mandate` gibt ihn nicht heraus.

## R3 Bezug zu einem Mandat

**Entscheidung**: Beim Fragen prüft `question` über `ReportedMandates.heads` mit Version 1, ob es das Mandat gibt, ob es eine abgeschlossene Version hat
und ob die fragende Person zuständig ist. Gespeichert werden Kennung und Nummer.

**Begründung**: Version 1 hat jedes Mandat mit einer abgeschlossenen Version. Die Schnittstelle liefert Zuständigkeit und Nummer, und eingeschränkte,
gelöschte und unbekannte Mandate schon gleich. Weil die Nummer an der Frage steht, entschlüsselt keine Liste ein Mandat. Die Nummer ändert sich nie
(049 FR-010).

Das Formular nutzt die vorhandene Mandatsliste (028) mit Suche. Sie zeigt auch Mandate, die nie abgeschlossen wurden; wählt jemand ein solches, weist der
Server es mit einem Feldfehler ab, und das Formular erklärt, welche möglich sind. Dafür die Liste zu ändern, griffe in `mandate` ein.

## R4 Gleichzeitiges Schreiben

**Entscheidung**: Jeder Beitrag und jeder Abschluss nennt `seenEntries`, die Zahl der gesehenen Beiträge. Die Änderung gilt nur, wenn die gespeicherte Zahl
gleich ist; sonst 409 `QUESTION_CHANGED`. Alles läuft in einer Transaktion über `TransactionRetries`.

**Begründung**: Beiträge werden nur angehängt. Ihre Zahl ist deshalb schon eine Version. Ein zweites Absenden desselben Formulars scheitert ebenso.

## R5 Protokoll

**Entscheidung**: `QUESTIONS_READ` vor jeder Ausgabe an die Geschäftsstelle mit den Kennungen von Fragen und Mandaten; `QUESTION_CHANGED` mit `action`
`ASKED`, `ANSWERED`, `REPLIED` oder `CLOSED` in der Transaktion. Wer eigene Fragen liest, wird nicht protokolliert, wie bei eigenen Entwürfen (025)
und Vorschlägen (048): Die Person liest ihre eigenen Texte und die Antworten darauf. Die Zahlen für Menü und Hinweis nennen nichts.

## R6 Benachrichtigung

**Entscheidung**: Zahl im Menü der Geschäftsstelle, Hinweis über der Mandatsliste. „Ungelesen“ steht an der Frage; Öffnen liest und löscht das Zeichen in
einem Schritt (`findAndModify`), damit keine Antwort dazwischen als gelesen gilt.

**Verworfen**: E-Mail. VERA versendet keine; das bräuchte Anbieter, Zugangsdaten, Ausgang ins Netz und eine Auftragsverarbeitung.

## R7 Reihenfolge und Fristen

**Entscheidung**: `since` nennt, seit wann der Stand gilt, und ordnet die Listen der Geschäftsstelle. Schreibt die Vertrauensperson zu einer wartenden Frage
noch etwas, bleibt `since` und damit ihr Platz. `expiresAt` steht nur an beantworteten und abgeschlossenen Fragen: 731 Tage nach dem letzten Beitrag oder dem
Abschluss, wie bei Meldungen und Vorschlägen. Ein TTL-Index löscht.

**Begründung**: Zwei Jahre gelten für Lesezugriffe (D5) und bisher für alle Vorgänge zwischen Vertrauensperson und Geschäftsstelle.

## R8 Gemeinsame Bausteine

- Zufällige Kennungen gab es schon in `catalog`, `mandate` und `office`. Für die vierte Stelle entsteht `shared.RandomIds`; `catalog` nutzt sie mit.
  `mandate` und `office` ändert dieses Feature nicht, weil #81 dort arbeitet; ihre Kopien fallen später weg.
- Die Positivliste der Zeichen gab es gleich in `mandate` und `trustedperson`. Für die dritte Stelle entsteht `shared.TextCharacters`; `trustedperson` nutzt
  sie mit, `mandate` später.
- Kennung der Anfrage und angemeldetes Konto mit beiden Faktoren lasen mehrere Module je für sich. `shared.RequestOrigin` und `shared.LoggedIn` fassen das
  zusammen; genutzt werden sie hier und dort, wo #81 nicht arbeitet.
- `MessageField` (Textfeld mit Zähler) und `useMenuCount` (Zahl im Menü) sind aus Textformular und Menü herausgelöst.
- In der Oberfläche ziehen `useLoaded` und `LoadState` aus `features/transfers` nach `shared/ui`; den Fehlertext liefert die Seite.

## R9 Wer antwortet

**Entscheidung** (Jochen, 2026-12-30): beide Rollen der Geschäftsstelle antworten und schließen ab. Die Filterkette bekommt dafür eine Ausnahme für `POST`
unter `/api/office/questions/`; für alles andere unter `/api/office/` bleibt es bei 046 (Schreibkraft liest nur). `Participants` prüft im Dienst dasselbe.

## R10 Wiederherstellung

**Entscheidung**: `RestoreFilter` sperrt auch `/api/questions`, bis die Wiederherstellung abgeschlossen ist; `/api/office` ist schon gesperrt.

**Grenze**: Der Abgleich holt nur Löschungen an Mandaten nach. Eine Frage zu einem Mandat, das zwischen Sicherung und Rücksicherung nach Widerspruch oder als
Fehlanlage gelöscht wurde, ist danach wieder da und endet erst nach ihrer Frist, wie heute die Meldungen aus 046. docs/data-retention.md nennt das.
