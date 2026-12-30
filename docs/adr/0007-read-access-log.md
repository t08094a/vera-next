# ADR 0007: Protokoll der Lesezugriffe

**Status**: Angenommen (umgesetzt mit 001-mandatsverwaltung; Grundlage research R15)

## Kontext

Jeder Lesezugriff auf Mandate soll mit Benutzer, Zeitpunkt und angezeigten Mandaten
nachvollziehbar sein, ohne Mandatsdaten zu speichern; ohne Protokolleintrag dürfen keine Daten
ausgegeben werden (FR-045). Anlass ist der künftige Lesezugriff der Geschäftsstelle.

## Entscheidung

- Je Listenabruf ein Sicherheitsereignis `MANDATE_LIST_READ` mit den IDs der ausgegebenen Seite,
  je geöffnetem Mandat `MANDATE_READ` mit seiner ID. Auch die Antwort einer Anlage, Änderung,
  Kündigung oder Rücknahme zählt als Lesezugriff.
- Geschrieben wird synchron in `security_events`, **bevor** die Antwort entsteht. Schlägt das
  Schreiben fehl, antwortet der Server mit 503 und gibt keine Mandatsdaten aus
  (`SECURITY_EVENT_NOT_RECORDED`).
- Seit Feature 026 je Suche nach Positionen ein Ereignis `POSITION_SEARCHED` mit den IDs der Mandate,
  deren Treffer ausgegeben werden (bei der Suche in einem Mandat immer dessen ID), auch ohne Treffer
  und nie mit dem Suchbegriff. Durchsuchte, aber nicht gezeigte Mandate stehen nicht im Ereignis.
  Eigene Mengenbegrenzung: 60 je 10 Minuten.
- Seit Feature 028 nennt `MANDATE_LIST_READ` bei gesetztem Filterbegriff zusätzlich `scope=FILTERED`, nie
  den Begriff. Es gibt ihn je Abruf, also auch mehrmals beim Tippen, und auch ohne Treffer.
- Seit Feature 030 je Öffnen eines Kündigungs- oder Rücknahmeschreibens ein Ereignis wie beim Lesen des
  Mandats, mit dessen ID, ohne Angabe, welches Schreiben es war.
- Zugriffe auf fremde oder unbekannte Mandate werden als `MANDATE_NOT_ACCESSIBLE` mit der
  angefragten ID festgehalten, falsch geformte IDs ohne ID.
- Gezählt werden Abrufe für die Mengenbegrenzung (FR-056): seit Feature 028 je 300 Listenabrufe und 300
  geöffnete Mandate je 10 Minuten.

## Folgen

- Eine zusätzliche Schreiboperation je Abruf. Gemessen mit 1.000 Mandaten je Vertrauensperson:
  95 % der Listenabrufe (100 Einträge) und Ansichten deutlich unter 2 Sekunden (SC-004,
  `MandatePerformanceTest`).
- Die Ereignisse enthalten keine Mandatsdaten; sie sind nur auf Speicherebene verschlüsselt
  (Risikoakzeptanz R-05) und gehen im Produktivbetrieb an ein getrenntes System (FR-061).

## Nachweise

`ReadMandatesIT.recordsReads`, `ReadMandatesIT.noDataWithoutReadEvent`, `MandateModuleTest`,
`MarkerValueLeakIT` (keine Markerwerte in Ereignissen), `MandatePerformanceTest`.

## Verworfen

Ereignis je Listenzeile (bis zu 100 Schreiboperationen je Abruf), asynchrones Schreiben (Daten
ohne Nachweis möglich).

## Nachtrag 2026-12-29 (Feature 046)

Der angekündigte Lesezugriff der Geschäftsstelle ist da (ADR 0041). Eigene Ereignisse trennen ihn von dem der Vertrauenspersonen:
`OFFICE_NOTICES_READ` (Seite der Liste, ein Ereignis mit allen Mandaten), `OFFICE_NOTICE_READ` und `OFFICE_CERTIFICATE_READ`
(je Abruf mit Meldung und Mandat). Die Vertrauensperson erzeugt `OFFICE_QUERIES_READ`, wenn der Hinweis über ihrer Liste Mandate
nennt. Es bleibt bei der Regel: erst das Ereignis, dann die Daten. Die Zahl neuer Meldungen nennt kein Mandat und wird nicht
protokolliert. Nachweise: `OfficeNoticesIT.recordsReads`, `OfficeNoticesIT.noDataWithoutReadEvent`, `OfficeQueriesIT`.

## Nachtrag 2026-12-29 (Feature 047)

Die Prüfung eines vorgelegten Versicherungsscheins (ADR 0042) zeigt Eckdaten eines Mandats und ist damit ein Lesezugriff. Jede Prüfung,
auch die eines alten Prüfcodes, erzeugt `OFFICE_CERTIFICATE_CHECKED` mit Verfahren (`QR_CODE` oder `LEGACY`) und Ergebnis (`GENUINE` oder
`NOT_GENUINE`), und zwar vor der Antwort. Das Mandat steht nur bei einem echten Code dabei, der Code selbst nie. Nachweise:
`CertificateCheckIT.noResultWithoutEvent`, `LegacyCheckIT`.

## Nachtrag 2026-12-29 (Feature 048)

Die Auswertung der freien Positionen liest alle laufenden Mandate (ADR 0043). Ihr Ereignis `OTHER_POSITIONS_READ` nennt deshalb nicht
die Kennungen, sondern Konto und Zahl der ausgewerteten Mandate: Tausende Kennungen je Ereignis sagten nur „alle laufenden“. Es bleibt bei
der Regel: erst das Ereignis, dann die Daten. Vorschläge sind Angaben für den Katalog, keine Mandatsinhalte; ihr Lesen wird wie beim
Katalog nicht protokolliert. Nachweise: `OtherPositionsIT.recordsTheRead`, `OtherPositionsIT.withoutReferences`.
