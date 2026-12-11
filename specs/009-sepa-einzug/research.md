# Research: SEPA-Einzugsdatei für den Jahresbeitrag

## R1 Formatversionen pain.008 in Deutschland

- **Befund**: Die Deutsche Kreditwirtschaft legt im DFÜ-Abkommen, Anlage 3, fest, welche
  ISO-20022-Versionen Banken annehmen. Seit Version 3.7 (17.11.2023) ist pain.008.001.08 das
  Format der SEPA-Lastschrift. pain.008.001.02 nehmen viele Banken seit 14./15.11.2026 nicht mehr
  an (z. B. GLS Bank ab 14.11.2026 00:01, Volksbank Stuttgart ab 15.11.2026); die Deutsche
  Kreditwirtschaft hat das allgemeine Ende ausgesetzt und will neue Termine nennen.
- **Entscheidung**: VERA erzeugt pain.008.001.08 und pain.008.001.02 (FR-010). Ausgeliefert gilt
  .08 ab 17.11.2023 offen, .02 vom 01.02.2014 bis 14.11.2026. Administratoren können die
  Zeiträume ändern (FR-011), weil sich die Termine verschieben und je Bank unterscheiden.
  Angezeigt werden höchstens die zwei neuesten gültigen Versionen (Jochen, FR-012).
- **Verworfen**: Versionen nur mit neuer VERA-Version ändern (zu träge bei verschobenen Terminen);
  freie Pflege beliebiger Versionen durch Admins (VERA kann nur Formate schreiben, die
  implementiert sind).
- **Quellen**: [GLS Bank, PAIN](https://www.gls.de/pain/);
  [Volksbank Stuttgart, Abschaltung alter Datenformate](https://www.volksbank-stuttgart.de/firmenkunden/zahlungsverkehr/ratgeber/aenderungen-pain-formate.html);
  [HypoVereinsBank, Formate September 2026](https://www.hypovereinsbank.de/content/dam/hypovereinsbank/unternehmen/pdf/Downloadcenter/ZV-Formate-DE.pdf);
  [Bundesbank, Technische Spezifikationen SEPA-Lastschrift](https://www.bundesbank.de/resource/blob/965760/d8f6b8f48bf10fad17b09e1ab4eb6bf9/472B63F073F071307366337C94F8C870/2025-10-05-technische-spezifikationen-sepa-lastschrift-data.pdf).
  Schemas: www.iso20022.org (in `backend/src/test/resources/sepa`, nur für Tests).

## R2 Inhalt der Datei

- Ein Gruppenkopf (`GrpHdr`: MsgId, CreDtTm, NbOfTxs, CtrlSum, InitgPty/Nm), ein
  Zahlungsblock (`PmtInf`: PmtMtd DD, SvcLvl SEPA, LclInstrm CORE, SeqTp RCUR, ReqdColltnDt,
  Cdtr, CdtrAcct, CdtrAgt, ChrgBr SLEV, CdtrSchmeId) und je Mandat ein `DrctDbtTxInf`
  (EndToEndId, InstdAmt EUR, MndtId, DtOfSgntr, DbtrAgt, Dbtr/Nm, DbtrAcct/IBAN, RmtInf/Ustrd).
- Unterschied .02/.08: BIC heißt `BIC` bzw. `BICFI`; ohne BIC steht `Othr/Id = NOTPROVIDED`.
- **SeqTp**: Seit November 2016 darf eine erste Lastschrift als RCUR eingereicht werden (EPC
  Rulebook); VERA kennt keine frühere Einreichung, daher immer RCUR.
- **Kennungen**: MsgId = „VERA-“ + Jahr + 16 Zeichen Zufall (Base32); PmtInfId = MsgId + „-1“;
  EndToEndId = „B“ + Wirtschaftsjahr + „-“ + Mandatsnummer (eindeutig je Lauf, stabil und
  nachvollziehbar). Alle ≤ 35 Zeichen, Zeichensatz nach R3.
- **Schreiben**: StAX (`XMLStreamWriter`, im JDK), keine neue Abhängigkeit; Ausgabe als
  Datenstrom ohne Zwischendatei (FR-020). Schemaprüfung nur in Tests (`javax.xml.validation`).

## R3 Zeichensatz

- SEPA-Basiszeichensatz: `a–z A–Z 0–9 / - ? : ( ) . , ' +` und Leerzeichen. VERA schreibt
  ä→ae, ö→oe, ü→ue, Ä→Ae, Ö→Oe, Ü→Ue, ß→ss, entfernt Akzente nach Unicode-Zerlegung (é→e) und
  ersetzt alles Übrige durch Leerzeichen; mehrere Leerzeichen werden eines, Namen werden auf
  70 Zeichen gekürzt. Gezählt wird, wie viele Namen sich dadurch ändern (FR-017).
- Der erweiterte deutsche Zeichensatz (Umlaute erlaubt) gilt nicht bei allen Banken; der
  Basissatz wird überall angenommen.

## R4 Beitrag

- Beitrag in Cent = (aufgerundete Tausender k) × (Satz in Tausendstel Promille m) / 10,
  kaufmännisch gerundet. Beispiel: 123.456,78 € → k = 124; 0,6 ‰ → m = 600; 124 × 600 / 10 =
  7.440 Cent = 74,40 €. Rechnung in `long`, kein Überlauf bis 999.999.999,99 € × 99,999 ‰.

## R5 Fälligkeitstag

- TARGET2-Feiertage: 1. Januar, Karfreitag, Ostermontag, 1. Mai, 25. und 26. Dezember; dazu
  Samstag und Sonntag. Ostern nach dem Gaußschen Algorithmus (anonymer gregorianischer
  Algorithmus). Frühester Tag: zweiter Geschäftstag nach heute (Einreichung D-1 plus ein Tag
  Puffer für die Freigabe im Online-Banking). Spätester: heute + 30 Tage (Annahme, spec).

## R6 Modulzuschnitt

- **Entscheidung**: neues Modul `contribution` („Beitragseinzug“) mit Einstellungen, Hinweisen,
  Läufen und Datei. Abhängigkeiten: `shared`, `audit`, `identity` (Rolle, erneute Anmeldung,
  Konten), `banking` (IBAN-Prüfung, BIC aus dem Verzeichnis), `mandate` (neue veröffentlichte
  Schnittstelle `ContributionMandates`, die laufende Mandate entschlüsselt und nur die nötigen
  Felder herausgibt, wie `MandateExport`).
- **Verworfen**: Einstellungen im Modul `organisation` (es darf `banking` nicht nutzen, und die
  Gläubigerdaten gehören fachlich zum Einzug); Lesen der Mandate über `MandateExport` (gibt mehr
  Felder heraus als nötig).
- **Sammlungen** (Rolle `veraApp` braucht Lesen/Schreiben, Anleitung Atlas ergänzen):
  `contribution_settings` (ein Dokument `_id: "settings"` mit `version`),
  `contribution_history` (nur anhängen, alte und neue Werte, IBAN im Verlauf vollständig, TTL
  731 Tage), `contribution_reviews` (je Konto bestätigte Gläubigerversion),
  `contribution_runs` (Angaben nach FR-021, TTL 3 Jahre).

## R7 Hinweis bei geänderten Gläubigerdaten (FR-007)

- `creditorVersion` zählt jede Änderung von Gläubiger-ID oder IBAN, auch die erste Eingabe.
  Offen ist der Hinweis für jedes Konto mit Rolle Administrator oder Lastschrift, das die
  Änderung nicht selbst gemacht und die Version nicht bestätigt hat.
- Erzeugen ist gesperrt, solange der Hinweis für die erzeugende Person offen ist, oder solange
  sie die Änderung selbst gemacht hat und noch niemand anderes sie bestätigt hat. So kann ein
  Konto mit beiden Rollen nicht allein Konto ändern und Datei erzeugen.

## R8 Liste ohne Lastschrift

- Die Liste kommt mit der Vorschau (eine Anfrage, Daten wie in der Datei). Gründe:
  `NO_DIRECT_DEBIT`, `INVALID_BANK_ACCOUNT`, `ZERO_AMOUNT`. Druck wie 008 über `print.css`.
- Jede Vorschau und jede Datei ist ein Sicherheitsereignis (Leseprotokoll, ADR 0007) mit
  Zahlen, ohne Inhalte.
