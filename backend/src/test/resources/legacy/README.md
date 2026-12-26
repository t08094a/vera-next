# Künstliche Testdateien des Altsystems (Feature 024)

Alle Dateien hier sind **erfunden** und mit dem **Testschlüssel** `Testschluessel01` verschlüsselt,
der nur in Tests gilt. Echte `*.vera`-Dateien, Sicherungen oder der Schlüssel des echten
Altsystems gehören nie in dieses Repository (Issue #76, spec FR-015).

Neu erzeugen (nur Python-Standardbibliothek, AES steht im Skript):

```bash
python3 generate.py
```

| Datei | Zweck |
|---|---|
| `gueltig-1.vera` | Hof mit Erntewert, Aufräumarbeiten, Maschine, Schlepper, zwei Rinderställen, Pflanzenschutz, unbekanntem Artikel, Einzelstück, Milchkühen, Wohnzimmer, Sonstigem häuslichem Inventar, Zeile ohne Artikel-ID, zwei Ausdrucken |
| `gueltig-2.vera`, `gueltig-3.vera` | kleine Mandate; in `gueltig-3.vera` eine ungültige E-Mail-Adresse |
| `ohne-ausdruck.vera` | kein Ausdruck: „gültig ab“ muss eingegeben werden |
| `ohne-nummer.vera` | Mandatsnummer „unbekannt“ |
| `abweichung.vera` | Summe weicht vom letzten Ausdruck ab |
| `ungueltige-felder.vera` | PLZ mit vier Ziffern, Anschrift ohne Hausnummer |
| `lange-notizen.vera` | Notizen mit 9.000 Zeichen auf Überlaufseiten |
| `varianten.vera` | optierend, Firma, ungültige IBAN, Erntewerte ohne Angaben, Silomais mit Rundung, Futter 2, PKW mit ungültigem Kennzeichen, Maschine über 50.000 €, Einzelstück mit Kaufdaten, Maßeinheit, zu langer Stallname, Name aus dem Katalog der Datei, Zeile ohne Betrag, Gleitkommabetrag |
| `firma-konto.vera` | Firma, Vorname und Nachname mit gültiger IBAN (028) |
| `langer-name.vera` | Firma und Nachname je 100 Zeichen, zusammen über der Grenze (028) |
| `abgelehnt-zeilen.vera` | ungültige Summe 5, unbekannte Summe, negativer Betrag |
| `viele-zeilen.vera` | 2.100 Zeilen (mehrstufiger B-Baum, zu groß) |
| `zwei-mandate.vera` | zwei Zeilen in `client` |
| `falscher-schluessel.vera` | mit anderem Schlüssel verschlüsselt |
| `beschaedigt.vera` | ab Seite 2 zerstört |
| `pdf-als.vera` | keine VERA-Datei |
| `paket.zip` | Paket mit sechs Dateien und `vera.pref` |
| `paket-100.zip` | 100 kleine Mandate für den Lasttest |
| `sqlite-zyklus.vera` | Wurzel der Tabelle `data` zeigt auf sich selbst |
| `sqlite-tiefe.vera` | Kette von 40 Innenseiten vor der Tabelle `data` |
| `sqlite-laenge.vera` | Zeile in `client` reicht über das Seitenende |
| `zip-bombe.zip` | 300 MB Nullen, Kopf behauptet 4096 Byte |
| `verhaeltnis.zip` | 1,5 MB Nullen, Verhältnis weit über 100 |
| `viele-eintraege.zip` | 501 Einträge |
| `pfad.zip` | `../`, absolute Pfade, Laufwerk, `a/../../`, dazu eine gültige Datei in einem Ordner |
