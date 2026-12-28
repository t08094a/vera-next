# Security Checklist: Druck- und PDF-Profile

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind der Zugriff auf Versicherungsscheine und Profile, die Eingabeprüfung, die Unversehrtheit des zusammengestellten Dokuments, Grenzen und der Umgang mit Namen.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [contracts/api.md](../contracts/api.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Jochen (Review des PR).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff

- [x] CHK001 Ist festgelegt, wer Profile lesen und ändern darf und dass kein Aufruf ein Konto entgegennimmt? [Completeness, Spec §FR-030]
  - Regelung: FR-030
- [x] CHK002 Sind die Rechte für die Ausgabe nach Profil dieselben wie für das gespeicherte Dokument, auch für fremde, unbekannte und eingeschränkte Mandate? [Consistency, Spec §FR-031, 021 §FR-014]
  - Regelung: FR-031
- [x] CHK003 Ist festgelegt, was bei einem inzwischen gelöschten Profil geschieht, ohne dass die Antwort etwas über das Mandat verrät? [Edge Case, Spec Edge Cases, Research R8]
  - Regelung: Edge Cases, R8
- [x] CHK004 Ist festgelegt, dass jede Ausgabe genau einmal und vorher als Lesezugriff protokolliert wird? [Measurability, Spec §FR-031, §SC-005]
  - Regelung: FR-031, SC-005

## Eingaben und Grenzen

- [x] CHK005 Sind für alle Eingaben Länge, Wertebereich, erlaubte Werte und Eindeutigkeit in Zahlen festgelegt? [Clarity, Spec §FR-004, data-model.md]
  - Regelung: FR-004, data-model.md „Prüfregeln“
- [x] CHK006 Ist festgelegt, dass der Server prüft und bei Fehlern abweist, statt still zu korrigieren? [Completeness, Spec §FR-032]
  - Regelung: FR-032
- [x] CHK007 Ist die Größe einer Zusammenstellung so begrenzt, dass Server und Browser nicht überlastet werden? [Coverage, Spec §FR-004, §SC-004]
  - Regelung: FR-004 (20 Exemplare), SC-004, FR-021 (Abbruch)
  - Bewertung: Für den Server ist die Grenze beziffert, für den Browser nicht. Beim Drucken zeichnet er jede Seite einzeln, auch
    Wiederholungen. Gemessen am 2026-12-28 (Chromium in der Cloud, 200 Positionen, 5 Seiten Inhalt): „Gesamtausdruck“ mit
    13 Seiten 1,4 s und 9 MB, 20× Inhalt mit 100 Seiten 6,8 s und 64 MB.
  - Einschätzung: Gleiche Seiten nur einmal zu zeichnen lohnt sich dafür nicht. Restrisiko: Mit 5000 Positionen (Voreinstellung
    der Höchstzahl, 024) wären es hochgerechnet bei „Gesamtausdruck“ rund 17 s und 160 MB, bei 20× Inhalt rund 3 Minuten und
    1,6 GB; dann kann der Tab der Vertrauensperson abstürzen. Der Druck zeigt den Fortschritt und lässt sich abbrechen, andere
    Personen und Daten sind nicht betroffen. Jochen nimmt dieses Restrisiko hin (2026-12-28).
- [x] CHK008 Ist die Grenze für das Speichern von Profilen beziffert und als feste Schutzgrenze gekennzeichnet? [Clarity, Spec §FR-033]
  - Regelung: FR-033
- [x] CHK009 Ist gleichzeitiges Ändern in zwei Fenstern geregelt? [Edge Case, Spec §FR-032, Edge Cases]
  - Regelung: FR-032, Edge Cases

## Unversehrtheit des Dokuments

- [x] CHK010 Ist festgelegt, dass das unterschriebene Dokument unverändert bleibt und die Ausgabe Seite für Seite damit übereinstimmt? [Completeness, Spec §FR-010, §FR-012]
  - Regelung: FR-010, FR-012, SC-003
- [x] CHK011 Ist die Regel für Leerseiten eindeutig, auch für das letzte Dokument und mehrseitige Versicherungsscheine? [Clarity, Spec §FR-011]
  - Regelung: FR-011, SC-002
- [x] CHK012 Ist festgelegt, dass die Ausgabe keine aktiven Inhalte enthält und weder am Server noch im Browser gespeichert bleibt? [Coverage, Spec §FR-013, §FR-031]
  - Regelung: FR-013, FR-031, FR-021 mit 032 FR-026

## Datenschutz (DSGVO)

- [x] CHK013 Ist begründet, warum Profile nicht wie die Angaben der Vertrauensperson verschlüsselt werden, und ist das Restrisiko benannt? [Assumption, Research R5]
  - Regelung: FR-034, R5
- [x] CHK014 Ist festgelegt, wo der Name eines Profils nicht stehen darf? [Completeness, Spec §FR-034]
  - Regelung: FR-034
- [x] CHK015 Sind Speicherdauer, Löschung und Auskunft für Profile geregelt? [Completeness, Spec §FR-035]
  - Regelung: FR-035
- [x] CHK016 Ist festgehalten, welche Unterlagen (Aufbewahrung, Sicherheitsinventar, Datenbankrolle) sich ändern? [Traceability, Spec §FR-035, §FR-040]
  - Regelung: FR-035, FR-040

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen ergänzt: Auskunft nach Art. 15 DSGVO (FR-035), eingeschränkte Mandate und keine Speicherung der Zusammenstellung (FR-031).
- Bewertet am 2026-12-28 im Auftrag von Jochen gegen den gemergten Stand: alle 16 Punkte sind erfüllt, CHK007 mit
  hingenommenem Restrisiko.  Dabei ergänzt: fehlendes `blankPages` in den Prüfregeln (CHK005), Leerraum am Rand als einzige Korrektur in FR-032 (CHK006),
  Verweis auf 032 FR-026 für den Druck in FR-021 (CHK012). Der Code entsprach dem schon.
