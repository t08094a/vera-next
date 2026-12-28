# Research: Mandatsanlage mit Entwurf und Aushändigung

Grundlage: Issue #163 mit den Entscheidungen von Jochen, Stand `main` 2026-12-27 (`872d233`):
`MandateService.create/update/versionStep`, `MandateVersions.close`, `MandateInputValidator`,
`OrganisationService.changeSingleItemRules`, Frontend `MandateForm.tsx`, `CloseVersionDialog.tsx`,
`MandateDetailPage.tsx`, `SingleItemRulesPage.tsx`.

## R1 Anlage ohne Versicherungssummen

- **Decision**: `insuredSums` ist beim Anlegen (`POST /api/mandates`) freiwillig. Fehlt es, entstehen neun
  Summen mit `0.00`. Wird es mitgeschickt, gelten alle bisherigen Prüfungen (Format, 1 bis 4 gleich
  `0.00`, Höchstbetrag von 7). Beim Ändern (`PUT`) bleibt es Pflicht.
- **Rationale**: Beim Ändern hieße „fehlt“ entweder „unverändert“ oder „0,00 €“; beides kann Beträge still
  verändern (Prinzip II). Beim Anlegen gibt es nichts zu verlieren.
- **Alternatives considered**: Das Feld beim Anlegen verbieten. Das bräuchte ein zweites Eingabeschema und
  bräche Test-Helfer und Altbestandsübernahme, ohne Nutzen für die Vertrauensperson.

## R2 Datum nur über den Abschluss

- **Decision**: `documentsHandedOverOn` entfällt aus `MandateInput` und steht in der Antwort `Mandate` als
  eigenes, nur lesbares Feld. `documentsHandoverEditable` entfällt. Weil unbekannte Felder abgewiesen
  werden, beantwortet der Server ein mitgeschicktes Datum mit 400.
- **Rationale**: Ein Weg, der das Feld nicht kennt, kann es nicht setzen (SC-003). `ValidatedMandate`
  bestand nur aus Inhalt und Datum und entfällt damit.
- **Alternatives considered**: Das Feld behalten und Änderungen abweisen: zwei Regeln statt keiner.

## R3 Prüfung und Speicherung beim Abschluss

- **Decision**: `POST …/versions/open/close` bekommt das freiwillige Feld `documentsHandedOverOn`.
  `MandateVersions.close` prüft es für Version 1: `REQUIRED`, `FORMAT` oder `DATE_RANGE`; erlaubt sind die
  Tage von „Tag des Abschlusses minus Höchstzahl“ bis zum Tag des Abschlusses (Europe/Berlin). Ab Version 2
  führt ein mitgeschicktes Datum zu `NOT_ALLOWED`. `VersionStepResult` trägt das Datum nach dem Schritt;
  `MandateService.storeStep` schreibt es mit Mandat, Version, Dokument und Änderungsprotokoll in derselben
  Transaktion.
- **Rationale**: Ganz oder gar nicht (FR-006) ergibt sich aus der vorhandenen Transaktion. Abweisen statt
  Übergehen folgt Prinzip II.
- **Alternatives considered**: Eigener Endpunkt für das Datum: zwei Schritte, die auseinanderfallen können.

## R3a Mandate aus dem Altsystem erkennen (FR-013)

- **Decision**: `OpenVersion` bekommt das Kennzeichen `takenOver`. `MandateImports` setzt es beim Übernehmen und
  beim Ersetzen; mit dem Abschluss von Version 1 entfällt es, weil es danach niemand braucht. Die Antwort nennt es
  nur, wenn es gilt; der Dialog blendet das Feld danach aus, `MandateVersions.close` entscheidet.
- **Rationale**: Die offene Version wird bei jeder Änderung des Mandats unverändert weitergegeben; ein eigenes
  Feld am Mandat müsste jede dieser Stellen mitführen. Fehlt es, gilt die strengere Regel.
- **Bestand**: `TakenOverBootstrap` setzt das Kennzeichen beim Start einmalig nach, wenn Version 1 offen ist und das
  Änderungsprotokoll einen Eintrag `IMPORTED` hat; den schreibt jede Übernahme seit 024. Vor 033 ersetzte Mandate
  tragen nur `UPDATED` und sind nicht sicher erkennbar; dort gilt die strengere Regel.
- **Alternatives considered**: Den Eintrag `IMPORTED` bei jedem Abschluss suchen: Das Protokoll ist Nachweis, keine
  laufende Entscheidungsgrundlage, und ersetzte Mandate tragen `UPDATED`.

## R4 Einstellung mit Gültigkeitsdatum

- **Decision**: Eigenes Dokument `handover_rules` in der Sammlung `organisation` mit Einträgen
  `{validFrom, days}`. Ein Eintrag gilt, bis der nächste beginnt; der erste beginnt am 01.01.1900.
  Voreinstellung `[{1900-01-01, 20}]`, Version 0. `GET`/`PUT /api/admin/organisation/handover-rules` mit
  erneuter Anmeldung, Version, Verlauf (`HANDOVER_RULES`) und Sicherheitsereignis wie 019. Veröffentlichte
  Schnittstelle `HandoverRules` des Moduls `organisation`.
- **Rationale**: Ohne Enddatum können keine Lücken und Überschneidungen entstehen; die Prüfung bleibt klein.
  Die Sammlung besteht, also braucht die Datenbankrolle keine neuen Rechte. Die „Prüfgrenzen“ (013) haben
  kein Gültigkeitsdatum und passen deshalb nicht.
- **Alternatives considered**: Feld `versionValidFromMonths` der Prüfgrenzen als Vorbild: ohne
  Gültigkeitsdatum, widerspricht dem Issue. Von–bis-Zeiträume wie 019: mehr Eingaben und Fehlerfälle.

## R5 Doppelten Code nicht verdreifachen

- **Decision**: `changeVatRates` und `changeSingleItemRules` ersetzen das Dokument mit demselben Ablauf. Die
  dritte Verwendung wird als private Methode `replaceSetting` ausgelagert; beide alten Stellen nutzen sie mit.
  Die Prüfung eines Kalendertags aus `SingleItemRulesValidation` wird als `CalendarDays` gemeinsam genutzt. Die
  Steuersätze (008) melden einen Tag außerhalb des Bereichs mit einem anderen Code und bleiben, wie sie sind.
- **Rationale**: Prinzip VIII: ab der dritten Stelle auslagern. Das Verhalten sichern die vorhandenen Tests.

## R6 Höchstzahl der Tage im Dialog

- **Decision**: `GET /api/organisation/sum-limits` (schon für den Dialog geladen: `versionValidFromMonths`)
  liefert zusätzlich `documentsHandoverDays`, den heute gültigen Wert.
- **Alternatives considered**: Eigener Endpunkt für eine Zahl: ein weiterer Aufruf und Fehlerfall je Seite.

## R7 Oberfläche

- **Decision**: Das Formular zeigt die Summen nur bei einem gespeicherten Mandat. Beim Anlegen lädt es keine
  Prüfgrenzen und sendet kein `insuredSums`, auch wenn ein alter Entwurf welche enthält. Das Feld der
  Aushändigung entfällt aus Formular und Entwurf (`draft-fields.json`, `draftFields.ts`).
  `CloseVersionDialog` zeigt bei Version 1 das Pflichtfeld mit Hinweis. Die Überschrift lautet
  „Mandat 30001 – Name“; der Fenstertitel bleibt wie bisher ohne Namen.
- **Rationale**: Die Überschrift ist Teil der Seite, Adresse und Fenstertitel landen im Verlauf des Browsers.

Eine eigene ADR ist nicht nötig: Die Entscheidungen folgen bestehenden Mustern (019, 020) und stehen hier.
