# ADR 0031: Dokumentvorschau mit pdf.js

**Status**: Angenommen (2026-12-26, Jochen; Grundlage research R1 bis R11 in
`specs/032-dokumentvorschau`, Issue #61).

## Kontext

Versicherungsschein, Schreiben, Fotos und Probedokument sollen sich in VERA ansehen lassen, ohne dass eine Datei
auf dem Gerät entsteht. Fest stehen dabei:

- Schreiben sind fremde Dateien. Nichts daraus darf ausgeführt oder anklickbar werden (032 FR-020, FR-021).
- Die Content-Security-Policy (CSP) bleibt unverändert, und VERA liefert alles selbst aus (032 FR-022).
- Eine unvollständig dargestellte Seite darf nie wie eine vollständige wirken (032 FR-030).
- Die Vorschau arbeitet auch in Browsern, die selbst keine PDFs anzeigen (032 FR-034).

## Entscheidung

- **pdf.js zeichnet jede Seite als Bild** (`pdfjs-dist`, Variante `legacy`). Benutzt wird nur die Kernbibliothek. Die
  fertige Oberfläche, Skripte, XFA und die Ebene für Links und Formulare bleiben weg.
- **Laden erst bei Bedarf**: Bibliothek und Worker sind eigene Dateien, die erst mit der ersten Vorschau geladen werden.
- **Schriften und Bilddekoder von VERA**: Ein kleines Vite-Plugin legt sie samt Lizenzen unter
  `/assets/pdfjs-<Version>/` ab. Die Dekoder laufen als JavaScript, weil WebAssembly die CSP lockern würde.
- **Eigener Worker-Einstieg**: pdf.js lässt fehlende oder defekte Bilder nur mit einer Warnung in der Konsole weg. Der
  Einstieg meldet, dass gewarnt wurde, ohne den Text. Die betroffene Seite bekommt einen Hinweis.
- **Drucken als Bild** mit 300 dpi über eigene Druckseiten (032 FR-011). `blob:` in der CSP ist dafür nicht nötig.
- **Feste Schutzgrenzen**: 40 Megapixel je Bild im PDF, 16 Megapixel je gezeichneter Seite, 15 Sekunden je Seite. Danach
  wird der Worker beendet.
- **Kein Umbau am Server**: Vorschau und Download benutzen dieselben Adressen, Rechte und Lesezugriffe.

## Neue Abhängigkeit

| Paket | Version | Zweck | Lizenz |
|---|---|---|---|
| `pdfjs-dist` | 6.5.438 | zeichnet PDFs im Browser | Apache-2.0 |

Mitgeliefert werden daraus, jeweils unverändert und mit Lizenztext:

| Teil | Zweck | Lizenz |
|---|---|---|
| Liberation Sans 1.07.4 | ersetzt Helvetica und Arial, wenn die Schrift im PDF fehlt | GPL 2 mit Ausnahme für Schriften |
| Foxit-Schriften | ersetzen die übrigen Standardschriften | BSD (3 Klauseln) |
| OpenJPEG | Bilder im Format JPEG 2000 | BSD (2 Klauseln), Anbindung von Mozilla ebenso |
| JBIG2-Dekoder aus PDFium | Bilder im Format JBIG2 und Fax | BSD (3 Klauseln), Anbindung von Mozilla Apache-2.0 |

Die Ausnahme für Schriften gilt für Dokumente, die Liberation Sans benutzen. Wer die Schriftdateien selbst weitergibt, muss
nach der GPL 2 auch auf die Quellen hinweisen. **Entschieden am 2026-12-27 (Jochen)**: VERA nimmt keinen Hinweis auf die Quellen
auf, weil die Schriftdateien nicht weitergegeben werden. Der Lizenztext wird weiter mitgeliefert.

`pdfjs-dist` nennt `@napi-rs/canvas` (MIT) als optionale Abhängigkeit. Sie dient nur Node und gelangt nicht in den Browser;
Installationsskripte sind abgeschaltet.

## Folgen

- **Älteste Browser der Vorschau** sind Chrome und Edge 125, Safari 18 und der aktuelle Firefox ESR. In älteren Browsern
  sagt VERA, dass die Vorschau nicht möglich ist, und bietet das Herunterladen an.
- **pdf.js verarbeitet fremde Dateien auf der Seite von VERA.** Sicherheitslücken darin haben eigene, kürzere Fristen
  (032 FR-028, docs/operations/dependency-updates.md). Das Restrisiko steht ab der Anzeige von Schreiben als R-28 in
  docs/risk-acceptance.md.
- Auch harmlose Warnungen von pdf.js lösen den Hinweis aus. Jede neue Version muss die heilen und defekten Prüfdateien
  der E2E-Tests bestehen.
- Können andere als die hochladende Person Dateien öffnen (#75, #78, #80), ist die Trennung neu zu bewerten.
- **Neubewertung für #60 (2026-12-29, Feature 044)**: Die Vorschau zeigt auch unterschriebene Dokumente. Ablegen und öffnen kann sie nur die
  zuständige Vertrauensperson, Prüfung und Darstellung sind dieselben wie bei Schreiben. Die Entscheidung gilt unverändert.
- **Neubewertung für #78 (2026-12-29, Feature 046)**: Erstmals öffnen andere als die ablegende Person hochgeladene Dateien: die
  Geschäftsstelle den unterschriebenen Versicherungsschein. Ablegen kann ihn nur eine angemeldete Vertrauensperson am eigenen Mandat, mit
  Eintrag im Änderungsprotokoll. Prüfung, Auslieferung und Darstellung als bloßes Bild bleiben gleich. Eine Lücke in pdf.js träfe aber eine
  Sitzung, die alle gemeldeten Mandate liest. Ein abgeschottetes `<iframe>` würde das mindern, verlangt aber weiter eine gelockerte CSP.
  Die Entscheidung bleibt; das Restrisiko R-28 hat Jochen am 2026-12-29 mit Auflage akzeptiert.
- **Neubewertung für #75 (2026-12-29, Feature 049)**: Nach einer Übergabe öffnet die neue Vertrauensperson Schreiben, Fotos und Dokumente, die
  eine andere abgelegt hat. Prüfung, Auslieferung und Darstellung bleiben gleich; eine Lücke in pdf.js träfe eine Sitzung, die nur eigene Mandate
  liest. Die Entscheidung bleibt; R-26 und R-28 hat Jochen am 2026-12-30 erneut akzeptiert.

## Verworfen

- **Betrachter des Browsers** in `<iframe>` oder `<object>`: verlangt eine gelockerte CSP, führt je nach Browser Skripte und
  Links aus und fehlt auf vielen Handys.
- **Seitenbilder vom Server**: Das Zeichnen fremder PDFs auf dem Server hat ADR 0029 als angreifbar verworfen.
- **`react-pdf`**: weitere Pakete für dieselbe Bibliothek.
- **Abgeschottetes `<iframe>`**: stärkere Trennung, aber gelockerte CSP und eigene Verständigung für Zoom, Tastatur und Druck.
