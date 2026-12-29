# Modul `annex`

Texte und PDFs der Anlagen zum Antrag: Produktinformationsblatt, Beratungsprotokoll, Empfangsbestätigung,
Datenschutzinformation und SEPA-Lastschriftmandat (Feature 041; ADR 0036; specs/041-anlagen-antrag).

**Nutzt**: `organisation` (Name des Vereins), `identity.RecentReauthentication`, `audit.SecurityEventLog`,
`shared` (`UsageLimiter`, `TransactionRetries`, Fehlerklassen). Kennt weder `mandate` noch `contribution`.

**Veröffentlicht**:

- `Annexes` für `mandate`: `create(Art, Angaben, Zeitpunkt)` mit der Fassung, die damals galt, und
  `directDebitMandate(Angaben, Konto)` mit dem heutigen Stand. Fehlt ein Text oder der Zahlungsempfänger,
  `StateConflictException` mit `ANNEX_TEXT_MISSING` oder `CREDITOR_MISSING`.
- `AnnexKind`, `AnnexSubject`, `DebitAccount`: Art, Angaben zum Mitglied und Konto.
- `AnnexCreditor` (Port): Name und Gläubiger-ID; `contribution` setzt ihn um. Ohne Umsetzung gilt der
  Zahlungsempfänger als fehlend.

**Eigene Daten**: `annex_texts`, ein Dokument je Fassung (`_id` = `<Art>:<Nummer>`). `veraApp` darf nur lesen
und einfügen. Keine Person, keine Löschfrist.

**Pakete**:

- `internal`: `AnnexTexts` (Lesen und Veröffentlichen; Fassung und Ereignis in einer Transaktion),
  `AnnexTextValidation`, `AnnexTextStore`, `AnnexText`, `AnnexService` (setzt `Annexes` um), `AnnexSamples`
  (Probedokument mit erfundenen Angaben), `Administrator`.
- `internal.document`: `AnnexMarkup` (Absatz, `# ` Überschrift, `- ` Aufzählung, `___` Schreiblinie),
  `AnnexDocument` (PDF mit OpenPDF), `AnnexContent`, `WinAnsi` (druckbare Zeichen).
- `internal.web`: `AdminAnnexController` (`/api/admin/annexes`, nur Administratoren).

**Regeln**:

- Der Aufrufer hat das Recht am Mandat geprüft und den Lesezugriff protokolliert, bevor er `Annexes` nutzt.
- Fassungen werden nie geändert oder gelöscht. Berichtigt wird mit einer neuen Fassung.
- Texte mit nicht druckbaren Zeichen werden abgewiesen, Angaben eines Mandats dagegen druckbar gemacht. Angaben
  gehen nie durch die Auszeichnung.
- Höchstens 20.000 Zeichen und 1.000 Zeilen je Text, 50 Veröffentlichungen je Administrator und Tag
  (`ANNEX_TEXT_PUBLISH`); feste Schutzgrenzen.
- Das Ereignis `ANNEX_TEXT_PUBLISHED` nennt Art und Nummer, nie den Text.
- Der Quelltext enthält keine Texte eines Vereins; ohne veröffentlichten Text gibt es die Anlage nicht.

**Tests**: `AnnexTextValidationTest`, `AnnexMarkupTest`, `AnnexDocumentTest`, `AnnexTextsIT`, `AnnexModuleTest`;
außerdem `VersionAnnexesIT` (Modul `mandate`), `SepaMandateIT` (Modul `contribution`), `AuthorizationMatrixIT`,
`DatabaseRoleIT`, `UsageLimiterIT`.
