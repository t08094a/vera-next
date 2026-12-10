# Research: Optierende Mandate

**Feature**: 008-optierende-mandate · **Stand**: 2026-12-10

Jede Entscheidung mit Begründung und verworfenen Alternativen. Quellen am Ende.

## R1 Bedeutung von „optierend“

**Entscheidung**: „Optierend“ heißt in VERA: Das Mitglied ist zum Vorsteuerabzug berechtigt,
die Umsatzsteuer ist im Schadenfall als Vorsteuer abziehbar (001 FR-017). Bei Landwirten ist
das der Fall, wenn sie nach § 24 Abs. 4 UStG auf die Durchschnittssatzbesteuerung verzichtet
haben („zur Regelbesteuerung optiert“) oder wegen eines Gesamtumsatzes über 600.000 Euro im
Vorjahr ohnehin regelbesteuert sind (§ 24 Abs. 1 Satz 1 UStG). Das bestehende Feld
`vatDeductible` bleibt; es kommt kein neues Feld hinzu.

**Rechtslage (Stand 2026-12-10)**:

- § 24 Abs. 1 UStG (Fassung JStG 2024, seit 1.1.2025): Durchschnittssätze nur bei Gesamtumsatz
  im Vorjahr bis 600.000 Euro; übrige Umsätze 7,8 %; Vorsteuer in gleicher Höhe pauschal,
  „ein weiterer Vorsteuerabzug entfällt“.
- § 24 Abs. 4 UStG: Erklärung bis zum 10. Tag eines Kalenderjahres, dass die Umsätze vom Beginn
  des vorangegangenen Kalenderjahres an nach den allgemeinen Vorschriften besteuert werden
  sollen; Bindung mindestens fünf Kalenderjahre; Widerruf zum Beginn eines Kalenderjahres bis
  zum 10. Tag dieses Jahres.
- Der Satz 7,8 % kann jährlich per Rechtsverordnung angepasst werden (§ 24 Abs. 5 UStG). Die
  Erklärung in VERA nennt den Satz deshalb nicht, nur das Prinzip.

**Verworfen**: Eigenes Feld „Besteuerungsart“ (pauschalierend/optierend/regelbesteuert):
Für die Summen zählt nur der Vorsteuerabzug; ein zweites Feld würde dem ersten widersprechen
können und Migration, Export und Löschfristen berühren.

## R2 Warum netto: Versicherungswert und Entschädigung

**Entscheidung**: Bei vorsteuerabzugsberechtigten Mitgliedern gelten die Summen ohne
Umsatzsteuer. Grundlage sind die Musterbedingungen der Feuerversicherung (AFB 2010):

- § 7 Nr. 3: „Ist der Versicherungsnehmer zum Vorsteuerabzug nicht berechtigt, so ist die
  Umsatzsteuer einzubeziehen.“ (Umkehrschluss: sonst nicht.)
- § 8 Nr. 8: „Die Umsatzsteuer wird nicht ersetzt, wenn der Versicherungsnehmer
  vorsteuerabzugsberechtigt ist.“

Bleiben die Summen brutto, zahlt das Mitglied Beitrag für Umsatzsteuer, die im Schadenfall
nicht ersetzt wird. Maßgeblich sind die Bedingungen und die Satzung der Brandversicherung; die
Erklärung sagt das ausdrücklich (Annahme in spec.md).

## R3 Häusliches Inventar bleibt brutto

**Entscheidung**: Häusliches Inventar wird nie umgerechnet (Vorgabe Jochen). Fachlich: Hausrat
gehört nicht zum Unternehmen; für seine Wiederbeschaffung gibt es keinen Vorsteuerabzug, auch
nicht beim optierenden Landwirt.

## R4 Umrechnungssatz: Auswahl nach geltendem Recht

**Entscheidung** (Jochen, 2026-12-10): Der Satz richtet sich nach dem aktuellen Gesetz, heute
19 %. Die Vertrauensperson wird über die möglichen Sätze informiert und wählt; der gewählte Satz
gilt für alle Summen außer Häuslichem Inventar.

- 19 % – allgemeiner Steuersatz (§ 12 Abs. 1 UStG), vorausgewählt: Gebäudeteile, Maschinen,
  Geräte, Vorräte, Leistungen (Aufräumung, Rettung).
- 7 % – ermäßigter Steuersatz (§ 12 Abs. 2 Nr. 1 UStG mit Anlage 2): u. a. Getreide (Nr. 13),
  Kartoffeln und Gemüse (Nr. 10), Stroh und Futterpflanzen (Nr. 23), Hausrinder, Hausschweine,
  Hausschafe, Hausziegen, Hausgeflügel (Nr. 1). Pferde stehen nicht in Anlage 2 (19 %).

Die Sätze stehen als benannte Liste an einer Stelle (`vatConversion.ts: VAT_RATE_CHOICES`); ändert
der Gesetzgeber die Sätze, ist das eine Änderung dieser Liste mit Release.

**Verworfen**: Fester Satz je Summe (7 % für Erntewert und Lebendes Inventar, 19 % sonst;
Vorschlag des Assistenten, von Jochen nicht gewählt); Satz frei eintippen (fehleranfällig);
Konfiguration im Server (kein Bedarf, Steuersätze ändern sich nur per Gesetz).

## R5 Rechnung ohne Gleitkomma

**Entscheidung**: Beträge sind Dezimaltexte mit zwei Nachkommastellen (`"10700.00"`).
Umgerechnet wird in ganzen Cent mit `BigInt`: `netto = (brutto × 100 + Teiler/2) ÷ Teiler`
mit Teiler `100 + Satz` (107 oder 119), ganzzahlig; das ist kaufmännisches Runden auf Cent
(ab einem halben Cent auf; ein genau halber Cent kann bei ungeraden Teilern nicht entstehen).
Höchstbetrag 999.999.999,99 € passt sicher.

**Verworfen**: `Number`-Rechnung (Rundungsfehler, verstößt gegen contracts/ui.md: Formulare);
Rechnung auf dem Server über einen neuen Endpunkt (siehe R6).

## R6 Umrechnung im Browser, Speichern wie bisher

**Entscheidung**: Vorschau und Übernahme rechnet das Formular; es entsteht kein neuer
Endpunkt. Gespeichert wird über `PUT /api/mandates/{id}` mit allen Prüfungen, Protokoll und
Gesamtsummen des Servers (001). Der Server muss die Umrechnung nicht kennen: er speichert
Beträge, die die Vertrauensperson bestätigt hat, wie jede andere Änderung.

**Verworfen**: Server-Endpunkt „Vorschau“ (neue Angriffsfläche, zusätzliche protokollierte
Lesezugriffe ohne Nutzen, Daten liegen im Formular ohnehin vor); automatische Umrechnung beim
Speichern ohne Vorschau (Vorgabe verlangt Vorschau; Vertrauensperson soll bestätigen).

## R7 Drucken und PDF über den Browser

**Entscheidung**: „Drucken / als PDF sichern“ ruft `window.print()` auf. Das Blatt wird über ein
React-Portal direkt in `body` gerendert, solange die Vorschau offen ist; ein eigenes Stylesheet
(`print.css`, gebündelt, erlaubt durch `style-src 'self'`) blendet am Bildschirm das Blatt aus
und im Druck alles außer dem Blatt. Desktop-Browser, Android und iOS bieten im Druckdialog
„Als PDF speichern“ bzw. Teilen als PDF.

**Verworfen**: PDF-Erzeugung im Server (neue Abhängigkeit, Datei mit Personendaten entsteht
auf dem Server); PDF-Bibliothek im Browser (neue Abhängigkeit, größeres Bundle); eigene Route
für das Blatt (die Werte sind noch nicht gespeichert und müssten über die URL oder einen
Zwischenspeicher übergeben werden).

## R8 Inhalt des Blatts und Datensparsamkeit

**Entscheidung**: Mandatsnummer, Name des Versicherungsnehmers, Datum, Tabelle (Summe, bisher,
Satz, umgerechnet), Gesamtsumme vorher/nachher, Hinweistext zur Situation, Kennzeichnung
„Vorschau – noch nicht gespeichert“. Keine IBAN, Kontaktdaten, Bemerkungen (FR-009): Das Blatt
kann beim Mitglied bleiben oder herumliegen.

## R9 Pflege der Sätze durch Administratoren

**Entscheidung** (Jochen, 2026-12-10): Administratoren pflegen die Liste (FR-012, FR-013).
Gespeichert wird sie als eigenes Dokument `_id: "vat_rates"` in der bestehenden Sammlung
`organisation`; der Verlauf nutzt `organisation_history` mit dem Feld `VAT_RATES`, das
Sicherheitsereignis ist `ORGANISATION_CHANGED` mit Art `VAT_RATES`. Damit braucht die
Datenbankrolle `veraApp` keine neuen Rechte (sie hat auf beiden Sammlungen schon `find`,
`insert`, `update`). Gibt es das Dokument nicht, gelten die ausgelieferten Sätze mit Version 0;
die erste Änderung legt es an (gleichzeitige erste Änderungen: eine gewinnt, die andere erhält
„inzwischen geändert“).

Lesen: `GET /api/organisation/vat-rates` für alle angemeldeten Vertrauenspersonen (die Vorschau
braucht es); ändern: `GET`/`PUT /api/admin/organisation/vat-rates` nur Administratoren, mit
erneuter Anmeldung wie bei der Organisation (006). Prüfung am Server nach Positivliste: Satz als
Text `^(0|[1-9][0-9]?)(\.[0-9])?$` (kein Gleitkomma, kein Exponent), mindestens 0,1;
Texte in NFC aus Buchstaben, Ziffern, einfachen Leerzeichen und `. , ; : - – & ( ) / ' ’ " „ “ ” % §`.
Höchstens 6 Satzarten halten die Auswahl auf dem Handy übersichtlich.

**Zeiträume** (Jochen, 2026-12-10): Jede Satzart trägt Zeiträume `{rate, validFrom,
validUntil?}`; Tage als Text `yyyy-MM-dd` (keine Zeitzonenfragen beim Speichern), streng
gelesen (z. B. 30.02. abgewiesen). Überschneidung wird nach Sortierung nach Beginn zwischen
Nachbarn geprüft; ein offenes Ende überschneidet jeden späteren Beginn. Gemeldet wird
`OVERLAP` am Beginn des später beginnenden Zeitraums. Verschiedene Satzarten überschneiden sich
zwangsläufig (19 % und 7 % gelten gleichzeitig) und werden nicht verglichen. Der heutige Tag
wird am Server in Europe/Berlin bestimmt; Vertrauenspersonen erhalten nur die heute gültigen
Sätze mit ihrem Zeitraum. Die ausgelieferten Sätze bilden die Rechtslage seit Einführung der
heutigen Sätze ab: allgemein 19 % seit 01.01.2007, ermäßigt 7 % seit 01.07.1983, befristet 16 %
und 5 % vom 01.07. bis 31.12.2020 (Zweites Corona-Steuerhilfegesetz), danach wieder 19 % und 7 %.

**Verworfen**: Sätze in der Konfiguration (Umgebungsvariable) – braucht Betrieb statt
Verwaltung; eigene Sammlung – neue Rechte der Rolle `veraApp` in Atlas nötig; Sätze mit
Gültigkeitsdatum zunächst verworfen, dann auf Wunsch von Jochen umgesetzt (siehe Zeiträume);
Zeiträume ohne Satzart (Überschneidungsregel wäre zwischen 19 % und 7 % nicht erfüllbar).

## Quellen

- § 24 UStG, aktuelle Fassung: https://lxgesetze.de/ustg/24 und
  https://www.buzer.de/24_UStG.htm (abgerufen 2026-12-10)
- UStAE 24.8 Verzicht auf die Durchschnittssatzbesteuerung:
  https://www.haufe.de/id/norm/umsatzsteuer-anwendungserlass-stand-zum-31122025-248-verzicht-auf-die-durchschnittssatzbesteuerung-HI17097138_p24.8.html
- Anlage 2 UStG (ermäßigter Satz): https://lxgesetze.de/ustg/AL-2
- AFB 2010 (Musterbedingungen, Fassung 2014, hier aus Unterlagen eines Versicherers):
  https://www.valuta-sv.de/site/assets/files/1541/0100-allgemeine-bedingungen-fuer-die-feuerversicherung-afb-2010_2014.pdf
- Entwicklung der Umsatzsteuersätze (19 % seit 2007, 7 % seit 1983): Bundesministerium der
  Finanzen, Monatsbericht 12/2019 „100 Jahre Umsatzsteuer“:
  https://www.bundesfinanzministerium.de/Monatsberichte/2019/12/Inhalte/Kapitel-3-Analysen/3-4-100-jahre-umsatzsteuer.html
- Befristete Senkung 01.07.–31.12.2020 auf 16 % und 5 %: Bayerisches Landesamt für Steuern,
  Kurzinfo Steuersenkung:
  https://www.lfst.bayern.de/fileadmin/RESSOURCEN/INFORMATIONEN/Steuerinfos/Steuerarten/Umsatzsteuer/Kurzinfo_Steuersenkung.pdf
