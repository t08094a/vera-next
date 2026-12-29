# Security Checklist: Informationsblatt im EU-Layout

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind 14 frei eingegebene Texte, die an alle Mitglieder gehen, und eine neue Einstellung.
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist für Blatt und Zulassungsnummer festgelegt, welche Rolle sie liest und ändert? [Completeness, Spec §FR-010, §FR-014, §FR-020]
  - Regelung: FR-010, FR-020 (Administratoren), FR-014 mit 041 FR-010 und FR-030 (Ausgabe nur durch die zuständige Vertrauensperson)
- [x] CHK002 Ist die erneute Anmeldung für beide Änderungen mit einer Höchstdauer beziffert? [Clarity, Spec §FR-014, §FR-022]
  - Regelung: FR-014 mit 041 FR-013 und FR-022, beide höchstens 5 Minuten

## Eingaben und Dokument

- [x] CHK003 Sind Länge, Zeilenzahl, Zeichenvorrat und Pflicht für jedes der 14 Felder festgelegt? [Completeness, Spec §FR-012, data-model „sheet“]
  - Regelung: FR-010 (alle Pflicht), FR-012 (Länge, Zeilen, Zeichenvorrat), data-model „sheet“ mit einer Zeile je Feld
- [x] CHK004 Ist abschließend beschrieben, welche Auszeichnung in welchen Feldern wirkt? [Clarity, Spec §FR-011, data-model „Auszeichnung“]
  - Regelung: FR-011 („sonst nichts“, nur in den Abschnitten), data-model „Auszeichnung“: im Kopf wirkt nichts davon
- [x] CHK005 Ist die Zulassungsnummer mit einer Positivliste und einer Länge beschrieben? [Clarity, Spec §FR-020]
  - Regelung: FR-020: 60 Zeichen, abschließende Liste, Beginn mit Buchstabe oder Ziffer
- [x] CHK006 Ist festgelegt, was mit Text statt Blatt und Blatt statt Text geschieht? [Coverage, Spec §FR-013]
  - Regelung: FR-013, data-model „Prüfregeln“ (`REQUIRED`, `NOT_ALLOWED`)
- [x] CHK007 Ist ausgeschlossen, dass Zeichen, Logo oder Text aktive oder fremde Inhalte in das Dokument bringen? [Coverage, Spec §FR-008, plan T-S5]
  - Regelung: FR-008, FR-010 (Zeichen setzt VERA), FR-012 (Zeichenvorrat), plan T-S5 (nichts wird von außen geladen)

## Nachweis der Fassung

- [x] CHK008 Ist geregelt, dass vorhandene Textfassungen unverändert bleiben und wann sie weiter erscheinen? [Consistency, Spec §FR-013, §US2]
  - Regelung: FR-013, US2 Szenario 2
- [x] CHK009 Ist benannt, welche Angaben des Blattes nicht zur Fassung gehören, sondern den heutigen Stand zeigen? [Clarity, Spec §FR-021]
  - Regelung: FR-021: Zulassungsnummer und Logo, alles andere gehört zur Fassung
- [x] CHK010 Ist festgelegt, wie die Empfangsbestätigung ein Blatt bezeichnet, damit der Nachweis eindeutig ist? [Clarity, Spec §FR-030]
  - Regelung: FR-030: Titel des Blattes mit Fassung, Textfassungen behalten ihren Namen

## Fehlerfälle und Last

- [x] CHK011 Ist beschrieben, was bei fehlendem oder nicht darstellbarem Logo und ohne Zulassungsnummer geschieht? [Coverage, Spec Edge Cases, §US3]
  - Regelung: Edge Cases (Blatt ohne Logo, Seitenzahl bleibt), US3 Szenario 1 (keine Zeile, kein Platzhalter)
- [x] CHK012 Sind Umfang, Seitenzahl und Zeit für das größte Blatt beziffert? [Measurability, Spec §FR-012, §SC-004]
  - Regelung: FR-012 (20.000 Zeichen, drei Seiten), SC-004 (2 Sekunden)
- [x] CHK013 Ist geregelt, dass Zulassungsnummer, Verlauf und Ereignis nur gemeinsam entstehen? [Completeness, Spec §FR-022]
  - Regelung: FR-022: gemeinsam oder gar nichts

## Datenschutz

- [x] CHK014 Ist festgelegt, dass das Blatt keine Angaben zum Mitglied enthält? [Clarity, Spec §FR-007]
  - Regelung: FR-007: weder Mitglied noch Mandat
- [x] CHK015 Sind die Orte genannt, an denen Texte und Nummer nicht stehen dürfen? [Completeness, Spec §FR-014, §FR-022]
  - Regelung: FR-014 mit 041 FR-031 und FR-032, FR-022 (Logs, Adressen, Ereignisse, Browser-Speicher)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-29 im Auftrag von Jochen: alle 15 Punkte erfüllt. Für CHK009 nennt FR-021 jetzt auch das Logo, für CHK015
  nennt FR-022 Logs, Adressen und Browser-Speicher. Beides war schon so umgesetzt; das Verhalten ändert sich nicht.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
