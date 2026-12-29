# Data Model: Meldungen an die Geschäftsstelle

## Sammlung `office_notices` (Modul `office`)

Rechte der Anwendung: lesen, einfügen, ändern, löschen.

| Feld | Typ | Bedeutung |
|------|-----|-----------|
| `_id` | Text | 128 Bit Zufall, Base64url (22 Zeichen) |
| `mandateId` | Text | Mandat; wird nie ausgegeben |
| `versionNumber` | Zahl | gemeldete Version, bei Kündigungen die letzte abgeschlossene; fehlt bei `MANDATE_REMOVED` |
| `mandateNumber` | Zahl | nur bei `MANDATE_REMOVED` |
| `kind` | Text | Art, siehe unten |
| `occurredAt` | Zeitpunkt | Abschluss, Kündigung oder Löschung |
| `status` | Text | `NEW`, `SEEN`, `DONE` |
| `seenBy`, `seenAt` | UUID, Zeitpunkt | Geschäftsführer, der die Meldung zuerst gesehen hat |
| `query` | Text | Stand der letzten Rückfrage: `OPEN`, `ANSWERED`, `CLOSED`; fehlt ohne Rückfrage |
| `doneBy`, `doneAt` | UUID, Zeitpunkt | wer sie zuletzt erledigt hat; nur bei `DONE` |
| `expiresAt` | Zeitpunkt | `doneAt` + 731 Tage; nur bei `DONE` |

Indizes: `status` + `occurredAt` absteigend + `_id`, `mandateId`, TTL auf `expiresAt`.

## Arten

| `NoticeKind` | Bezeichnung | Auslöser |
|--------------|-------------|----------|
| `NEW_MANDATE` | Neues Mandat | Abschluss von Version 1 |
| `TAKEN_OVER` | Übernahme aus dem Altsystem | Abschluss von Version 1 eines übernommenen Mandats |
| `INCREASE` | Erhöhung | Abschluss, Gesamtsumme höher |
| `DECREASE` | Reduzierung | Abschluss, Gesamtsumme niedriger |
| `DATA_CHANGE` | Datenänderung | Abschluss, Gesamtsumme gleich |
| `TERMINATED` | Kündigung oder Ausschluss | Kündigung entsteht oder ändert sich |
| `TERMINATION_LIFTED` | Kündigung aufgehoben | Rücknahme oder irrtümlich erfasst |
| `MANDATE_REMOVED` | Mandat gelöscht | Widerspruch oder Fehlanlage |

## Übergänge

| Von | Aktion | Nach | Felder |
|-----|--------|------|--------|
| `NEW` | Geschäftsführer öffnet | `SEEN` | `seenBy`, `seenAt`, falls noch leer |
| `SEEN` | erledigen | `DONE` | `doneBy`, `doneAt`, `expiresAt`; `query` `OPEN` wird `CLOSED` |
| `DONE` | wieder öffnen | `SEEN` | `doneBy`, `doneAt`, `expiresAt` entfallen |
| `SEEN` | Rückfrage | `SEEN` | `query` = `OPEN` |
| `NEW`, `SEEN` | Antwort | `NEW` | `query` = `ANSWERED` |

Nach einer Kürzung des Mandats (004) bleibt `query` stehen, die Texte sind gelöscht; die Meldung zeigt dann keine Rückfragen.
Jede andere Kombination ändert nichts. Erledigen und Rückfrage bei `NEW` weist der Server mit `NOTICE_UNREAD` ab.

## Sammlung `mandate_queries` (Modul `mandate`)

Rechte der Anwendung: lesen, einfügen, ändern, löschen; Löschlauf: lesen, löschen; die Wartung erbt die Rechte der Anwendung.

| Feld | Typ | Bedeutung |
|------|-----|-----------|
| `_id` | Text | 128 Bit Zufall, Base64url |
| `mandateId` | Text | Mandat |
| `noticeId` | Text | Meldung; Verweis ohne Kenntnis von `office` |
| `status` | Text | `OPEN`, `ANSWERED`, `CLOSED` |
| `question`, `answer` | verschlüsselt | Texte, gebunden an `_id` und Feld; `answer` nur bei `ANSWERED` |
| `askedBy`, `askedAt` | UUID, Zeitpunkt | Geschäftsführer |
| `answeredBy`, `answeredAt` | UUID, Zeitpunkt | Vertrauensperson |
| `expiresAt` | Zeitpunkt | mit der erledigten Meldung; sonst leer |

Indizes: `mandateId` + `askedAt`, `status` + `mandateId`, eindeutig `noticeId` bei `status` = `OPEN`, `noticeId`, TTL auf `expiresAt`.

Text: nach Entfernen von Leerraum an den Enden 1 bis 2.000 Zeichen, Zeilenumbrüche erlaubt, keine Steuer- und Richtungszeichen (wie die
Bemerkungen des Mandats).

## Feld am Mandat

`queryAskedAt` (Zeitpunkt der letzten Rückfrage) in `mandates`. Die Version des Mandats ändert sich dadurch nicht. Es lässt eine neue
Rückfrage mit einer gleichzeitigen Löschung, Kürzung oder Neuverschlüsselung des Mandats kollidieren (research R10).

## Ereignisse von `mandate`

| Ereignis | Felder |
|----------|--------|
| `VersionClosed` | `mandateId`, `versionNumber`, `kind` (`NEW_MANDATE`, `TAKEN_OVER`, `INCREASE`, `DECREASE`, `DATA_CHANGE`), `closedAt` |
| `TerminationChanged` | `mandateId`, `versionNumber`, `terminated`, `changedAt` |
| `MandateRemoved` | `mandateId`, `mandateNumber`, `removedAt` |
| `QueryAnswered` | `mandateId`, `noticeId`, `answeredAt` |

## `ReportedVersion` (Lese-Schnittstelle)

Mandatsnummer, Vertrauensperson (Kontokennung), Name des Versicherungsnehmers laut Version, Nummer, „gültig ab“, Gesamtsumme vorher und
nachher, geänderte Versicherungssummen (Schlüssel, vorher, nachher), Anzahl neuer, geänderter und entfernter Positionen, Wechsel des
Versicherungsnehmers ja/nein, heutige Kündigung (Art, Eingang, Ende) oder keine.

## Sicherheitsereignisse

| Typ | Konto | `subjectIds` | Details |
|-----|-------|--------------|---------|
| `OFFICE_NOTICES_READ` | Leser | Mandate der Seite | – |
| `OFFICE_NOTICE_READ` | Leser | Meldung, Mandat | – |
| `OFFICE_CERTIFICATE_READ` | Leser | Meldung, Mandat; beim unterschriebenen dazu das Dokument | – |
| `OFFICE_NOTICE_CHANGED` | Handelnder | Meldung, Mandat | `action` = `DONE`, `REOPENED` oder `QUERY_ASKED` |
| `OFFICE_QUERIES_READ` | Vertrauensperson | Mandate des Hinweises; ohne offene Rückfrage kein Ereignis | – |
| `OFFICE_QUERY_ANSWERED` | Vertrauensperson | Rückfrage, Mandat | – |

Die Rückfragen am Mandat zu lesen, zählt und protokolliert VERA als Lesen des Mandats (`MANDATE_READ`).
