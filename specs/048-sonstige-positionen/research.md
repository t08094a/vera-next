# Research: „Sonstige“ Positionen vorschlagen und auswerten

## R1 Wo eine Zuordnung steht

**Entscheidung**: neben dem Mandat, in der Sammlung `position_assignments` des Moduls `catalog`: Kennung der Position → Kennung der
Vorlage, dazu die Kennung des Mandats. `Position.templateId` (037) bleibt die Herkunft und ändert sich nie.

**Begründung**: Die Geschäftsstelle darf kein Mandat ändern (046 FR-014). Schriebe der Abgleich in den Inhalt, stiege die Version jedes
betroffenen Mandats, offene Formulare würden mit `STALE_VERSION` abgewiesen, und beim Verwerfen einer offenen Version (020) ginge die
Zuordnung verloren, weil der abgeschlossene Schnappschuss sie nicht kennt. Kennungen von Positionen sind 128 Bit Zufall und bleiben über
alle Versionen gleich. Die Sammlung enthält keine Angaben aus dem Mandat.

**Verworfen**: `templateId` in den Inhalt schreiben (siehe oben); Zuordnung je Bezeichnung statt je Position (speichert Titel aus Mandaten
unverschlüsselt und ändert still, was später eingetragen wird).

## R2 Wie ein Vorschlag entsteht

**Entscheidung**: Die Position wird mit `proposeTemplate: true` gespeichert. `mandate` prüft die Angaben mit `TemplateRules` und
veröffentlicht `PositionProposed` in der Transaktion, die das Mandat speichert; `catalog` hört synchron zu und legt den Vorschlag an.

**Begründung**: dasselbe Muster wie ADR 0041; Position und Vorschlag gibt es nur gemeinsam (FR-001), und `mandate` kennt `catalog` nicht.
`MandateService.changeContent` bekommt dafür einen Schritt, der in derselben Transaktion läuft, auch wenn sich am Inhalt nichts ändert (nur
der Haken wurde gesetzt).

**Verworfen**: zweiter Aufruf nach dem Speichern (nicht gemeinsam); Port-Methode `propose` (eine Schreiboperation im Leseport).

## R3 Lesen über alle Mandate

**Entscheidung**: `mandate.FreePositions` mit festen Feldern (`Found`): Kennungen von Mandat und Position, Summe, Gruppenart, Titel,
Vergleichswörter und Betrag. Es liest wie `ContributionMandatesService` über einen Cursor alle laufenden Mandate ohne Kürzung und
Einschränkung, entschlüsselt eines nach dem anderen und behält nur diese Felder. Zuordnungen kennt es nicht; die filtert `catalog`.

**Begründung**: feste Felder verhindern, dass Bemerkungen oder Kennzeichen hinausgelangen. Kennungen verlassen `catalog` nie (FR-016).

**Folge**: Jede Auswertung entschlüsselt alle laufenden Mandate. Bei 1.000 Mandaten bleibt das in SC-004; ein Zwischenspeicher würde
Titel und Beträge außerhalb der Mandate halten und entfällt.

## R4 Gleiche und ähnliche Bezeichnungen

**Entscheidung**: Zeile = Summe + Gruppenart + Schlüssel. Der Schlüssel entsteht aus `SearchText.normalize` ohne alles außer Buchstaben und
Ziffern. Ähnlich: gleiche Summe und entweder dieselben Wörter in anderer Folge oder Editierabstand ≤ 1 (kürzerer Schlüssel ab 5 Zeichen)
beziehungsweise ≤ 2 (ab 9). Ähnliche Zeilen bilden zusammenhängende Gruppen (`cluster`). Verglichen werden je Summe die 2.000 häufigsten Zeilen
(feste Schutzgrenze gegen quadratischen Aufwand), Abbruch über Länge und Schranke.

**Begründung**: dieselbe Normalisierung wie die Suche (026), kein neues Paket. „Ähnlich“ ist nur ein Hinweis; entscheiden muss eine Person.

**Verworfen**: Kölner Phonetik (findet „Grubber“/„Graber“, erklärt sich niemandem), Sprachmodell, Suchindex.

## R5 Stand beim Zuordnen

**Entscheidung**: Der Browser schickt die Zeilen (Summe, Gruppenart, Schlüssel). Der Server wertet neu aus und ordnet zu, was in diesem Moment
frei ist. Hat eine Zeile keine freie Position mehr, antwortet er mit 409 `NO_FREE_POSITIONS` und ändert nichts. Vorlage, Verlauf,
Ereignis und Zuordnungen entstehen in einer Transaktion.

**Begründung**: keine Kennungen von Positionen im Browser, kein gespeicherter Zwischenstand.

## R6 Vorlage und Vorschlag gleichzeitig entschieden

**Entscheidung**: Der Stand eines Vorschlags ändert sich nur mit der Bedingung `status = OPEN`. Trifft sie nicht zu, 409 `PROPOSAL_DECIDED`;
die Transaktion samt neuer Vorlage wird zurückgerollt. „Höchstens ein offener je Position“ sichert ein eindeutiger Index auf
`openPositionId`, den es nur bei offenen gibt. Wer zuordnet, liest die Vorlage in der Transaktion und erhöht dabei kein Feld; wird sie
gleichzeitig zurückgezogen, bleibt eine Zuordnung zu einer zurückgezogenen Vorlage. Das ist erlaubt (037 FR-009).

## R7 Rechte

**Entscheidung**: `/api/office/position-proposals/**` und `/api/office/other-positions/**` verlangen schon in der Filterkette
`OFFICE_MANAGER` oder `ADMINISTRATOR`, auch für `GET`; der Dienst prüft Rolle und Faktoren erneut. Die Pflege unter `/api/admin/**` bleibt
unverändert. Seiten und Menüpunkt sind für beide Rollen dieselben.

**Begründung**: Entscheidung von Jochen. Der Pfad sagt, worum es geht, nicht wer zugreift; zwei Pfade für dieselbe Sache entfallen.

**Folge**: Administratoren sehen erstmals Angaben aus Mandaten, allerdings ohne Bezug zum Mandat (R-38).

## R8 Protokoll

**Entscheidung**: Änderungen erzeugen wie bisher `POSITION_TEMPLATES_CHANGED` mit der Aktion des Verlaufs. Neu ist `OTHER_POSITIONS_READ` je
Auswertung mit der Zahl der Mandate statt ihrer Kennungen.

**Begründung**: Tausende Kennungen je Ereignis sagten nur „alle laufenden“. ADR 0007 bekommt dazu einen Nachtrag. Offene Vorschläge sind
Angaben für den Katalog, keine Mandatsinhalte; ihr Lesen wird wie beim Katalog nicht protokolliert.

## R9 Ende der Zuordnungen

**Entscheidung**: Ein täglicher Lauf in `catalog` fragt `FreePositions.kept` nach den Mandaten, die es ungekürzt noch gibt, und entfernt die
Zuordnungen der anderen. Eine entfernte Position behält ihre Zuordnung bis dahin, weil sie beim Verwerfen einer Version oder einer
Rücknahme (045) wiederkommen kann.

**Begründung**: Der getrennte Löschlauf (`veraRetention`) braucht keine Rechte auf die neue Sammlung. Vorbild ist `OrphanPhotoCleanup`.

## R10 Hinweis an die Vertrauensperson

**Entscheidung**: Hinweis über der Mandatsliste mit Verweis auf `/vorschlaege`; das Öffnen der Seite bestätigt. Kein Menüpunkt (wie 046 R11).
