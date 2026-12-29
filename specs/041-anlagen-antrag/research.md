# Research: Anlagen zum Antrag

## R1 Wo die Texte liegen

**Entscheidung**: Neues Modul `annex` mit eigener Sammlung `annex_texts`. Es besitzt Texte, Auszeichnung und Gestaltung der
Anlagen. `mandate` übergibt nur die Angaben, die eingesetzt werden.

**Begründung**: Texte des Vereins sind keine Mandatsdaten und keine Angaben der Organisation. Die Pflege hat eigene Regeln
(unveränderliche Fassungen). `mandate` ist schon das größte Modul.

**Verworfen**: `organisation` (das Dokument `ORGANISATION` ist änderbar, sein Verlauf endet nach 731 Tagen; der Nachweis der
Fassung soll bleiben); `mandate` (weitere Verwaltungsaufgabe im größten Modul).

## R2 Fassungen und gleichzeitiges Veröffentlichen

**Entscheidung**: Ein Dokument je Fassung mit `_id` = `<ART>:<Nummer>`, nur Einfügen. Die Rolle `veraApp` darf lesen und einfügen,
weder ändern noch löschen. Der eindeutige Schlüssel `_id` entscheidet beim gleichzeitigen Veröffentlichen: Der zweite Versuch
scheitert als `STALE_VERSION`.

**Folge**: Ein Fehler im Text lässt sich nur durch eine neue Fassung berichtigen. Zu Versionen, die mit der fehlerhaften Fassung
abgeschlossen wurden, erscheint weiter die fehlerhafte; genau die hat das Mitglied erhalten.

## R3 Welche Fassung zu einer Version gehört

**Entscheidung**: Aus dem Zeitpunkt des Abschlusses abgeleitet: die Fassung mit der höchsten Nummer, die höchstens zu diesem
Zeitpunkt veröffentlicht war, sonst Fassung 1. Nichts wird an der Version gespeichert.

**Begründung**: Fassungen sind unveränderlich und tragen ihren Zeitpunkt, deshalb ist das Ergebnis immer gleich. Es gilt auch für
Versionen, die vor diesem Feature abgeschlossen wurden. `MandateVersions` bleibt unberührt.

**Grenze**: Fassung 1 zu einer älteren Version ist das, was heute ausgehändigt wird, nicht was damals auf Papier übergeben wurde.

**Verworfen**: Nummern der Fassungen in der Version speichern (ändert den Abschluss, ohne mehr zu beweisen).

## R4 Text statt fertiger PDF

**Entscheidung** (von Jochen am 2026-12-28 bestätigt): Alle fünf Anlagen als Text. Auszeichnung: Leerzeile trennt Absätze, `# `
Überschrift, `- ` Aufzählung, eine Zeile nur aus mindestens drei `_` eine Schreiblinie. Andere Zeilen erscheinen wörtlich.

**Begründung**: Ein Weg für alle Anlagen, Fassung und Mandatsnummer auf jeder Seite, durchsuchbar, keine Prüfung fremder Dateien.

**Verworfen**: HTML oder Markdown (Links, Bilder und fremder Code müssten herausgefiltert werden); PDF hochladen (Prüfung auf
aktive Inhalte, Größe, Schriften und Seitenformat, kein Einsetzen von Angaben). Später möglich, ohne Fassungen zu ändern.

## R5 Schrift und Zeichen

**Entscheidung**: Helvetica mit Windows-1252 wie der Versicherungsschein (021 research R2). Ein Text mit anderen Zeichen wird beim
Veröffentlichen abgewiesen (`INVALID_CHARACTERS`). Angaben des Mandats ersetzt `mandate` wie bisher (`PdfText.printable`).

**Begründung**: Beim Text kann der Administrator das Zeichen ändern, beim Namen eines Mitglieds die Vertrauensperson nicht immer.
Verboten sind auch in Windows-1252 darstellbare unsichtbare Zeichen (Steuerzeichen, weiches Trennzeichen). Tabulatoren und `\r` werden wie
andere Steuerzeichen abgewiesen; ein Eingabefeld im Browser liefert Zeilenenden immer als `\n`.

## R6 Gläubigerdaten ohne Kreis zwischen Modulen

**Entscheidung**: `annex` veröffentlicht den Port `AnnexCreditor`, `contribution` setzt ihn um (wie `CutoffDirectory` für
`mandate.ContributionCutoffs`).

**Begründung**: `contribution` hängt von `mandate` ab, `mandate` von `annex`. Ein Zugriff von `annex` oder `mandate` auf
`contribution` ergäbe einen Kreis. Der Port gibt nur Name und Gläubiger-ID heraus, nicht IBAN und BIC des Vereins.

## R7 Angaben auf dem SEPA-Lastschriftmandat

Pflichtangaben sind Name und Gläubiger-ID des Zahlungsempfängers, Mandatsreferenz, Art der Zahlung, Name und Anschrift des
Zahlungspflichtigen, IBAN, Ort, Datum und Unterschrift (Muster der Kreditwirtschaft, z. B.
<https://www.sparkasse.de/content/dam/sparkasse/downloads/firmenkunden/sepa-lastschrift-mandat_fk.pdf>). VERA setzt sie ein. Der
Ermächtigungstext mit dem Hinweis auf die Erstattung binnen acht Wochen kommt vom Verein.

Einen abweichenden Kontoinhaber kennt VERA nur mit Namen. Das Formular nennt deshalb Name und Anschrift des Mitglieds und
getrennt den Kontoinhaber.

## R8 Produktinformationsblatt

§ 4 VVG-InfoV verweist für Verbraucher auf das Standardformat der Durchführungsverordnung (EU) 2017/1469 mit fester Reihenfolge,
Überschriften in Frageform und Bildzeichen (<https://www.gesetze-im-internet.de/vvg-infov/__4.html>). Mit dem Textformat aus R4
lassen sich Gliederung und Inhalt abbilden, Bildzeichen und Farben nicht. Als Annahme in der Spec, Hinweis im PR.

## R9 Einzelne Dokumente ausgeben

**Entscheidung**: Eigener Pfad `GET …/versions/{number}/output/{document}`. Der Server behandelt ihn wie ein Profil mit genau
diesem Dokument einmal und ohne Leerseiten.

**Verworfen**: Neue vorgegebene Profile je Dokument (belegen Kennungen, erscheinen in den Einstellungen und als Favorit);
Parameter `document` am bestehenden Pfad (zwei Parameter, die sich ausschließen).

## R10 Lesezugriff genau einmal

`MandateVersions.document` und `.get` protokollieren je einen Lesezugriff. Eine Ausgabe mit Versicherungsschein und Anlagen
braucht beides. Neuer Dienst `VersionOutputs` in `mandate.internal` liest das Mandat einmal über `MandateService.readOwn` und
holt danach gespeichertes Dokument, Fassungen und Angaben. Reihenfolge der Prüfungen: Profil, Recht am Mandat, Version,
Einzugsermächtigung, Texte, Gläubigerdaten. Damit verrät eine Meldung nie etwas über ein fremdes Mandat.

## R11 Zusammenstellen aus mehreren Dateien

`OutputSequence` rechnet künftig mit Seiten beliebiger Dokumente statt mit Seitenzahlen des gespeicherten PDFs; `OutputComposer`
öffnet mehrere Quellen. Ist das Ergebnis genau die gespeicherte Datei, wird sie weiter Byte für Byte ausgegeben (036 FR-012).
Ist es genau eine Anlage, wird sie ohne Kopieren ausgegeben.

## R12 Grenzen

20.000 Zeichen ergeben im ungünstigsten Fall 60 KB und passen in die Grenze von 64 KB je Anfrage (wie 038 R5). 1.000 Zeilen
begrenzen die Seiten eines Textes aus lauter Zeilenumbrüchen. Bei höchstens 20 Exemplaren je Ausgabe bleibt die Größe
beschränkt; Kopien derselben Seite teilen sich den Inhalt. SC-004 wird mit größten Texten gemessen.
