# Feature Specification: Versicherungsschein als DIN-A4-Dokument

**Feature Branch**: `021-versicherungsschein-dokument`

**Created**: 2026-12-22

**Status**: Draft

**Issue**: [#70](https://github.com/t08094a/vera-next/issues/70)

**Input**: User description: "Issue #70 „Versicherungsschein mit Inhaltsverzeichnis als
DIN-A4-Dokument zur Unterschrift erzeugen“. VERA erzeugt je abgeschlossener Version eines Mandats
(020) das Versicherungsdokument als PDF (DIN A4 hoch): Seite 1 Versicherungsschein (im Altsystem
„Mantelbogen“), ab Seite 2 „Inhalt“ (Positionsverzeichnis). Am Ende jeder Versionserstellung zur
Unterschrift durch Versicherungsnehmer und Vertrauensperson; eine abgeschlossene Version ergibt
immer dasselbe Dokument. Aufbau wie im Altsystem; Prüfcode als QR-Code (#73), Daten der
Vertrauensperson (#74); Prüfgrenzen 013; nicht Teil: digitale Unterschrift (#59), Vorschau (#61),
Profile (#71), Anlagen (#72). …"

## Clarifications

### Session 2026-12-22

- Q: Woran erkennt VERA „2a Mähdrescher“ und „2a Schlepper über 50.000 €“? → A (Jochen):
  Schlepper sind Fahrzeuge der Art „Schlepper“ mit Betrag je Stück über einer Grenze aus den
  Einstellungen (Voreinstellung 50.000 €); für Mähdrescher kommt eine neue Maschinenart
  „Mähdrescher“ dazu (FR-004, FR-017).
- Q: Welche Angaben der Vertrauensperson stehen auf Seite 1 bis #74? → A (Jochen): Der
  Anzeigename aus dem Konto; das Telefon bleibt leer, bis #74 es liefert (FR-009).
- Q: Gehört die Pflege des Briefkopfs in dieses Feature, mit Logo? → A (Jochen): Ja, in 021 auf
  der Seite „Organisation“, ohne Logo; das Logo kommt später (z. B. mit #71) (FR-011).
- Q: Welchen Banknamen zeigt das Dokument unter „Bankverbindung“? → A (Jochen): Den beim Abschluss
  der Version aus dem Bankleitzahlenverzeichnis ermittelten Banknamen mit BIC; er wird mit der
  Version festgehalten (FR-012).
- Q: Zählen „Mähdrescher“ und „Schlepper über 50.000 €“ nur 2a oder auch Einzelstücke in 2c? →
  A (Jochen): 2a und 2c; Beschriftung „davon Mähdrescher“ bzw. „davon Schlepper über 50.000 €“
  ohne Summennummer (FR-004).
- Q: Was passiert, wenn Bemerkung, Namen oder Anschrift nicht in ihr Feld auf Seite 1 passen? →
  A (Jochen): Kein Problem, die Eingaben sind begrenzt (Bemerkung höchstens 2.000 Zeichen). Seite 1
  zeigt alle Angaben vollständig, ohne Kürzung und ohne Fortsetzung (FR-003).
- Q: Werden die festen Texte mit voreingestelltem Wortlaut ausgeliefert? → A (Jochen): Ja, mit dem
  Wortlaut des Altsystems als Voreinstellung, in den Einstellungen änderbar (FR-011, FR-018).
- Q: Was zeigt das Feld „Fax“ des Versicherungsnehmers? → A (Jochen): Es entfällt; Fax wird nicht
  mehr unterstützt, auch nicht im Briefkopf (FR-003, FR-011).
- Beim Planen (Jochen 2026-12-22): Das PDF wird beim Abschluss der Version erzeugt und mit ihr
  gespeichert; spätere Layoutänderungen ändern es nicht (FR-002, FR-015).
- Q: Was geschieht mit dem gespeicherten PDF bei der Kürzung nach 004 (X+4)? → A (Jochen): Es
  bleibt als Vertragsdokument bis X+11 und wird mit dem Mandat gelöscht; eine gesonderte
  Bestätigung ist nicht nötig (FR-015).
- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet; Ergänzungen mit
  Zustimmung von Jochen: scheitert die Erzeugung, wird der Abschluss abgelehnt (FR-002); Prüfsumme,
  keine aktiven Inhalte, Auslieferung (FR-015, FR-019); Zugriff, Auskunft (FR-014).
- Nach dem Code-Review (Jochen 2026-12-22): Bevor Mandate angelegt werden können, müssen alle
  notwendigen Einstellungen, inkl. Briefkopf, eingestellt sein (FR-021). Pflichtangaben des
  Briefkopfs → A: Anschrift und Telefon der Geschäftsstelle, Geschäftsführer, 1. Vorsitzender,
  Bankverbindung des Vereins; Webadresse und weitere Vorstandsmitglieder freiwillig (FR-011).
  Versionen vor 021 erhalten ihr Dokument erst, wenn der Briefkopf vollständig ist (FR-015a).
  Ein Probedokument beim Pflegen des Briefkopfs prüft, dass Kopf und Fuß auf die Seite passen
  (FR-020).

## Ausgangslage

- 020 speichert je abgeschlossener Version einen unveränderlichen Schnappschuss des
  Versicherungsscheins mit allen Stammdaten zum Abschluss, die Art (Neuaufnahme, Erhöhung,
  Reduzierung, Datenänderung), „gültig ab“ und die Gesamtsummen alt und neu.
- 001 hat die Erstellung des Versicherungsscheins ausgeklammert. Die Mitglieder bekommen bisher
  kein Dokument aus VERA; die Mandatsseite lässt sich nur über den Browser drucken.
- Die Organisation (006) kennt Name, Kurzname und einen Kontakt für Fragen zum Zugang, aber keinen
  Briefkopf (Vorstand, Geschäftsführer, Geschäftsstelle, Bankverbindung, Webadresse).
- Konten der Vertrauenspersonen haben nur eine Benutzerkennung, weder Anzeigenamen noch
  Telefonnummer (#74 ergänzt das).
- Maschinen (011) haben die Arten Bodenbearbeitung/Pflege, Ernte, Laden/Transport,
  Innenwirtschaft und Werkstatt; Fahrzeuge u. a. die Art „Schlepper“. Eine Art „Mähdrescher“ gibt
  es nicht.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Dokument zur Unterschrift nach dem Abschluss (Priority: P1)

Die Vertrauensperson schließt eine Version ab (020) und lädt direkt danach das Dokument der
Version als PDF herunter, druckt es auf DIN A4 und lässt es vom Versicherungsnehmer unterschreiben.

**Why this priority**: Ohne unterschriebenes Dokument ist der Versicherungsschein für das Mitglied
nicht verbindlich; das ist der Zweck der Versionierung (#54).

**Independent Test**: Version 1 eines Mandats mit Positionen abschließen, Dokument herunterladen:
Seite 1 Versicherungsschein mit allen Blöcken, ab Seite 2 das Positionsverzeichnis, A4 hoch.

**Acceptance Scenarios**:

1. **Given** eine soeben abgeschlossene Version, **When** die Vertrauensperson „Dokument
   herunterladen“ wählt, **Then** erhält sie ein PDF im Format DIN A4 hoch, Seite 1
   „Versicherungsschein“, ab Seite 2 „Inhalt“.
2. **Given** das Dokument, **Then** zeigt Seite 1 von oben nach unten: Kopf des Vereins, „Art des
   Vertrages“, Feldblock des Versicherungsnehmers, Summen 1 bis 7 mit Gesamtsumme neu und alt und
   den Zeilen „darunter“, Hinweis § 35 und Empfangsbestätigung, zwei Unterschriftsfelder, Fuß des
   Vereins.
3. **Given** eine Version, **When** das Dokument später erneut abgerufen wird, auch nach Änderung
   der Stammdaten, des Briefkopfs, des Layouts oder einer neuen Version, **Then** ist es dieselbe
   Datei wie beim Abschluss.
4. **Given** eine offene Version, **Then** gibt es kein Dokument (nur abgeschlossene Versionen).

---

### User Story 2 - Positionsverzeichnis „Inhalt“ (Priority: P1)

Ab Seite 2 stehen alle Positionen der Version nach Summe und Gruppe, mit Detailzeilen, Summen je
Gruppe und dem Abschluss mit Vorsorge und Gesamtsummen.

**Why this priority**: Das Verzeichnis ist Teil des unterschriebenen Vertrags; ohne es fehlt der
Nachweis, was versichert ist.

**Independent Test**: Mandat mit Erntewert (Fläche, Ertrag, Preis), Totem Inventar in Gruppen,
Fahrzeug mit Kennzeichen, Raum im Häuslichen Inventar und einer leeren Gruppe: Dokument zeigt
alles in der Reihenfolge der Mandatsseite, die leere Gruppe nicht.

**Acceptance Scenarios**:

1. **Given** Positionen unter mehreren Summen, **Then** steht je Summe eine Überschrift (z. B.
   „1) Erntewert/Vorräte aus alter Ernte“, „2a) Totes Inventar“), darunter die Gruppen mit
   Buchstaben, Räume und Ställe, je Position eine Zeile mit Titel und Betrag in Euro.
2. **Given** eine Position mit Bemerkung (öffentlich), Kennzeichen, Fabrikat/Typ oder Anzahl über
   1, **Then** stehen diese eingerückt unter ihr; die interne Bemerkung erscheint nie.
3. **Given** eine Erntewert-Position mit Fläche, Ertrag und Preis, **Then** lautet ihre
   Detailzeile z. B. „21 ha à 50 dt zu 40 EUR pro dt“.
4. **Given** eine Gruppe ohne Positionen, **Then** erscheint sie nicht.
5. **Given** ein langes Verzeichnis, **Then** steht keine Überschrift allein am Seitenende und
   keine Position wird von ihren Detailzeilen getrennt.
6. **Given** jede Seite ab Seite 2, **Then** trägt sie Kopf mit Titel „Inhalt“ und Fußzeile mit
   Versicherungsnehmer, Anzahl der Positionen, Mandatsnummer, Stand und „Seite n von m“;
   gezählt werden nur die Seiten des Inhalts.

---

### User Story 3 - Dokument früherer Versionen (Priority: P2)

Die Vertrauensperson lädt das Dokument jeder abgeschlossenen Version aus der Versionsliste (020),
z. B. wenn das Mitglied eine Kopie braucht.

**Why this priority**: Nachweis gegenüber Mitglied und Geschäftsstelle; baut auf US1 auf.

**Independent Test**: Mandat mit zwei Versionen: Dokument der Version 1 zeigt Summen, Anschrift und
„Neuaufnahme“ von Version 1, Dokument der Version 2 „Erhöhung“ mit den Werten von Version 2.

**Acceptance Scenarios**:

1. **Given** die Versionsliste, **When** die Vertrauensperson bei Version n „Dokument“ wählt,
   **Then** erhält sie das Dokument dieser Version mit den Stammdaten zum Abschluss.
2. **Given** ein fremdes Mandat oder eine unbekannte Version, **Then** gibt es kein Dokument
   (wie nicht vorhanden).

---

### User Story 4 - Briefkopf des Vereins pflegen (Priority: P2)

Ein Administrator pflegt die Angaben für Kopf und Fuß des Dokuments und die festen Texte.

**Why this priority**: Ohne Briefkopf ist das Dokument unvollständig; die Angaben ändern sich
selten und gehören in die Einstellungen, nicht in den Code.

**Independent Test**: Administrator trägt Vorstand und Geschäftsstelle ein; das nächste Dokument
zeigt sie; ein schon erzeugtes Dokument einer älteren Version bleibt unverändert.

**Acceptance Scenarios**:

1. **Given** die Seite der Organisation, **When** ein Administrator Briefkopf und Texte ändert,
   **Then** gelten sie für Versionen, die danach abgeschlossen werden; mit Änderungsverlauf,
   erneuter Anmeldung und Sicherheitsereignis wie die übrigen Angaben (006).
2. **Given** eine Version, die vor der Änderung abgeschlossen wurde, **Then** zeigt ihr Dokument
   den Briefkopf, der bei ihrem Abschluss galt.

---

### Edge Cases

- Mandat mit vielen Positionen (bis 200) und langen Bemerkungen: Umbruch über mehrere Seiten, jede
  Seite mit Kopf und Fußzeile; Seite 1 bleibt eine Seite.
- Lange Namen, Anschriften oder Bemerkungen auf Seite 1: Die Eingaben sind begrenzt (Name 200,
  Bemerkung 2.000 Zeichen); Seite 1 zeigt sie vollständig und umgebrochen, nie gekürzt, und passt
  auch mit den längsten zulässigen Angaben auf eine Seite.
- Sonderzeichen (Umlaute, „ß“, „€“, Anführungszeichen) erscheinen korrekt.
- Werte mit Cent: auf ganze Euro gerundet (kaufmännisch); die Gesamtsumme ist die gerundete
  gespeicherte Gesamtsumme, nicht die Summe der gerundeten Werte.
- Optierendes Mandat: Beträge mit Kennzeichnung netto/brutto wie auf der Mandatsseite (018).
- Version, deren Angaben ohne Aufbewahrungspflicht nach 004 gekürzt sind: das gespeicherte
  Dokument bleibt vollständig bis X+11 (FR-015).
- Archiviertes Mandat: Dokumente der Versionen bleiben abrufbar, solange die Verarbeitung nicht
  eingeschränkt ist (004).
- Briefkopf ohne Pflichtangaben: kein Mandat kann angelegt und keine Version abgeschlossen werden
  (FR-021); die Mandatsseite eines bestehenden Mandats mit offener Version weist darauf hin.
- Briefkopf zu lang für Kopf oder Fuß: Speichern wird abgelehnt, nichts wird gekürzt (FR-020).
- Sehr langer Name des Versicherungsnehmers: die Fußzeile des Inhalts bricht um, statt zu kürzen.

## Requirements *(mandatory)*

### Functional Requirements

- <a id="fr-001"></a>**FR-001**: VERA MUSS für jede abgeschlossene Version eines Mandats (020) ein Dokument als PDF
  im Format DIN A4 hoch (210 × 297 mm) erzeugen können, druckbar ohne Skalierung; für offene
  Versionen nicht.
- <a id="fr-002"></a>**FR-002**: Das Dokument MUSS beim Abschluss der Version aus ihrem Schnappschuss
  (Versicherungsschein und Stammdaten zum Abschluss), ihrer Art, ihrem „gültig ab“, ihren
  Gesamtsummen und dem dann gültigen Briefkopf entstehen und mit der Version gespeichert werden
  (FR-015). Kann das Dokument nicht erzeugt oder gespeichert werden oder wäre es größer als 5 MB,
  MUSS der Abschluss abgelehnt werden: nichts wird gespeichert, die Version bleibt offen, mit der
  Meldung „Das Dokument konnte nicht erzeugt werden, bitte später erneut versuchen“. Jeder Abruf
  liefert genau dieses Dokument; spätere Änderungen an Layout, Briefkopf,
  Einstellungen oder Stammdaten ändern es nicht. Als „Stand“ zeigt es den Abschluss der Version.
- <a id="fr-003"></a>**FR-003**: Seite 1 („Versicherungsschein“) MUSS von oben nach unten enthalten: Kopf (Name und
  Webadresse des Vereins, Titel, Geschäftsstelle mit Geschäftsführer, Anschrift, Telefon,
  Vorstand, Satz zur Inhaltsversicherung auf Gegenseitigkeit); „Art des Vertrages“; Feldblock
  (Versicherungsnehmer, Mandatsnummer, Vertrauensperson, Telefon Vertrauensperson; Straße, Mitglied
  seit, gültig ab; PLZ, Ort, IBAN; Telefon, Mobil, Bankverbindung; E-Mail, Bemerkung öffentlich;
  ein Fax gibt es nicht); „Alle Werte gerundet auf ganze Euro“; links Summen 1 bis 7 mit Prozentsatz bei
  Vorsorge und Aufräumungs- und Rettungskosten sowie Gesamtsumme neu und alt, rechts die Zeilen
  „darunter“; Hinweis § 35 der Satzung und Empfangsbestätigung; Unterschriftsfelder „Datum,
  Unterschrift (Vertrauensperson)“ und „Datum, Unterschrift (Versicherungsnehmer)“; Fuß
  (1. Vorsitzender, Geschäftsführer, Geschäftsstelle, Bankverbindung des Vereins). Seite 1 MUSS
  immer genau eine Seite sein und alle Angaben vollständig zeigen, auch bei den längsten zulässigen
  Eingaben (Bemerkung 2.000 Zeichen); nichts wird gekürzt.
  *(ergänzt durch [045 FR-008](../045-mandat-auf-null-setzen/spec.md): Eine Version über 0,00 € nennt auf Seite 1, ab wann kein
  Versicherungsschutz mehr besteht.)*
- <a id="fr-004"></a>**FR-004**: Die Zeilen „darunter“ MÜSSEN „1. Vorräte aus alter Ernte“ und „1.
  Aufräumungsarbeiten“ (aus den Erntewert-Positionen nach 014) sowie „davon Mähdrescher“ und „davon
  Schlepper über 50.000 €“ (Betrag laut Einstellung) zeigen: Mähdrescher sind die Positionen in 2a
  und 2c mit der Maschinenart „Mähdrescher“; Schlepper über der Grenze sind die Fahrzeuge der Art
  „Schlepper“ in 2a und 2c mit einem Betrag je Stück über der Grenze aus den Einstellungen
  (FR-017). Jede Zeile zeigt die Summe
  (Betrag × Anzahl) der betroffenen Positionen, ohne sie gibt sie 0 aus.
- <a id="fr-005"></a>**FR-005**: Ab Seite 2 („Inhalt“) MUSS das Dokument alle Positionen nach Summe und Gruppe in der
  Reihenfolge der Mandatsseite zeigen: je Summe eine Überschrift, Gruppen mit Buchstaben (a, b, …),
  Räume je Gebäude, Ställe; je Position Titel und Betrag in Euro, eingerückt die Detailzeilen
  (Bemerkung öffentlich, Kennzeichen, Fabrikat/Typ, Anzahl, beim Erntewert Fläche, Ertrag und
  Preis); freie Positionen mit „Sonstiges:“ (#90, sobald es sie gibt); Summe je Gruppe; am Ende
  Vorsorge mit Prozentsatz, Feuerwehrkosten, Aufräumungs- und Rettungskosten, Gesamtsumme alt und
  neu. Gruppen ohne Positionen MÜSSEN fehlen. Die interne Bemerkung, Fotos, Abschreibungspläne
  und Angaben des Änderungsprotokolls DÜRFEN nie erscheinen.
- <a id="fr-006"></a>**FR-006**: Seitenumbrüche MÜSSEN eine Überschrift mit mindestens ihrer ersten Position und
  eine Position mit ihren Detailzeilen zusammenhalten.
- <a id="fr-007"></a>**FR-007**: Jede Seite ab Seite 2 MUSS den Kopf mit Titel „Inhalt“ und eine Fußzeile mit
  Versicherungsnehmer, Anzahl der Positionen, Mandatsnummer, Stand und „Seite n von m“ tragen.
  Gezählt werden nur die Seiten des Inhalts, beginnend mit 1. Der Versicherungsschein (Seite 1) und
  Leerseiten für beidseitigen Druck (036) haben keine Seitenzahl (Jochen 2026-12-29).
- <a id="fr-008"></a>**FR-008**: Alle Beträge MÜSSEN kaufmännisch auf ganze Euro gerundet erscheinen; bei
  optierenden Mandaten mit Kennzeichnung netto/brutto wie auf der Mandatsseite (018). Zeichen, die
  die Schrift des Dokuments nicht darstellen kann, werden durch „?“ ersetzt.
- <a id="fr-009"></a>**FR-009**: Die Daten der Vertrauensperson auf Seite 1 MÜSSEN aus ihrem Konto kommen und mit
  dem Abschluss der Version festgehalten werden (FR-012): bis #74 die Benutzerkennung (Konten
  haben keinen Anzeigenamen; Korrektur der Antwort „Anzeigename“ beim Planen, 2026-12-22);
  „Telefon Vertrauensperson“ bleibt leer, bis #74 Name und Kontaktdaten liefert. Die
  Benutzerkennung im Dokument ist eine personenbezogene Angabe der Vertrauensperson; sie wird mit
  dem Dokument aufbewahrt, und eine Auskunft an die Vertrauensperson umfasst sie.
- <a id="fr-010"></a>**FR-010**: Jede Seite MUSS eine Fläche für den Prüfcode der Version tragen; den QR-Code selbst
  füllt #73 (umgesetzt in 047). Auf Dokumenten aus der Zeit davor bleibt die Fläche leer.
- <a id="fr-011"></a>**FR-011**: Administratoren MÜSSEN Briefkopf (Webadresse, Geschäftsführer, Anschrift und Telefon
  der Geschäftsstelle, Vorstand mit 1. Vorsitzendem, Bankverbindung des Vereins) und die festen
  Texte (Satz zur Inhaltsversicherung, Hinweis § 35, Empfangsbestätigung) in den Einstellungen
  auf der Seite „Organisation“ pflegen können, mit Änderungsverlauf, erneuter Anmeldung und
  Sicherheitsereignis wie in 006. Ein Logo gehört nicht dazu. Längen wie im Datenmodell; nur
  druckbare Zeichen, Zeilenumbrüche nur in Anschrift, Vorstand und Texten; die drei festen Texte
  sind zum Speichern Pflicht; die IBAN des Vereins wird wie in 007 geprüft; Feldfehler statt
  stiller Korrektur. Pflichtangaben für die Vollständigkeit (FR-021): Anschrift und Telefon der
  Geschäftsstelle, Geschäftsführer, 1. Vorsitzender, Kontoinhaber, IBAN und Bank des Vereins;
  Webadresse und weitere Vorstandsmitglieder sind freiwillig. Die Seite markiert die
  Pflichtangaben und weist auf einen unvollständigen Briefkopf hin.
- <a id="fr-012"></a>**FR-012**: Das Dokument MUSS Briefkopf, Angaben der Vertrauensperson, Bankname mit BIC zur IBAN
  (aus dem Verzeichnis in Gebrauch, 007) und die Grenze für Schlepper so zeigen, wie sie beim
  Abschluss galten; mit dem gespeicherten Dokument (FR-002) bleiben sie erhalten.
- <a id="fr-013"></a>**FR-013**: Nach dem Abschluss einer Version MUSS die Mandatsseite das Dokument zum Ansehen (032
  FR-002), zum Drucken und zum Herunterladen anbieten; die Versionsliste (020) je Version ebenso. Drucken und Herunterladen
  stellen das gespeicherte Dokument nach einem Profil zusammen (036 FR-010).
- <a id="fr-014"></a>**FR-014**: Das Dokument DARF nur die zuständige Vertrauensperson abrufen; Administratoren,
  Geschäftsstelle und Exporteure nicht; fremde Mandate oder unbekannte Versionen sind „nicht
  vorhanden“ (001). Jeder Abruf MUSS im Lesezugriffsprotokoll stehen (ADR 0007) und zählt zur
  Lesegrenze wie das Lesen eines Mandats. Bei archivierten Mandaten bleibt es abrufbar; ab der
  Einschränkung nach 004 nicht mehr für die Vertrauensperson. Eine Auskunft nach Art. 15 DSGVO über
  ein Mandat umfasst die gespeicherten Dokumente.
- <a id="fr-015"></a>**FR-015**: Das Dokument MUSS verschlüsselt wie die Version gespeichert werden, gebunden an
  Mandat und Versionsnummer, und unveränderlich sein; die Datenbankrolle der Anwendung kann es
  nicht ändern (020 FR-006, FR-021). Die Schlüsselpflege verschlüsselt es mit. Vor jeder
  Auslieferung wird seine Prüfsumme verglichen; bei Abweichung oder Fehler beim Entschlüsseln wird
  nichts ausgeliefert, die Vertrauensperson erhält „Dokument beschädigt, bitte Administrator
  informieren“, und ein Sicherheitsereignis `DOCUMENT_INTEGRITY_FAILED` ohne Inhalte entsteht. Das
  Dokument ist Vertragsdokument (Art. 6 Abs. 1 lit. b und c DSGVO; Geschäftsbrief nach § 257 HGB
  bzw. § 147 AO) und bleibt bei der Kürzung nach 004 (X+4) vollständig erhalten; gelöscht wird es
  mit dem Mandat (X+11, Fehlanlage, Widerspruch, 020 FR-014) und nach einer Wiederherstellung aus
  einer Sicherung erneut, wenn fällig.
- <a id="fr-015a"></a>**FR-015a**: Versionen, die vor diesem Feature abgeschlossen wurden, MÜSSEN ihr Dokument
  einmalig im dann aktuellen Layout erhalten, sobald der Briefkopf vollständig ist (FR-021): beim
  Start oder, ohne Neustart, nachdem ein Administrator den vollständigen Briefkopf gespeichert hat.
  Gekürzte Versionen (004) erhalten keines, weil ihr Schnappschuss nicht mehr alles enthält. Die
  Release-Hinweise nennen das.
- <a id="fr-016"></a>**FR-016**: Die Prüfgrenzen (013) gelten beim Abschluss der Version (020); ein Dokument einer
  abgeschlossenen Version wird nicht wegen später geänderter Grenzen verweigert.
- <a id="fr-017"></a>**FR-017**: Positionen mit Maschinenangaben (011) MÜSSEN die Maschinenart „Mähdrescher“ wählen
  können. Administratoren MÜSSEN die Grenze für „Schlepper über …“ in den Einstellungen (Seite
  „Prüfgrenzen“) pflegen können, 0,01 bis 10.000.000,00 € mit zwei Nachkommastellen,
  Voreinstellung 50.000 €, mit Verlaufsfeld `TRACTOR_VALUE_LIMIT` wie die übrigen Prüfgrenzen; die
  Zeile auf Seite 1 nennt die Grenze.
- <a id="fr-018"></a>**FR-018**: Die festen Texte MÜSSEN bis zur ersten Änderung durch einen Administrator diesen
  Wortlaut haben (Jochen 2026-12-22):
  - Satz zur Inhaltsversicherung: „Inhaltsversicherung auf Gegenseitigkeit – der genaue
    Versicherungsumfang ist aus der aktuellen Satzung inkl. Sicherheitsvorschriften zu erfahren.“
  - Hinweis § 35: „Gemäß §35 unserer Satzungen sind die Versicherungssteuer und die
    Feuerschutzsteuer in den Beiträgen und Gebühren enthalten.“
  - Empfangsbestätigung: „Ich bestätige hiermit, dass ich die aktuelle Satzung, die
    Sicherheitsvorschriften, die Produktinformationen sowie das Beratungsprotokoll des
    Versicherungsvereins Buchheim erhalten habe.“
- <a id="fr-019"></a>**FR-019**: Das Dokument DARF keine aktiven Inhalte enthalten (kein JavaScript, keine Formulare,
  keine eingebetteten Dateien, keine Links). Es MUSS als Anhang mit dem Dateinamen
  `Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf` (ohne Namen des Mitglieds) und ohne
  Zwischenspeicherung im Browser oder Proxy ausgeliefert werden. Inhalte des Dokuments und des
  Briefkopfs DÜRFEN nicht in technischen Logs, Fehlermeldungen oder Sicherheitsereignissen
  erscheinen.
- <a id="fr-020"></a>**FR-020**: Beim Speichern des Briefkopfs und beim Ändern des Vereinsnamens MUSS VERA prüfen,
  dass Kopf (jede Seite) und Fuß (Seite 1) des Versicherungsscheins auf die Seite passen; sonst
  wird mit einem Hinweis abgelehnt, welcher Teil zu lang ist, und nichts gekürzt. Kopf und Fuß
  hängen nur von Vereinsname und Briefkopf ab, die Prüfung gilt damit für jedes Dokument.
  Administratoren MÜSSEN vor dem Speichern ein Probedokument mit erfundenen Daten und dem
  eingegebenen Briefkopf ansehen (032 FR-002) und herunterladen können; es wird nichts gespeichert. Beim Abschluss wird
  zusätzlich geprüft; passt etwas nicht, wird mit „Dokument konnte nicht erzeugt werden“ abgelehnt
  (FR-002).
- <a id="fr-021"></a>**FR-021**: Solange der Briefkopf eine Pflichtangabe (FR-011) nicht enthält, DÜRFEN keine
  Mandate angelegt und keine Versionen abgeschlossen werden (Jochen 2026-12-22: alle notwendigen
  Einstellungen vor dem ersten Mandat); die Vertrauensperson erhält einen Hinweis, dass ein
  Administrator den Briefkopf unter „Organisation“ pflegen muss.

### Key Entities

- **Versicherungsdokument**: Seite 1 Versicherungsschein, ab Seite 2 Inhalt; entsteht beim
  Abschluss einer Version und wird mit ihr gespeichert; unveränderlich.
- **Briefkopf**: Angaben des Vereins für Kopf und Fuß und die festen Texte; in den Einstellungen
  gepflegt; das Dokument zeigt den Stand beim Abschluss.
- **Zeilen „darunter“**: aus den Positionen abgeleitete Teilsummen von Summe 1 sowie von 2a und 2c
  zusammen (Erntewert-Arten, Maschinenart „Mähdrescher“, Fahrzeugart „Schlepper“ über der Grenze).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Der Abschluss einer Version mit 200 Positionen dauert mit Erzeugung des Dokuments
  höchstens 5 Sekunden; der Abruf des gespeicherten Dokuments höchstens 1 Sekunde.
- <a id="sc-002"></a>**SC-002**: Jeder Abruf des Dokuments einer Version liefert dieselbe Datei, auch nach Änderungen
  an Layout, Briefkopf, Einstellungen oder Stammdaten.
- <a id="sc-003"></a>**SC-003**: Gedruckt auf DIN A4 ohne Skalierung passen alle Seiten vollständig auf das Blatt;
  Seite 1 ist immer genau eine Seite.
- <a id="sc-004"></a>**SC-004**: Ein Product-Owner-Abgleich mit dem Beispiel des Altsystems ergibt dieselbe
  Reihenfolge der Blöcke auf Seite 1 und dieselbe Gliederung des Inhalts.
- <a id="sc-005"></a>**SC-005**: Kein Dokument enthält eine interne Bemerkung oder Werte eines fremden Mandats.

## Assumptions

- Das Dokument lässt sich herunterladen und seit 032 (#61) auch in VERA ansehen.
- Unterschrieben wird handschriftlich auf dem Ausdruck; die digitale Unterschrift kommt mit #59.
- Zusammenstellung, Anzahl und Leerseiten nach Druck- bzw. PDF-Profil kommen mit #71; bis dahin
  gibt es genau eine Zusammenstellung (Seite 1 und Inhalt).
- Das Abschreibungsdokument für Einzelstücke in 2c (#92) ist ein eigenes Feature, sobald die
  Vorlage vorliegt.
- Die Untergruppen des Toten Inventars im Altsystem (Bodenbearbeitung, Ernte, Transport,
  Innenwirtschaft, Werkstatt) entsprechen den Gruppen bzw. Maschinenarten, die VERA bereits kennt
  (011, 015); VERA erfindet keine weiteren.
- „Stand“ in der Fußzeile ist der Abschluss der Version (FR-002), nicht der Zeitpunkt des Abrufs.
- Das PDF entsteht mit der Bibliothek OpenPDF (nur Kernmodul, mit Prüfsummen und
  Schwachstellenscan, research R1).

## Out of Scope

- Digitale Unterschrift und Ablage unterschriebener Dokumente (#59, #60).
- PDF-Vorschau im Browser (#61, umgesetzt in 032), Druck- und PDF-Profile (#71), Anlagen zum Antrag (#72).
- QR-Prüfcode und seine Prüfung durch die Geschäftsstelle (#73, umgesetzt in 047).
- Pflege eigener Daten der Vertrauensperson (#74).
- Logo des Vereins im Briefkopf (später, z. B. mit #71).
- Abschreibungsdokument je Einzelstück (#92, Vorlage folgt).
- Versand des Dokuments per E-Mail.
