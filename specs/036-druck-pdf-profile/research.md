# Research: Druck- und PDF-Profile

## R1: Wo wird zusammengestellt?

- **Entscheidung**: Der Server stellt für Druck und PDF zusammen, je Abruf und ohne zu speichern. Quelle ist das beim Abschluss
  gespeicherte PDF (021), nach Entschlüsselung und Vergleich der Prüfsumme.
- **Begründung**: Eine einzige, gut testbare Stelle für Abfolge und Leerseiten. Der Download braucht ohnehin eine fertige Datei,
  und Anlagen (#72) lassen sich dort ergänzen, ohne dass der Browser mehrere Dateien holt.
- **Verworfen**:
  - Seitenfolge im Browser: für den Druck schneller, weil jede Seite nur einmal gezeichnet würde. Die Regeln stünden aber doppelt
    da, und für das PDF bräuchte es eine weitere Bibliothek.
  - Dokumente je Profil neu erzeugen: könnte vom unterschriebenen Dokument abweichen (021 FR-002).

## R2: Womit werden Seiten kopiert?

- **Entscheidung**: `PdfReader` und `PdfCopy` aus OpenPDF 4.0.1, schon vorhanden (ADR 0021). Leerseiten entstehen mit
  `addPage(PageSize.A4, 0)`.
- **Begründung**: `PdfCopy` übernimmt Seiten unverändert und teilt ihre Inhalte zwischen den Exemplaren. Versuch mit 40 Seiten: 20
  Exemplare mit Leerseiten (820 Seiten) in 36 bis 143 ms, 163 KB statt 43 KB.
- **Verworfen**: PDFBox zum Zusammenfügen: kann es auch, ist aber nur zum Lesen fremder PDFs eingeführt.
- **Aktive Inhalte**: Quelle ist nur das eigene Dokument, das keine enthält (021 FR-019). `PdfCopy` übernimmt nur Seiten, keine
  Aktionen oder Anhänge des Dokuments.

## R3: Wie werden Versicherungsschein und Inhalt getrennt?

- **Entscheidung**: Seite 1 ist der Versicherungsschein, der Rest der Inhalt. Die Zahl steht als benannte Konstante bei
  `InsuranceDocument`. Die Zusammenstellung selbst rechnet mit beliebigen Seitenbereichen.
- **Begründung**: 021 FR-003 verlangt genau eine Seite, geprüft in `InsuranceDocumentTest` mit den längsten Eingaben. Bereits
  gespeicherte Dokumente enthalten keine andere Kennzeichnung und lassen sich nicht ergänzen.
- **Folge**: Wird der Versicherungsschein später mehrseitig, muss die Seitenzahl je Version gespeichert werden; die Regel für
  Leerseiten stimmt dann ohne Änderung (Tests mit 1 bis 3 Seiten).

## R4: Wo liegen die Profile?

- **Entscheidung**: Modul `trustedperson`, eigene Sammlung `trusted_person_output_profiles`, ein Dokument je Konto. `mandate` fragt
  über den Port `OutputProfiles` nach einem Profil der angemeldeten Person.
- **Begründung**: 023 R3 sieht das Modul dafür vor, `mandate` darf es schon benutzen, und es entsteht kein Zyklus. Eine eigene
  Sammlung hält Schlüsselpflege und Verlauf der Angaben unberührt.
- **Verworfen**: Felder in `trusted_person_details`: Dort ist alles verschlüsselt, protokolliert und an die Vollständigkeit der
  Angaben gebunden. Profile hätten dann ohne Name und Telefon keinen Platz.

## R5: Verschlüsseln?

- **Entscheidung**: Nein. Profile enthalten Einstellungen und einen kurzen Namen, keine Mandatsdaten.
- **Begründung**: Die Oberfläche sagt, dass keine Namen von Mitgliedern hineingehören (FR-034). Verschlüsselung brauchte einen
  weiteren Datenschlüssel je Konto und eine weitere Schlüsselpflege ohne Schutzgewinn. Die Datenbank ist wie alle Sammlungen auf
  dem Weg und auf dem Datenträger verschlüsselt.
- **Restrisiko**: Jemand schreibt trotz Hinweis einen Namen hinein. Lesen kann ihn über VERA nur die Person selbst.

## R6: Vorgegebene Profile

- **Entscheidung**: Stehen im Code mit fester Kennung; gespeichert werden nur eigene Profile, der Favorit und die Kennungen der
  vorgegebenen Profile mit Leerseiten. Ohne gespeichertes Dokument gilt die Voreinstellung.
- **Begründung**: Es sind keine fachlichen Grenzwerte, Sätze oder Fristen. VERA kann sie mit #72 um Anlagen ergänzen, ohne Daten
  umzustellen.

## R7: Schnittstelle zum Speichern

- **Entscheidung**: Ein `GET` und ein `PUT` für alle Profile mit dem gelesenen Stand (`version`). Neue Profile haben keine Kennung;
  der Server vergibt sie. Eine unbekannte Kennung wird abgewiesen.
- **Begründung**: Höchstens 40 kleine Einträge. Eindeutige Namen, Favorit und Anzahl prüft der Server an einer Stelle.
- **Verworfen**: eigene Endpunkte je Profil: vier weitere Adressen mit denselben Prüfungen.

## R8: Schnittstelle zum Ausgeben

- **Entscheidung**: `GET /api/mandates/{mandateId}/versions/{number}/output?kind=PRINT|PDF&profile=<Kennung>` in einem eigenen
  Controller. Zuerst wird das Profil der angemeldeten Person geprüft (409 `PROFILE_NOT_AVAILABLE`), dann das Dokument wie beim
  bisherigen Abruf gelesen.
- **Begründung**: Ein fehlendes Profil kostet keinen Lesezugriff und verrät nichts über das Mandat, weil es vorher geprüft wird. Die
  Kennung ist kein Mandatsdatum. Rechte, Lesezugriff, Grenze und Prüfsumme bleiben in `MandateVersions.document`.
- `GET …/document` bleibt für die Vorschau.

## R9: Auswahl in der Oberfläche

- **Entscheidung**: Ein kleiner Dialog je Zweck, „Versicherungsschein drucken“ und „Versicherungsschein als PDF“, mit Auswahlfeld
  und Zusammenstellung. Aus der Vorschau öffnet er sich über ihr. Die Vorschau bekommt dafür zwei freiwillige Aktionen im
  `PreviewRequest`; Schreiben, Fotos und Probedokument bleiben wie sie sind.
- **Druck**: `openPreviewDocument` und `printDocument` aus 032 mit der zusammengestellten Datei.
- **Begründung**: `Modal` unterstützt mehrere Fenster übereinander. Ein Klick mehr als bisher, dafür nie ein unerwarteter Druck.

## R10: Grenze beim Speichern

- **Entscheidung**: Neue Art `OUTPUT_PROFILES_SAVE`, 60 je Stunde, wie bei den Angaben (023).
