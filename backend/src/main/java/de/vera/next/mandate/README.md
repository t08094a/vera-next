# Modul `mandate`

Mandate der Vertrauenspersonen: anlegen, auflisten, öffnen, bearbeiten, kündigen, ausschließen,
archivieren, als Fehlanlage löschen, Widerspruch (US2 bis US5, US7; FR-010 bis FR-029,
FR-063 bis FR-072).

**Veröffentlicht**: `MandateKeyMaintenance` (nur Wartungswerkzeug). Fachlicher Zugang nur über
HTTP (`/api/mandates/**`).

**Nutzt** (007): `banking.IbanRules` für die Prüfung der IBAN (Fehlercodes `INVALID_CHARACTERS`,
`COUNTRY_NOT_ALLOWED`, `INVALID_LENGTH`, `INVALID_STRUCTURE`, `INVALID_CHECKSUM`) und
`banking.BankDirectory` für das Antwortfeld `bank` (Bankname, Ort, BIC; nie gespeichert).

**Daten**: `mandates` (Inhalt mit Datenschlüssel je Mandat verschlüsselt), `sequences`.

**Regeln**: Jede Abfrage filtert nach der zuständigen Vertrauensperson; fremde, gelöschte und
unbekannte Mandate verhalten sich gleich. Eingaben werden nach Positivliste geprüft. Änderung,
gezählte Nutzung und Protokolleintrag in einer Transaktion auf der aktuellen Version.
Lesezugriffe werden vor der Ausgabe protokolliert. Der wirksame Status archiviert ab dem 1.1.
nach dem Vertragsende; ein stündlicher Lauf speichert ihn (`ArchivingJob`).

**Tests**: `MandateInputValidationTest`, `TotalSumsTest`, `TerminationRulesTest`,
`CreateMandateIT`, `ReadMandatesIT`, `ForeignMandateReadIT`, `UpdateMandateIT`, `TerminationIT`,
`ArchivingJobIT`, `ErroneousDeletionIT`, `ObjectionIT`, `MandateModuleTest`,
`ForeignMandateAccessIT`, `MarkerValueLeakIT`, `MandatePerformanceTest`.

## Ergänzung Feature 004

**Veröffentlicht zusätzlich**: `MandateRetention` (`findDue`, `reduce`, `restrict`, `erase`,
`eraseResidue`), `DueMandate`, `DueRule`; nur für das Modul `retention`, ändernde Methoden
nur in dessen Transaktion mit der Rolle `veraRetention`.

**Daten zusätzlich**: `retention.reducedAt`, `retention.restrictedAt`, `erased` (Grabstein).

**Regeln zusätzlich**: Fälligkeiten werden aus den Daten berechnet, nie gespeichert
(`DueDates`). `REDUCE` entfernt die nicht pflichtigen Felder (`RetentionFields`) und
verschlüsselt den Rest mit Gleichheitsprüfung neu; die Antwort trägt `retentionReduced`.
Eingeschränkte Mandate verhalten sich für Vertrauenspersonen wie gelöschte. Nach `ERASE` bleibt
ein Grabstein, der die Nummer belegt hält.

**Tests zusätzlich**: `RetentionFieldsTest`, `MandateRetentionFindDueIT`,
`RestrictedMandateIT`; die Läufe prüft das Modul `retention`.

## Ergänzung Feature 005

**Veröffentlicht zusätzlich**: `MandateExport` (`forEach`), `ExportScope`, `ExportKind`,
`ExportedMandate`, `ExportedChange`; nur für das Modul `export`.

**Regeln zusätzlich**: `MandateExportService` liest die Mandate mit Status `ACTIVE` und
`ARCHIVED` über einen Cursor in Gruppen zu 100, entschlüsselt hier und gibt nur die Felder der
Art heraus: beim Export für die Finanzbehörde die pflichtigen (`RetentionFields`), beim
Vollexport alle vorhandenen samt Zuständigkeit. Eingeschränkte und reduzierte Mandate sind
enthalten und gekennzeichnet; Grabsteine, Fehlanlagen und widersprochene Mandate nie. Der
Verlauf kommt aus `audit.ChangeLogExport`, ebenso gefiltert, beim Zeitraum bis zum Ende des
letzten Tages.

**Tests zusätzlich**: `MandateExportIT`.

## Ergänzung Feature 010

**HTTP zusätzlich**: `/api/mandates/{id}/positions` (anlegen, ändern, entfernen) und
`…/positions/{positionId}/photo` (hochladen bis 10 MB, abrufen als Bild oder Vorschau,
entfernen); Antwort jeder Änderung ist das Mandat mit neuer Version.

**Daten zusätzlich**: `positions` im verschlüsselten Inhalt (höchstens 200);
`mandate_photos` (Bild und Vorschau, mit dem Datenschlüssel des Mandats verschlüsselt).

**Regeln zusätzlich**: Die Versicherungssummen 1 bis 4 (`InsuredSums.POSITION_SUMS`) sind immer
Σ Betrag × Anzahl ihrer Positionen, ohne Positionen 0,00 (`PositionSums`, 017, ADR 0018); jede
abweichende Eingabe, auch beim Anlegen, ist `COMPUTED_FROM_POSITIONS`. Gespeicherte Inhalte
werden beim Lesen neu berechnet (`ContentProtection.decrypt` →
`StoredContent.withSumsFromPositions()`), die Gesamtsummen folgen 001 FR-019. Nur die
Einzelwerte 5 bis 7 werden von Hand erfasst.
Fotos werden nur als JPEG/PNG angenommen, vor dem Dekodieren auf 40 MP begrenzt und ohne
Metadaten neu geschrieben (`PhotoProcessing`). Ersetzen, Entfernen, Fehlanlage, Widerspruch,
`REDUCE` und Grabstein entfernen die Fotos; Schlüsselwechsel verschlüsselt sie um.

**Tests zusätzlich**: `PositionValidationTest`, `PositionSumsTest`, `PhotoProcessingTest`,
`MandatePositionsIT`.

## Ergänzung Feature 015 und 016

**HTTP zusätzlich**: `/api/mandates/{id}/position-groups` (Räume, Ställe, Gruppen; 015),
`/api/mandates/{id}/buildings` (Gebäude anlegen, umbenennen, löschen; 016) und
`PUT /api/mandates/{id}/household-order` (Reihenfolge von Gebäuden und Räumen per Drag & Drop;
016); Antwort jeder Änderung ist das Mandat mit neuer Version. Dienste `MandatePositionGroups`,
`MandateBuildings`, `MandateHouseholdOrder`, alle über `MandateService.changeContent`.

**Daten zusätzlich**: `groups` und `buildings` im verschlüsselten Inhalt. Unter
„4. Häusliches Inventar“ hat jedes Mandat mindestens ein Gebäude, jedes Gebäude die zwei
Standardgruppen „Sonstiges häusliches Inventar“ und „Nicht Hauseigent. o. häusliches Inventar“
(`GroupKind.HOUSEHOLD_MISC`, `HOUSEHOLD_NON_OWNER`), jeder Raum ein Gebäude und jede Position eine
Gruppe. Die Reihenfolge von Gebäuden und Räumen ist die Reihenfolge der Listen.

**Regeln zusätzlich**: Inhalt vor 016 wird nicht migriert; `HouseholdStructure` ergänzt beim
Lesen das erste Gebäude „Wohnhaus“ (feste ID), die Standardgruppen (ID aus Gebäude-ID und Art
abgeleitet), das Gebäude der Räume und die Gruppe der Positionen (ADR 0017). Standardgruppen
lassen sich weder anlegen noch ändern noch löschen; das letzte Gebäude bleibt; Räume dürfen gleich
heißen (die Oberfläche zeigt den Namenskonflikt), nur nicht wie eine Standardgruppe ihres Gebäudes. Höchstens 50 Gruppen ohne Standardgruppen und 20 Gebäude.

**Tests zusätzlich**: `MandateContentNormalizationTest`, `BuildingTest`, `BuildingValidatorTest`,
`PositionGroupTest`, `PositionGroupValidatorTest`, `MandatePositionGroupsIT`,
`MandateBuildingsIT`, `MandateHouseholdOrderIT`.

## Ergänzung Feature 019

Einzelstücke über der Wertgrenze im Toten Inventar (specs/019-einzelstuecke-abschreibung, ADR
0019): `Position.singleItem` (`SingleItemDetails`) mit Bedingungen, „Erste Abschreibung zum“ und
Zusatzangaben; `MandateContent.commercialOperation` („gewerblich“). `PositionValidator` prüft
sie mit der heute gültigen Wertgrenze aus `organisation.SingleItemRules`. `DepreciationPlan`
rechnet den Plan eines Einzelstücks, `MandateDepreciation` die Pläne eines Mandats und die Werte
von 2c und Vorsorge zum heutigen Tag; `MandateResponse.depreciation` trägt sie. Nichts davon wird
gespeichert, Summen, Gesamtsumme und Änderungsprotokoll bleiben unberührt. Die neuen Felder sind
aufbewahrungspflichtig (`RetentionFields`) und stehen im Export.

**Tests**: `DepreciationPlanTest`, `SingleItemDetailsTest`, `SingleItemValidationTest`,
`MandateSingleItemIT`, `RetentionFieldsTest`, `StoredContentTest`, `MandateExportIT`.

## Ergänzung Feature 020

Versionen des Versicherungsscheins (specs/020-versionierung-versicherungsschein, ADR 0020):
`MandateDocument.openVersion` kennzeichnet die offene Version; der Mandatsinhalt ist dann der
Entwurf. `MandateVersions` öffnet, schließt ab, verwirft und setzt zurück, alles über
`MandateService.versionStep` mit derselben Besitz-, Status- und Versionsprüfung wie jede Änderung.
Abgeschlossene Versionen (`MandateVersion`) liegen verschlüsselt in `mandate_versions`
(`MandateVersionStore`), gebunden an Mandat und Nummer; die Anwendung ändert sie nie.
`VersionChanges` vergleicht netto, `VersionHistory` leitet die Historie ab, `VersionReset` setzt
ein Element zurück. `MandateVersions.effective` liefert den am Stichtag wirksamen Stand für
Beitragseinzug und Export. `VersionBootstrap` gibt Bestandsmandaten eine Version 1. Kürzung und
Löschung (004) erfassen die Versionen mit.

**Tests**: `VersionChangesTest`, `VersionResetTest`, `VersionHistoryTest`,
`MandateVersionStoreIT`, `MandateVersionsIT`, `VersionBootstrapIT`, `DatabaseRoleIT`,
`ContributionIT`, `MandateExportIT`, `ReduceIT`, `EraseIT`, `MarkerValueLeakIT`.

## Ergänzung Feature 021

Versicherungsschein als PDF (specs/021-versicherungsschein-dokument, ADR 0021): Beim Abschluss
erzeugt `VersionDocuments` mit `document.InsuranceDocument` (OpenPDF) das Dokument aus Schnappschuss,
Briefkopf (`organisation.Letterhead`), Benutzerkennung (`identity.AccountDirectory`), Bank
(`banking.BankDirectory`) und Grenze für Schlepper (`organisation.VersionRules`) und speichert es
verschlüsselt in `mandate_version_documents` (`MandateVersionDocumentStore`). `MandateVersions.document`
liefert es nach Prüfsummenvergleich aus. `DisplayOrder` hält die Reihenfolge von Positionen und
Gruppen für Mandatsseite und Dokument. Löschung, Schlüsselpflege und Startschritt erfassen die
Dokumente.

**Tests**: `DocumentFiguresTest`, `InsuranceDocumentTest`, `VersionDocumentIT`,
`VersionDocumentFailureIT`, `VersionBootstrapIT`, `MaintenanceIT`, `EraseIT`, `ReduceIT`.

## Ergänzung Feature 022

Logo im Versicherungsschein (specs/022-organisation-logo, ADR 0022): `VersionDocuments` liest beim
Abschluss das gespeicherte Logo über `organisation.OrganisationLogo` und gibt es mit
`DocumentInput.logo` an `InsuranceDocument`; `document.LogoDrawing` zeichnet ein PNG als Bild, ein
SVG mit JSVG (`DENY_EXTERNAL`) als Form, links im Kopf in höchstens 40 × 25 mm, die Zeilen des
Kopfes daneben 1,2-fach. Kann das Logo nicht gezeichnet werden (`LogoNotDrawableException`),
entsteht das Dokument ohne Logo (`certificate_logo_skipped`). `CertificateLayoutService.sample`
nimmt das Logo für Probedokument und Passungsprüfung der Organisation.

**Tests**: `InsuranceDocumentTest` (Logo), `VersionDocumentIT.certificateLogo`.

## Ergänzung Feature 023

**Nutzt zusätzlich**: `trustedperson.TrustedPersonContact`. `MandateService.create` und
`VersionDocuments.create` lehnen nach dem Briefkopf mit `TRUSTED_PERSON_INCOMPLETE` ab, solange
Name oder Telefon der Vertrauensperson fehlen oder nicht lesbar sind. `DocumentInput.trustedPerson`
ist eine `TrustedPersonLine` (statt der Benutzerkennung); `InsuranceDocument` zeigt Name und Telefon
und darunter eine Zeile mit den gefüllten Angaben E-Mail und Mobil. Der Feldblock von Seite 1 ist
dafür enger gesetzt (Zeilenabstand 1,15, Innenabstand 2 Punkt). `VersionBootstrap` erzeugt fehlende
Dokumente erst mit vollständigen Angaben und erneut nach `TrustedPersonDetailsCompleted`.

**Tests zusätzlich**: `InsuranceDocumentTest` (Zeile der Vertrauensperson, längste Eingaben),
`VersionDocumentIT.trustedPersonOnCertificate`, `.trustedPersonIncomplete`,
`VersionBootstrapIT.waitsForTrustedPersonDetails`.

## Ergänzung Feature 024

**Übernahme aus dem Altsystem** im Paket `internal.legacy` (ADR 0024): `LegacyPackageReader`
(ZIP oder einzelne Datei, Grenzen, nur im Speicher), `LegacyFileDecryptor` (Verfahren des
Altsystems), `SqliteReader` (nur lesend, mit Grenzen gegen manipulierte Dateien),
`LegacyArticleMapping` mit der Tabelle `resources/mandate/legacy-articles.csv`, `LegacyMandateMapper`
(Stammdaten und Positionen durch die Validatoren des Anlegens) und `LegacyImportService` (Vorschau
und Übernahme, je Datei eine Transaktion). `MandateImports` legt Mandate mit offener Version 1 und
Protokoll `IMPORTED` an, ersetzt eigene Mandate ohne abgeschlossene Version (`UPDATED`) und hebt
den Nummernzähler (`MandateNumberAllocator.reserveThrough`). Positionen tragen `importReview`, bis
sie gespeichert werden. Endpunkte `GET /api/legacy-import/status`, `POST /api/legacy-import/preview`,
`POST /api/legacy-import` (Multipart, `LegacyImportController`, `LegacyImportAdvice`).

**Nutzt zusätzlich**: `organisation.LegacyImportSetting`, `organisation.MandateLimits` (Höchstzahl
der Positionen statt der früheren Konstante 200, erste Nummer neuer Mandate im
`MandateNumberAllocator`); Nutzungsgrenze `LEGACY_IMPORT`;
Ereignisse `LEGACY_IMPORT_PERFORMED`, `LEGACY_IMPORT_REJECTED`; Konfiguration
`vera.legacy-import.key`.

**Tests zusätzlich**: `LegacyFileDecryptorTest`, `SqliteReaderTest`, `LegacyPackageReaderTest`,
`LegacyArticleMappingTest`, `LegacyMandateMapperTest`, `LegacyImportIT`, `LegacyImportLoadIT`
(künstliche Dateien aus `src/test/resources/legacy/generate.py`). Lokal:
`LegacyBackupCheck` (Profil `localDev`, nur Zahlen).

## Ergänzung Feature 025

**Entwürfe der Mandatsformulare** im Paket `internal.draft` (ADR 0025): Sammlung `mandate_drafts`
(`DraftStore`, Indizes in `MandateIndexes`), ein Entwurf je Konto und Formularziel (`DraftTarget`),
Positivliste `resources/mandate/draft-fields.json` (`DraftForm`, vom Frontend mitgeprüft), eigener
Datenschlüssel je Entwurf (`DraftProtection`), `DraftService` mit abgeleiteten Zuständen
(`MANDATE_ARCHIVED`, `OBJECT_DELETED`) und Bindung nach dem Speichern eines neuen Objekts.
`DraftMandates` (in `internal`) liefert die Fakten eines eigenen Mandats. Endpunkte unter
`/api/drafts` (`DraftController`, `DraftAdvice`: abgewiesene Sicherungen mit höchstens einem
`INPUT_REJECTED` je Formular und Stunde, `DraftRejectionGate`). Entwürfe werden in der Transaktion
gelöscht, die das Mandat reduziert, einschränkt, löscht oder als Fehlanlage oder nach Widerspruch
entfernt (`MandateRetentionService`, `MandateService`); `KeyMaintenance` verschlüsselt sie über
`DraftKeyMaintenance` neu. Nutzungsgrenze `DRAFT_SAVE`, Ereignis `DRAFT_NOT_ACCESSIBLE`. Tests:
`DraftFormTest`, `DraftTargetTest`, `DraftProtectionTest`, `DraftServiceIT`, `DraftAccessIT`,
`DraftRetentionIT`, `DraftKeyMaintenanceIT`, `DraftLoadIT`.

## Ergänzung Feature 026

**Suche nach Versicherungspositionen** im Paket `internal.search` (ADR 0026), ohne eigene Daten:
`SearchMandates` (in `internal`) liest und entschlüsselt eigene Mandate gruppenweise mit den nötigen
Versionen und ist die einzige Klasse der Suche mit Zugriff auf Datenbank und Schlüssel. `SearchText`
normalisiert, `PositionMatcher` vergleicht und nennt Fundstellen (nie den Text der internen
Bemerkung), `TypeLabels` liest die Bezeichnungen aus `resources/mandate/type-labels.json` (vom Frontend
mitgeprüft), `HitState` kennzeichnet Abweichungen vom heute gültigen Stand, `PositionSearch` steuert
Ablauf, Zeitgrenze und Protokoll. Endpunkt `POST /api/mandates/position-search`
(`PositionSearchController`); `PositionSearchCounter` zählt jede Anfrage vor dem Lesen des Rumpfs.
Nutzungsgrenze `POSITION_SEARCH`, Ereignis `POSITION_SEARCHED`. Tests:
`SearchTextTest`, `PositionMatcherTest`, `TypeLabelsTest`, `SearchRequestTest`, `HitStateTest`,
`PositionSearchTest`, `SearchMandatesIT`, `PositionSearchIT`, `PositionSearchAccessIT`,
`PositionSearchPerformanceTest`.

Der Filter der Positionsliste (Feature 029) vergleicht nach denselben Regeln im Browser
(`frontend/src/features/search/positionMatch.ts`). Eine neue durchsuchte Angabe gehört deshalb in
`PositionMatcher`, in `positionMatch.ts` und in `src/test/resources/mandate/search-cases.json`; die Datei
prüfen `SearchCasesTest` und das Frontend.

## Ergänzung Feature 027

**Laufende Mandate an einem Tag** für das Modul `contribution`: `ContributionMandates.forEachRunning`
liefert je Mandat die Gesamtsumme am Bezugstag und am Stichtag aus den verschlüsselten Schnappschüssen
(`ApplyingVersion`, `MandateVersions.collectionStates`), auch für inzwischen archivierte Mandate, nie
für eingeschränkte, reduzierte oder gelöschte.

**Widerruf der Einzugsermächtigung**: `POST /api/mandates/{id}/direct-debit/revocation` ist auch an einem
archivierten Mandat möglich (FR-024, `DirectDebitRevocationIT`); die zweite Ausnahme sind nachgereichte
Schreiben (030).

**HTTP zusätzlich**: `GET /api/mandates/{id}/versions/open/contribution-floors` liefert je
Wirtschaftsjahr, in das „gültig ab“ der offenen Version fallen kann, den Stichtag für
Reduzierungen und die Gesamtsumme an diesem Tag (`ContributionFloors`). Der Abschlussdialog weist
damit auf Reduzierungen hin, die den Beitrag des Jahres nicht mehr senken. Weder Prämiensatz noch
Beitrag; der Abruf wird wie das Lesen des Mandats protokolliert.

**Schnittstelle zusätzlich**: `ContributionCutoffs` liefert die Stichtage; das Modul
`contribution` implementiert sie. Ohne Implementierung (Modultests) gibt es keine Stichtage.

**Tests zusätzlich**: `ContributionFloorsIT` (im Modul `contribution`).

## Ergänzung Feature 028

**Mandatsliste filtern und sortieren** im Paket `internal.list` (ADR 0028), ohne eigene Daten:
`ListedMandates` (in `internal`) liest und entschlüsselt die eigenen Mandate einer Stufe (`ListedStatus`)
gruppenweise, behält je Mandat nur einen `ListEntry` und zählt nicht lesbare. `ListRequest` prüft die
Eingabe, `ListFilter` vergleicht mit `SearchText`, `ListOrder` sortiert mit dem deutschen `Collator`,
`ListPage` blättert, `MandateList` steuert Ablauf und Protokoll. Endpunkt `POST /api/mandates/list`
(`MandateListController`); `MandateListCounter` zählt jede Anfrage vor dem Lesen des Rumpfs.
Nutzungsgrenze `MANDATE_LIST`, Ereignis `MANDATE_LIST_READ`. Tests: `ListRequestTest`, `ListFilterTest`,
`ListOrderTest`, `ListedMandatesIT`, `MandateListIT`, `MandateListAccessIT`,
`MandateListPerformanceTest`.

**Name des Versicherungsnehmers**: Firma, Vorname und Nachname sind eigene Felder; angezeigt wird überall
`Policyholder.displayName()`.

## Ergänzung Feature 030

**Verlauf der Kündigungen**: `Termination` trägt eine Nummer; `TerminationHistory` verschiebt eine
zurückgenommene oder durch Ausschluss ersetzte Kündigung nach `pastTerminations` und macht
„irrtümlich erfasst“ rückgängig. `MandateTerminations` prüft Termin und Zustand und schreibt Mandat
und Protokoll in einer Transaktion.

**Schreiben**: `MandateLetters` prüft eine Datei, legt sie verschlüsselt in `mandate_letters` ab
(`MandateLetterStore`) und setzt den Verweis `LetterReference` am Mandat, alles in einer Transaktion.
`PdfLetterCheck` und `BoundedPdfParser` prüfen PDFs, `PhotoProcessing.letter` schreibt Bilder neu.
`LetterRules` entscheidet, was an archivierten Mandaten möglich ist. Fehlanlage, Widerspruch und
Löschlauf entfernen alle Schreiben, der Schlüsselwechsel verschlüsselt sie neu. Ausgeliefert wird ein
Schreiben nur als Download; die Oberfläche zeigt es zusätzlich als Bild der Seiten an (032, ADR 0031).

**HTTP zusätzlich**: `GET`, `PUT` und `DELETE` auf
`/api/mandates/{id}/terminations/{number}/letters/{kind}` sowie `POST …/termination/error` und
`…/termination/revocation/error`; die Rücknahme verlangt `receivedOn`.

**Tests zusätzlich**: `MandateLettersIT`, `MandateLetterStoreIT`, `LetterKeyMaintenanceIT`,
`LetterRetentionIT` (Modul `retention`), `PdfLetterCheckTest`, `TerminationHistoryTest`,
`LetterPerformanceTest`.

## Ergänzung Feature 033

**Anlage ohne Versicherungssummen**: `MandateInputValidator.validateNew` lässt `insuredSums` fehlen und
setzt dann alle neun Summen auf 0,00; `validate` (Ändern, Übernahme) verlangt sie weiter.

**Aushändigung der Unterlagen**: `documentsHandedOverOn` gehört nicht mehr zu `MandateInput`. Nur
`MandateVersions.close` setzt es, bei Version 1, gemeinsam mit dem Abschluss und nach
`organisation.HandoverRules` (höchstens N Kalendertage vor dem Abschluss, Europe/Berlin). Ab Version 2
und bei übernommenen Mandaten ist ein Datum `NOT_ALLOWED`. `OpenVersion.takenOver` kennzeichnet Version 1
eines Mandats aus dem Altsystem; nur `MandateImports` setzt es (FR-013). `TakenOverBootstrap` holt es beim Start
für Mandate nach, die vor 033 übernommen wurden (Eintrag `IMPORTED` über `audit.ChangeLogExport.subjectsWith`).

**Tests zusätzlich**: `MandateHandoverIT`, `LegacyImportIT` (Abschluss ohne Aushändigung), `TakenOverBootstrapIT`.

## Ergänzung Feature 036

Ausgabe nach Profil (specs/036-druck-pdf-profile, ADR 0033): `VersionOutputController`
(`GET /api/mandates/{id}/versions/{nummer}/output`) fragt zuerst `trustedperson.OutputProfiles` nach dem
Profil der angemeldeten Person (sonst 409 `PROFILE_NOT_AVAILABLE`, ohne Lesezugriff) und liest dann das
gespeicherte PDF über `MandateVersions.document` mit denselben Rechten, Grenzen und Lesezugriffen.
`document.OutputSequence` berechnet die Seitenfolge mit Leerseiten, `document.OutputComposer` kopiert die
Seiten mit OpenPDF. Entspricht die Folge dem Original, geht die gespeicherte Datei unverändert hinaus.
Nichts davon wird gespeichert. `InsuranceDocument.CERTIFICATE_PAGES` trennt Versicherungsschein und Inhalt.

**Tests**: `OutputSequenceTest`, `OutputComposerTest`, `VersionOutputIT`, `ForeignMandateAccessIT`,
`AuthorizationMatrixIT`.

## Ergänzung Feature 041

Anlagen zum Antrag (specs/041-anlagen-antrag, ADR 0036): `VersionOutputs` stellt gespeichertes PDF und Anlagen
nach Profil oder einzeln zusammen (`GET …/versions/{nummer}/output/{dokument}`) und ersetzt dafür den Weg über
`MandateVersions.document` aus 036. Es liest das Mandat genau einmal: Recht, Zählung und Lesezugriff gelten für die
ganze Ausgabe. `OutputAnnexes` übergibt `annex.Annexes` die Angaben, für das SEPA-Lastschriftmandat vom heutigen
Stand und nur mit Einzugsermächtigung (sonst entfällt es, allein verlangt 409 `NO_DIRECT_DEBIT`), für alle anderen
Anlagen aus dem Stand der Version. `document.OutputComposer` kopiert Seiten aus mehreren Dateien; besteht die
Ausgabe aus genau einer Datei, geht diese unverändert hinaus.

**Tests**: `VersionAnnexesIT`, `OutputSequenceTest`, `OutputComposerTest`, `SepaMandateIT` (Modul `contribution`).

## Ergänzung Feature 037

**Vorlagen für Positionen**: `Position.templateId` nennt die Vorlage, aus der eine Position stammt. Beim
Anlegen muss es sie geben (`UNKNOWN`), auch zurückgezogen; beim Ändern bleibt die gespeicherte Herkunft
(`NOT_ALLOWED` bei einer anderen). Sie ist nicht aufbewahrungspflichtig (`RetentionFields`), zählt beim
Vergleich von Versionen nicht (`VersionChanges`) und steht nur im Vollexport, mit dem heutigen Titel.
Die Übernahme aus dem Altsystem setzt sie anhand der Artikelnummer (`LegacyMandateMapper`, eine Abfrage je
Datei); ohne passende Vorlage bleibt sie leer. Ein Entwurf merkt sich die gewählte Vorlage
(`draft-fields.json`).

**Schnittstellen zusätzlich**, beide für das Modul `catalog`: `TemplateRules` prüft Vorlagen mit denselben
Regeln wie Positionen und liefert die 378 Vorlagen des Altsystems (`PositionTemplateRules`,
`LegacyArticleMapping`). Den Port `PositionTemplates` implementiert `catalog`; ohne Implementierung
(Modultests) gibt es keine Vorlagen.

**Tests zusätzlich**: `PositionTemplateRulesTest`, `PositionTemplateIT`,
`LegacyMandateMapperTest.positionsNameTheirTemplate`, `LegacyImportIT.positionsNameTheirTemplate`.

## Ergänzung Feature 039

**Berichtigung der Aushändigung** (specs/039-aushaendigung-berichtigen): `HandoverController`
(`GET` und `POST /api/mandates/{id}/handover/correction`) und `HandoverCorrections` ändern ein gespeichertes
`documentsHandedOverOn` mit Begründung. Die Regel für das Datum steht nur in `HandoverDates` und gilt für Abschluss und
Berichtigung; bei der Berichtigung zählt der Tag, an dem Version 1 abgeschlossen wurde. Ohne gespeichertes Datum oder
ohne abgeschlossene Version 1 antwortet der Server mit `HANDOVER_NOT_CORRECTABLE`.

`MandateService.correctHandover` erlaubt das auch bei gekündigten und archivierten Mandaten, zählt es als Änderung des
Tages und speichert Datum und Eintrag `HANDOVER_CORRECTED` in einer Transaktion.
`MandateRepository.storeCorrectedHandover` setzt nur Datum, Version und Zeitpunkt und nichts mehr, sobald der Löschlauf das
Mandat gekennzeichnet hat. Die Begründung (`documentsHandoverReason`) steht nur im Änderungsprotokoll und ist wie das Datum
nicht aufbewahrungspflichtig (`RetentionFields`). Die Dauer der Widerspruchsfrist steht nur in `MandateDeadlines`.

**Tests zusätzlich**: `HandoverDatesTest`, `HandoverCorrectionIT`, `ReduceIT.reducesCorrection`,
`MandateExportIT.correctionInFullHistoryOnly`, `MarkerValueLeakIT.correctionMarkersNowhere`.

## Ergänzung Feature 040

**Erinnerung an die Überprüfung der Versicherungssummen** (specs/040-erinnerung-ueberpruefung, ADR 0035):
`SumReviewController` mit `GET /api/mandates/reviews`, `GET /api/mandates/reviews/count` und `GET` und
`POST /api/mandates/{id}/review`. Die Fälligkeit wird bei jedem Abruf berechnet, nie gespeichert.

- `ReviewCandidates` ist wie `ListedMandates` die einzige Klasse der Überprüfung mit Datenbank und Schlüssel.
- `internal.review`: `DueCheck` (beide Gründe), `PriceChange` und `HarvestDeviation` (Erntewert), `SumReviews` (Dienst, nur in
  der Webanwendung).
- Der Inhalt der letzten abgeschlossenen Version wird nur entschlüsselt, wenn die Preise die Schwelle überhaupt erreichen.
  Die Liste entschlüsselt außerdem die Namen der fälligen Mandate, die Zahl nicht.
- Beginn der Frist ist der spätere Tag aus dem Abschluss der letzten Version und `sumsReviewedOn`; nach
  einer Überprüfung ohne Änderung gilt die eigene, kürzere Frist der Einstellung (`yearsAfterReview`).

`MandateService` speichert `sumsReviewedOn` und den Eintrag `SUMS_REVIEWED` in einer Transaktion. Der Vermerk (`sumsReviewNote`)
steht nur im Änderungsprotokoll. Beide sind nicht aufbewahrungspflichtig (`RetentionFields`). Jeder Konstruktor von
`MandateDocument` verlangt den Tag, damit ihn keine Kopie verliert.

**Tests zusätzlich**: `DueCheckTest`, `HarvestDeviationTest`, `DueReviewPageTest`, `MandateDocumentTest`, `SumReviewIT`,
`ReduceIT.reducesReview`, `MandateExportIT.reviewInFullHistoryOnly`, `MarkerValueLeakIT.reviewMarkersNowhere`; Leistung:
`SumReviewPerformanceTest`.

## Ergänzung Feature 042

**Wechsel des Versicherungsnehmers** (specs/042-versicherungsnehmer-wechsel, ADR 0037): `PolicyholderChangeController`
(`PUT /api/mandates/{id}/policyholder-change`, `POST …/policyholder-change/withdrawal`) und `PolicyholderChangeService`
erfassen, ersetzen und entfernen den Wechsel der offenen Version. Er liegt als `PolicyholderChange` mit den letzten Angaben des
bisherigen Versicherungsnehmers (`Holder`) in `MandateContent.policyholderChanges`, verschlüsselt.

- **Früherer Stand**: Name, Anschrift, Kontakt und Konto des aktuellen Inhalts gelten nur für den heutigen Versicherungsnehmer. Wer
  daraus eine frühere Version zusammensetzt, ruft zuerst `MandateContent.asOfVersion` auf. So nennt auch das
  SEPA-Lastschriftmandat (`OutputAnnexes`) das Konto des Versicherungsnehmers der gewählten Version.
- **Zahler**: Wer ein Wirtschaftsjahr zahlt, entscheidet nur `PolicyholderChanges.payer`. `ContributionMandates.forEachRunning`
  bekommt dafür eine `CollectionPeriod`; `RunningMandate` enthält Angaben genau einer Person und ihr Unterschriftsdatum. Die
  Mandatsreferenz bleibt die Mandatsnummer.
- **Kündigung des Erwerbers**: `Termination.Kind.ACQUIRER_IMMEDIATE` und `ACQUIRER_YEAR_END`; Frist und Sperren in
  `AcquirerTerminations`, Dauer aus `organisation.AcquirerTerminationRules`. `DEATH` gibt es nicht mehr, gespeicherte Werte werden
  als `ORDINARY` gelesen. `Termination.changeVersion` nennt den Wechsel, auf dem sie beruht; nur für ihn lebt sie nach einer
  Rücknahme wieder auf. Solange sie gilt, gibt es keinen Ausschluss wegen Nichtzahlung.
- **Widerruf der Einzugsermächtigung**: mit `versionNumber` die des bisherigen Versicherungsnehmers dieses Wechsels, jederzeit.
- **Name schon geändert**: Trägt die offene Version einen anderen Namen als die letzte abgeschlossene, gibt es 409
  `POLICYHOLDER_EDITED`; sonst gälte der Nachfolger als bisheriger.
- **Aushändigung**: Der Abschluss einer Version mit Wechsel verlangt `documentsHandedOverOn`; `HandoverCorrections` berichtigt es
  mit `versionNumber`.

**Tests zusätzlich**: `PolicyholderChangeIT`, `PolicyholderChangesTest`, `AcquirerTerminationIT`, `TerminationTest`,
`HandoverCorrectionIT.handoverOfPolicyholderChange`, `ReduceIT`, `MarkerValueLeakIT.policyholderChangeMarkersNowhere`.

## Ergänzung Feature 044

**Unterschriebene Dokumente** (specs/044-unterschriebene-dokumente, ADR 0039): `SignedDocuments` listet, speichert, liest und entfernt sie,
`SignedDocumentStore` legt je Datei einen verschlüsselten Eintrag in `signed_documents` an. `SignedDocumentKind` nennt die fünf Arten und
ob eine Art bei der Kürzung entfällt, `SignedDocumentRules` prüft Bezeichnung und Version und entscheidet über das Entfernen.

- **Das Mandat bleibt unverändert.** Jede Änderung erhöht in ihrer Transaktion nur `signedDocumentsRevision`
  (`MandateRepository.claimForDocuments`). Wer Mandate löscht, kürzt oder neu verschlüsselt, schreibt ohnehin am selben Dokument und stößt
  so mit ihr zusammen. Wer etwas Neues mit den Dokumenten tut, muss das Mandat ebenso beanspruchen.
- **Dateiprüfung**: `UploadedFileCheck` prüft Schreiben und Dokumente nach denselben Regeln, höchstens zwei zugleich.
- **Ende**: Fehlanlage und Widerspruch (`MandateService`) sowie die Löschung (`MandateRetentionService`) entfernen alle, die Kürzung nur die
  Arten ohne Aufbewahrungspflicht; `KeyMaintenance` verschlüsselt alle neu. Der Export (005) kennt sie nicht.
- **Archiviertes Mandat**: Nachreichen wie bei Schreiben nach `LetterRules.addable`, die dritte Ausnahme neben Widerruf (027) und
  Aushändigung (039).

**Schnittstelle zusätzlich**: `SignedCertificates` gibt unterschriebene Versicherungsscheine einer Version heraus, für #78. Sie prüft keine
Person und schreibt kein Protokoll; beides muss der Aufrufer vorher tun. Bis #78 ruft sie niemand auf.

**HTTP zusätzlich**: `GET` und `POST /api/mandates/{id}/documents` sowie `GET` und `DELETE …/documents/{documentId}`
(`SignedDocumentController`). Nutzungsgrenze `SIGNED_DOCUMENT_CHANGE`.

**Tests zusätzlich**: `SignedDocumentsIT`, `SignedDocumentStoreIT`, `SignedDocumentRulesTest`, `UploadedFileCheckTest`,
`SignedDocumentKeyMaintenanceIT`, `SignedDocumentRetentionIT` (Modul `retention`), `SignedDocumentPerformanceTest`.

## Ergänzung Feature 045

**Gekündigtes Mandat auf 0,00 € setzen** (specs/045-mandat-auf-null-setzen, ADR 0040): `ZeroVersionController`
(`GET` und `POST /api/mandates/{id}/zero-version`) und `ZeroVersions` schließen in einem Schritt eine Version ohne Positionen und mit neun
Summen 0,00 € ab. Ihre Nummer steht als `zeroVersion` an der Kündigung; ein Ausschluss wegen Nichtzahlung übernimmt sie.

- **Geltende Versionen**: `MandateVersionStore` nimmt für `latest`, `heads` und `lastClosings` das Mandat und lässt aufgehobene weg
  (`MandateDocument.liftedVersions`). Wer Versionen für einen Stichtag liest, nutzt nur diese Wege. Die nächste Nummer zählt auch aufgehobene.
- **Aufheben**: `MandateTerminations` hebt die Version bei Rücknahme und „irrtümlich erfasst“ in derselben Transaktion auf und setzt den
  Versicherungsschein der vorigen Version in den aktuellen Inhalt ein; Stammdaten bleiben. „Rücknahme irrtümlich erfasst“ lässt sie wieder
  gelten, wenn es seither keine Version gibt.
- **Sperren**: Solange das Mandat auf 0,00 € gesetzt ist, ergeben eine neue Version und ein Wechsel des Versicherungsnehmers 409 `ZEROED`.
- **Beitrag**: `ContributionMandatesService` gibt das Mandat nicht weiter, wenn am Bezugstag die 0-€-Version gilt und die Summe am Stichtag
  0,00 € ist oder fehlt. `contribution` weiß davon nichts.
- **Fotos**: `OrphanPhotoCleanup` zählt die Fotos der vorigen Version als verwendet.
- **Dokument**: Seite 1 nennt, ab wann kein Versicherungsschutz mehr besteht (`DocumentInput.endsCover`), bei jeder Reduzierung auf 0,00 €.

**Tests zusätzlich**: `ZeroVersionIT`, `ZeroVersionRevocationIT`, `MandateVersionStoreIT.liftedVersions`, `InsuranceDocumentTest.endOfCover`,
`ForeignMandateAccessIT`, `AuthorizationMatrixIT`, `MarkerValueLeakIT.zeroVersionMarkersNowhere`.

## Ergänzung Feature 046

**Meldungen an die Geschäftsstelle** (specs/046-geschaeftsstelle-meldungen, ADR 0041). Dieses Modul kennt `office` nicht.

**Veröffentlicht zusätzlich**, nur für `office`:

- Ereignisse `VersionClosed`, `TerminationChanged`, `MandateRemoved` und `QueryAnswered`, immer in der Transaktion der Änderung;
  `MandateService` veröffentlicht die ersten drei. Der Startlauf der Versionen (`VersionBootstrap`) meldet nichts. Eine Kündigung wird
  nur gemeldet, wenn sich Art, Eingang oder Ende ändern und schon eine Version abgeschlossen ist.
- `ReportedMandates` mit `ReportedVersion`, `ReportedHead` und `ReportedCertificate`: feste Felder ohne Positionen, Bemerkungen und
  Fotos und nur die Seite „Versicherungsschein“. Eine aufgehobene Version (045) nennt `liftedAt` und zählt nicht als Vorgängerin.
  Eingeschränkte und gelöschte Mandate sind `UNAVAILABLE`. Zugriff und Lesezugriff
  prüft und protokolliert `office`.
- `OfficeQueries` und `OfficeQuery`: Rückfragen stellen, schließen und lesen, ändernd nur in der Transaktion von `office`.

**HTTP zusätzlich** (`MandateQueryController`, `MandateQueries`): `GET /api/mandates/queries`, `GET /api/mandates/{id}/queries` und
`POST /api/mandates/{id}/queries/{rückfrage}/answer`, nur für die zuständige Vertrauensperson, auch bei archivierten Mandaten.

**Daten zusätzlich**: `mandate_queries` (`MandateQueryStore`), Texte mit dem Datenschlüssel des Mandats verschlüsselt und an die
Kennung gebunden. Kürzung, Löschung, Fehlanlage und Widerspruch entfernen sie; `KeyMaintenance` verschlüsselt sie neu. `queryAskedAt`
am Mandat ändert dessen Version nicht: Es lässt eine Rückfrage mit einer gleichzeitigen Löschung, Kürzung oder Neuverschlüsselung
kollidieren, damit kein Text zurückbleibt.

**Tests zusätzlich** (im Modul `office`, weil sie eine Meldung brauchen): `OfficeQueriesIT`, `QueryKeyMaintenanceIT`,
`OfficeCertificateIT`, `OfficeRemovalIT`; außerdem `ReduceIT.removesQueries`, `MarkerValueLeakIT.officeMarkersNowhere`.

## Ergänzung Feature 047

**Prüfcode als QR-Code** (specs/047-pruefcode-qr, ADR 0042). `CheckCodes` signiert die Eckdaten einer Version mit `VERA_CHECK_CODE_KEY` und
bildet den Link für den QR-Code. `VersionDocuments` gibt ihn an `document.InsuranceDocument` weiter; `document.CheckCodeDrawing` zeichnet ihn
als Vektoren auf jede Seite, auch auf das Inhaltsverzeichnis, nicht auf leere Seiten für den doppelseitigen Druck. Ältere gespeicherte
Dokumente bleiben ohne QR-Code. Das Probedokument der Organisation trägt einen, der nirgends gilt.

**Veröffentlicht zusätzlich**, nur für `office`: `CertificateChecks` mit `CheckedCertificate`. `CertificateCheckService` berechnet die Signatur aus
der gespeicherten Version neu; gespeichert wird nichts. Die Schnittstelle prüft keine Person: Rolle, Grenzen und Protokoll sind Sache des
Aufrufers. Unbekannte, gelöschte und eingeschränkte Mandate liefern dasselbe leere Ergebnis wie ein falscher Code; ist die Version nicht
lesbar, folgt `CHECK_NOT_POSSIBLE`.

**Regel**: Der Schlüssel steht in keinem Log und keiner Fehlermeldung. Wer signierte Felder ändert, braucht eine neue Fassung des Zwecks in
`CheckCodes`, sonst gelten gedruckte Codes nicht mehr.

**Tests zusätzlich**: `CheckCodesTest`, `InsuranceDocumentTest`, `VersionDocumentIT.checkCodeOfVersion`, `VersionOutputIT.checkCodeInOutput`; im
Modul `office` `CertificateCheckIT`.

## Ergänzung Feature 048

**„Sonstige“ Positionen** (specs/048-sonstige-positionen, ADR 0043). Dieses Modul kennt `catalog` nicht.

**Veröffentlicht zusätzlich**, nur für `catalog`:

- Ereignis `PositionProposed`, synchron in der Transaktion, die die Position speichert. Lehnt der Zuhörer ab, wird auch die Position
  nicht gespeichert. Es enthält nur, was eine Vorlage hat; `MandatePositions` prüft es vorher mit `TemplateRules`.
- `FreePositions`: Positionen ohne eigene Vorlage aus allen laufenden Mandaten mit festen Feldern (`Found`), ob es eine Position noch gibt und
  welche Mandate noch Positionen haben. Rolle und Protokoll prüft und schreibt `catalog`; die Kennungen gibt es nie aus.
- `PositionTemplateState` und eine Methode am Port `PositionTemplates`: Vorlage einer Position aus Herkunft oder Zuordnung und ob ein
  Vorschlag offen ist.

**HTTP zusätzlich**: Feld `proposeTemplate` beim Speichern einer Position (nur ohne Vorlage) und
`GET /api/mandates/{id}/positions/{position}/template`, nur für die zuständige Vertrauensperson.

`Position.templateId` bleibt die Herkunft; eine Zuordnung steht nur in `catalog`. Der Vollexport nennt die zugeordnete Vorlage, der Export
an die Finanzbehörde nicht.

**Tests zusätzlich**: `FreePositionsIT`, `PositionTemplateIT`; im Modul `catalog`: `PositionProposalsIT`, `OtherPositionsIT`.

## Ergänzung Feature 049

**Mandate übergeben** (specs/049-mandate-uebergeben, ADR 0044). `ownerId` ändert nur die Annahme einer Übergabe; kein anderes Modul kann das.

**Veröffentlicht zusätzlich**: Ereignis `MandatesTransferred` mit `TransferReason`, in der Transaktion der Annahme, nur für `office`.

**Pakete zusätzlich**: `internal.transfer` mit `MandateTransfers` (Vertrauensperson), `AbsenceTransfers` (Geschäftsführer und Administrator bei
gesperrtem Konto), `TransferOffers` (prüft und legt ein Angebot an), `TransferAcceptance` (Übergang in einer Transaktion), `TransferPeople` und
`TransferStaff` (wählbare und handelnde Personen), `TransferStore`, `TransferEvents` und `TransferView`; `internal.transfer.web` mit
`MandateTransferController` (`/api/mandates/transfers/**`) und `AbsenceTransferController` (`/api/absence-transfers/**`). `TransferableMandates`
ist der einzige Zugang dieses Pakets zu den Mandaten.

**Daten zusätzlich**: `mandate_transfers`: Personen, Grund, Stand und je Mandat Kennung und Nummer, keine Namen und Inhalte. Ein eindeutiger
Teilindex auf `mandates.id` lässt je Mandat nur ein offenes Angebot zu; beendete enden nach 731 Tagen (TTL `expiresAt`). `TransferIndexes` legt beides nur
in der Webanwendung an; der Löschlauf hat keine Rechte auf die Sammlung.

**Regeln**:

- Vor der Annahme öffnet ein Angebot nichts. Danach ist nur die neue Person zuständig; Nummer, Inhalt und Datenschlüssel bleiben.
- Eine offene Version oder ein offener Entwurf hält ein Mandat bei eigenen Angeboten zurück, bei der Annahme erneut geprüft. Bei gesperrtem
  Konto geht die offene Version mit; Entwürfe der bisherigen Person löscht `DraftStore.removeAllOf` immer.
- Neue Daten an einem Mandat, die nicht über `ownerId` geschützt sind, müssen beim Übergang mitgehen oder enden. Ausnahme sind die
  Vorschläge für Vorlagen (048): Sie bleiben bei der vorschlagenden Person und zeigen ihr weder Mandat noch Betrag.
- Anbieten verlangt die erneute Anmeldung. Fremd, unbekannt und falsch geformt antworten gleich.
- Für den Administrator wird kein Name entschlüsselt.

**Tests zusätzlich**: `TransferIT`, `TransferAccessIT`, `AbsenceTransferIT`, `TransferLoadIT`, `MarkerValueLeakIT.transferMarkersNowhere`; im Modul
`office` `OfficeTransferIT`; außerdem `AuthorizationMatrixIT`, `HttpSurfaceIT`, `RestoreIT`, `DatabaseRoleIT`.

## Ergänzung Feature 050

`ReportedMandates` und das Ereignis `MandateRemoved` nutzt zusätzlich `question`: für den Bezug einer Frage und um sie mit dem Mandat zu löschen. Hier ändert
sich nichts; dieses Modul kennt `question` nicht.
