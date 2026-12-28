# Security Checklist: Häufige Fragen (FAQ) in VERA

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind frei eingegebene Texte, die alle Vertrauenspersonen lesen, die Berechtigung sie zu ändern und der Nachweis der Änderungen.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist für jede Rolle und für nicht angemeldete Personen festgelegt, ob sie die Fragen lesen und ändern dürfen? [Completeness, Spec §FR-001, §FR-005]
  - Regelung: [FR-001](../spec.md), [FR-005](../spec.md), T-F2 in [plan.md](../plan.md#threat-model)
- [x] CHK002 Ist eindeutig, dass der Server entscheidet und nicht nur der Menüpunkt fehlt? [Clarity, Spec §FR-001, §US1]
  - Regelung: [FR-001](../spec.md), US1 Szenario 3
- [x] CHK003 Ist die erneute Anmeldung mit einer Höchstdauer beziffert und mit den übrigen Einstellungen einheitlich? [Consistency, Spec §FR-008]
  - Regelung: [FR-008](../spec.md), US2 Szenario 2

## Eingaben und Ausgabe

- [x] CHK004 Sind Länge, Anzahl und Gesamtumfang mit Zahlen festgelegt und passen sie zur Höchstgröße einer Anfrage? [Clarity, Spec §FR-006, Research §R5]
  - Regelung: [FR-006](../spec.md), [R5](../research.md)
- [x] CHK005 Sind erlaubte und verbotene Zeichen je Feld abschließend beschrieben, auch unsichtbare und solche, die die Schreibrichtung ändern? [Completeness, Spec §FR-007]
  - Regelung: [FR-007](../spec.md), [R6](../research.md), [data-model.md](../data-model.md)
- [x] CHK006 Ist festgelegt, dass Eingaben abgewiesen und nicht still geändert werden, und sind die Ausnahmen genannt? [Clarity, Spec §FR-007]
  - Regelung: [FR-007](../spec.md)
- [x] CHK007 Ist festgelegt, wie Auszeichnungen, Skripte und Internetadressen in einem Text behandelt werden, sodass es sich prüfen lässt? [Measurability, Spec §FR-003, Edge Cases]
  - Regelung: [FR-003](../spec.md), [Edge Cases](../spec.md#edge-cases), T-F1 in [plan.md](../plan.md#threat-model)

## Nebenläufigkeit und Fehlerfälle

- [x] CHK008 Ist festgelegt, was bei gleichzeitigen Änderungen gilt und was mit den eigenen Eingaben geschieht? [Coverage, Exception Flow, Spec §FR-008]
  - Regelung: [FR-008](../spec.md), US2 Szenario 3, Meldung in [ui.md](../contracts/ui.md)
- [x] CHK009 Ist das Verhalten für eine leere Liste, für nicht ladbare Fragen und für Speichern ohne Unterschied festgelegt? [Coverage, Spec Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases)
- [x] CHK010 Ist festgelegt, dass Stand, Verlauf und Sicherheitsereignis nur gemeinsam entstehen? [Gap, Exception Flow]
  - Regelung: [FR-009](../spec.md) (ergänzt)

## Nachweis

- [x] CHK011 Ist festgelegt, was der Verlauf enthält und was das Sicherheitsereignis nicht enthalten darf? [Completeness, Spec §FR-009]
  - Regelung: [FR-009](../spec.md), [data-model.md](../data-model.md)
- [x] CHK012 Ist die Aufbewahrung alter Texte festgelegt, auch nach dem Entfernen eines Eintrags? [Clarity, Spec §FR-009, Plan Restrisiko]
  - Regelung: [FR-009](../spec.md), Restrisiko in [plan.md](../plan.md#threat-model)

## Datenschutz

- [x] CHK013 Ist festgelegt, wie verhindert werden soll, dass Namen oder Mandatsdaten in die Texte geraten, und ist das verbleibende Risiko benannt? [Completeness, Spec §FR-011]
  - Regelung: [FR-011](../spec.md), T-F7 und Restrisiko in [plan.md](../plan.md#threat-model)
- [x] CHK014 Sind die Orte genannt, an denen Texte nicht stehen dürfen (Logs, Adressen, Browser-Speicher, Fehlermeldungen)? [Completeness, Spec §FR-015]
  - Regelung: [FR-015](../spec.md), T-F6 in [plan.md](../plan.md#threat-model)
- [x] CHK015 Ist festgelegt, welche personenbezogenen Daten neu gespeichert werden, und ist geklärt, welche Unterlagen anzupassen sind? [Gap, Spec §FR-015]
  - Regelung: [FR-015](../spec.md), [Assumptions](../spec.md#assumptions) (ergänzt)

## Richtigkeit der mitgelieferten Texte

- [x] CHK016 Ist festgelegt, dass die mitgelieferten Antworten keine einstellbaren Werte nennen und keine Steuerberatung sind? [Clarity, Spec §FR-013, §FR-014]
  - Regelung: [FR-013](../spec.md), [FR-014](../spec.md)
- [x] CHK017 Lässt sich objektiv prüfen, dass jede mitgelieferte Aussage stimmt? [Measurability, Spec §SC-004]
  - Regelung: [SC-004](../spec.md), Nachweis in [research.md](../research.md) R8 (ergänzt)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK010, CHK015 und CHK017; Spec und Research sind an den genannten Stellen ergänzt.
- Bewertet am 2026-12-28 im Auftrag von Jochen: alle 17 Punkte erfüllt. Dabei präzisiert, ohne das Verhalten zu ändern:
  CHK005 (FR-007, verbotene Zeichen abschließend), CHK008 (FR-008, eigene Eingaben), CHK012 (FR-009, 731 Tage) und CHK015
  (FR-015). Für CHK017 ist jede Antwort einzeln belegt (research.md R8); fünf mitgelieferte Antworten waren ungenau und
  sind berichtigt (Nr. 4, 8, 9, 11 und 16).
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
