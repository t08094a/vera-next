# Security Checklist: Kündigung und Rücknahme mit Termin und Schreiben

**Purpose**: Vor der Umsetzung prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind hochgeladene Dateien, der Zugriff auf eingescannte Schreiben, Änderungen an archivierten Mandaten, der Nachweis im Protokoll und die Löschung.
**Created**: 2026-12-26
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-implement`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Hochgeladene Dateien

- [x] CHK001 Sind erlaubte Formate, Größe, Seitenzahl und Bildmaße vollständig und mit Zahlen festgelegt? [Completeness, Spec §FR-010, §FR-012]
  - Regelung: [FR-010](../spec.md#fr-010), [FR-012](../spec.md#fr-012)
- [x] CHK002 Ist eindeutig, welche aktiven Inhalte eines PDFs zur Ablehnung führen und welche erlaubt bleiben (z. B. Verweise auf Webseiten, Startansicht)? [Clarity, Spec §FR-012, Research R4]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK003 Verlangt die Spec, dass auch kleine, aber stark komprimierte Dateien VERA nicht überlasten können? [Gap, Plan T-K2]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK004 Ist festgelegt, was mit einer Datei geschieht, die sich nicht vollständig prüfen lässt (beschädigt, unbekannter Aufbau)? [Coverage, Exception Flow, Spec §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK005 Ist der Verzicht auf einen Virenscanner begründet, und ist benannt, wann er neu zu bewerten ist (#75, #78)? [Assumption, Plan Restrisiko]
  - Regelung: [Assumptions](../spec.md#assumptions)
- [x] CHK006 Lässt sich „DARF im Browser nichts ausführen können“ objektiv prüfen? [Measurability, Spec §FR-021]
  - Regelung: [FR-021](../spec.md#fr-021)
- [x] CHK007 Sind die Grenzen für Hochladen und Öffnen je Vertrauensperson mit Zahl und Zeitraum festgelegt? [Clarity, Spec §FR-025, Research R10]
  - Regelung: [FR-025](../spec.md#fr-025)

## Zugriff

- [x] CHK008 Sind für jede Tätigkeit (Ablegen, Öffnen, Ersetzen, Entfernen) die berechtigte Rolle und das Verhalten für alle anderen festgelegt? [Completeness, Spec §FR-020]
  - Regelung: [FR-020](../spec.md#fr-020)
- [x] CHK009 Ist „verhalten sich gleich“ für fremde und nicht vorhandene Schreiben messbar, auch bei geratener Kennung? [Measurability, Spec §FR-020, §SC-003]
  - Regelung: [FR-020](../spec.md#fr-020), [SC-003](../spec.md#sc-003)
- [x] CHK010 Ist festgelegt, ob Schreiben eines eingeschränkten Mandats noch erreichbar sind? [Coverage, Spec §FR-030]
  - Regelung: [FR-030](../spec.md#fr-030)

## Archivierte Mandate

- [x] CHK011 Ist die Ausnahme zum Nachreichen eindeutig begrenzt: was, wo, bis wann und mit welcher Bestätigung? [Clarity, Spec §FR-014]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK012 Ist geregelt, was geschieht, wenn an einem archivierten Mandat versehentlich das Schreiben einer anderen Person abgelegt wurde, obwohl Ersetzen und Entfernen ausgeschlossen sind (Art. 16, 17 DSGVO)? [Gap, Recovery Flow, Spec §FR-014]
  - Regelung: [FR-014](../spec.md#fr-014), [Assumptions](../spec.md#assumptions) (nach 24 Stunden nur noch Einzelfallentscheidung außerhalb von VERA)
- [x] CHK013 Ist für Vorgänge, die sofort und endgültig archivieren, die Warnung vor der Bestätigung festgelegt? [Completeness, Spec §FR-008]
  - Regelung: [FR-008](../spec.md#fr-008)
- [x] CHK014 Ist festgelegt, welche Regeln gelten, wenn das Mandat während des Hochladens archiviert oder geändert wird? [Edge Case]
  - Regelung: [Edge Cases](../spec.md#edge-cases)

## Nachweis

- [x] CHK015 Sind alle Vorgänge aufgezählt, die ins Änderungsprotokoll gehören, samt den Angaben, die dort stehen und nicht stehen dürfen? [Completeness, Spec §FR-023]
  - Regelung: [FR-023](../spec.md#fr-023)
- [x] CHK016 Ist eine Berichtigung im Protokoll eindeutig von einer echten Rücknahme unterscheidbar, mit den bisherigen Werten? [Clarity, Spec §FR-007, §FR-008, User Story 3]
  - Regelung: [FR-007](../spec.md#fr-007), [FR-008](../spec.md#fr-008)
- [x] CHK017 Ist festgelegt, ob der Lesezugriff das geöffnete Schreiben nennt oder nur das Mandat? [Ambiguity, Spec §FR-022, Research R9]
  - Regelung: [FR-022](../spec.md#fr-022)
- [x] CHK018 Ist für Lesen und Ändern festgelegt, was gilt, wenn das Protokoll nicht geschrieben werden kann? [Coverage, Exception Flow, Spec §FR-022, §FR-023]
  - Regelung: [FR-022](../spec.md#fr-022), [FR-023](../spec.md#fr-023)
- [x] CHK019 Ist festgelegt, welche Ablehnungen ein Sicherheitsereignis auslösen und welche Angaben es enthalten darf? [Clarity, Spec §FR-024]
  - Regelung: [FR-024](../spec.md#fr-024)

## Datensparsamkeit (DSGVO)

- [x] CHK020 Ist geregelt, wie mit Unterlagen umzugehen ist, die nicht zum Schreiben gehören oder besonders schützenswert sind, z. B. eine Sterbeurkunde bei Kündigung wegen Todesfalls (Art. 5, 9 DSGVO)? [Gap]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK021 Passt „PDF wird unverändert gespeichert“ dazu, dass Bilder ohne Metadaten und Dateinamen gar nicht gespeichert werden, obwohl ein PDF Verfasser und Titel enthalten kann? [Consistency, Spec §FR-012, §FR-015]
  - Regelung: [FR-012](../spec.md#fr-012), [FR-015](../spec.md#fr-015)
- [x] CHK022 Sind Zweck und Grundlage für das Speichern der Schreiben benannt? [Completeness, Spec §FR-030]
  - Regelung: [FR-030](../spec.md#fr-030)

## Aufbewahrung und Löschung

- [x] CHK023 Sind Frist, Klasse und Verhalten bei Kürzung, Einschränkung und Löschung für Schreiben und frühere Kündigungen eindeutig? [Clarity, Spec §FR-030]
  - Regelung: [FR-030](../spec.md#fr-030)
- [x] CHK024 Sind alle Anlässe aufgezählt, bei denen ein Schreiben gelöscht werden muss, auch Ersetzen, Entfernen und beide Berichtigungen? [Completeness, Spec §FR-007, §FR-008, §FR-013, §FR-031]
  - Regelung: [FR-007](../spec.md#fr-007), [FR-008](../spec.md#fr-008), [FR-013](../spec.md#fr-013), [FR-014](../spec.md#fr-014), [FR-031](../spec.md#fr-031)
- [x] CHK025 Passt die Frist „spätestens nach einem Tag“ für verwaiste Dateien zum geplanten nächtlichen Lauf, der Dateien unter einer Stunde auslässt? [Conflict, Spec §FR-031, Research R6]
  - Regelung: [FR-031](../spec.md#fr-031)
- [x] CHK026 Ist festgelegt, wie lange gelöschte Schreiben noch in Sicherungen stehen, und ist „nicht mehr vorhanden oder lesbar“ damit vereinbar? [Consistency, Gap, Spec §SC-006]
  - Regelung: [FR-031](../spec.md#fr-031), [SC-006](../spec.md#sc-006)

## Dokumentation und Zusammenspiel

- [x] CHK027 Sind alle anzupassenden Unterlagen genannt, auch Datenschutzhinweise, Verzeichnis der Verarbeitungstätigkeiten und Datenbankrechte? [Completeness, Dependency, Spec §FR-033]
  - Regelung: [FR-033](../spec.md#fr-033)
- [x] CHK028 Ist eindeutig, was der Export an die Finanzbehörde aus diesem Feature enthält und was nicht? [Clarity, Spec §FR-032]
  - Regelung: [FR-032](../spec.md#fr-032)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-26 im Auftrag von Jochen: 13 Punkte waren durch die Spec abgedeckt; für CHK002 bis CHK007, CHK012, CHK017, CHK019 bis CHK022 und CHK025 bis CHK027 wurde die Spec ergänzt (siehe Clarifications).
- Zitate in CHK021 und CHK025 geben den Stand vor der Ergänzung wieder.
- Jochen hat die Restrisiken R-26 und R-27 am 2026-12-26 angenommen (plan.md). Offen bleibt die Bestätigung der Rechtsgrundlage durch den Verantwortlichen (FR-030).
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
