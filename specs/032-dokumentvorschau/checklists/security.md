# Security Checklist: Vorschau für Dokumente und Bilder

**Purpose**: Vor der Umsetzung prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind die Darstellung fremder PDFs auf der Seite von VERA, der Zugriff und sein Nachweis, Spuren auf dem Gerät, unvollständig dargestellte Seiten und die neue Abhängigkeit.
**Created**: 2026-12-26
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks` und `/speckit-implement`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Fremde Dateien im Browser

- [x] CHK001 Ist vollständig aufgezählt, welche Inhalte einer Datei wirkungslos bleiben müssen (Skripte, Aktionen, Formulare, Links, eingebettete Dateien)? [Completeness, Spec §FR-020, Plan T-V1, T-V2]
  - Regelung: [FR-020](../spec.md#fr-020)
- [x] CHK002 Ist eindeutig, welche Angaben aus einem fremden Schreiben VERA anzeigen darf und welche nicht (Seitenbild, Text, Titel, Verfasser)? [Clarity, Spec §FR-021, Plan T-V8]
  - Regelung: [FR-021](../spec.md#fr-021)
- [x] CHK003 Passen „nur das Bild der Seiten“ für Schreiben und der lesbare Text für Screenreader widerspruchsfrei zusammen? [Consistency, Spec §FR-021, §FR-033]
  - Regelung: [FR-021](../spec.md#fr-021), [FR-033](../spec.md#fr-033)
- [x] CHK004 Ist die Grenze zwischen Datei und Bedienung von VERA so beschrieben, dass sich „außerhalb ihrer Seitenfläche“ objektiv prüfen lässt? [Measurability, Spec §FR-020]
  - Regelung: [FR-020](../spec.md#fr-020)
- [x] CHK005 Sind die Grenzen gegen Überlastung mit Werten festgelegt, oder verweist die Spec eindeutig auf die Stelle, an der sie stehen? [Clarity, Spec §FR-023, Data Model „Feste Schutzgrenzen“]
  - Regelung: [FR-023](../spec.md#fr-023); weitere Werte in [data-model.md](../data-model.md#feste-schutzgrenzen-nicht-einstellbar)
- [x] CHK006 Ist festgelegt, wie schnell bekannte Sicherheitslücken in dem Teil behoben sein müssen, der fremde Dateien verarbeitet, und was bis dahin gilt (z. B. Vorschau für Schreiben abschalten)? [Gap, Plan T-V10]
  - Regelung: [FR-028](../spec.md#fr-028)
- [x] CHK007 Ist benannt, wann das Risiko fremder PDFs neu zu bewerten ist (#60, #75, #78, #80) und wer dem Restrisiko R-28 zustimmt? [Assumption, Plan Restrisiken]
  - Regelung: [Assumptions](../spec.md#assumptions), [FR-040](../spec.md#fr-040); Zustimmung durch Jochen in [plan.md](../plan.md#threat-model)

## Schutz der Seite und Lieferkette

- [x] CHK008 Ist eindeutig, ob die Content-Security-Policy unverändert bleiben muss? Die Spec lässt „jede andere Änderung“ mit Begründung zu, der Plan schließt sie aus. [Conflict, Spec §FR-022, Plan Constraints]
  - Regelung: [FR-022](../spec.md#fr-022)
- [x] CHK009 Ist „keine fremden Dienste oder Adressen“ auch für Schriften, Hilfsdateien und Fehlermeldungen festgelegt und messbar? [Completeness, Measurability, Spec §FR-022, §SC-004]
  - Regelung: [FR-022](../spec.md#fr-022), [SC-004](../spec.md#sc-004)
- [x] CHK010 Sind Auswahl, feste Version und Prüfung einer neuen Abhängigkeit als Anforderung oder Vorgabe benannt? [Dependency, Spec §Assumptions, Plan T-V10]
  - Regelung: [FR-028](../spec.md#fr-028), [Assumptions](../spec.md#assumptions)

## Zugriff und Nachweis

- [x] CHK011 Sind für jede der vier Dateiarten die berechtigte Rolle und das Verhalten für alle anderen festgelegt? [Completeness, Spec §FR-001, §FR-024]
  - Regelung: [FR-001](../spec.md#fr-001), [FR-024](../spec.md#fr-024)
- [x] CHK012 Gibt es ein messbares Erfolgskriterium dafür, dass fremde und nicht vorhandene Dateien sich gleich verhalten? [Acceptance Criteria, Gap, Spec §FR-024]
  - Regelung: [FR-024](../spec.md#fr-024), [SC-008](../spec.md#sc-008)
- [x] CHK013 Ist festgelegt, was mit einer offenen Vorschau geschieht, wenn das Konto währenddessen gesperrt wird oder das Mandat eingeschränkt oder gelöscht wird? [Edge Case, Gap, Spec §Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases)
- [x] CHK014 Ist eindeutig, wie viele Lesezugriffe entstehen, wenn jemand erneut versucht, neu öffnet oder neben der Vorschau direkt herunterlädt? [Clarity, Spec §FR-013, §FR-025, §FR-031, §SC-005]
  - Regelung: [FR-013](../spec.md#fr-013), [FR-025](../spec.md#fr-025), [FR-031](../spec.md#fr-031), [SC-005](../spec.md#sc-005)
- [x] CHK015 Ist begründet, warum Abrufe von Fotos nicht einzeln protokolliert werden, Schreiben und Versicherungsscheine aber schon? [Consistency, Spec §FR-025]
  - Regelung: [FR-025](../spec.md#fr-025)
- [x] CHK016 Ist festgelegt, was gilt, wenn der Lesezugriff nicht protokolliert werden kann? [Coverage, Exception Flow, Spec §FR-025]
  - Regelung: [FR-025](../spec.md#fr-025)
- [x] CHK017 Ist festgelegt, ob ein Sicherheitsereignis entsteht, wenn sich eine gespeicherte Datei nicht anzeigen lässt oder eine Schutzgrenze erreicht, oder ist der Verzicht begründet? [Gap, Spec §FR-023, §FR-030]
  - Regelung: [FR-023](../spec.md#fr-023)

## Datenschutz auf dem Gerät (DSGVO)

- [x] CHK018 Ist abschließend festgelegt, wo Dateien und Seitenbilder liegen dürfen und wann sie verworfen sein müssen? [Completeness, Spec §FR-026, §SC-006]
  - Regelung: [FR-026](../spec.md#fr-026), [SC-006](../spec.md#sc-006)
- [x] CHK019 Ist geregelt, dass Inhalte nach dem Abmelden oder Sitzungsende auch über „Zurück“ im Browser nicht wieder erscheinen? [Coverage, Gap, Spec §FR-026]
  - Regelung: [FR-026](../spec.md#fr-026)
- [x] CHK020 Sind Dateinamen für Herunterladen und Drucken so festgelegt, dass keine Personennamen darin stehen, auch der Titel des Druckauftrags? [Completeness, Spec §FR-010, §FR-027]
  - Regelung: [FR-010](../spec.md#fr-010), [FR-027](../spec.md#fr-027)
- [x] CHK021 Sind alle Orte genannt, an denen Inhalte, Namen und Titel nicht stehen dürfen, auch bei Fehlern? [Completeness, Spec §FR-027, Plan T-V9]
  - Regelung: [FR-027](../spec.md#fr-027)
- [x] CHK022 Sind die Grenzen des Schutzes benannt, die VERA nicht durchsetzen kann (Bildschirmfoto, Druckwarteschlange, heruntergeladene Datei)? [Assumption, Spec §Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions)
- [x] CHK023 Ist geklärt, ob sich Zweck, Empfänger oder Speicherdauer ändern und ob Datenschutzhinweise und Verzeichnis der Verarbeitungstätigkeiten anzupassen sind? [Gap, Spec §FR-040]
  - Regelung: [FR-041](../spec.md#fr-041)

## Störungen und Verlässlichkeit

- [x] CHK024 Ist „unvollständig“ so bestimmt, dass sich prüfen lässt, wann der Hinweis erscheinen muss, und gibt es dafür ein Erfolgskriterium? [Measurability, Spec §FR-030, Plan T-V7]
  - Regelung: [FR-030](../spec.md#fr-030), [SC-009](../spec.md#sc-009)
- [x] CHK025 Steht in der Spec, was beim Drucken gilt, wenn eine Seite unvollständig ist? Bisher legt das nur der Vertrag der Oberfläche fest. [Gap, Consistency, Spec §FR-011, §FR-030, Contract ui.md „Drucken“]
  - Regelung: [FR-030](../spec.md#fr-030), [SC-009](../spec.md#sc-009)
- [x] CHK026 Ist festgelegt, wie VERA sich in Browsern ohne Vorschau verhält, ohne dass Schutz oder Download entfallen? [Coverage, Alternate Flow, Spec §FR-034]
  - Regelung: [FR-034](../spec.md#fr-034)

## Unterlagen

- [x] CHK027 Sind alle Regeln und Unterlagen genannt, die sich durch die Anzeige fremder Dateien ändern, auch die Risikoakzeptanz (R-26, R-28)? [Completeness, Dependency, Spec §FR-040, Plan Restrisiken]
  - Regelung: [FR-040](../spec.md#fr-040), [FR-041](../spec.md#fr-041)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-26 im Auftrag von Jochen: 11 Punkte waren durch die Spec abgedeckt; für CHK005, CHK006, CHK008 bis CHK010, CHK012 bis CHK014, CHK017, CHK019, CHK020, CHK022 bis CHK025 und CHK027 wurde die Spec ergänzt (siehe Clarifications).
- Zitate in CHK008 und CHK025 geben den Stand vor der Ergänzung wieder.
- Jochen hat dem Restrisiko R-28 und der Anpassung von R-26 am 2026-12-26 zugestimmt (plan.md).
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
