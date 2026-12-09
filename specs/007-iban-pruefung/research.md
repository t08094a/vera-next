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
der bisherige `mandate/internal/validation/IbanValidator` entfällt. `banking` besitzt die
Sammlung `bank_directory_versions` (R4) und hängt von `shared` und `audit` (Sicherheitsereignisse
des Abrufs, R9) ab.

**Verworfen**: Alles in `mandate/internal` (das Verzeichnis ist keine Fähigkeit der
Mandatsverwaltung und wird mit eigener Pflege und eigenem Rhythmus erneuert); Ablage in
`shared` (der gemeinsame Kern soll klein bleiben, Constitution III).

## R4 Verzeichnis in der Datenbank, ausgelieferte Fassung als Grundlage

**Entscheidung**: Gebraucht wird ein Auszug der Bankleitzahlendatei (Textformat) der
Bundesbank: nur Sätze mit Merkmal 1 (bankleitzahlführender Zahlungsdienstleister), Felder
Bankleitzahl, Kurzbezeichnung, Ort, BIC (rund 3.500 Einträge).

- **Ausgeliefert**: die Textdatei der Bundesbank unverändert als
  `backend/src/main/resources/banking/blz.txt` mit `blz.properties` (`validFrom`, `validUntil`;
  Quelle und SHA-256 im Kommentar). Derselbe Parser wie beim Abruf liest sie beim Start; ein
  eigener Auszug als CSV und ein Werkzeug dafür entfallen (Umsetzung 2026-12-09: weniger Code,
  die Datei bleibt unverändert, wie die Nutzungsbedingungen verlangen, R10). Sie gilt vor dem ersten
  erfolgreichen Abruf und wenn der Abruf abgeschaltet ist (FR-016). Fehlt er oder verletzt er die
  Feldregeln, startet die Anwendung nicht (Fehlschlag sicher, Constitution I).
- **Heruntergeladen**: jede übernommene Fassung als ein Dokument in der neuen Sammlung
  `bank_directory_versions` (Einträge als Liste, rund 250 KB, unter der Grenze von 16 MB),
  `_id` = SHA-256 der Quelldatei. Dadurch übernehmen mehrere Instanzen dieselbe Fassung nur
  einmal (Einfügen mit fester ID). Aufbewahrt werden die aktuelle und die vorige Fassung; ältere
  löscht der Abruf.
- **In Gebrauch** ist die Fassung mit dem spätesten `validFrom ≤ heute`, bei Gleichstand die
  heruntergeladene. Jede Instanz hält sie als unveränderliche Tabelle im Speicher und prüft
  stündlich und nach jedem eigenen Abruf, ob eine andere Fassung gilt.

Feldregeln (Bankleitzahl 8 Ziffern, BIC nach ISO 9362 oder leer, Name und Ort ohne Steuerzeichen
und ohne `<`, `>`) gelten für ausgelieferte und heruntergeladene Fassungen gleich, und beim Laden
aus der Datenbank noch einmal.

Angezeigt wird die Kurzbezeichnung (bis 27 Zeichen), weil sie auf das Telefon passt; der Ort steht
daneben. Sätze mit Löschvermerk werden unverändert übernommen (Spec, Randfälle).

**Verworfen**: nur Datei im Programm (Erneuerung bräuchte PR und Release, von Jochen am
2026-12-09 abgelehnt); Speicherung je Bank als eigenes Dokument (viele Schreibvorgänge, keine
atomare Übernahme); die vollständige Datei mit allen Filialen (2 MB, für die Anzeige nicht
nötig); das erweiterte Format mit IBAN-Regeln (nur über die NExt-Plattform für juristische
Personen, und die Berechnung ist Out of Scope).

## R5 Formular ermittelt die Bank selbst

**Entscheidung**: `GET /api/bank-directory` liefert angemeldeten Vertrauenspersonen den ganzen
Auszug (Bankleitzahl, Name, Ort, BIC; gzip rund 60 KB) mit `ETag`. Das
Formular lädt ihn, sobald Einzugsermächtigung „Ja“ gewählt ist, hält ihn für die Sitzung im
Speicher und sucht die Bankleitzahl einer gültigen deutschen IBAN lokal. `ETag` ist die
Prüfsumme der Fassung in Gebrauch. Damit verlässt die
Bankleitzahl während der Eingabe den Browser nicht (FR-012) und die Anzeige ist sofort da
(SC-002). Die Detailansicht bekommt die Bank mit der Antwort des Mandats (R6).

**Verworfen**: Abfrage je Bankleitzahl (`GET /api/banks/{blz}`): die Bankleitzahl stünde in URLs
und Zugriffsprotokollen und jede Eingabe brauchte eine Anfrage; Auslieferung im JavaScript-Bündel
(wäre ohne Anmeldung abrufbar und jede neue Fassung änderte das Bündel).

## R6 Bank in der Antwort des Mandats, nicht im Mandat

**Entscheidung**: `Mandate` erhält auf oberster Ebene das nur lesbare Feld `bank`
(`{ name, place, bic }` oder `null`), das der Dienst bei jeder Antwort aus `BankDirectory`
ermittelt (FR-008). (Geplant war `Mandate.bankAccount.bank`; da `content.bankAccount` die Form
der Eingabe hat, steht `bank` bei der Umsetzung daneben.) `MandateInput` bleibt unverändert; ein mitgesendetes `bank` wird wie jedes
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

## R9 Erneuerung durch VERA selbst

**Entscheidung** (Jochen, 2026-12-09: ohne PR, VERA lädt selbst): Ein geplanter Abruf in
`banking` läuft täglich um 05:30 Uhr (Europe/Berlin) und nach dem Start, wenn die Fassung in
Gebrauch abgelaufen ist:

1. Abruf der Download-Seite der Bundesbank (feste Adresse aus der Konfiguration, research R12).
2. Suche nach Links auf `blz-aktuell-txt-data.txt` unter `https://www.bundesbank.de/resource/blob/`
   und der Gültigkeit im Linktext („gültig vom TT.MM.JJJJ bis TT.MM.JJJJ“). Die Adresse der Datei
   ändert sich mit jeder Fassung (Ressourcen-ID und Hash im Pfad); nur die Seite ist stabil.
3. Für jede gefundene Fassung, deren Gültigkeit noch nicht vorliegt: Download, Prüfung (Feldregeln
   aus R4, Plausibilität aus R12), Auszug, Speicherung mit `validFrom` aus dem Linktext. Eine im
   Voraus veröffentlichte Fassung wird gespeichert, aber erst ab `validFrom` verwendet (SC-005).
4. Protokoll: `BANK_DIRECTORY_UPDATED` bzw. `BANK_DIRECTORY_REJECTED` mit Grund als
   Sicherheitsereignis und im Betriebsprotokoll, mit Fassung und Zahl der Einträge, ohne Inhalte
   (FR-015).

Schlägt ein Schritt fehl (Seite nicht erreichbar, kein passender Link, Linktext ohne Gültigkeit,
Regelverstoß), wird nichts übernommen; der nächste Lauf versucht es erneut. Ist die Fassung in
Gebrauch abgelaufen, schreibt `banking` beim Start und täglich die Warnung
`BANK_DIRECTORY_EXPIRED` (FR-009). Die Uhr kommt aus `Clock`; Tests laufen mit fester Uhr und
einem lokalen Testserver statt der Bundesbank.

Abschalten: `VERA_BANK_DIRECTORY_DOWNLOAD=false` (Vorgabe `true`; die Tests setzen `false`, damit
kein Test ins Internet geht). Die ausgelieferte Fassung wird mit jedem Release durch die aktuelle
Datei der Bundesbank ersetzt (`docs/operations/maintenance.md`); `ShippedBankDirectoryTest` prüft
sie mit denselben Regeln, damit neue Installationen nicht mit einer sehr alten Fassung starten.
Die Seite kann neben der aktuellen auch eine angekündigte Fassung verlinken; übernommen wird jede
Textdatei, deren Gültigkeit nach der jüngsten bekannten Fassung beginnt, früheste zuerst.

**Verworfen**: Erneuerung per PR und Release (Jochen); Upload durch einen Administrator (Jochen);
CI-Bot, der PRs öffnet (bräuchte ebenfalls ein Release); Abruf der Blob-Adresse direkt aus der
Konfiguration (ändert sich mit jeder Fassung).

## R10 Nutzung der Bundesbank-Datei

**Entscheidung**: Die Bundesbank stellt die Datei unverbindlich im Internet bereit und verweist
auf die Hinweise im Impressum. Vor der ersten Aufnahme der Datei ins Repository (Task T001)
werden diese Hinweise gelesen und das Ergebnis mit Quelle in diesem Abschnitt festgehalten. Lassen
sie die Weitergabe im Programm nicht zu, wird die Umsetzung von US2 angehalten und Jochen gefragt;
US1 hängt nicht davon ab.

**Ergebnis T001 (gelesen am 2026-12-09)**: Benutzerhinweise der Bundesbank, „Nutzungsbedingungen –
Für den allgemeinen Gebrauch der Website“, Abschnitt 4.1
(https://www.bundesbank.de/de/startseite/benutzerhinweise/benutzerhinweise-642874?index=2): Von der
Bundesbank erstellte Informationen dürfen für persönlichen oder geschäftlichen Gebrauch
gespeichert, weitergegeben und vervielfältigt werden; sie dürfen nicht verändert oder verfälscht
werden; Weitergabe und Vervielfältigung mit der Angabe „Quelle: Deutsche Bundesbank“. Folgen:
VERA liefert die Datei unverändert aus (kein bearbeiteter Auszug), nennt die Quelle in
`blz.properties`, im README des Moduls und an jeder Bankanzeige („Quelle: Deutsche Bundesbank“).
Die Bundesbank haftet nicht für Richtigkeit (Abschnitt 2); die Anzeige ist nur ein Hinweis.

## R11 Oberfläche

**Entscheidung**: Das IBAN-Feld formatiert beim Tippen in Vierergruppen, ohne den Cursor zu
versetzen, und prüft nach jeder Eingabe; Fehler erscheinen erst beim Verlassen des Feldes oder
beim Speichern (keine Fehlermeldung während des Tippens einer unvollständigen IBAN). Unter dem Feld
steht bei Gültigkeit „gültig“ und bei deutschen IBANs die Bank, bei unbekannter Bankleitzahl der
Hinweis aus US2. Meldungen werden über `aria-describedby` angesagt; die Bank über eine
`aria-live="polite"`-Region. Kein neuer Bildschirm, keine neue Route.

## R12 Sicherheit des Abrufs

**Entscheidung**:
- **Nur Bundesbank, nur HTTPS**: Seite und Datei MÜSSEN `https://www.bundesbank.de/` als
  Präfix haben; Weiterleitungen werden nicht verfolgt. Die Adresse der Seite kommt aus der
  Konfiguration (`VERA_BANK_DIRECTORY_PAGE_URL`, Vorgabe die Download-Seite) und wird beim Start
  gegen dasselbe Präfix geprüft; ein Link von der Seite gilt nur, wenn er es auch erfüllt
  (kein SSRF über Seiteninhalt). TLS mit der Vertrauensbasis der JVM, kein Abschalten der
  Prüfung.
- **Grenzen**: Verbindungsaufbau 10 s, Antwort 60 s; Seite höchstens 2 MB, Datei höchstens
  10 MB (aktuell 2 MB), gelesen als Strom mit Abbruch bei Überschreitung; nur
  unkomprimierte TXT-Datei (keine ZIP-Verarbeitung, kein Entpackrisiko). Die Seite wird nicht
  als HTML ausgewertet, sondern mit einem festen regulären Ausdruck nach Link und Gültigkeit
  durchsucht.
- **Plausibilität** gegenüber der Fassung in Gebrauch: mindestens 3.000 Einträge mit Merkmal 1,
  höchstens 5 % weggefallene Bankleitzahlen, Gültigkeit beginnt an einem Montag in März, Juni,
  September oder Dezember und liegt nicht vor der Fassung in Gebrauch, Dauer 80 bis 100 Tage.
  Verstoß → `BANK_DIRECTORY_REJECTED` mit Grundcode, keine Übernahme.
- **Kein Zugriff nach außen sonst**: Der HTTP-Client steht nur in
  `banking/internal/download`; ein Architekturtest verbietet ihn überall sonst. Anfragen tragen
  keine Cookies, keine Kennung der Instanz und einen neutralen `User-Agent` (`VERA`).
- **Betrieb**: Die Netzwerkregeln der Produktion erlauben ausgehend nur `www.bundesbank.de:443`
  (Eintrag in `docs/operations/security-inventory.md`).

**Restrisiko**: Die Bundesbank signiert die Datei nicht. Wer die Bundesbank-Seite oder die
TLS-Verbindung kompromittiert, kann eine plausible, aber falsche Fassung einspielen. Folge:
falsche Bankangaben in der Anzeige, nicht in gespeicherten Daten, Prüfung oder Export (FR-008).
Vorschlag: als R-20 in `docs/risk-acceptance.md` vorlegen.

**Verworfen**: Abruf über einen Proxy-Dienst Dritter; Verfolgen von Weiterleitungen;
Verarbeitung der ZIP-Datei (kleiner, aber Entpackrisiko ohne Nutzen).

## Quellen

- Deutsche Bundesbank, Bankleitzahlen: Download, Gültigkeit 07.12.2026–07.03.2027, Formate TXT/CSV/XML
  (https://www.bundesbank.de/de/aufgaben/unbarer-zahlungsverkehr/serviceangebot/bankleitzahlen/download-bankleitzahlen-602592)
- Deutsche Bundesbank, Download-Seite: einziger TXT-Link `…/resource/blob/602632/<hash>/…/blz-aktuell-txt-data.txt`,
  Gültigkeit nur im Linktext (Stand 2026-12-09)
- Deutsche Bundesbank, Bank sort codes: vierteljährliche Änderung, Feld 8 BIC
  (https://www.bundesbank.de/en/tasks/payment-systems/services/bank-sort-codes)
- Deutsche Bundesbank, Merkblatt Bankleitzahlendatei (Satzaufbau)
  (https://bundesbank.de/resource/blob/602848/e03b419f5fd0cab2e11187714702cabc/472B63F073F071307366337C94F8C870/merkblatt-bankleitzahlendatei-data.pdf)
- EPC, EPC409-09 List of SEPA Scheme Countries v8.0
- SWIFT, IBAN Registry (ISO 13616)
