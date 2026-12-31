# Release-Hinweise

Hinweise für Betrieb und Verantwortliche zu Änderungen, die beim Einspielen einer neuen Version
Handlungen verlangen oder sichtbare Folgen haben. Je Feature ein Abschnitt, neueste zuerst.

## Feature 050 – Fragen an die Geschäftsstelle

**Grundlage**: specs/050-fragen-geschaeftsstelle, ADR 0045, Issue #68

- **Erst die Datenbankrolle ausrollen, dann VERA.** Neue Sammlung `office_questions`: `veraApp` braucht find, insert, update und remove, dazu
  createCollection, createIndex und listIndexes (`deploy/mongodb/app-role.js`, docs/operations/atlas-rolle-veraapp.md). Ohne die Rechte startet
  VERA nicht. `veraRetention` bleibt unverändert, `veraMaintenance` erbt die Rechte.
- Eine Vertrauensperson stellt eine Frage über „Häufige Fragen“ oder „Fragen an die Geschäftsstelle“ in der Mandatsliste, auf Wunsch mit Bezug zu einem
  eigenen Mandat mit abgeschlossener Version. VERA bestätigt den Eingang.
- **Geschäftsführer und Schreibkraft** sehen im Menü „Fragen“ mit der Zahl der wartenden, lesen alle Fragen, antworten und schließen ab. Vom Mandat sehen sie
  dort nur die Nummer. An jeder Antwort steht für die Geschäftsstelle, wer sie geschrieben hat; die Vertrauensperson liest nur „Geschäftsstelle“.
- Auf eine Antwort weist VERA die Vertrauensperson über ihrer Mandatsliste hin. Beide Seiten schreiben weiter, bis eine die Frage abschließt. VERA versendet
  keine E-Mail.
- Gelöscht wird zwei Jahre nach dem letzten Beitrag oder Abschluss. Wartende Fragen bleiben, bis sie jemand beantwortet oder abschließt.
- `reencrypt` verschlüsselt auch die Fragen neu und nennt ihre Zahl.
- Der Verantwortliche ergänzt das Verzeichnis der Verarbeitungstätigkeiten (docs/data-retention.md, Feature 050). Zum Risiko R-40 siehe
  docs/risk-acceptance.md.
- OpenAPI 1.52.0. Keine neuen Umgebungsvariablen und Abhängigkeiten.

## Feature 049 – Mandate an eine andere Vertrauensperson übergeben

**Grundlage**: specs/049-mandate-uebergeben, ADR 0044, Issue #75

- **Erst die Datenbankrolle ausrollen, dann VERA.** Neue Sammlung `mandate_transfers`: `veraApp` braucht find, insert und update, dazu
  createCollection, createIndex und listIndexes (`deploy/mongodb/app-role.js`, docs/operations/atlas-rolle-veraapp.md). Ohne die Rechte startet
  VERA nicht. `veraRetention` bleibt unverändert.
- Eine Vertrauensperson bietet einzelne, mehrere oder alle Mandate einer anderen an, über „Übergaben“ in der Mandatsliste oder „Mandat
  übergeben“ am Mandat. Dafür meldet sie sich erneut an und wählt einen Grund. Mandate mit offener Version oder offenem Entwurf muss sie vorher
  klären.
- **Die neue Person nimmt an oder lehnt ab.** Bis dahin sieht sie nur die Mandatsnummern, und die bisherige Person arbeitet weiter. Danach ist
  allein die neue zuständig. Mandatsnummer, Referenz des SEPA-Mandats, Versionen, Dokumente, Fotos, Schreiben, Rückfragen und Verlauf bleiben.
- **Ausfall einer Vertrauensperson**, etwa bei Tod: Ein Administrator sperrt das Konto. Danach bieten der Geschäftsführer oder ein
  Administrator die Mandate unter „Übergaben bei Ausfall“ einer oder mehreren anderen an. Hier gehen auch offene Versionen mit. Administratoren
  sehen dabei Nummern und Status, keine Namen von Mitgliedern.
- Die Geschäftsstelle bekommt je angenommener Übergabe eine Meldung „Übergabe“ mit Personen, Grund und Nummern.
- Ausgestellte Versicherungsscheine nennen weiter die Vertrauensperson, die sie abgeschlossen hat; erst die nächste Version nennt die neue.
- Der Verantwortliche ergänzt das Verzeichnis der Verarbeitungstätigkeiten (docs/data-retention.md, Feature 049). Zu den Risiken R-26, R-28
  und R-39 siehe docs/risk-acceptance.md.
- OpenAPI 1.51.0. Keine neuen Umgebungsvariablen und Abhängigkeiten.

## Feature 048 – „Sonstige“ Positionen vorschlagen und auswerten

**Grundlage**: specs/048-sonstige-positionen, ADR 0043, Issue #90

- **Vorschlagen**: Bei einer Position ohne Vorlage gibt es den Haken „Für alle Vertrauenspersonen vorschlagen“. Ohne Haken bleibt sie
  einmalig wie bisher. Vorgeschlagen werden Titel, Summe, Gruppe und Art, nie Betrag oder Bemerkungen.
- **Entscheiden**: Geschäftsführer und Administratoren sehen im Menü „Vorschläge“ mit der Zahl der offenen. Sie nehmen an (auch mit
  geändertem Titel), führen mit einer vorhandenen Vorlage zusammen oder lehnen mit Begründung ab. Wer zuerst entscheidet, entscheidet
  endgültig. Die Vertrauensperson sieht das Ergebnis über ihrer Mandatsliste und unter „Meine Vorschläge“.
- **Auswerten**: „Sonstige Positionen“ zeigt alle freien Positionen der laufenden Mandate mit Häufigkeit und Beträgen; gleich geschriebene
  bilden eine Zeile, ähnliche stehen beieinander. Aus welchem Mandat sie stammen, zeigt VERA nicht.
- **Zuordnen**: Eine oder mehrere Zeilen lassen sich einer vorhandenen oder neuen Vorlage zuordnen und wieder lösen. Das verknüpft nur:
  Mandate, Beträge, Fotos und Versicherungsscheine bleiben unverändert. Der Vollexport nennt die zugeordnete Vorlage.
- **Vor dem Einspielen**: Datenbankrolle `veraApp` um `position_template_proposals` und `position_assignments` ergänzen (lesen, einfügen,
  ändern, löschen), siehe docs/operations/atlas-rolle-veraapp.md. Ohne die Rechte startet VERA nicht.
- **Hinweis an die Vertrauenspersonen**: keine Namen von Mitgliedern in den Titel einer Position schreiben. Titel freier Positionen lesen jetzt
  auch Geschäftsführer und Administratoren (Risiko R-38).
- Der Verantwortliche ergänzt das Verzeichnis der Verarbeitungstätigkeiten (docs/data-retention.md, Feature 048).
- OpenAPI 1.50.0. Keine neuen Umgebungsvariablen und Abhängigkeiten.

## Feature 047 – Prüfcode als QR-Code

**Grundlage**: specs/047-pruefcode-qr, ADR 0042, Issue #73

- Jeder neue Versicherungsschein trägt auf jeder Seite einen QR-Code. Die Geschäftsstelle prüft ihn mit der Kamera des Smartphones, mit der
  Kamera in VERA oder mit einem Handscanner auf der neuen Seite „Prüfen“. VERA zeigt, ob der Schein zu einer abgeschlossenen Version gehört,
  und nennt die Eckdaten zum Vergleich mit dem Ausdruck. Prüfen dürfen „Geschäftsführer“ und „Schreibkraft“.
- Wer den Link ohne Rolle der Geschäftsstelle öffnet, erfährt nichts über das Mandat.
- **Bisherige Versicherungsscheine** bleiben ohne QR-Code, auch wenn man sie erneut ausgibt. Erst die nächste Version trägt einen.
- **Prüfcodes aus dem Altsystem** lassen sich mit Gesamtsumme und Anzahl der Positionen prüfen. Sie beweisen wenig (Risiko R-37); VERA sagt das
  bei jedem Ergebnis.
- **Vor dem Einspielen** im Secret-Dienst ablegen, nie in Repository, Ticket oder Chat (docs/operations/maintenance.md, „Prüfcodes“):
  - `VERA_CHECK_CODE_KEY`: neuer, eigener Zufallsschlüssel, mindestens 256 Bit, Base64. **Ohne ihn starten VERA, Wartungswerkzeug und
    Löschlauf nicht.** Eine Kopie getrennt verwahren: Geht er verloren, lassen sich gedruckte QR-Codes nicht mehr prüfen.
  - `VERA_LEGACY_CHECK_SECRET`: Geheimnis der Prüfcodes des Altsystems. Ohne es ist nur die Prüfung alter Codes nicht verfügbar.
  - `VERA_CHECK_CODE_PREVIOUS_KEYS`: erst nach einem Schlüsselwechsel nötig.
- `VERA_PUBLIC_ORIGIN` muss die endgültige Adresse nennen. Sie steht in jedem gedruckten QR-Code; zieht VERA später um, führt der Link ins
  Leere, und es bleiben Kamera in VERA und Handscanner.
- Seiten erlauben jetzt die eigene Kamera (`Permissions-Policy: camera=(self)`). Setzt ein vorgeschalteter Proxy diesen Header selbst, dort
  anpassen. Bilder der Kamera verlassen den Browser nicht.
- OpenAPI 1.49.0. Neue Abhängigkeiten: ZXing `core` 3.5.4 (Server) und `qr` 0.7.2 (Browser). Keine neuen Rechte der Datenbankrollen.

## Feature 046 – Meldungen an die Geschäftsstelle

**Grundlage**: specs/046-geschaeftsstelle-meldungen, ADR 0041, Issues #78 und #62

- Schließt eine Vertrauensperson eine Version ab, steht sie bei der Geschäftsstelle unter „Meldungen“: neues Mandat, Übernahme aus dem
  Altsystem, Erhöhung, Reduzierung oder Datenänderung, mit Summen vorher und nachher und dem Versicherungsschein dieser Version. Auch
  Kündigung, Ausschluss, ihre Aufhebung und gelöschte Mandate werden gemeldet; ein Mandat, das auf 0,00 € gesetzt wurde, erscheint als
  Reduzierung und nach einer Rücknahme mit dem Hinweis, dass diese Version aufgehoben ist. Einzelne Positionen, Bemerkungen, Fotos und Schreiben
  sieht die Geschäftsstelle nicht.
- **Zwei neue Rollen**: „Geschäftsführer“ liest, erledigt Meldungen und stellt Rückfragen; „Schreibkraft“ liest nur. Beide lassen sich
  mit jeder anderen Rolle verbinden, auch mit „Administrator“. Niemand kann sie sich selbst geben.
- **Rückfragen**: Der Geschäftsführer schreibt eine Rückfrage zu einer Meldung. Die Vertrauensperson sieht über ihrer Mandatsliste einen
  Hinweis und antwortet am Mandat; danach ist die Meldung wieder „neu“.
- **Unterschriebener Versicherungsschein**: Hat die Vertrauensperson ihn am Mandat abgelegt, steht er auch an der Meldung zu dieser Version,
  mit allen eingescannten Seiten. Andere unterschriebene Dokumente sieht die Geschäftsstelle nicht. Das Ablegen meldet VERA nicht eigens.
- Benachrichtigt wird nur in VERA: Das Menü zeigt die Zahl der neuen Meldungen. E-Mails gibt es nicht. Abschlüsse vor dem Einspielen
  werden nicht nachgemeldet.
- **Vor dem Einspielen**: Datenbankrolle `veraApp` um `office_notices` und `mandate_queries` ergänzen (lesen, einfügen, ändern,
  löschen), `veraRetention` um `mandate_queries` (lesen, löschen), siehe docs/operations/atlas-rolle-veraapp.md. Ohne die Rechte startet
  VERA nicht.
- **Nach dem Einspielen**: Ein Administrator vergibt die Rollen unter „Verwaltung“ → „Konten und Rollen“.
- Der Verantwortliche ergänzt das Verzeichnis der Verarbeitungstätigkeiten (docs/data-retention.md). Auflage aus R-36:
  die Rollen nur an Personen der Geschäftsstelle geben und jährlich prüfen.
- Behoben: Einem Konto ließen sich nicht mehr als drei Rollen zugleich geben.
- OpenAPI 1.48.0. Keine neuen Umgebungsvariablen und Abhängigkeiten.

## Feature 044 – Unterschriebene Dokumente am Mandat

**Grundlage**: specs/044-unterschriebene-dokumente, ADR 0039, Issue #60

- **Erst die Datenbankrollen ausrollen, dann VERA.** Neue Sammlung `signed_documents`: `veraApp` braucht find, insert, update und
  **remove**, dazu createCollection, createIndex und listIndexes; `veraRetention` braucht find und remove
  (`deploy/mongodb/app-role.js`, `deploy/mongodb/retention-role.js`, Anleitung docs/operations/atlas-rolle-veraapp.md). Ohne die Rechte
  startet VERA nicht, und der Löschlauf bricht ab.
- Auf der Mandatsseite gibt es den Bereich „Unterschriebene Dokumente“. Dort lassen sich eingescannte oder fotografierte Dokumente
  ablegen, ansehen, herunterladen und entfernen: Versicherungsschein, SEPA-Lastschriftmandat, Empfangsbestätigung, Beratungsprotokoll und
  „Sonstiges“ mit eigener Bezeichnung. Ein Versicherungsschein gehört immer zu einer abgeschlossenen Version.
- Erlaubt sind PDF bis 20 Seiten, JPEG und PNG, höchstens 10 MB. Passwortschutz, Skripte und Anhänge werden abgewiesen. Je Mandat sind
  200 Dokumente und zusammen 200 MB möglich, je Vertrauensperson und Tag 100 Vorgänge.
- **Am archivierten Mandat** lässt sich bis 31.12. X+3 nachreichen; Nachgereichtes ist nur 24 Stunden lang entfernbar.
- **Aufbewahrung**: Versicherungsschein und SEPA-Lastschriftmandat zehn Jahre nach Vertragsende, die übrigen Arten drei Jahre. Der
  Löschlauf entfernt sie von selbst.
- In VERA selbst unterschreiben kann man weiterhin nicht. Mit VERA erzeugte Dokumente werden nicht von selbst abgelegt.
- Das Öffnen eines Mandats zählt jetzt zwei Lesezugriffe statt einem (Grenze unverändert 300 je 10 Minuten).
- **Das Original auf Papier aufbewahren.** VERA prüft keine Unterschrift, und bis zur Archivierung lässt sich ein Dokument entfernen
  (Risiko R-34, akzeptiert mit dieser Auflage). Die Vertrauenspersonen müssen das wissen.
- Der Verantwortliche ergänzt das Verzeichnis der Verarbeitungstätigkeiten (docs/data-retention.md, Feature 044).
- Dialoge mit einer Auswahlliste schließen sich nicht mehr, wenn in der Liste die Eingabetaste gedrückt wird.
- OpenAPI 1.47.0. Keine Änderung an Umgebungsvariablen, Abhängigkeiten und Content-Security-Policy.

## Feature 045 – Gekündigtes Mandat vorzeitig auf 0,00 € setzen

**Grundlage**: specs/045-mandat-auf-null-setzen, ADR 0040, Issue #94

- Bei einem gekündigten Mandat gibt es im Abschnitt „Kündigung“ die Schaltfläche „Auf 0,00 € setzen …“. Sie schließt in einem Schritt eine
  neue Version ohne Positionen ab. Der Dialog und der Versicherungsschein nennen, ab wann kein Versicherungsschutz mehr besteht.
  Unterschrieben wird auf Papier; VERA prüft die Unterschrift nicht.
- **Beitragseinzug**: Gilt die Version spätestens am Stichtag für Reduzierungen (Voreinstellung Ende Februar), steht das Mandat für dieses
  Jahr weder in der Einzugsdatei noch auf der Liste der Mandate ohne Lastschrift. Gilt sie erst danach, ist der Beitrag trotzdem fällig;
  der Dialog sagt es vorher. Das gilt auch nach einer Kündigung durch den Erwerber.
- **Rücknahme der Kündigung**: Die vorige Version gilt wieder ab ihrem ursprünglichen „gültig ab“, mit allen Positionen und Fotos, und der
  volle Beitrag ist fällig. Die Version über 0,00 € bleibt als „aufgehoben“ sichtbar. „Kündigung irrtümlich erfasst“ wirkt ebenso.
- Bis zu einer Rücknahme lassen sich weder eine neue Version noch ein Wechsel des Versicherungsnehmers beginnen; Stammdaten bleiben änderbar.
- Auch wenn ein Mandat auf dem bisherigen Weg auf 0,00 € reduziert wird, nennt der neue Versicherungsschein das Ende des Schutzes. Solche
  Mandate stehen weiter auf der Liste.
- Der Export kennt zusätzlich `AUF_NULL_GESETZT`, `version.aufgehoben`, `aufgehobenAm` und `aufhebungsgrund`.
- OpenAPI 1.46.0. Keine Änderung an Datenbankrollen, Umgebungsvariablen, Abhängigkeiten und Content-Security-Policy.

## Feature 043 – Informationsblatt im EU-Layout

**Grundlage**: specs/043-informationsblatt-eu, ADR 0038

- Das Produktinformationsblatt erscheint im Standardformat der Durchführungsverordnung (EU) 2017/1469: Titel, neun feste
  Überschriften, zwei Spalten, farbige Bildzeichen. Es ist auch in Schwarz-Weiß lesbar und nennt keine Angaben zum Mitglied.
- **Nach dem Einspielen**: Ein Administrator füllt unter „Verwaltung“ → „Anlagen zum Antrag“ die 14 Felder des Blattes aus und
  veröffentlicht es. VERA bringt keine Texte mit. Eine vorhandene Textfassung gilt bis dahin weiter, zu früher abgeschlossenen
  Versionen auch danach.
- Zwei Seiten sind die Regel. Ein Blatt mit mehr als drei Seiten lässt sich nicht veröffentlichen.
- Neu unter „Verwaltung“ → „Organisation“: „Zulassungsnummer (freiwillig)“. Sie steht sofort im Kopf jedes ausgegebenen Blattes.
- Den Inhalt verantwortet der Verein und lässt ihn rechtlich prüfen.
- OpenAPI 1.44.0. Keine Änderung an Datenbankrollen, Umgebungsvariablen, Abhängigkeiten und Content-Security-Policy.

## Seitenzahl im Versicherungsschein

- Die Fußzeile zählt nur noch die Seiten des Inhalts: Die erste heißt „Seite 1 von m“ statt „Seite 2 von m“. Der Versicherungsschein
  selbst und Leerseiten für beidseitigen Druck haben wie bisher keine Seitenzahl.
- Bereits gespeicherte Dokumente abgeschlossener Versionen bleiben unverändert und behalten ihre alte Zählung.
- Füllten die Positionen eine Seite genau bis zum Ende, stand in der Fußzeile eine Seite zu viel, zum Beispiel „Seite 2 von 3“ auf
  der letzten von zwei Seiten. Jetzt stimmt die Zahl. Es fehlte dabei nie eine Seite.
- Keine Änderung an OpenAPI, Datenbankrollen und Umgebungsvariablen.

## Häufige Fragen – Nebenversicherung

**Grundlage**: specs/038-faq (FR-012)

- Die mitgelieferten Fragen erklären jetzt unter „Versicherungsumfang“, was eine Nebenversicherung ist. Es sind damit 17.
- **Wurden die häufigen Fragen schon geändert**, erscheint die neue Frage nicht von selbst; ein Administrator ergänzt sie dann
  unter Verwaltung → „Häufige Fragen“.
- Keine Änderung an OpenAPI, Datenbankrollen und Umgebungsvariablen.

## Fehlerbehebung – erneute Anmeldung scheiterte gelegentlich

- Nach richtigem Passwort meldete „Mit Passkey bestätigen“ manchmal „Die Anmeldung war nicht möglich“, vor allem unter
  Last. Eine gleichzeitig laufende Anfrage hatte den Passwortschritt in der Sitzung überschrieben. Jetzt speichert jede
  Anfrage nur noch, was sie selbst an der Sitzung geändert hat.
- Laufende Sitzungen bleiben beim Einspielen gültig. Keine Änderung an OpenAPI, Datenbankrollen und Umgebungsvariablen.

## Feature 042 – Wechsel des Versicherungsnehmers

**Grundlage**: specs/042-versicherungsnehmer-wechsel, ADR 0037, Issue #83

- Auf der Mandatsseite gibt es „Versicherungsnehmer wechseln“, sobald Version 1 abgeschlossen ist: für Hofübergabe und Erbfall, mit
  Tag des Übergangs und den Angaben des neuen Versicherungsnehmers. Mandatsnummer, „Mitglied seit“, Positionen, Fotos und Historie
  bleiben. Der Wechsel gehört zur nächsten Version und gilt erst mit ihrem Abschluss; bis dahin lässt er sich ändern oder
  zurücknehmen.
- Der Abschluss verlangt „Unterlagen ausgehändigt am“ für den neuen Versicherungsnehmer. Das Datum lässt sich wie das erste
  berichtigen. Einen Widerspruch gibt es nach einem Wechsel nicht mehr.
- Nach einer Hofübergabe lässt sich eine **außerordentliche Kündigung durch den Erwerber** erfassen, mit sofortiger Wirkung oder zum
  Jahresende, innerhalb der Frist. **Die Kündigung „wegen Todesfalls“ entfällt**: Erben treten in den Vertrag ein und kündigen regulär.
- **Beitragseinzug**: Das Jahr des Wechsels zahlt der neue Versicherungsnehmer, frühere Jahre der bisherige. Kündigt der Erwerber
  außerordentlich, zahlt der bisherige den vollen Jahresbeitrag. Der neue erteilt ein eigenes SEPA-Lastschriftmandat; Referenz bleibt
  die Mandatsnummer, Unterschriftsdatum ist der Tag des Abschlusses. Die Einzugsermächtigung des bisherigen lässt sich beim Wechsel
  auf der Mandatsseite widerrufen.
- Solange eine Kündigung des Erwerbers gilt, ist kein Ausschluss wegen Nichtzahlung möglich, weil sonst der Falsche zahlte.
- Neu unter Verwaltung: „Sonderkündigung“ legt fest, wie viele Monate der Erwerber hat (Voreinstellung und Mindestmaß 1 Monat).
- Export: neue Vorgänge `VERSICHERUNGSNEHMER_GEWECHSELT` und `WECHSEL_ZURUECKGENOMMEN`, neue Felder `versicherungsnehmerwechsel.*` im
  Verlauf, neue Werte von `beendigung.art` statt `KUENDIGUNG_TOD`.
- Die mitgelieferte Antwort zu „Was kann ich ohne neue Version ändern?“ nennt den Wechsel. **Wurden die häufigen Fragen schon
  geändert**, passt ein Administrator sie unter Verwaltung → „Häufige Fragen“ selbst an.
- OpenAPI 1.43.0. Keine Änderung an Datenbankrollen, Umgebungsvariablen und Content-Security-Policy.

## Feature 041 – Anlagen zum Antrag

**Grundlage**: specs/041-anlagen-antrag, ADR 0036, Issue #72

### Vor dem Einspielen

- **Datenbankrolle `veraApp` ergänzen**: neue Sammlung `annex_texts` (find, insert; kein Ändern, kein Löschen). Ohne das Recht startet
  VERA, aber die Seite „Anlagen zum Antrag“ und jede Ausgabe mit Anlage scheitern. Anleitung:
  docs/operations/atlas-rolle-veraapp.md.
- OpenAPI 1.42.0. Keine neue Abhängigkeit und keine neue Umgebungsvariable.

### Nach dem Einspielen

- **VERA bringt keine Texte mit.** Ein Administrator trägt die Texte des Vereins unter „Verwaltung“ → „Anlagen zum Antrag“ ein, sieht
  sie als Probedokument an und veröffentlicht sie. Bis dahin meldet VERA beim Ausgeben, dass der Text fehlt.
- Das SEPA-Lastschriftmandat braucht außerdem Name und Gläubiger-ID aus „Verwaltung“ → „Beitragseinzug“.
- Für Verbraucher schreibt § 4 VVG-InfoV beim Produktinformationsblatt ein festes Format mit Bildzeichen vor (Durchführungsverordnung
  (EU) 2017/1469). Dieses Format druckt VERA seit Feature 043, siehe oben.

### Sichtbare Änderungen

- „Drucken …“ und „Dokument herunterladen (PDF)“ bieten neben den Profilen jedes Dokument einzeln an: Versicherungsschein, Inhalt,
  Produktinformationsblatt, Beratungsprotokoll, Empfangsbestätigung, Datenschutzinformation und SEPA-Lastschriftmandat.
- Eigene Druck- und PDF-Profile können Anlagen enthalten. Die vorgegebenen Profile bleiben, wie sie sind.
- VERA setzt Name, Anschrift und Mandatsnummer ein, beim SEPA-Lastschriftmandat auch Konto und Zahlungsempfänger. Es erscheint nur,
  wenn eine Einzugsermächtigung vorliegt.
- Jede Veröffentlichung ist eine neue Fassung. Zu einer Version erscheint die Fassung, die bei ihrem Abschluss galt; die Fußzeile nennt
  sie. Das SEPA-Lastschriftmandat nimmt immer den heutigen Stand.
- Das Formular „Zahlungsweise“ des Altsystems entfällt.

### Für Entwickler

- Neues Modul `annex`; E2E-Konten bis `e2e.139` und `e2eadmin.31`, neu `us61-anlagen-zum-antrag`.

## Feature 040 – Erinnerung an die Überprüfung der Versicherungssummen

**Grundlage**: specs/040-erinnerung-ueberpruefung, ADR 0035, Issue #82

- „Meine Mandate“ nennt die Zahl der Mandate, deren Versicherungssummen zu überprüfen sind, und führt zu einer Liste mit dem
  Grund. Auf der Mandatsseite steht derselbe Hinweis. Von dort legt die Vertrauensperson eine neue Version an oder hält mit
  einem Vermerk fest, dass die Summen überprüft sind und bleiben.
- VERA erinnert 5 Jahre nach dem Abschluss der letzten Version und 1 Jahr nach „Überprüft, keine Änderung“. Administratoren
  ändern beide Fristen und die Abweichung des Erntewerts (20 %) unter Verwaltung → „Überprüfung der Summen“.
- **Nach dem Einspielen können viele Mandate zugleich fällig sein**, weil die Frist auch für vorhandene Versionen gilt. Wer das
  nicht möchte, stellt vorher eine längere Frist ein.
- Der Hinweis wegen veränderter Getreidepreise wirkt erst, wenn der Abruf der LfL-Preise eingeschaltet ist und mindestens zwei
  Ausgaben übernommen sind (R-21).
- Tag und Vermerk stehen im Änderungsprotokoll und im Vollexport (neuer Vorgang `SUMMEN_UEBERPRUEFT`, neue Felder
  `summenUeberprueftAm` und `summenUeberprueftVermerk`). Der Export an die Finanzbehörde bleibt gleich.
- OpenAPI 1.41.0. Keine Änderung an Datenbankrollen, Umgebungsvariablen und Content-Security-Policy.

## Fehlerbehebung – Serverfehler bei gleichzeitigem Speichern

- Trafen zwei Speichervorgänge auf dieselben Daten und dauerte der erste länger als etwa eine Zehntelsekunde, bekam der
  zweite einen Serverfehler (500). Gespeichert wurde dabei nichts Falsches. Jetzt wartet VERA bis zu 5 Sekunden auf den
  ersten Vorgang und speichert dann oder meldet wie bisher, dass sich die Daten inzwischen geändert haben.
- Das gilt auch für das Widerrufen eines Einladungscodes, die Änderung des Passworts und das Ersetzen eines Mandats bei
  der Übernahme aus dem Altsystem; dort gab es bisher keinen zweiten Versuch.
- Keine Änderung an OpenAPI, Datenbankrollen und Umgebungsvariablen.

## Feature 039 – Datum der Aushändigung berichtigen

**Grundlage**: specs/039-aushaendigung-berichtigen, Issue #176

- Auf der Mandatsseite gibt es „Aushändigung berichtigen“, sobald Version 1 mit einem Datum abgeschlossen ist. Die
  Vertrauensperson gibt das richtige Datum und eine Begründung an; die Nachfrage nennt altes und neues Datum und was sich
  für einen Widerspruch ändert. Danach zählt das neue Datum.
- Erlaubt sind dieselben Tage wie beim Abschluss von Version 1. Das geht auch, wenn die Widerspruchsfrist abgelaufen oder
  das Mandat gekündigt oder archiviert ist. Mandate ohne Datum, etwa aus dem Altsystem, bekommen auch so keines.
- Altes und neues Datum und die Begründung stehen im Änderungsprotokoll und im Vollexport (neuer Vorgang
  `AUSHAENDIGUNG_BERICHTIGT`, neues Feld `unterlagenAusgehaendigtBegruendung`). Der Export an die Finanzbehörde bleibt
  gleich.
- Der Dialog „Version abschließen“ und die mitgelieferte Antwort zu „Was kann ich ohne neue Version ändern?“ nennen die
  Berichtigung. **Wurden die häufigen Fragen schon geändert**, bleibt dort der alte Satz stehen; ein Administrator passt ihn
  dann unter Verwaltung → „Häufige Fragen“ an.
- OpenAPI 1.40.0. Keine Änderung an Datenbankrollen, Umgebungsvariablen und Content-Security-Policy.

## Feature 038 – Häufige Fragen

**Grundlage**: specs/038-faq, Issue #67

- Vertrauenspersonen finden im Hauptmenü „Häufige Fragen“: 16 mitgelieferte Fragen zu Umsatzsteuer, Erntewerten,
  Versicherungsschein und Versionen sowie Sitzung und Entwürfen.
- Administratoren ändern, ergänzen, ordnen und entfernen die Fragen unter Verwaltung → „Häufige Fragen“, mit erneuter
  Anmeldung. Der Verlauf steht auf der Seite „Organisation“.
- **Nach dem Einspielen** sollten Administratoren die mitgelieferten Texte lesen und bei Bedarf an den Verein anpassen.
  Nach der ersten Änderung bleiben die Texte, wie sie sind; neue Versionen von VERA ändern sie nicht mehr.
- OpenAPI 1.39.0. Keine Änderung an Datenbankrollen, Umgebungsvariablen und Content-Security-Policy.

## Feature 037 – Auswahllisten für Versicherungspositionen

**Grundlage**: specs/037-auswahllisten-positionen, ADR 0034, Issue #89

### Vor dem Einspielen

- **Datenbankrolle `veraApp` ergänzen**, sonst startet VERA nicht: neue Sammlungen `position_templates` (find, insert, update)
  und `position_template_history` (find, insert). Anleitung: docs/operations/atlas-rolle-veraapp.md.
- OpenAPI 1.38.0: neue Aufrufe unter `/api/position-templates` und `/api/admin/position-templates`; Positionen haben
  zusätzlich `templateId`.
- Der Vollexport enthält zu jeder Position mit Vorlage zusätzlich das Feld `vorlage`. Der Export an die Finanzbehörde bleibt
  gleich.

### Nach dem Einspielen

- Der Katalog ist zuerst leer. Ein Administrator übernimmt unter „Verwaltung“ → „Positionsvorlagen“ mit „Liste des Altsystems
  übernehmen“ 378 Vorlagen oder legt eigene an. Ohne Vorlagen ändert sich beim Erfassen nichts.

### Sichtbare Änderungen

- Beim Hinzufügen einer Position lässt sich eine Vorlage suchen und auswählen. Sie füllt Titel, Art, Summe, Raum oder Stall
  und Eigenschaften aus; alles bleibt änderbar. Freie Positionen sind weiter möglich.
- Eine Position merkt sich ihre Vorlage, auch in einem fortgesetzten Entwurf. Spätere Änderungen am Katalog ändern keine
  bestehende Position.
- Bei der Übernahme eines Mandats aus dem Altsystem erhält jede Position die Vorlage ihrer Artikelnummer. Dafür muss die
  Liste vorher übernommen sein; bereits übernommene Mandate werden nicht nachträglich verknüpft.

## Feature 036 – Druck- und PDF-Profile

**Grundlage**: specs/036-druck-pdf-profile, ADR 0033, Issue #71

### Vor dem Einspielen

- **Datenbankrollen neu einspielen** (`deploy/mongodb/app-role.js`, docs/operations/atlas-rolle-veraapp.md): neue Sammlung
  `trusted_person_output_profiles` (Lesen, Einfügen, Ändern; kein Löschen). Ohne das Recht lassen sich Versicherungsscheine
  weder drucken noch herunterladen.
- OpenAPI 1.37.0. Keine neue Abhängigkeit und keine neue Umgebungsvariable.

### Sichtbare Änderungen

- Neben „Versicherungsschein ansehen“ steht „Drucken …“. Es fragt nach dem Druckprofil und druckt ohne Umweg über eine Datei.
  Vorausgewählt ist „Gesamtausdruck“: 3× Versicherungsschein, 2× Inhalt.
- „Dokument herunterladen (PDF)“ fragt nach dem PDF-Profil. Der Standard liefert dieselbe Datei wie bisher.
- „Einstellungen“ hat den Abschnitt „Druck- und PDF-Profile“: Favorit und Standard wählen, eigene Profile anlegen, Leerseiten
  für beidseitigen Druck einschalten. Den beidseitigen Druck selbst stellt man im Druckdialog ein.
- Drucken und Herunterladen des Versicherungsscheins zählen auch aus der Vorschau je als eigener Lesezugriff.

### Für Entwickler

- E2E-Konten bis `e2e.128`, neu `us56-druck-pdf-profile`.

## Feature 035 – Monitoring

**Grundlage**: specs/035-monitoring, ADR 0032, Issue #65

- Ohne neue Einstellung ändert sich nichts. Messwerte einschalten: `VERA_MONITORING_PORT` und `VERA_MONITORING_TOKEN`; den Anschluss nie
  veröffentlichen.
- Logzeilen nennen keine Konto-ID mehr (`userId`, `user.id`, `account`). Auswertungen darauf umstellen: Die Korrelations-ID führt zum
  Ereignis in `security_events`.
- Dashboard mit Log (Loki), Alarme und die Vorlage für Splunk: docs/operations/monitoring.md. Alarme benachrichtigen noch niemanden (P-22).
- Keine Änderung an Datenbank, Datenbankrollen und OpenAPI.

## Feature 034 – Warnung vor weiterer Einzugsdatei nach Umstellung des Wirtschaftsjahres

**Grundlage**: specs/034-warnung-wirtschaftsjahr, Issue #132

- „Beitragseinzug“ warnt jetzt auch vor früheren Dateien, deren Wirtschaftsjahr sich mit dem gewählten überschneidet, zum
  Beispiel nach einer Umstellung von 01.01. auf 01.07. Ohne Bestätigung entsteht keine Datei.
- Die Warnung nennt je früherer Datei auch die Formatversion und den Fälligkeitstag.
- Vor dem Einspielen ist nichts zu tun. Die Beträge ändern sich nicht.

## Feature 033 – Mandatsanlage mit Entwurf und Aushändigung

**Grundlage**: specs/033-mandatsanlage-aushaendigung, Issue #163

- „Neues Mandat“ fragt keine Versicherungssummen mehr ab. Nach der Anlage stehen alle auf 0,00 €; 5 bis 7 werden in der
  Version in Bearbeitung eingetragen.
- „Unterlagen ausgehändigt am“ steht nicht mehr im Mandatsformular. Der Dialog „Version abschließen“ verlangt es bei
  Version 1; danach ist es nicht mehr änderbar (seit Feature 039 mit Begründung). Bei Mandaten aus dem Altsystem wird es nicht abgefragt, dort gibt es
  keinen Widerspruch. Das gilt auch für schon früher übernommene Mandate mit offener Version 1; sie werden beim
  ersten Start erkannt. Nur in VERA angelegte und vorher durch eine Datei ersetzte Mandate werden noch gefragt.
- Neu unter Verwaltung: „Aushändigung der Unterlagen“ legt fest, wie viele Tage das Datum höchstens vor dem Abschluss
  liegen darf, mit Gültigkeitsdatum. Voreinstellung: 20 Tage.
- Die Überschrift der Mandatsseite nennt Mandatsnummer und Name oder Firma.
- OpenAPI 1.36.0. Keine Änderung an Datenbankrollen, Umgebungsvariablen und Content-Security-Policy.

## Feature 032 – Vorschau für Dokumente und Bilder

**Grundlage**: specs/032-dokumentvorschau, ADR 0031, Issue #61

### Vor dem Einspielen

- **Die Vorschau arbeitet ab Chrome und Edge 125, Safari 18 und dem aktuellen Firefox ESR.** In älteren Browsern verweist
  VERA auf das Herunterladen.
- OpenAPI 1.35.0: `GET /api/mandates/{mandateId}/versions/{number}` liefert zusätzlich `mandateNumber`.
- Keine Änderung an Datenbank, Datenbankrollen, Umgebungsvariablen und Content-Security-Policy.
- VERA liefert zusätzlich Schriften und Bilddekoder unter `/assets/pdfjs-<Version>/` aus.

### Sichtbare Änderungen

- „Versicherungsschein ansehen“ öffnet das Dokument einer abgeschlossenen Version in VERA, ohne dass eine Datei auf dem Gerät
  entsteht: in der Versionsleiste, in der Versionsliste und auf der Seite der Version. Blättern, Zoomen, Drehen,
  Drucken und Herunterladen sind dort möglich.
- „Drucken“ in der Vorschau druckt immer alle Seiten ungedreht in Originalgröße auf DIN A4, mit 300 dpi. Im Druckdialog
  „Tatsächliche Größe“ oder 100 % lassen. Safari vor 18.2 kann zusätzliche Ränder drucken; dann die Datei herunterladen und
  dort drucken.
- Ein Klick auf ein Kündigungs- oder Rücknahmeschreiben öffnet es in VERA, statt es herunterzuladen. „Herunterladen“ steht
  daneben. Links, Formulare und Skripte im Schreiben sind in der Anzeige wirkungslos. Kann VERA eine Seite nicht sicher
  vollständig darstellen, steht an ihr ein Hinweis, und VERA druckt das Schreiben nicht.
- Ein Klick auf das kleine Foto einer Position öffnet das große in VERA statt in einem neuen Tab. Zoomen, Drehen, Drucken
  und Herunterladen sind dort möglich; die Datei heißt `Foto-<Mandatsnummer>.jpg`.
- Administratoren sehen sich das Probedokument zum Briefkopf und zum ausgewählten Logo in VERA an, bevor sie speichern:
  „Probedokument ansehen“ und „Probedokument mit diesem Logo ansehen“. Bei ungültigen Angaben stehen die Fehler am Feld, und
  nichts öffnet sich. Das Herunterladen steht daneben.
- Lässt sich ein Schreiben wegen einer Störung nicht laden, nennt VERA das jetzt so, statt um Prüfung der Eingabe zu bitten.
- Jedes Öffnen eines Versicherungsscheins oder Schreibens steht wie ein Download als Lesezugriff im Protokoll und zählt zur
  Grenze der Lesezugriffe. Fotos gehören wie bisher zum Öffnen des Mandats.
- Das Herunterladen bleibt daneben. In der Versionsliste heißt es „Herunterladen (PDF)“ statt „Dokument (PDF)“. Das steht
  auch so auf dem Ausdruck der Mandatsseite, sonst sind Ausdrucke unverändert.
- Ist die Grenze der Lesezugriffe erreicht, nennt VERA jetzt auch beim Herunterladen diesen Grund.
- Die Warnung vor dem Sitzungsende steht oben über allem, auch über einem offenen Dialog. Die Seite bleibt bedienbar.

### Für Entwickler

- Neues Paket: `pdfjs-dist` 6.5.438. Kürzere Fristen für Sicherheitslücken: docs/operations/dependency-updates.md.
- `npm run check` enthält zusätzlich `check:pdfjs`.
- E2E-Konten bis `e2e.120` und `e2eadmin.25`.
- Die Prüfdateien der Vorschau laufen in der CI zusätzlich in Firefox (`us53-vorschau-pruefdateien`).

## Feature 031 – Einheitliches Erscheinungsbild

**Grundlage**: specs/031-erscheinungsbild, ADR 0030, Issue #146

### Vor dem Einspielen

- **Älteste unterstützte Browser sind Chrome 111, Safari 16.4 und Firefox 128.** Ältere zeigen die Gestaltung
  unvollständig. VERA lässt sich dort weiter bedienen, und Rechte und Eingaben prüft wie bisher der Server.
- Keine Änderung an OpenAPI, Datenbank, Datenbankrollen, Umgebungsvariablen und Content-Security-Policy.

### Sichtbare Änderungen

- Alle Seiten haben einheitliche Farben, Schriftgrößen und Abstände. Abläufe, Texte und Rechte sind gleich
  geblieben.
- Die Kopfzeile zeigt Logo, Titel, Menü und „Abmelden“ voneinander abgesetzt; der Menüpunkt der aktuellen Seite ist
  hervorgehoben.
- Anmeldung, Kontoanlage und Zurücksetzen des Zugangs stehen in einer schmalen Spalte. Wird ein neues Passwort
  abgelehnt, steht der Grund direkt am Feld.
- Rückfragen und kurze Dialoge sind Fenster über der gesperrten Seite: Abmelden, Löschen, Kündigung, Rücknahme,
  Ausschluss, Widerspruch, Version abschließen, ungespeicherte Änderungen und die Rückfragen der Verwaltung. Ein Klick
  daneben schließt sie nicht. Eingabe- und Escape-Taste wirken wie bisher.
- Endgültige Aktionen haben ein eigenes Zeichen, einen stärkeren Rand und Abstand zu „Abbrechen“. „Kündigung erfassen“
  gehört nur dazu, wenn das Mandat sofort archiviert wird, „Abmelden“ nur, wenn Eingaben verloren gehen.
- Mandat, frühere Versionen und Mandatsformular sind in Abschnitte gegliedert. Angaben stehen auf breiten Bildschirmen
  nebeneinander, Beträge untereinander und rechtsbündig. Der Status steht als Marke unter der Mandatsnummer.
- Die Positionsliste ist enger: Titel und Betrag stehen in einer Zeile, die Überschrift der Versicherungssumme bleibt auf
  breiten Bildschirmen beim Scrollen stehen. Bemerkungen behalten ihre Zeilenumbrüche.
- „Foto hinzufügen“ und „Foto ersetzen“ sind Schaltflächen ohne die Angabe des Browsers „Keine ausgewählt“. „Foto
  ersetzen“ und „Entwurf verwerfen“ sind als endgültige Aktionen gekennzeichnet; eine Rückfrage kommt nicht dazu.
- Die Navigation der Verwaltung steht auf breiten Bildschirmen neben dem Inhalt, sonst darüber. Die aktuelle Seite ist
  hervorgehoben, Hinweise stehen über dem Inhalt. Alle Seiten der Verwaltung sind in Abschnitte gegliedert; Erfolg und
  Fehler einer Aktion tragen verschiedene Zeichen.
- In Umsatzsteuersätzen, Prüfgrenzen, Einzelstücken, Einstellungen, Export und Beitragseinzug steht der Grund einer
  abgelehnten Angabe direkt am Feld. Beträge und Sätze stehen rechtsbündig untereinander.
- In „Zugang verwalten“ steht der Grund eines abgelehnten Passworts am Feld. „Entfernen“ eines Passkeys und „Neue
  Ersatzcodes erzeugen“ sind als endgültige Aktionen gekennzeichnet; eine Rückfrage kommt nicht dazu.
- „Logo entfernen“ und „Logo speichern“ über einem vorhandenen Logo sind als endgültige Aktionen gekennzeichnet; eine
  Rückfrage kommt nicht dazu.
- Die Formulare für Position, Gruppe oder Raum und Gebäude stehen auf breiten Bildschirmen rechts neben dem Mandat, das
  lesbar bleibt; auf schmalen füllen sie den Bildschirm. Solange ein Formular offen ist, sind die Bedienelemente der
  Seite gesperrt. Nur „Abmelden“ bleibt auf breiten Bildschirmen bedienbar.
- Die Trefferliste der Positionssuche rückt neben einem offenen Formular über das Mandat, wenn der Platz für drei Spalten
  nicht reicht. Sie verdeckt weder die geöffnete Position noch das Element mit dem Tastaturfokus.
- Würde die Warnung vor dem Sitzungsende das Element mit dem Tastaturfokus ganz verdecken, wechselt sie an den unteren Rand.
- In der Mandatsliste öffnen Name oder Firma und die Mandatsnummer das Mandat, die übrige Zeile nicht. Der Status steht
  als Marke, und „(Entwurf)“ steht unter dem Betrag. Die Spaltenüberschriften bleiben beim Scrollen stehen, auf schmalen
  Bildschirmen auch der Versicherungsnehmer.
- Fehler, Warnung, Hinweis und Erfolg unterscheiden sich durch Farbe und Zeichen.
- Im Menü der Verwaltung steht an Punkten mit offener Aktion ein „!“. Der Text „(Aktion erforderlich)“ erscheint,
  wenn die Maus darüber steht oder der Punkt den Tastaturfokus hat; Screenreader lesen ihn immer.
- Texte nur für Screenreader sind nicht mehr sichtbar.
- Breite und lange Tabellen scrollen in einem eigenen Bereich, der auch mit der Tastatur erreichbar ist.
- Ausdrucke aus dem Browser sind unverändert.

### Für Entwickler

- Neue Pakete, nur zur Entwicklung: `tailwindcss` und `@tailwindcss/vite` 4.3.5, `@axe-core/playwright` 4.14.1.
- `npm run check` enthält zusätzlich `check:styles`. Regeln und Bausteine: frontend/design.md.
- E2E-Konten bis `e2e.125`, `e2eadmin.23` und `e2eexport.07`.

## Fehlerbehebung – Kündigung beim Jahreswechsel (#139)

- Lag der Jahreswechsel zwischen der Anzeige des Vertragsendes und der Bestätigung, wurde das Mandat ohne
  Warnung endgültig archiviert. Jetzt ändert VERA in diesem Fall nichts, zeigt die Warnung und verlangt eine
  erneute Bestätigung. Datum und ausgewähltes Schreiben bleiben im Dialog erhalten.
- OpenAPI 1.34.0: `POST /api/mandates/{mandateId}/termination` verlangt `archivesImmediately` und antwortet
  ohne Warnung mit 409 `WOULD_ARCHIVE`. Beim Einspielen offene Seiten einmal neu laden.

## Feature 030 – Kündigung und Rücknahme mit Termin und Schreiben

**Grundlage**: specs/030-kuendigung-ruecknahme-schreiben, ADR 0029, Issue #95

### Vor dem Einspielen

- **Erst die Datenbankrollen ausrollen, dann VERA.** Neue Sammlung `mandate_letters`: `veraApp` darf
  finden, einfügen, ändern und entfernen, `veraRetention` finden und entfernen
  (docs/operations/atlas-rolle-veraapp.md). Fehlen die Rechte, startet VERA nicht.
- OpenAPI 1.33.0. Die Rücknahme verlangt `receivedOn`. Keine neue Abhängigkeit, keine neue
  Umgebungsvariable, keine Datenumstellung.
- E2E-Konten bis `e2e.109`.

### Nach dem Einspielen

- Der Verantwortliche bestätigt die Rechtsgrundlage für die Schreiben und ergänzt das Verzeichnis der
  Verarbeitungstätigkeiten (docs/data-retention.md, Abschnitt 030).

### Sichtbare Änderungen

- „Kündigung zurücknehmen“ fragt nach dem Eingang der schriftlichen Rücknahme. Ohne gültiges Datum gibt
  es keine Rücknahme.
- Das Mandat zeigt im Bereich „Kündigung“ die geltende und alle früheren Kündigungen mit Eingang,
  Vertragsende, Rücknahme und Schreiben. Frühere Rücknahmen aus der Zeit vor diesem Feature stehen weiter
  nur im Änderungsprotokoll.
- Kündigungs- und Rücknahmeschreiben lassen sich als PDF (bis 20 Seiten) oder Bild ablegen, höchstens
  10 MB, beim Erfassen oder später. PDFs mit Passwort, Skripten oder Anhängen weist VERA ab.
- „Kündigung irrtümlich erfasst“ und „Rücknahme irrtümlich erfasst“ machen einen falschen Eintrag
  rückgängig. Beides steht im Änderungsprotokoll.
- An einem archivierten Mandat lässt sich ein fehlendes Schreiben nachreichen und 24 Stunden lang wieder
  entfernen.
- Der Export an die Finanzbehörde nennt im Verlauf den Eingang der Rücknahme, enthält aber keine Schreiben.

## Feature 028 – Mandatsliste filtern und sortieren (Teil 2)

**Grundlage**: specs/028-mandatsliste-filtern, ADR 0028, Issue #77

### Vor dem Einspielen

- OpenAPI 1.32.0: `POST /api/mandates/list` ersetzt `GET /api/mandates`.
- Alle Endpunkte weisen Zahlen statt der Namen bei Aufzählungswerten jetzt mit 400 ab, zum Beispiel
  `"status": 0`. Bisher wählte die Zahl den Wert an dieser Stelle. Die Oberfläche sendet nur Namen.
- Neue Zählerart `MANDATE_LIST` in der vorhandenen Sammlung. Keine neue Sammlung, keine geänderten
  Datenbankrollen, keine neue Abhängigkeit, keine neue Umgebungsvariable.

### Nach dem Einspielen

- Verzeichnis der Verarbeitungstätigkeiten ergänzen (docs/data-retention.md, Abschnitt 028).

### Sichtbare Änderungen

- „Meine Mandate“ hat das Feld „Mandate filtern“. Es findet beim Tippen Mandatsnummer, Name, Firma,
  Postleitzahl und Ort; Wortteile genügen, „mueller“ findet auch „Müller“.
- Statt „Aktive“ und „Archivierte“ gibt es die Auswahl „Laufende“, „Nur gekündigte“, „Archivierte“ und
  „Alle“.
- Die Liste zeigt zusätzlich Postleitzahl, Gesamtsumme und letzte Änderung und lässt sich nach jeder Spalte
  sortieren.
- Begriff, Status, Sortierung und Seite bleiben erhalten, wenn man ein Mandat öffnet oder den Bereich
  wechselt, nicht nach dem Neuladen oder Abmelden.
- Ist ein Mandat nicht lesbar, zeigt die Liste die übrigen und nennt die Zahl der fehlenden. Die Anwendung
  protokolliert dann `mandate_list_mandate_unreadable`.

### Für Entwickler

- E2E-Konten bis `e2e.106`.

## Feature 028 – Firma, Vorname und Nachname getrennt (Teil 1 von „Mandatsliste filtern“)

**Grundlage**: specs/028-mandatsliste-filtern (FR-022 bis FR-025), Issue #77

### Vor dem Einspielen

- **Bestehende Mandate sind danach nicht mehr lesbar.** Der frühere gemeinsame Name wird nicht
  umgerechnet, weil es noch keine echten Mandate gibt. Die Testdatenbank deshalb **vor** dem Einspielen
  leeren und die Testmandate danach neu anlegen: Schon ein altes Mandat lässt Export,
  Beitragseinzug und den Löschlauf mit einem Fehler enden. Enthält eine Installation echte Mandate,
  diese Version nicht einspielen.
- OpenAPI 1.31.0: `policyholder` hat `company`, `firstName` und `lastName` statt `name`; eine Eingabe mit
  `name` wird abgewiesen.
- **Exportformat 2**: `versicherungsnehmer.firma`, `.vorname` und `.nachname` statt
  `versicherungsnehmer.name`. Wer Exportdateien maschinell auswertet, muss das berücksichtigen.
- Keine neue Sammlung, keine geänderten Datenbankrollen, keine neue Abhängigkeit, keine neue
  Umgebungsvariable.

### Sichtbare Änderungen

- Das Mandatsformular hat für den Versicherungsnehmer die Felder „Firma“, „Vorname“ und „Nachname“.
  Firma oder Nachname ist Pflicht; ein Vorname allein genügt nicht.
- Überall sonst steht der Name zusammen, zum Beispiel „Huber GbR, Hans Huber“, auch auf dem
  Versicherungsschein. Zusammen sind höchstens 200 Zeichen erlaubt.
- Die Übernahme aus dem Altsystem übernimmt alle drei Felder. Bisher ging der Personenname verloren, wenn
  eine Firma angegeben war. Fehlt der Nachname, wird der Vorname als Nachname übernommen und in der
  Vorschau genannt. Der Kontoinhaber bleibt wie bisher die Firma, sonst Vorname und Nachname.
- Die Änderungszusammenfassung einer Version nennt Firma, Vorname und Nachname einzeln.

## Feature 027 – Beitragsregel mit Stichtag für Reduzierungen

**Grundlage**: specs/027-beitragsregel-stichtag, ADR 0027, Issue #93

### Vor dem Einspielen

- **Beiträge können sich ändern.** Bisher zählte die Gesamtsumme am Tag der Erzeugung. Jetzt zählt
  mindestens die Summe vom Stichtag: Wurde ein Mandat danach reduziert, ist sein Beitrag für dieses Jahr
  höher als nach der alten Berechnung. Mitglieder gegebenenfalls informieren.
- OpenAPI 1.30.0. Vorschau und Datei des Beitragseinzugs erwarten `referenceDate` statt `fiscalYear`.
- Keine neue Sammlung, keine geänderten Datenbankrollen, keine neue Abhängigkeit, keine neue
  Umgebungsvariable.

### Nach dem Einspielen

- Ein Administrator prüft unter „Verwaltung → Beitragseinzug“ den Stichtag für Reduzierungen.
  Voreingestellt ist der letzte Tag im Februar, auch für bestehende Installationen.
- Verzeichnis der Verarbeitungstätigkeiten ergänzen (docs/data-retention.md, Abschnitt 027).

### Sichtbare Änderungen

- „Beitragseinzug“ fragt, welcher Stand zählen soll: heute oder ein bestimmter Tag. So lässt sich im
  Januar noch der Beitrag für das vorige Jahr einziehen, auch von Mandaten, die zum Jahresende endeten.
- Die Vorschau listet alle Mandate, deren Beitrag aus der höheren Summe vom Stichtag folgt, mit beiden
  Summen, Beitrag und Art der Zahlung. Beide Listen lassen sich einzeln drucken und tragen einen
  Vertraulichkeitsvermerk. Die SEPA-Datei enthält weiter nur den Betrag.
- Ändert sich zwischen Vorschau und Erzeugung etwas an Anzahl oder Summe, entsteht keine Datei; VERA
  verlangt eine neue Vorschau.
- Administratoren pflegen Stichtage mit Zeitraum und Vermerk. Gibt es für ein betroffenes Jahr schon
  eine Datei, fragt VERA nach.
- „Version abschließen“ weist darauf hin, wenn eine Reduzierung nach dem Stichtag den Beitrag des Jahres
  nicht mehr senkt. Der Abschluss bleibt möglich.
- Vertrauenspersonen können bei einem archivierten eigenen Mandat die Einzugsermächtigung widerrufen.
  Das Mitglied ist dann Barzahler und steht nie in der Datei.
- Behoben: Wurde bei einem Prämiensatz nur der Vermerk geändert, ging die Änderung verloren. Fehler bei
  „Gültig ab/bis“ einer Dateiversion stehen jetzt am Feld.

## Feature 029 – Positionsliste im Mandat filtern

**Grundlage**: specs/029-positionsliste-filtern, ADR 0026 (Nachtrag), Issue #125

### Vor dem Einspielen

- Nur das Frontend ändert sich: keine Änderung an OpenAPI, Datenbankrollen, Abhängigkeiten oder
  Umgebungsvariablen.
- E2E-Konten bis `e2e.104`.

### Nach dem Einspielen

- Nichts zu tun.

### Sichtbare Änderungen

- Über den Positionen eines Mandats und einer früheren Version steht das Feld „Positionsliste
  filtern“. Beim Tippen bleiben nur passende Positionen stehen, nach denselben Regeln wie bei der
  Suche; „2 von 5 Positionen“ nennt die Anzahl. Raum, Gruppe und Gebäude grenzen nur ein: „küche
  herd“ findet den Herd der Küche, „küche“ allein nichts.
- Summen, Ausdruck und Rückfragen vor dem Löschen umfassen immer alle Positionen.
- Der Filter bleibt beim Bearbeiten bestehen. Ist etwas Gespeichertes deshalb nicht zu sehen, sagt
  VERA das. Räume und Gebäude lassen sich nur ohne Filter verschieben.
- Der Begriff verlässt den Browser nicht und ist nach dem Verlassen der Seite weg.

## Feature 026 – Suche nach Versicherungspositionen

**Grundlage**: specs/026-positionssuche, ADR 0026, Issue #57

### Vor dem Einspielen

- OpenAPI 1.29.0. Keine neue Sammlung, keine geänderten Datenbankrollen, keine neue Abhängigkeit,
  keine neue Umgebungsvariable.
- E2E-Konten bis `e2e.101`.

### Nach dem Einspielen

- Nichts zu tun. Neue Ereignisart `POSITION_SEARCHED` in der Auswertung der Sicherheitsereignisse
  berücksichtigen. Die Protokollzeile `position_search_mandate_unreadable` nennt ein Mandat, das sich
  bei einer Suche nicht lesen ließ; tritt sie außerhalb der Schlüsselpflege auf, das Mandat prüfen.
- Verzeichnis der Verarbeitungstätigkeiten ergänzen (docs/data-retention.md, Abschnitt 026).

### Sichtbare Änderungen

- „Meine Mandate“ hat ein Suchfeld für Positionen in allen eigenen Mandaten, z. B. nach Kennzeichen,
  Hersteller, Seriennummer oder Bezeichnung, auch zusammen mit Name, Raum oder Gebäude („huber
  traktor“). Mandatsseite und Ansicht einer Version durchsuchen nur dieses Mandat bzw. diese Version.
- Jeder Treffer sagt, ob er dem heute gültigen Stand entspricht, z. B. „Entwurf – noch nicht
  abgeschlossen“, „entfällt ab …“ oder „nicht mehr versichert, zuletzt in Version 1“, und zeigt
  „gekündigt zum …“ oder „archiviert“.
- Frühere Versionen und archivierte Mandate werden nur auf Wunsch durchsucht.
- Ein Klick springt zur Position; die Trefferliste bleibt neben dem Mandat offen, bis man sie schließt.
  Sie kann Angaben anderer Mitglieder zeigen: Schaut ein Mitglied mit auf den Bildschirm, die Liste
  schließen. Interne Bemerkungen zeigt sie nie im Wortlaut.

## Feature 025 – Eingaben als Entwurf auf dem Server sichern

**Grundlage**: specs/025-entwuerfe-sitzungsende, ADR 0025, Issue #64

### Vor dem Einspielen

- Rollenskripte neu einspielen (`deploy/mongodb/app-role.js`, `retention-role.js`,
  `maintenance-role.js`): neue Sammlung `mandate_drafts`. Die Anwendung legt Sammlung und Indizes
  beim Start an.
- OpenAPI 1.28.0. Keine neue Abhängigkeit, keine neue Umgebungsvariable.

### Nach dem Einspielen

- Nichts zu tun. Die Schlüsselpflege des Wartungswerkzeugs verschlüsselt jetzt auch die Entwürfe
  neu und nennt ihre Anzahl.

### Sichtbare Änderungen

- Formulare mit Mandatsdaten (Mandat anlegen und bearbeiten, Gebäude, Position, Raum oder Gruppe)
  sichern Eingaben etwa 2 Sekunden nach der letzten Eingabe als Entwurf auf dem Server; eine Zeile
  unter dem Formular zeigt „Entwurf gesichert um …“. Auf dem Gerät bleibt nichts.
- Öffnet man ein Formular mit Entwurf, bietet VERA zuerst „Entwurf fortsetzen“ oder „Entwurf
  verwerfen“ an. Wurde das Mandat seit dem Entwurf gespeichert, sind abweichende Felder mit dem
  gespeicherten Wert markiert.
- Neue Seite „Meine Entwürfe“ im Menü der Vertrauensperson, mit Anzahl. Entwürfe lassen sich dort
  fortsetzen und einzeln löschen. VERA löscht Entwürfe nicht von selbst, nur mit ihrem Mandat
  (Reduzieren, Einschränken, Löschen).
- Nach einer abgelaufenen Sitzung öffnet VERA nach der Anmeldung das zuletzt bearbeitete
  Formular; sonst weist die Startseite auf vorhandene Entwürfe hin.
- Zwei Minuten vor dem Ende der Sitzung erscheint eine Warnung mit „Sitzung verlängern“; vor der
  Grenze von 8 Stunden ohne Verlängerung. Die Anmeldeseite nach einem Ablauf sagt, dass Eingaben
  gesichert sind.
- Abbrechen oder Verlassen eines Mandatsformulars verwirft die Eingaben nicht; ein kurzer Hinweis
  sagt „Eingaben als Entwurf gesichert“. Einstellungsformulare fragen beim Verlassen mit
  ungespeicherten Änderungen nach. Beim Abmelden nennt VERA die Zahl der Entwürfe.

## Feature 024 – Mandate aus dem Altsystem übernehmen

**Grundlage**: specs/024-altsystem-import, ADR 0024, Issue #76

### Vor dem Einspielen

- Neue Umgebungsvariable `VERA_LEGACY_IMPORT_KEY`: der Schlüssel des Altsystems VERA, genau 16
  Zeichen. **Betriebsgeheimnis**: nur im Secret-Dienst, nie im Repository, in Tickets oder Logs.
  Leer (Vorgabe) heißt: kein Import. Ein Schlüssel mit anderer Länge verhindert den Start.
- Multipart ist jetzt eingeschaltet, wird aber nur für `POST /api/legacy-import/preview` und
  `POST /api/legacy-import` ausgewertet (bis 25 MB, nur im Speicher); alle anderen Anfragen bleiben
  bei JSON und 64 KB.
- OpenAPI 1.27.0; E2E-Konten bis `e2e.96` und `e2eadmin.21`, E2E-Stack mit dem Testschlüssel der
  künstlichen Dateien. Keine neue Abhängigkeit, keine neue Sammlung.

### Nach dem Einspielen

- Der Import ist ausgeschaltet. Für die Umstellung: Schlüssel setzen, als Administrator unter
  „Organisation“ → „Import aus dem Altsystem“ einschalten (erneute Anmeldung).
- **Nach der Umstellung wieder ausschalten und `VERA_LEGACY_IMPORT_KEY` entfernen.**
- **Neue Mandatsnummern beginnen ab 30000** (Prüfgrenze „Erste Nummer neuer Mandate“, änderbar
  von 10000 bis 99999). Bereits vergebene Nummern bleiben; der Zähler springt beim nächsten neuen
  Mandat auf mindestens den eingestellten Wert.
- Empfehlung: Vor der Umstellung keine neuen Mandate anlegen lassen. Wer es doch tut, kann eine
  Nummer bekommen, die eine noch nicht übernommene Datei trägt; diese Datei fragt dann nach einer
  anderen Nummer.

### Sichtbare Änderungen

- Neue Seite „Übernahme aus dem Altsystem“ für Vertrauenspersonen (Link auf „Meine Mandate“, nur
  bei eingeschaltetem Import): ZIP-Paket oder einzelne `*.vera`, Vorschau je Datei mit Hinweisen und
  Fehlern, Auswahl übernehmen, überspringen oder ersetzen, „gültig ab“ bei Dateien ohne Ausdruck,
  Frage nach einer zugewiesenen Mandatsnummer bei Dateien ohne gültige Nummer.
- Übernommene Mandate haben eine offene Version 1; die Vertrauensperson prüft sie und schließt sie
  selbst ab. Positionen aus der Übernahme, die geprüft werden sollten, tragen den Hinweis „Aus dem
  Altsystem übernommen – bitte prüfen“, bis sie einmal gespeichert sind.
- Änderungsprotokoll und Export kennen den Vorgang `IMPORTED` bzw. `UEBERNOMMEN`.
- Die Höchstzahl der Positionen je Mandat ist jetzt eine Prüfgrenze (Voreinstellung 5000 statt
  fest 200, einstellbar von 100 bis 10000) und gilt für das Hinzufügen und die Übernahme.
- Neue feste Schutzgrenze: Ein Mandat, dessen Inhalt größer als 7 MB würde, lässt sich nicht
  speichern; die Oberfläche bittet dann, Texte zu kürzen oder Positionen zusammenzufassen. Das
  entspricht grob einigen tausend voll beschriebenen Positionen; die Daten des Altsystems liegen
  weit darunter.
- Auf der Seite „Prüfgrenzen“ gibt es zwei neue Felder: „Höchstzahl der Positionen je Mandat“ und
  „Erste Nummer neuer Mandate“; beide mit Verlauf.

## Feature 023 – Angaben der Vertrauensperson

**Grundlage**: specs/023-vertrauensperson-daten, ADR 0023, Issue #74

### Vor dem Einspielen

- Datenbankrollen neu einspielen (`deploy/mongodb/app-role.js`): neue Sammlung
  `trusted_person_details` (Lesen, Einfügen, Ändern; kein Löschen). Die Wartungsrolle erbt sie.
- OpenAPI 1.26.0; E2E-Konten bis `e2e.95` (`e2e.95` bleibt ohne Angaben).
- Keine neue Abhängigkeit.

### Nach dem Einspielen

- **Alle Vertrauenspersonen sind zunächst gesperrt**: Bis sie unter „Einstellungen“ Name und
  Telefon eingetragen haben, können sie keine Mandate anlegen und keine Versionen abschließen. Ein
  Hinweis oben auf jeder Seite führt zu den Einstellungen. Mandate ansehen und bearbeiten geht
  weiter. Bitte die Vertrauenspersonen vorab informieren.
- Dokumente von Versionen vor 021, die noch keines haben, entstehen erst, wenn die zuständige
  Vertrauensperson ihre Angaben gespeichert hat.

### Sichtbare Änderungen

- Neue Seite „Einstellungen“ für Vertrauenspersonen: Name und Telefon (Pflicht), Mobil, E-Mail,
  Anschrift und Bankverbindung für die Einhebegebühr (freiwillig), mit Verlauf. Jede Änderung der
  Bankverbindung verlangt eine erneute Anmeldung. Höchstens 60 Speichervorgänge je Stunde.
- Der Versicherungsschein zeigt Name und Telefon der Vertrauensperson statt der Benutzerkennung,
  darunter, wenn gefüllt, E-Mail und Mobil. Der Feldblock auf Seite 1 ist dafür etwas enger
  gesetzt. Bereits erzeugte Dokumente bleiben unverändert.
- Die Kontenübersicht der Verwaltung zeigt Name und Telefon der Vertrauenspersonen, nur lesend.
- Die Schlüsselpflege des Wartungswerkzeugs verschlüsselt auch die Angaben der Vertrauenspersonen
  neu; ihre Ausgabe nennt deren Anzahl.

## Feature 022 – Logo der Organisation

**Grundlage**: specs/022-organisation-logo, ADR 0022, Issue #105

### Vor dem Einspielen

- Neue Abhängigkeit JSVG 2.2.0 (`com.github.weisj:jsvg`, Prüfsummen in `verification-metadata.xml`).
- OpenAPI 1.25.0; E2E-Administratoren bis `e2eadmin.20`.
- Keine neuen Sammlungen und keine neuen Datenbankrechte: Logos liegen in `organisation`.

### Sichtbare Änderungen

- Unter „Verwaltung → Organisation → Logos“ wählen Administratoren je ein Logo (PNG oder SVG) für
  den Versicherungsschein und für die Programmoberfläche, prüfen es (Vorschau, Probedokument) und
  speichern es mit erneuter Anmeldung. Ein SVG mit Text, Skripten oder externen Verweisen wird
  abgelehnt; Schriftzüge bitte in Pfade umwandeln.
- Das Logo des Versicherungsscheins steht links neben dem Vereinsnamen im Kopf jeder Seite
  (höchstens 40 × 25 mm) von Versionen, die danach abgeschlossen werden; die Zeilen des Kopfes
  stehen daneben etwas enger. Bereits erzeugte Dokumente bleiben unverändert.
- Das Programm-Logo steht in der Kopfzeile und auf Anmeldeseite, Kontoanlage und Zurücksetzen
  neben dem Namen der Organisation; es ist ohne Anmeldung abrufbar.
- Die Höchstgröße für Logos (Vorgabe 1 MB, 0,1 bis 2,0 MB) ist auf derselben Seite einstellbar.
- Beide Logos sind freiwillig; ohne Logo bleibt alles wie bisher.

## Feature 021 – Versicherungsschein als DIN-A4-Dokument

**Grundlage**: specs/021-versicherungsschein-dokument, ADR 0021, Issue #70

### Vor dem Einspielen

- Datenbankrollen neu einspielen (`app-role.js`, `retention-role.js`, `maintenance-role.js`):
  neue Sammlung `mandate_version_documents`, die Anwendung darf sie nicht ändern.
- Neue Abhängigkeit OpenPDF 4.0.1 (Kernmodul, Prüfsummen in `verification-metadata.xml`).
- OpenAPI 1.24.0; E2E-Testkonten bis `e2e.94`.

### Direkt nach dem Einspielen

- **Bis ein Administrator den Briefkopf vollständig gepflegt hat, können keine Mandate angelegt
  und keine Versionen abgeschlossen werden** (Meldung an die Vertrauenspersonen). Pflichtangaben
  unter „Organisation“: Anschrift und Telefon der Geschäftsstelle, Geschäftsführer,
  1. Vorsitzender, Kontoinhaber, IBAN und Bank des Vereins; die drei festen Texte sind
  voreingestellt. Mit „Probedokument herunterladen (PDF)“ lässt sich das Ergebnis vorher ansehen.
- Sobald der Briefkopf vollständig gespeichert ist, erhalten die vor 021 abgeschlossenen Versionen
  ihr Dokument einmalig im aktuellen Layout, im Hintergrund und ohne Neustart (gekürzte Versionen
  nicht).

### Sichtbare Änderungen

- Beim Abschluss einer Version entsteht das Dokument (Seite 1 Versicherungsschein, ab Seite 2
  Inhalt) und wird gespeichert. „Dokument herunterladen (PDF)“ in der Versionsleiste, in der Liste
  „Versionen“ und auf der Seite einer Version; jeder Abruf liefert dieselbe Datei.
- Neue Maschinenart „Mähdrescher“; neue Prüfgrenze „Schlepper über … €“ (Voreinstellung 50.000).
- Ein Briefkopf, mit dem Kopf oder Fuß des Versicherungsscheins nicht auf die Seite passen, wird
  beim Speichern abgelehnt; nichts wird gekürzt.
- Das gespeicherte Dokument bleibt als Vertragsdokument bei der Kürzung (X+4) erhalten und wird
  mit dem Mandat gelöscht (`docs/data-retention.md`).

## Feature 020 – Versionierung des Versicherungsscheins

**Grundlage**: specs/020-versionierung-versicherungsschein, ADR 0020, Issues #54, #55, #56

### Vor dem Einspielen

- Datenbankrollen neu einspielen (`deploy/mongodb/app-role.js`, `retention-role.js`,
  `maintenance-role.js`): neue Sammlung `mandate_versions`, die Anwendung darf sie nicht ändern.
- Bestandsmandate ohne Version erhalten beim ersten Start eine abgeschlossene Version 1 (gültig ab
  wie das Mandat). OpenAPI 1.22.0; der Export behält Version 1 und erhält nur neue Felder
  (`versionen`, im Vollexport `entwurf`). E2E: Testkonten bis `e2e.93`.

### Sichtbare Änderungen

- Die Mandatsseite zeigt oben den Versicherungsschein: die offene Version als Entwurf mit den
  bisherigen Änderungen und „Zurücksetzen“ je Element, sonst die letzte abgeschlossene Version
  mit „Versicherungsschein aktualisieren“.
- Positionen, Gruppen, Räume, Gebäude, Name, öffentliche Bemerkung, Einzelwerte 5 bis 7,
  „Optierend“ und „gewerblich“ sind nur in einer offenen Version änderbar. Anschrift, Kontakt,
  Bankverbindung und die übrigen Stammdaten bleiben jederzeit änderbar.
- „Version abschließen“ zeigt die Zusammenfassung als Vorschau; ab Version 2 mit „gültig ab“
  (heute bis höchstens 12 Monate, einstellbar unter „Prüfgrenzen“). Ab Version 2 lässt sich eine
  offene Version verwerfen.
- Neuer Abschnitt „Versionen“ mit Zusammenfassungen, Historie je Element und der Seite einer
  Version (nur lesbar, mit den Stammdaten zum Abschluss).
- Beitragseinzug und Export an die Finanzbehörde berücksichtigen nur die am Stichtag geltende
  abgeschlossene Version; ein neues Mandat zählt erst nach dem Abschluss von Version 1.

## Feature 019 – Einzelstücke über 50.000 € mit jährlicher Abschreibung

**Grundlage**: specs/019-einzelstuecke-abschreibung, ADR 0019, Issue #92

### Vor dem Einspielen

- Nichts zu tun: noch keine Bestandsdaten. Neue Felder fehlen in gespeicherten Mandaten und gelten
  als „nein“ bzw. „kein Einzelstück“. OpenAPI 1.21.0; der Export behält Version 1 und erhält nur
  neue optionale Felder (`gewerblich`, `positionen[].einzelstueck`). E2E: Testkonten bis
  `e2e.92` und `e2eadmin.19` (CI-Seeds angepasst).

### Sichtbare Änderungen

- Positionen im Toten Inventar (2a bis 2c) mit einem Betrag je Stück über der Wertgrenze fragen
  nach zwei Bedingungen (überwiegend außerhalb des Betriebs, fremdarbeitende
  Bruchteilsgemeinschaft) und nach Zusatzangaben; in 2c mit „Erste Abschreibung zum“ (vorbelegt
  01.01. nach „gültig ab“) und Anzahl 1. Steht ein solcher Gegenstand mit Bedingung in 2a/2b,
  weist VERA darauf hin, dass er nach 2c gehört.
- Das Mandatsformular hat „Versicherungsbetrieb ist gewerblich“ (Ja/Nein).
- Die Mandatsseite zeigt den Abschnitt „Abschreibung der Einzelstücke“ mit dem Plan je
  Einzelstück und an 2c und Vorsorge „heute: …“; auch im Druck. Der Versicherungsschein, die
  Gesamtsumme, der Beitrag und das Änderungsprotokoll ändern sich durch die Abschreibung nicht.
- Neue Seite „Einzelstücke“ in der Administration: Wertgrenze, Anteil außerhalb, Abschreibung je
  Kalenderjahr und Untergrenze mit Zeiträumen (Voreinstellung 50.000 € / 50 % / 10 % / 50.000 €).
  Laufende Pläne behalten die Fassung zum Datum ihrer ersten Abschreibung.
- Speicherdauer: „gewerblich“ und die Einzelstück-Angaben werden wie die Versicherungssummen bis
  X+11 aufbewahrt (`docs/data-retention.md`).

## Feature 018 – Netto oder brutto bei optierenden Mandaten

**Grundlage**: specs/018-netto-brutto-positionen, Issue #58

### Vor dem Einspielen

- Keine Änderung an Datenbank, API oder Export. E2E: Testkonten bis `e2e.91` (CI-Seeds
  angepasst).
- Speicherdauer: „optierend“ wird jetzt wie die Versicherungssummen bis X+11 aufbewahrt statt ab
  X+4 gelöscht, weil es angibt, ob die Summen netto oder brutto gelten (018 FR-008). Der Entwurf
  der Datenschutzhinweise (`specs/004-aufbewahrung-loeschung/drafts/datenschutzhinweise-speicherdauer.entwurf.md`)
  ist angepasst.

### Sichtbare Änderungen

- Bei optierenden Mandaten weist das Positionsformular vor dem Betrag darauf hin, ihn netto (ohne
  Umsatzsteuer) einzugeben; bei „4. Häusliches Inventar“ immer brutto. Keine Bestätigung nötig.
- Das Mandatsformular weist bei „Optierend: Ja“ darauf hin, dass alle Beträge außer Häuslichem
  Inventar netto gelten, auch die Positionen.
- Die Mandatsseite kennzeichnet bei optierenden Mandaten die Summen und die Überschriften der
  Positionen mit „netto“ bzw. bei 4 mit „brutto“, auch im Druck.
- Eine Nutzung je Position (betrieblich/privat) gibt es nicht: außer dem Häuslichen Inventar gilt
  alles als betrieblich.
- Archivierte Mandate zeigen nach Ablauf der Frist X+4 weiter „Optierend“ (Abschnitt „Steuer“)
  und die Kennzeichnung; der Hinweis auf die gelöschten Angaben nennt „optierend“ nicht mehr.

## Feature 017 – Summen nur aus Positionen

**Grundlage**: specs/017-summen-aus-positionen, ADR 0018, Issue #98

### Vor dem Einspielen

- **Bestätigen, dass kein Produktivmandat Summen 1 bis 4 ohne Positionen hat.** Ab dieser Version
  zeigen die Summen 1 (Erntewerte), 2a–2c, 3 und 4 immer die Summe ihrer Positionen; von Hand
  eingetragene Werte ohne Positionen erscheinen mit 0,00 € und werden nicht übernommen. Die
  Gesamtsumme „neu“ folgt, „alt“ ist dann der bisherige Wert; Beitragslauf und Export nutzen die
  berechneten Werte.
- Keine Änderung an Datenbank oder Rolle `veraApp` und keine Migration: die Summen werden beim
  Lesen berechnet und mit der nächsten Änderung gespeichert.
- OpenAPI 1.20.0: keine neuen Felder; `POST /api/mandates` lehnt jetzt Summen 1 bis 4 ungleich
  0,00 mit `COMPUTED_FROM_POSITIONS` ab, `PUT /api/mandates/{mandateId}` auch Summen ohne
  Positionen ungleich 0,00.
- E2E: Testkonten bis `e2e.90` (CI-Seeds angepasst).

### Sichtbare Änderungen

- Im Mandatsformular sind die Summen 1 bis 4 nur eine Anzeige, bei einem neuen Mandat 0,00 €.
  Eingegeben werden nur noch Vorsorgeversicherung, Feuerwehrkosten sowie Aufräumungs- und
  Rettungskosten.
- Nach dem Löschen der letzten Position einer Summe, auch mit einem Raum, einer Gruppe oder einem
  Gebäude, zeigt die Summe 0,00 €.
- Die Mandatsseite kennzeichnet die Summen 1 bis 4 immer mit „(aus Positionen)“.
- Hinweise, Vorsorge-Vorschlag und Höchstbetrag der Aufräumungskosten (013) rechnen bei einem neuen
  Mandat mit 0,00 € für die Summen 1 bis 4; die Aufräumungskosten werden am besten nach den
  Positionen eingetragen.

## Feature 016 – Standardgruppen, Räume und Gebäude im Häuslichen Inventar

**Grundlage**: specs/016-hausrat-standardgruppen, ADR 0017

### Vor dem Einspielen

- Keine Änderung an Datenbank oder Rolle `veraApp` und keine Migration: Gebäude und
  Standardgruppen stehen im verschlüsselten Inhalt; gespeicherte Mandate werden beim Lesen ergänzt.
- OpenAPI 1.19.0: neue Endpunkte `POST/PUT/DELETE /api/mandates/{id}/buildings` und
  `PUT /api/mandates/{id}/household-order`, Feld `buildings` am Mandat, `buildingId` an Gruppen.
  Unter „4. Häusliches Inventar“ ist eine Sortierreihenfolge bei Räumen nicht mehr erlaubt.
- Neue Abhängigkeit im Frontend: `@atlaskit/pragmatic-drag-and-drop` 4.0.1 und
  `@atlaskit/pragmatic-drag-and-drop-hitbox` 3.0.0 (Apache-2.0), CSP unverändert.
- Export (Version 1, ergänzt): jedes Mandat hat jetzt `gebaeude` und `gruppen` (die Standardgruppen
  bestehen immer), Gruppen und Positionen unter `hausrat` nennen ihr Gebäude, neue Arten
  `SONSTIGES_HAUSRAT` und `NICHT_HAUSEIGENTUM`. Empfänger, die `gruppen` als „Mandat hat Gruppen“
  gelesen haben, sehen mehr Einträge.

### Sichtbare Änderungen

- Jedes Mandat zeigt unter „4. Häusliches Inventar“ die Standardgruppen „Sonstiges häusliches
  Inventar“ und „Nicht Hauseigent. o. häusliches Inventar“. Sie lassen sich weder umbenennen noch
  löschen. Positionen ohne Raum stehen in „Sonstiges häusliches Inventar“; „ohne Raum“ gibt es
  nicht mehr.
- Räume kommen ans Ende und lassen sich per Drag & Drop oder mit „Nach oben“/„Nach unten“ ordnen.
- Räume dürfen im selben Gebäude gleich heißen; VERA zeigt dann an den Räumen und im Raumdialog
  einen Hinweis auf den Namenskonflikt und bittet um eine eindeutige Bezeichnung. Nur die Namen der
  Standardgruppen sind für Räume gesperrt.
- Mit „Gebäude hinzufügen“ entsteht ein weiteres Gebäude mit eigenen Standardgruppen; das erste
  heißt „Wohnhaus“. Ab zwei Gebäuden zeigt VERA je Gebäude einen Abschnitt mit Zwischensumme;
  Gebäude und Räume lassen sich ziehen, Räume auch in ein anderes Gebäude. Ein Gebäude mit
  Positionen wird nur nach Bestätigung mit seinen Räumen und Positionen gelöscht; das letzte
  Gebäude bleibt.
- Im Druck fehlen unter 4 leere Räume, Standardgruppen und Gebäude sowie alle Schaltflächen.

## Feature 015 – Räume, Ställe und Gruppen

**Grundlage**: specs/015-raeume-staelle

### Vor dem Einspielen

- Keine Änderung an Datenbank oder Rolle `veraApp`: Gruppen stehen im verschlüsselten Inhalt des
  Mandats.
- OpenAPI 1.18.0: neue Endpunkte `POST/PUT/DELETE /api/mandates/{id}/position-groups`, Feld
  `positionGroups` am Mandat und `groupId` an Positionen.
- Export: neue Liste `gruppen` und Feld `gruppe` je Position
  (specs/005-export-finanzbehoerde/contracts/export-format.md).

### Sichtbare Änderungen

- Unter jeder Summe mit Positionen (1, 2a–2c, 3, 4) lassen sich Gruppen anlegen: unter
  „4. Häusliches Inventar“ Räume (Wohnzimmer, Küche, Bad/WC …), unter „2a) Totes Inventar“
  Ställe (Rinder, Schweine, sonstiger Stall), überall die freie Art „Gruppe“. Jede Gruppe hat
  eine eigene Bezeichnung (eindeutig je Summe), höchstens 50 Gruppen je Mandat.
- Positionen lassen sich im Positionsformular einer Gruppe ihrer Summe zuordnen. Die Liste zeigt
  je Gruppe eine Zwischensumme, danach die Positionen „ohne Raum“ bzw. „ohne Gruppe“. Die
  Versicherungssummen ändern sich dadurch nicht.
- Löschen einer Gruppe mit Positionen verlangt eine Bestätigung; dabei werden alle ihre
  Positionen mit ihren Fotos mitgelöscht und die Summe neu berechnet.

## Feature 014 – Erntewert-Berechnung

**Grundlage**: specs/014-erntewert-berechnung

### Vor dem Einspielen

- Rolle `veraApp` in Atlas um `reference_yields`, `reference_price_issues` und
  `reference_status` (find, insert, update) ergänzen (docs/operations/atlas-rolle-veraapp.md).
- OpenAPI 1.17.0: Positionsart `HARVEST` mit Feld `harvest`; neue Endpunkte
  `GET /api/reference-values` und `GET /api/admin/reference-values`; Prüfgrenzen mit der Spanne
  der Aufräumarbeiten (`harvestClearanceMinPercent`, `harvestClearanceMaxPercent`).
- Referenzwerte sind aus. Erträge: `VERA_REFERENCE_YIELDS_DOWNLOAD=true` und `VERA_GENESIS_TOKEN`
  (Geheimnis) setzen, Ausgang zu `genesis.destatis.de:443` freigeben. Preise: erst nach
  schriftlicher Einwilligung der LfL (R-21) `VERA_REFERENCE_PRICES_DOWNLOAD=true` setzen und
  `www.lfl.bayern.de:443` freigeben (docs/operations/maintenance.md).
- Export: neue Gruppe `erntewert` je Position (specs/005-export-finanzbehoerde/contracts/export-format.md).

### Sichtbare Änderungen

- Unter „1. Erntewerte“ gibt es nur noch Positionen der Art „Erntewert“ mit Fruchtart; der
  Betrag ergibt sich aus Fläche × Ertrag × Preis bzw. Menge × Preis (Getreide, Stroh, Futter,
  Hackfrüchte, Sonderkultur, Futterzukauf, Silomais) oder wird direkt erfasst (Vorräte alter
  Ernte, Aufräumarbeiten). Bestehende Positionen unter Summe 1 bleiben, neue Positionen anderer
  Art sind dort nicht mehr möglich.
- Optierende Mandate: Preis ohne Umsatzsteuer, Betrag auf volle 50 € aufgerundet, mit Hinweis und
  ungerundetem Wert in Formular, Liste und Vorschau der Umrechnung.
- Hinweis bei Summe 1, wenn die Aufräumarbeiten außerhalb der Spanne (Vorgabe 7,5 bis 30 %)
  liegen; die Spanne legen Administratoren auf der Seite „Prüfgrenzen“ fest.
- Seite „Prüfgrenzen“: Abschnitt „Referenzwerte“ mit Stand, letztem Versuch, Ablehnung,
  Hervorhebung nach zwei Monaten und Verlauf der Preise.

## Feature 013 – Prüfgrenzen der Einzelwerte

**Grundlage**: specs/013-pruefgrenzen-einzelwerte

### Vor dem Einspielen

- Keine Handlung nötig: keine neue Sammlung, keine neuen Rechte der Rolle `veraApp` (der
  Höchstanteil liegt als Dokument `_id: "sum_limits"` in der Sammlung `organisation`).
- OpenAPI 1.16.0: neue Endpunkte `GET /api/organisation/sum-limits` und
  `GET/PUT /api/admin/organisation/sum-limits`; Anlegen und Ändern eines Mandats antworten mit
  422 `ABOVE_LIMIT` an `insuredSums.clearanceAndSalvageCosts`, wenn die Aufräumungs- und
  Rettungskosten über dem Höchstbetrag liegen.
- Bestehende Mandate über dem Höchstbetrag (15 %) lassen sich erst wieder speichern, wenn der
  Betrag gesenkt ist; das Formular setzt ihn beim Öffnen selbst und sagt es.

### Sichtbare Änderungen

- Formular und Detailseite weisen hin, wenn die Vorsorge über 20 %, die Feuerwehrkosten unter
  5.000 € oder die Aufräumungs- und Rettungskosten unter 7,5 % der Gesamtsumme liegen.
- Die Aufräumungs- und Rettungskosten sind gedeckelt (Vorgabe 15 % der Gesamtsumme); eine höhere
  Eingabe ersetzt das Formular durch den Höchstbetrag.
- Knopf „Vorsorge vorschlagen“: 15 % einer auf volle 1.000 € aufgerundeten Gesamtsumme.
- Neue Verwaltungsseite „Prüfgrenzen“ (`/verwaltung/pruefgrenzen`) für den Höchstanteil (1 bis
  50 %), mit Verlauf auf der Seite „Organisation“.

## Feature 012 – Gliederung der Versicherungspositionen in Gruppen

**Grundlage**: specs/012-positionsgruppen

### Vor dem Einspielen

- Keine Handlung nötig: keine neuen Daten, keine neue Sammlung, keine neuen Rechte. Export und
  SEPA-Datei bleiben unverändert.
- OpenAPI 1.15.0: Positionen unter `precautionaryCover`, `fireBrigadeCosts` und
  `clearanceAndSalvageCosts` werden mit 422 `SINGLE_VALUE` am Feld `insuredSum` abgewiesen
  (Anlegen, Ändern).

### Sichtbare Änderungen

- Die Versicherungssummen stehen überall nummeriert: 1. Erntewerte, 2a) bis 2c) Totes Inventar,
  3. Lebendes Inventar, 4. Häusliches Inventar, 5. Vorsorgeversicherung, 6. Feuerwehrkosten,
  7. Aufräumungs- und Rettungskosten. „2. Totes Inventar“ zeigt die Zwischensumme aus 2a bis 2c
  (nur Anzeige, geht nicht zusätzlich in die Gesamtsumme ein).
- 5, 6 und 7 sind Einzelwerte: nur ein Betrag, keine Positionen.

## Feature 011 – Positionsarten Maschine und Menge mit Einheit

**Grundlage**: specs/011-positionsarten-maschine-menge

### Vor dem Einspielen

- Keine Handlung nötig: keine neue Sammlung, keine neuen Rechte. Bestehende Positionen bleiben
  unverändert.
- OpenAPI 1.14.0: Position und PositionInput haben die Art `MACHINE` und die Felder `machine`
  und `measure`.

### Sichtbare Änderungen

- Neue Art „Maschine“ mit Fabrikat (Pflicht), Typ, Fahrgestell- oder Seriennummer, Baujahr,
  Ausführung und Maschinenart. Kommt eine Seriennummer im Mandat mehrfach vor, zeigt VERA einen
  Hinweis.
- Positionen der Arten „Allgemein“ und „Maschine“ können eine Menge mit Einheit haben (t, dt,
  kg, m³, l, m², m, kW). Die Menge ändert weder Betrag noch Summe.
- Der Export enthält Maschinenangaben und Menge (Felder `maschine` und `menge`).

## Feature 010 – Versicherungspositionen

**Grundlage**: specs/010-versicherungspositionen, ADR 0015

### Vor dem Einspielen

- **Rolle `veraApp` in Atlas ändern** (docs/operations/atlas-rolle-veraapp.md): find, insert,
  update, **remove** auf `mandate_photos`, mit createCollection, createIndex, listIndexes. Ohne
  diese Rechte startet die neue Version nicht. Die Löschrolle braucht find und remove auf
  `mandate_photos` (deploy/mongodb/retention-role.js).
- OpenAPI 1.13.0: sechs neue Endpunkte unter `/api/mandates/{id}/positions`; die
  Mandatsänderung nimmt optional `positionsVatRate` an.
- Anfragen bis 10 MB nur für `PUT …/positions/{positionId}/photo`; ein vorgeschalteter Proxy
  muss diese Größe für den Pfad durchlassen.

### Sichtbare Änderungen

- Auf der Mandatsseite gibt es den Bereich „Positionen“: Positionen je Versicherungssumme mit
  Titel, Betrag × Anzahl, Sortierreihenfolge, Beschreibung, Bemerkung extern (für den
  Versicherungsnehmer) und intern, Foto mit Vorschaubild.
- Art „Kfz“ mit amtlichem Kennzeichen, Fahrzeug-Identnummer, Hersteller, Typ, Fahrzeugart und
  Erstzulassung; Kennzeichen oder Identnummer ist Pflicht.
- Hat eine Versicherungssumme Positionen, ergibt sie sich aus Betrag × Anzahl und ist im
  Formular „Bearbeiten“ nur lesbar. Bei der Umrechnung auf optierend (008) werden mit der
  Übernahme auch die Beträge der Positionen je Stück auf netto umgerechnet und auf volle 50 €
  aufgerundet, außer bei Häuslichem Inventar.
- Fotos werden im Browser verkleinert; angenommen werden JPEG und PNG (iPhone liefert JPEG).
- Der Export enthält die Positionen ohne Fotos und ohne Bemerkung intern.

## Feature 009 – SEPA-Lastschriftdatei für den Jahresbeitrag

**Grundlage**: specs/009-sepa-einzug, ADR 0014

### Vor dem Einspielen

- **Rolle `veraApp` in Atlas ändern** (docs/operations/atlas-rolle-veraapp.md): find, insert,
  update auf `contribution_settings` und `contribution_reviews`; find, insert auf
  `contribution_history` und `contribution_runs`; jeweils mit createCollection, createIndex,
  listIndexes. Ohne diese Rechte startet die neue Version nicht.
- OpenAPI 1.11.0 mit acht neuen Endpunkten und der Rolle `DIRECT_DEBIT`.

### Nach dem Einspielen

1. Ein Administrator trägt unter „Verwaltung“ → „Beitragseinzug“ Gläubiger-ID, Name und IBAN des
   Vereinskontos, den Prämiensatz (derzeit 0,6 ‰) und bei Bedarf den Beginn des
   Wirtschaftsjahres ein (Vorgabe 01.01.).
2. Ein Administrator vergibt unter „Konten und Rollen“ die Rolle „Lastschrift“ (auch an sich
   selbst möglich).
3. Eine andere Person als die ändernde bestätigt die Gläubigerdaten; erst dann ist eine Datei
   möglich.

### Sichtbare Änderungen

- Neue Rolle „Lastschrift“ mit der Seite „Beitragseinzug“: Wirtschaftsjahr, Version (höchstens
  die zwei neuesten gültigen) und Fälligkeitstag wählen, Vorschau mit Summen und der Liste der
  Mandate ohne Einzugsermächtigung (druckbar), Datei nach erneuter Anmeldung herunterladen.
- Wurde für das Wirtschaftsjahr schon eine Datei erzeugt, warnt die Seite und verlangt eine
  Bestätigung.
- Neue Verwaltungsseite „Beitragseinzug“ mit Änderungsverlauf; ein Punkt in der Navigation
  zeigt geänderte Gläubigerdaten an, die noch zu prüfen sind.
- Ausgeliefert: pain.008.001.08 gültig ab 17.11.2023, pain.008.001.02 bis 14.11.2026.

## Feature 008 – Optierende Mandate

**Grundlage**: specs/008-optierende-mandate

### Vor dem Einspielen

Nichts zu tun: keine neue Sammlung, keine neuen Rechte der Rolle `veraApp`, keine neue
Einstellung. Die Umsatzsteuersätze liegen als Dokument `vat_rates` in der bestehenden Sammlung
`organisation`; bis zur ersten Änderung gelten die ausgelieferten Sätze (heute 19 %
vorausgewählt und 7 %, mit den Zeiträumen seit 2007 bzw. 1983 einschließlich der Senkung im
zweiten Halbjahr 2020). OpenAPI 1.10.0 mit drei neuen Endpunkten.

### Sichtbare Änderungen

- Am Feld „Optierend“ erklärt ein aufklappbarer Text, was optierend heißt (Vorsteuerabzug,
  Landwirte nach § 24 UStG), welche Folgen es für die Versicherungssummen hat und dass
  Häusliches Inventar immer mit Umsatzsteuer bleibt. Bei „Ja“ weist das Formular darauf hin,
  die Summen ohne Umsatzsteuer einzutragen.
- Wird ein gespeichertes Mandat auf „Optierend = Ja“ umgestellt, zeigt das Formular eine
  Vorschau der Summen ohne Umsatzsteuer. Der Satz ist wählbar (19 % vorausgewählt, 7 % mit
  Erläuterung); Häusliches Inventar wird nie umgerechnet. Die Beträge lassen sich übernehmen,
  zurücknehmen und erst mit „Änderungen speichern“ speichern (Protokoll wie jede Änderung).
- Die Vorschau lässt sich drucken oder über den Druckdialog des Browsers als PDF sichern. Das
  Blatt enthält Mandatsnummer, Name des Versicherungsnehmers, Summen und einen Hinweis zur
  Situation, keine Bankverbindung, Kontaktdaten oder Bemerkungen.
- Bei der Umstellung von „Ja“ auf einen anderen Wert erscheint nur ein Hinweis; die Summen
  werden nicht umgerechnet.
- Neue Verwaltungsseite „Umsatzsteuersätze“: Administratoren pflegen die Sätze, die die
  Vorschau anbietet, als Satzarten (bis 6, mit Bezeichnung, Erläuterung und einer
  vorausgewählten) mit Zeiträumen (Satz, gültig ab, gültig bis oder offen; keine
  Überschneidung). Die Vorschau bietet die heute gültigen Sätze an. Speichern
  verlangt eine erneute Anmeldung; jede Änderung steht mit altem und neuem Stand im
  Änderungsverlauf der Seite „Organisation“. Ändert der Gesetzgeber die Sätze, ist keine neue
  Version nötig.

## Feature 007 – IBAN-Prüfung und Bankanzeige

**Grundlage**: specs/007-iban-pruefung, ADR 0013

### Vor dem Einspielen

- Datenbankrolle `veraApp` neu einspielen (`deploy/mongodb/app-role.js`): Rechte `find`, `insert`,
  `remove` auf die neue Sammlung `bank_directory_versions`; `find`, `insert`, `update` auf die
  neuen Sammlungen `bank_directory_notices` und `bank_directory_reviews` (Hinweis zu R-20).
- **Netzwerkfreigabe**: ausgehend HTTPS zu `www.bundesbank.de:443`. VERA lädt damit täglich um
  05:30 Uhr neue Fassungen des Bankleitzahlenverzeichnisses. Ohne Freigabe arbeitet VERA mit der
  ausgelieferten Fassung weiter und meldet jeden Fehlschlag als Sicherheitsereignis
  `BANK_DIRECTORY_REJECTED` (`UNREACHABLE`). Wer den Abruf nicht will:
  `VERA_BANK_DIRECTORY_DOWNLOAD=false`.

### Einstellungen

| Variable | Standard | Bedeutung |
|----------|----------|-----------|
| `VERA_BANK_DIRECTORY_DOWNLOAD` | `true` | täglicher Abruf von der Bundesbank |
| `VERA_BANK_DIRECTORY_PAGE_URL` | Download-Seite der Bundesbank | nur ändern, wenn die Bundesbank die Seite verlegt; muss auf `https://www.bundesbank.de/` liegen, sonst startet VERA nicht |

### Sichtbare Änderungen

- Das IBAN-Feld gruppiert beim Tippen in Vierergruppen, meldet „IBAN gültig“ und zeigt Fehler
  mit Art (Land, Länge, Aufbau, Prüfziffer) beim Verlassen des Feldes. Zulässig sind nur IBANs
  aus dem SEPA-Raum mit der Länge und dem Aufbau ihres Landes.
- Unter einer deutschen IBAN stehen Bankname, Ort und BIC aus dem Verzeichnis der Bundesbank
  („Quelle: Deutsche Bundesbank“), bei unbekannter Bankleitzahl ein Hinweis. Auch die
  Detailansicht zeigt die Bank. Bankangaben werden nicht gespeichert und nicht exportiert.
- **Bestehende Mandate**: Eine gespeicherte ausländische IBAN, die die Länderregeln verletzt, ist
  in der Detailansicht markiert; das Mandat lässt sich erst nach Korrektur der IBAN wieder
  speichern.
- API: Fehlercode `FORMAT` für `bankAccount.iban` ersetzt durch genauere Codes; neues Feld `bank`
  im Mandat; neuer Endpunkt `GET /api/bank-directory` (OpenAPI 1.8.0).

### Restrisiko

- R-20 (nicht signierte Bundesbank-Datei) ist abgemildert (Entscheidung Jochen 2026-12-10):
  Ändert eine neue Fassung Bankname, Ort oder BIC einer bekannten Bankleitzahl, oder lehnt VERA
  eine Fassung ab (außer bei fehlender Erreichbarkeit), sehen alle Administratoren in der
  Verwaltung einen Hinweis mit den Änderungen oder dem Grund, bis sie ihn bestätigen. Neue
  Endpunkte `GET /api/admin/bank-directory/notices` und `POST …/notices/review` (OpenAPI 1.9.0).

## Feature 006 – Organisation

**Grundlage**: specs/006-organisation, ADR 0012

### Vor dem Einspielen

- Datenbankrolle `veraApp` neu einspielen (`deploy/mongodb/app-role.js`): Rechte auf die neuen
  Sammlungen `organisation` und `organisation_reviews` (ohne Entfernen) und `organisation_history`
  (nur anhängen).

### Nach dem Einspielen

- **Organisation anlegen**: Ein Administrator öffnet „Verwaltung“ → „Organisation“, meldet sich
  erneut an und trägt Name, Kurzname und einen Kontakt für Fragen zum Zugang ein (Bezeichnung
  und E-Mail-Adresse oder Telefonnummer). Bis dahin lassen sich **keine Einladungscodes**
  erzeugen (Meldung „Zuerst die Organisation anlegen“). Einrichtungscode und Ersteinrichtung
  bleiben möglich.
- Der Kontakt ist öffentlich sichtbar (Anmeldeseite, Kontoanlage, Zurücksetzen). Bitte eine
  Funktionsbezeichnung und -adresse wählen, keine private Adresse.

### Sichtbare Änderungen

- Kopfzeile und Fenstertitel zeigen „VERA next – Kurzname“.
- Anmeldeseite, „Konto mit Einladungscode anlegen“ und „Zugang zurücksetzen“ zeigen den Namen
  der Organisation und den Kasten „Fragen zum Zugang“.
- Neue Seite „Organisation“ in der Verwaltung, erster Eintrag; mit Hinweispunkt, solange die
  Organisation fehlt. Sie zeigt „zuletzt geändert am … von …“ und den Änderungsverlauf.
- Die Wörter aus Name und Kurzname zählen als Kontextwörter der Passwortregel; die festen
  Organisationswörter wurden aus `identity/context-words.txt` entfernt. Bestehende Passwörter
  bleiben gültig, die Regel gilt beim nächsten Festlegen.

### Restrisiko

- R-19 (übernommenes Administratorkonto ändert den Kontakt) ist abgemildert: Nach jeder Änderung
  sehen alle anderen Administratoren in der Verwaltung einen Hinweis, bis sie die Prüfung mit
  „Angaben geprüft“ bestätigen (docs/risk-acceptance.md).

## Feature 005 – Export an die Finanzbehörde

**Grundlage**: specs/005-export-finanzbehoerde, ADR 0011

### Vor dem Einspielen

- Datenbankrolle `veraApp` neu einspielen (`deploy/mongodb/app-role.js`): Rechte auf die neue
  Sammlung `exports` (ohne Entfernen).
- Exportverzeichnis bereitstellen (`VERA_EXPORT_DIRECTORY`), das in keiner Sicherung landet,
  z. B. `tmpfs` oder `emptyDir` (docs/operations/maintenance.md, production-readiness P-21).
  Bei mehreren Instanzen muss es gemeinsam sein; sonst nur eine Instanz betreiben, denn der Start
  jeder Instanz beendet alle Exporte.

### Einstellungen

- `vera.export.full-enabled` (`VERA_EXPORT_FULL_ENABLED`) ist aus. Den Vollexport nur für einen
  Systemwechsel auf Anweisung des Verantwortlichen einschalten.
- `vera.retention.restriction-enabled` aus Feature 004 kann jetzt eingeschaltet werden: der
  Export macht eingeschränkte Mandate weiter zugänglich (004 FR-010a).

### Sichtbare Änderungen

- Neue Rolle „Export“. Administratoren vergeben sie unter „Konten und Rollen“, auch sich selbst;
  am eigenen Konto ist nur diese Rolle änderbar.
- Neue Seite „Export“: verschlüsselte ZIP-Datei (AES-256, z. B. mit 7-Zip zu öffnen), Passwort
  wird nur einmal angezeigt, Download 24 Stunden lang.
- Ein Neustart der Anwendung beendet alle Exporte; bereitliegende Dateien sind neu zu erzeugen.

## Feature 004 – Aufbewahrung und Löschung

**Grundlage**: specs/004-aufbewahrung-loeschung, ADR 0010

### Einmalige Wirkung beim ersten Start

- **Alte Sicherheitsereignisse verschwinden.** Beim ersten Start legt die Anwendung einen
  TTL-Index auf `security_events.occurredAt` mit 731 Tagen an. MongoDB entfernt daraufhin
  einmalig alle Sicherheitsereignisse und Lesezugriffe, die älter als 731 Tage sind, innerhalb
  etwa einer Minute. Das ist gewollt (Spec FR-013). Wer diese Einträge noch braucht, etwa für
  eine laufende Untersuchung, sichert sie vor dem Einspielen gesondert.
- **Der erste Löschlauf löscht nichts.** Er zählt die fälligen Mandate und wartet auf die
  Freigabe eines Administrators unter „Verwaltung → Aufbewahrung“ (Spec FR-005a). Vorher die
  bestehenden Hinderungsgründe als Löschsperren setzen.

### Vor dem Einspielen

- Rolle `veraRetention` und Benutzer `vera_retention` mit eigenem Zertifikat anlegen
  (`deploy/mongodb/retention-role.js`, deploy/mongodb/README.md). Die Webanwendung bekommt
  diese Zugangsdaten nie.
- Täglichen Zeitplaner einrichten: `RetentionApplication run` um 02:30 Uhr Europe/Berlin mit
  `VERA_RETENTION_MONGODB_URI` (docs/operations/maintenance.md, production-readiness P-19).
- Aufbewahrung der Sicherungen auf mindestens und höchstens 35 Tage einstellen
  (docs/operations/backup-restore.md, production-readiness P-20).
- Wiederherstellungsverfahren mit der neuen Prüfliste und dem Schritt `restored` übernehmen
  (docs/operations/backup-restore.md).

### Einstellungen

- `vera.retention.restriction-enabled` (`VERA_RETENTION_RESTRICTION_ENABLED`) ist standardmäßig
  aus. Erst einschalten, wenn der Export an die Finanzbehörde in Betrieb ist (Spec FR-010a; mit
  Feature 005 erfüllt).

### Sichtbare Änderungen

- Administratoren: neuer Eintrag „Aufbewahrung“ mit Löschsperren, Freigabe und Bestätigung nach
  einer Wiederherstellung; ein Hinweispunkt zeigt, wenn eine Aktion aussteht.
- Vertrauenspersonen: ab dem 1.1. des vierten Jahres nach Vertragsende fehlen bei archivierten
  Mandaten Kontaktdaten, Bemerkungen, „Mitglied seit“, „optierend“ und die Aushändigung der
  Unterlagen, mit einem Hinweis. Ab dem 1.1. des elften Jahres sind die Mandate gelöscht.
  Während einer Wiederherstellung sind Mandate vorübergehend nicht verfügbar.
- Datenschutzhinweise: die Ergänzung zur Speicherdauer ist vor dem Produktivbetrieb
  freizugeben (production-readiness P-16, Spec FR-021).
