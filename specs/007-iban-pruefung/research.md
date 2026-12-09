# Research: IBAN prüfen und vervollständigen

**Feature**: 007-iban-pruefung · **Stand**: 2026-12-09

Jede Entscheidung mit Begründung und verworfenen Alternativen. Quellen am Ende.

## R1 Länderregeln als eigene Tabelle der SEPA-Länder

**Entscheidung**: VERA führt eine eigene Tabelle mit einem Eintrag je Land des
SEPA-Lastschriftverfahrens: Ländercode, Länge der IBAN und Aufbau des länderspezifischen Teils
(BBAN) als Folge von Abschnitten `n` (Ziffern), `a` (Großbuchstaben), `c` (Ziffern oder
Großbuchstaben) mit Länge, wie im IBAN-Register von SWIFT angegeben. Die Länderliste folgt der
EPC-Liste der SEPA-Länder (EPC409-09); Gebiete ohne eigenen Ländercode (z. B. Åland, französische
Überseegebiete) sind über den Code ihres Mutterlandes abgedeckt.

Prüfreihenfolge (FR-004): unzulässige Zeichen → Land nicht zulässig → Länge → Aufbau →
Prüfziffer. Der erste Fehler wird gemeldet.

**Verworfen**:
- Bibliothek wie iban4j: neue Abhängigkeit (Constitution VIII) für eine Tabelle von rund
  40 Zeilen; kennt alle Länder des Registers statt der SEPA-Liste und bringt im Frontend
  ohnehin nichts.
- Nur Prüfziffer und Gesamtlänge: erkennt Fehler im Aufbau nicht, die SWIFT je Land festlegt
  (z. B. Buchstaben an Ziffernstellen).

## R2 Eine Quelle für Server und Formular

**Entscheidung**: Die Tabelle steht einmal als `backend/src/main/resources/iban/sepa-countries.json`.
Ein Skript `frontend/scripts/generate-iban-rules.mjs` erzeugt daraus
`frontend/src/shared/format/ibanRules.generated.ts`; `npm run check:iban` (wie `check:api`)
läuft in CI und schlägt fehl, wenn die erzeugte Datei abweicht. Gemeinsame Testfälle
(`backend/src/test/resources/iban/cases.json`: Beispiele aus dem IBAN-Register je Land und
Negativfälle) werden von JUnit und Vitest gelesen, damit beide Seiten gleich urteilen (FR-002,
SC-001).

**Verworfen**: Frontend lädt die Regeln zur Laufzeit vom Server (eine Anfrage mehr, Prüfung
erst nach dem Laden); zwei getrennt gepflegte Tabellen (driften auseinander).

## R3 Neues Modul `banking`

**Entscheidung**: Ein neues Modul `banking` besitzt Länderregeln und Bankleitzahlenverzeichnis
und veröffentlicht `IbanRules` (Prüfung) und `BankDirectory` (Ermittlung). `mandate` nutzt beide;
der bisherige `mandate/internal/validation/IbanValidator` entfällt. `banking` hat keine eigene
Datenbanksammlung und hängt nur von `shared` ab.

**Verworfen**: Alles in `mandate/internal` (das Verzeichnis ist keine Fähigkeit der
Mandatsverwaltung und wird mit eigener Pflege und eigenem Rhythmus erneuert); Ablage in
`shared` (der gemeinsame Kern soll klein bleiben, Constitution III).

## R4 Verzeichnis als Auszug im Programm, nicht in der Datenbank

**Entscheidung**: Ausgeliefert wird ein Auszug der Bankleitzahlendatei (Textformat) der
Bundesbank: nur Sätze mit Merkmal 1 (bankleitzahlführender Zahlungsdienstleister), Felder
Bankleitzahl, Kurzbezeichnung, Ort, BIC. Ablage:
`backend/src/main/resources/banking/bank-directory.csv` (UTF-8) und
`banking/bank-directory.properties` mit `validFrom`, `validUntil`, `sourceFile`, `sourceSha256`.
Beim Start wird der Auszug in eine unveränderliche Tabelle geladen (rund 3.500 Einträge, unter
1 MB Speicher). Fehlt er, ist er unvollständig oder verletzt ein Satz die Feldregeln
(Bankleitzahl 8 Ziffern, BIC nach ISO 9362 oder leer, Name und Ort ohne Steuerzeichen und ohne
`<`, `>`), startet die Anwendung nicht (Fehlschlag sicher, Constitution I).

Angezeigt wird die Kurzbezeichnung (bis 27 Zeichen), weil sie auf das Telefon passt; der Ort steht
daneben. Sätze mit Löschvermerk werden unverändert übernommen (Spec, Randfälle).

**Verworfen**: Speicherung in MongoDB (braucht Sammlung, Rechte und Ladevorgang im Betrieb,
ohne Nutzen: die Daten ändern sich nur mit einer neuen Fassung); die vollständige Datei mit allen
Filialen (2 MB, für die Anzeige nicht nötig); das erweiterte Format mit IBAN-Regeln (nur über die
NExt-Plattform für juristische Personen, und die Berechnung ist Out of Scope).

## R5 Formular ermittelt die Bank selbst

**Entscheidung**: `GET /api/bank-directory` liefert angemeldeten Vertrauenspersonen den ganzen
Auszug (Bankleitzahl, Name, Ort, BIC; gzip rund 60 KB) mit `ETag` aus `sourceSha256`. Das
Formular lädt ihn, sobald Einzugsermächtigung „Ja“ gewählt ist, hält ihn für die Sitzung im
Speicher und sucht die Bankleitzahl einer gültigen deutschen IBAN lokal. Damit verlässt die
Bankleitzahl während der Eingabe den Browser nicht (FR-012) und die Anzeige ist sofort da
(SC-002). Die Detailansicht bekommt die Bank mit der Antwort des Mandats (R6).

**Verworfen**: Abfrage je Bankleitzahl (`GET /api/banks/{blz}`): die Bankleitzahl stünde in URLs
und Zugriffsprotokollen und jede Eingabe brauchte eine Anfrage; Auslieferung im JavaScript-Bündel
(wäre ohne Anmeldung abrufbar und jede neue Fassung änderte das Bündel).

## R6 Bank in der Antwort des Mandats, nicht im Mandat

**Entscheidung**: `Mandate.bankAccount` erhält das nur lesbare Feld `bank`
(`{ name, place, bic }` oder `null`), das der Dienst bei jeder Antwort aus `BankDirectory`
ermittelt (FR-008). `MandateInput` bleibt unverändert; ein mitgesendetes `bank` wird wie jedes
unbekannte Feld mit 400 abgewiesen. Änderungsprotokoll, Liste und Export bleiben unberührt.

**Verworfen**: BIC im Mandat speichern (veraltet mit Fusionen von Banken, mehr Daten im Mandat,
Export und Änderungsprotokoll müssten angepasst werden, ohne dass jemand es braucht).

## R7 Fehlercodes

**Entscheidung**: Der Fehlercode `FORMAT` für `bankAccount.iban` wird ersetzt durch
`INVALID_CHARACTERS`, `COUNTRY_NOT_ALLOWED`, `INVALID_LENGTH`, `INVALID_STRUCTURE`;
`INVALID_CHECKSUM` bleibt. Antworten enthalten weiterhin keine Eingabewerte (001 R10); die
Zeichenzahlen in der Meldung („erwartet 22, eingegeben 21“) bildet das Formular aus seiner
Tabelle und dem Feldinhalt. OpenAPI wird 1.8.0. Frontend und Backend werden gemeinsam
ausgeliefert (ein Artefakt), daher keine Übergangsfrist.

## R8 Bestehende Mandate

**Entscheidung**: Gespeicherte IBANs werden nicht migriert. Die Detailansicht prüft die IBAN
mit denselben Regeln im Browser und zeigt bei einem Fehler den Hinweis „IBAN entspricht nicht den
Regeln, bitte mit dem Mitglied klären“. Eine Änderung des Mandats ist erst nach Korrektur der IBAN
speicherbar, weil der Server jede Speicherung vollständig prüft (001 FR-022). Eine Auswertung
aller gespeicherten IBANs entfällt: Sie sind anwendungsseitig verschlüsselt (ADR 0005), und vor
007 galt bereits die Prüfziffer, betroffen können nur ausländische IBANs falscher Länge sein.

## R9 Erneuerung des Verzeichnisses

**Entscheidung**: Ein Java-Programm ohne Abhängigkeiten,
`tools/bank-directory/BankDirectoryExtract.java` (Start als Einzeldatei mit `java`), liest die
von der Bundesbank heruntergeladene Textdatei (ISO-8859-1, feste Satzlänge), prüft die
Feldregeln aus R4 und schreibt Auszug und Eigenschaften. Die neue Fassung kommt per PR in das
Repository; der Review sieht die Änderungen als Textdiff. Der Ablauf steht in
`docs/operations/maintenance.md` mit den Terminen (Montag nach dem ersten Samstag im März, Juni,
September, Dezember; Datei etwa drei bis vier Wochen vorher verfügbar).

Ist `validUntil` überschritten, schreibt `banking` beim Start und täglich eine Warnung
`BANK_DIRECTORY_EXPIRED` ins Betriebsprotokoll (ohne Daten aus dem Verzeichnis) und arbeitet weiter
(FR-009). Die Uhr kommt aus `Clock` (Tests mit fester Uhr).

**Verworfen**: Geplanter CI-Lauf, der die Datei holt und selbst einen PR öffnet (Netzwerkzugriff
aus CI und ein Bot mit Schreibrecht für vier Änderungen im Jahr; kann später nachgerüstet werden);
Laden der Datei im Betrieb zur Laufzeit (Verbindung nach außen aus der Produktion, FR-010).

## R10 Nutzung der Bundesbank-Datei

**Entscheidung**: Die Bundesbank stellt die Datei unverbindlich im Internet bereit und verweist
auf die Hinweise im Impressum. Vor der ersten Aufnahme der Datei ins Repository (Task T001)
werden diese Hinweise gelesen und das Ergebnis mit Quelle in diesem Abschnitt festgehalten. Lassen
sie die Weitergabe im Programm nicht zu, wird die Umsetzung von US2 angehalten und Jochen gefragt;
US1 hängt nicht davon ab.

## R11 Oberfläche

**Entscheidung**: Das IBAN-Feld formatiert beim Tippen in Vierergruppen, ohne den Cursor zu
versetzen, und prüft nach jeder Eingabe; Fehler erscheinen erst beim Verlassen des Feldes oder
beim Speichern (keine Fehlermeldung während des Tippens einer unvollständigen IBAN). Unter dem Feld
steht bei Gültigkeit „gültig“ und bei deutschen IBANs die Bank, bei unbekannter Bankleitzahl der
Hinweis aus US2. Meldungen werden über `aria-describedby` angesagt; die Bank über eine
`aria-live="polite"`-Region. Kein neuer Bildschirm, keine neue Route.

## Quellen

- Deutsche Bundesbank, Bankleitzahlen: Download, Gültigkeit 07.12.2026–07.03.2027, Formate TXT/CSV/XML
  (https://www.bundesbank.de/de/aufgaben/unbarer-zahlungsverkehr/serviceangebot/bankleitzahlen/download-bankleitzahlen-602592)
- Deutsche Bundesbank, Bank sort codes: vierteljährliche Änderung, Feld 8 BIC
  (https://www.bundesbank.de/en/tasks/payment-systems/services/bank-sort-codes)
- Deutsche Bundesbank, Merkblatt Bankleitzahlendatei (Satzaufbau)
  (https://bundesbank.de/resource/blob/602848/e03b419f5fd0cab2e11187714702cabc/472B63F073F071307366337C94F8C870/merkblatt-bankleitzahlendatei-data.pdf)
- EPC, EPC409-09 List of SEPA Scheme Countries v8.0
- SWIFT, IBAN Registry (ISO 13616)
