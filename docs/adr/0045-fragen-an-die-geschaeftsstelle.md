# ADR 0045: Fragen an die Geschäftsstelle

**Status**: Vorgeschlagen (Grundlage research R1 bis R10 in `specs/050-fragen-geschaeftsstelle`). Ergänzt ADR 0005, ADR 0007 und ADR 0041.

## Kontext

Findet eine Vertrauensperson unter „Häufige Fragen“ keine Antwort, musste sie anrufen oder eine E-Mail schreiben, in der leicht Angaben zu einem
Mitglied stehen. Jochen hat am 2026-12-30 entschieden: Die Geschäftsstelle antwortet in VERA, ohne E-Mail; Geschäftsführer und Schreibkraft
antworten; beide Seiten schreiben hin und her, bis eine die Frage abschließt.

## Entscheidung

- **Eigenes Modul `question`** mit der Sammlung `office_questions`. Eine Frage braucht kein Mandat und gehört der Person, die sie stellt. Das Modul
  veröffentlicht nur die Neuverschlüsselung für das Wartungswerkzeug.
- **Ein Dokument je Frage** mit eigenem Datenschlüssel und höchstens 50 Beiträgen. Betreff und jeder Text sind einzeln verschlüsselt und an Frage,
  Feld und Stelle im Verlauf gebunden.
- **Bezug zu einem Mandat** nur als Kennung und Nummer, geprüft über `ReportedMandates`. Die Geschäftsstelle bekommt nur die Nummer.
- **Jede Änderung nennt, wie viele Beiträge die Person gesehen hat.** Stimmt die Zahl nicht mehr, speichert VERA nichts.
- **Benachrichtigt wird in VERA**: Zahl im Menü der Geschäftsstelle, Hinweis über der Mandatsliste der Vertrauensperson.
- **Schreibkraft**: Für Fragen darf sie anders als bei Meldungen (ADR 0041) auch schreiben, denn eine Antwort ändert kein Mandat. Dafür gibt es eine
  eigene Regel vor der allgemeinen für `/api/office/**`.

## Verworfen

- E-Mail: VERA versendet keine. Es bräuchte Anbieter, Zugangsdaten, Ausgang ins Netz und eine Auftragsverarbeitung.
- Rückfragen aus 046 erweitern: Sie setzen Meldung und Mandat voraus und enden mit der Meldung.
- Übernahme in die „Häufigen Fragen“: Antworten enthalten oft Angaben zu Mitgliedern.
- Datenschlüssel des Mandats: Fragen ohne Bezug haben keinen, und `mandate` gibt ihn nicht heraus.

## Folgen

- Im Freitext können trotz Hinweis Namen von Mitgliedern stehen. Sie bleiben bis zu zwei Jahre nach dem Ende der Frage lesbar (R-40).
- Wartende Fragen enden nicht von selbst.
- Wird ein Mandat nach Widerspruch oder als Fehlanlage gelöscht, verschwinden seine Fragen in derselben Transaktion. Nach einer Rücksicherung holt der
  Abgleich das nicht nach (research R10).
- `shared` bekommt `RandomIds`, `TextCharacters`, `RequestOrigin` und `LoggedIn` statt weiterer Kopien. `mandate` und `office` stellen später um.
- Neue Rechte der Datenbankrolle `veraApp`: `office_questions` (docs/operations/atlas-rolle-veraapp.md).
