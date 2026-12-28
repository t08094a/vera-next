# ADR 0033: Druck- und PDF-Profile

**Status**: Vorgeschlagen (2026-12-28; Grundlage research R1 bis R9 in `specs/036-druck-pdf-profile`, Issue #71). Angenommen mit
dem Merge durch den Verantwortlichen.

## Kontext

Vertrauenspersonen brauchen den Versicherungsschein mehrfach und in fester Reihenfolge, auf Papier anders als in der Datei. Fest
stehen dabei:

- Das beim Abschluss gespeicherte PDF ist das vereinbarte Dokument und ändert sich nie (021 FR-002).
- Anlagen (#72) kommen später als weitere Dokumente dazu.
- Ein Browser kann den beidseitigen Druck nicht einschalten; er lässt sich nur mit Leerseiten vorbereiten.

## Entscheidung

- **Der Server stellt je Abruf zusammen** und speichert nichts. Er kopiert Seiten des gespeicherten PDFs mit `PdfCopy` aus
  OpenPDF. Entspricht die Folge dem Original, liefert er die gespeicherte Datei Byte für Byte.
- **Ein Weg für Druck und PDF**: ein Endpunkt mit Art und Profil. Der Browser druckt das Ergebnis wie bisher als Bilder mit
  300 dpi (ADR 0031).
- **Zwei getrennte Listen je Konto** im Modul `trustedperson`. Vorgegebene Profile stehen im Code; gespeichert werden nur eigene
  Profile, Favoriten und die Wahl der Leerseiten.
- **`mandate` fragt über den Port `OutputProfiles`** nach einem Profil der angemeldeten Person, bevor es das Mandat liest. Ein
  gelöschtes Profil kostet so keinen Lesezugriff und verrät nichts über das Mandat.
- **Unverschlüsselt**: Profile enthalten keine Mandatsdaten. Das Formular bittet, keine Namen von Mitgliedern einzutragen.
- **Leerseiten** stehen vor jedem weiteren Exemplar, wenn bisher eine ungerade Zahl von Seiten ausgegeben ist. So beginnt jedes
  Dokument auf einer Vorderseite.

## Verworfen

- Seitenfolge im Browser: Regeln doppelt, und für die Datei wäre eine weitere Bibliothek nötig.
- Dokumente je Profil neu erzeugen: könnte vom unterschriebenen Dokument abweichen.
- Profile bei den Angaben der Vertrauensperson: Diese sind verschlüsselt, protokolliert und an Name und Telefon gebunden.

## Folgen

- Die Trennung von Versicherungsschein und Inhalt beruht darauf, dass der Versicherungsschein genau eine Seite hat (021 FR-003).
  Wird er mehrseitig, muss die Seitenzahl je Version gespeichert werden.
- Drucken und Herunterladen aus der Vorschau sind eigene Lesezugriffe.
- Die Datenbankrolle `veraApp` braucht Rechte auf `trusted_person_output_profiles`, bevor die Version eingespielt wird.
- Das Löschen von Konten (eigenes Feature) muss die Profile mitlöschen.
