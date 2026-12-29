# Modul `annex`

Texte und PDFs der Anlagen zum Antrag: Produktinformationsblatt, Beratungsprotokoll, Empfangsbestätigung,
Datenschutzinformation und SEPA-Lastschriftmandat (Feature 041; ADR 0036; specs/041-anlagen-antrag). Das
Produktinformationsblatt erscheint im Layout der Durchführungsverordnung (EU) 2017/1469 (Feature 043; ADR 0038;
specs/043-informationsblatt-eu).

**Nutzt**: `organisation` (Name des Vereins, Logo, Zulassungsnummer), `identity.RecentReauthentication`, `audit.SecurityEventLog`,
`shared` (`UsageLimiter`, `TransactionRetries`, Fehlerklassen). Kennt weder `mandate` noch `contribution`.

**Veröffentlicht**:

- `Annexes` für `mandate`: `create(Art, Angaben, Zeitpunkt)` mit der Fassung, die damals galt, und
  `directDebitMandate(Angaben, Konto)` mit dem heutigen Stand. Fehlt ein Text oder der Zahlungsempfänger,
  `StateConflictException` mit `ANNEX_TEXT_MISSING` oder `CREDITOR_MISSING`.
- `AnnexKind`, `AnnexSubject`, `DebitAccount`: Art, Angaben zum Mitglied und Konto.
- `AnnexCreditor` (Port): Name und Gläubiger-ID; `contribution` setzt ihn um. Ohne Umsetzung gilt der
  Zahlungsempfänger als fehlend.

**Eigene Daten**: `annex_texts`, ein Dokument je Fassung (`_id` = `<Art>:<Nummer>`) mit `text` oder, beim
Informationsblatt seit 043, `sheet` (14 Felder). `veraApp` darf nur lesen
und einfügen. Keine Person, keine Löschfrist.

**Pakete**:

- `internal`: `AnnexTexts` (Lesen und Veröffentlichen; Fassung und Ereignis in einer Transaktion),
  `AnnexBody` (Text oder Blatt), `AnnexBodyValidation`, `AnnexTextValidation`, `ProductSheetValidation`,
  `ProductSheets` (Logo, Zulassungsnummer, Seitenzahl), `AnnexTextStore`, `AnnexText`, `AnnexService` (setzt
  `Annexes` um), `AnnexSamples` (Probedokument mit erfundenen Angaben), `Administrator`.
- `internal.document`: `AnnexMarkup` (Absatz, `# ` Überschrift, `- ` Aufzählung, `___` Schreiblinie),
  `AnnexDocument` (PDF mit OpenPDF), `AnnexContent`, `PageFooter`, `WinAnsi` (druckbare Zeichen). Für das
  Informationsblatt: `SheetField` (Felder mit Überschrift, Bildzeichen, Zeichen und Grenzen), `ProductSheet`,
  `SheetContent`, `SheetDocument` (Aufbau des Blattes), `SheetColumn` (Satz einer Spalte), `SheetSign`, `SvgForms`
  (Zeichen aus `resources/annex/icons` und Logo).
- `internal.web`: `AdminAnnexController` (`/api/admin/annexes`, nur Administratoren).

**Regeln**:

- Der Aufrufer hat das Recht am Mandat geprüft und den Lesezugriff protokolliert, bevor er `Annexes` nutzt.
- Fassungen werden nie geändert oder gelöscht. Berichtigt wird mit einer neuen Fassung.
- Texte mit nicht druckbaren Zeichen werden abgewiesen, Angaben eines Mandats dagegen druckbar gemacht. Angaben
  gehen nie durch die Auszeichnung.
- Höchstens 20.000 Zeichen und 1.000 Zeilen je Text, 50 Veröffentlichungen je Administrator und Tag
  (`ANNEX_TEXT_PUBLISH`); feste Schutzgrenzen.
- Überschriften, Reihenfolge, Farben und Zeichen des Informationsblatts schreibt die Verordnung vor. Neue Fassungen
  entstehen nur aus den 14 Feldern und haben höchstens drei Seiten. Das Blatt nennt keine Angaben zum Mitglied;
  Logo und Zulassungsnummer zeigen den heutigen Stand.
- Das Ereignis `ANNEX_TEXT_PUBLISHED` nennt Art und Nummer, nie den Text.
- Der Quelltext enthält keine Texte eines Vereins; ohne veröffentlichten Text gibt es die Anlage nicht.

**Tests**: `AnnexTextValidationTest`, `AnnexMarkupTest`, `AnnexDocumentTest`, `AnnexTextsIT`, `AnnexModuleTest`,
`ProductSheetValidationTest`, `SheetDocumentTest`, `ProductSheetIT`;
außerdem `VersionAnnexesIT` (Modul `mandate`), `SepaMandateIT` (Modul `contribution`), `AuthorizationMatrixIT`,
`DatabaseRoleIT`, `UsageLimiterIT`.
