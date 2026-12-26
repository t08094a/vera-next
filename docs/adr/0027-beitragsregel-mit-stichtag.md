# ADR 0027: Beitragsregel mit Stichtag für Reduzierungen und wählbarem Bezugstag

**Status**: Angenommen (2026-12-25, mit der Umsetzung von Feature 027-beitragsregel-stichtag;
Grundlage research R1 bis R9, Issue #93). Ergänzt ADR 0014.

## Kontext

Der Jahresbeitrag entstand aus der Gesamtsumme am Tag der Erzeugung (ADR 0014). Eine Reduzierung im
Herbst senkte damit den Beitrag des ganzen Jahres. Nach der Regel des Vereins senken Reduzierungen den
Beitrag des laufenden Jahres nur, wenn sie bis zu einem Stichtag gelten, üblicherweise Ende Februar;
Erhöhungen zählen immer voll. Außerdem war ein Einzug im Januar für das vorige Jahr nicht richtig
möglich: Es zählte der Stand im Januar, und zum Jahresende gekündigte Mandate fehlten.

## Entscheidung

- **Beitragsrelevante Summe** ist der höhere Wert aus dem Stand am Bezugstag und dem Stand am Stichtag
  des Wirtschaftsjahres. Stände dazwischen zählen nicht. Gilt am Stichtag keine Version oder liegt er
  nach dem Bezugstag, zählt nur der Bezugstag (Jochen 2026-12-25).
- **Bezugstag statt Wirtschaftsjahr** (R1): Wählbar ist heute oder ein Tag ab dem ersten Tag des vorigen
  Wirtschaftsjahres. Er bestimmt Wirtschaftsjahr, Prämiensatz und Stichtag.
- **„Gültig ab“ der abgeschlossenen Versionen** entscheidet, nicht der Zeitpunkt des Abschlusses. Beide
  Summen stammen aus dem verschlüsselten Schnappschuss, nicht aus dem ungeschützten Feld der Version
  (R3).
- **Laufende Mandate am Bezugstag** (R2): Auch inzwischen archivierte Mandate zählen, wenn ihr Vertrag
  an dem Tag noch lief; eingeschränkte, reduzierte und gelöschte nie. Bankverbindung und
  Einzugsermächtigung zählen in der aktuellen Fassung. Eine widerrufene Ermächtigung macht das Mandat
  für jeden Bezugstag zum Barzahler; dafür lässt sie sich auch an archivierten Mandaten widerrufen.
- **Stichtage in den Einstellungen** (R4) mit Zeiträumen wie die Prämiensätze; voreingestellt ist der
  letzte Tag im Februar. Betrifft eine Änderung ein Jahr, für das es schon eine Datei gibt, verlangt
  VERA eine Bestätigung.
- **Die Datei muss der Vorschau entsprechen**: Weichen Anzahl oder Summe ab, entsteht keine Datei.
- **Hinweis beim Abschluss einer Version** (R5): `mandate` veröffentlicht die Schnittstelle
  `ContributionCutoffs`, `contribution` implementiert sie. Die Abhängigkeit bleibt einseitig
  `contribution` → `mandate`.
- **Beide Summen nur in VERA**: Vorschau und druckbare Listen zeigen sie, die SEPA-Datei nur den Betrag.
  Gespeichert werden je Erzeugung Bezugstag, Stichtag und zwei Zahlen, keine Summen je Mandat.

## Folgen

- Beiträge können höher sein als nach der bisherigen Berechnung, wenn ein Mandat nach dem Stichtag
  reduziert wurde. Die Liste „Mandate mit höherer beitragsrelevanter Summe“ macht das erklärbar.
- Je Mandat werden höchstens zwei Versionen entschlüsselt. Gemessen mit 1.000 Mandaten zu je fünf
  Versionen mit 50 Positionen (`ContributionPreviewPerformanceTest`, Entwicklungsrechner): langsamste
  Vorschau 2,0 s. Die Grenze aus SC-005 (10 s) prüft der nächtliche Lauf.
- Wer die Rolle „Lastschrift“ hat, kann mit einem früheren Bezugstag einen anderen Betrag erzeugen
  (Risikoakzeptanz R-24).

## Verworfen

- **Stand zum Jahresende speichern**: zusätzliche Kopie von Mandatsdaten, die Löschregeln bräuchte.
- **Wirtschaftsjahr und Bezugstag getrennt wählen**: widersprüchliche Eingaben möglich.
- **Stichtag fest im Programm**: Der Verein kann ihn beschließen und muss ihn selbst ändern können.
- **Beide Summen im Verwendungszweck**: Versicherungssummen gingen an die Banken.
