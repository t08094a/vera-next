# Security Checklist: Meldungen an die Geschäftsstelle

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind zwei neue Rollen, die Versicherungsscheine aller Mandate lesen, ein gemeinsamer Bearbeitungsstand und frei eingegebene Texte zwischen Geschäftsstelle und Vertrauensperson.
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist für jede der beiden Rollen abschließend festgelegt, was sie lesen und was sie ändern darf? [Completeness, Spec §FR-001, §FR-002, §FR-012, §FR-020]
  - Regelung: FR-001 (beide lesen; nur der Geschäftsführer erledigt, öffnet wieder und fragt), FR-012, FR-014 (kein Zurückweisen, keine Änderung am Mandat), FR-020
- [x] CHK002 Ist festgelegt, was die Rollen ausdrücklich nicht eröffnen (Mandate, Inhalt, Fotos, Schreiben, Verwaltung)? [Clarity, Spec §FR-002, §FR-010, §FR-011]
  - Regelung: FR-002 (abschließende Aufzählung), FR-010 (keine Positionen, Bemerkungen, Schreiben), FR-011 (Seiten mit dem Inhalt liefert der Server nicht aus)
- [x] CHK003 Ist die Verbindung mit „Administrator“ widerspruchsfrei zu 001 FR-015 geregelt, und ist das Restrisiko benannt? [Consistency, Spec §FR-004, Plan R-36]
  - Regelung: FR-004 ergänzt 001 FR-015 ausdrücklich (dort jetzt mit Verweis); Restrisiko R-36 in docs/risk-acceptance.md, am 2026-12-29 akzeptiert
- [x] CHK004 Ist festgelegt, dass sich niemand eine der Rollen selbst gibt, auch bei gleichzeitigen Änderungen? [Coverage, Spec §FR-004]
  - Regelung: FR-004 (nicht an sich selbst, auch nicht bei gleichzeitigen Änderungen), research R5 (Prüfung in der Transaktion)
- [x] CHK005 Ist beziffert, ab wann ein Entzug der Rolle wirkt? [Measurability, Spec §FR-003]
  - Regelung: FR-003 (ab der nächsten Anfrage), User Story 2 (2)
- [x] CHK006 Ist festgelegt, wer Rückfragen zu einem Mandat lesen und beantworten darf, und dass andere nichts von ihnen erfahren? [Completeness, Spec §FR-021, §FR-022]
  - Regelung: FR-021 (nur die zuständige Vertrauensperson, andere erfahren nichts), FR-022 (nur sie antwortet), User Story 4 (5)

## Zugriff und Protokoll

- [x] CHK007 Ist für jeden lesenden Zugriff festgelegt, dass er vor der Ausgabe protokolliert wird und was bei einem Fehler geschieht? [Completeness, Spec §FR-016]
  - Regelung: FR-016 (Liste, Meldung, Versicherungsschein, Rückfragen am Mandat; ohne Protokoll keine Daten)
- [x] CHK008 Ist begründet, warum die bloße Zahl der Meldungen kein protokollierter Lesezugriff ist? [Clarity, contracts/api.md]
  - Regelung: contracts/api.md (nennt kein Mandat); ADR 0007, Nachtrag
- [x] CHK009 Sind die Grenzen für Lesen, Ändern und Antworten beziffert? [Measurability, Spec §FR-017, Research R9]
  - Regelung: FR-017 (um die Zahlen aus research R9 ergänzt)
- [x] CHK010 Ist festgelegt, dass unbekannte, falsch geformte und nicht zugängliche Kennungen gleich beantwortet werden? [Coverage, Spec §FR-017, contracts/api.md]
  - Regelung: FR-017, contracts/api.md (404), plan T-G7 (auch falsch geformte)

## Entstehen und Bearbeiten

- [x] CHK011 Ist für jede Meldung festgelegt, dass sie nur zusammen mit ihrer Ursache entsteht? [Completeness, Spec §FR-005, §FR-006, §FR-007]
  - Regelung: FR-005 (mit der Version oder gar nicht), FR-006, FR-007 (in derselben Änderung)
- [x] CHK012 Sind alle Übergänge des Stands samt gleichzeitiger Änderungen eindeutig beschrieben? [Clarity, Spec §FR-012, §FR-013, §FR-023, data-model „Übergänge“]
  - Regelung: FR-012, FR-013, FR-023, data-model „Übergänge“ (jede andere Kombination ändert nichts), Edge Cases (gleichzeitig)
- [x] CHK013 Ist festgelegt, dass eine Antwort nicht ungelesen untergehen kann? [Coverage, Spec §FR-022, §FR-023, §SC-007]
  - Regelung: FR-022 (Antwort setzt auf „neu“), FR-023 (ungelesene Antwort verhindert das Erledigen), SC-007

## Eingaben

- [x] CHK014 Sind Länge, erlaubte Zeichen und Anzahl der Texte abschließend und mit Zahlen festgelegt? [Clarity, Spec §FR-020, §FR-022, data-model]
  - Regelung: FR-020 (1 bis 2.000 Zeichen, ohne Steuerzeichen; eine offene, 20 insgesamt), FR-022, data-model „Sammlung mandate_queries“ (Richtungszeichen)
- [x] CHK015 Ist festgelegt, dass die schreibende Person weiß, wer den Text liest? [Completeness, Spec §FR-025]
  - Regelung: FR-025 (Hinweis an beiden Formularen und Absender)

## Datenschutz

- [x] CHK016 Ist begrenzt und begründet, welche Angaben eines Mitglieds die Geschäftsstelle sieht? [Completeness, Spec §FR-009, §FR-010, §FR-011]
  - Regelung: FR-009, FR-010, FR-011 (abschließend), Clarifications (Entscheidung), Assumptions (Name, Anschrift, IBAN und Summen auf der Seite), docs/data-retention.md (Zweck und Rechtsgrundlage)
- [x] CHK017 Ist geregelt, dass Texte der Rückfragen wie Mandatsdaten verschlüsselt, gekürzt und gelöscht werden? [Completeness, Spec §FR-024, Research R10]
  - Regelung: FR-024 (verschlüsselt, mitbehandelt bei Kürzung, Löschung und Schlüsselwechsel), research R10
- [x] CHK018 Sind Aufbewahrung und Ende von Meldungen und Rückfragen beziffert, auch für gelöschte und eingeschränkte Mandate? [Measurability, Spec §FR-007, §FR-019, §FR-024]
  - Regelung: FR-019 (zwei Jahre nach dem Erledigen; um offene Meldungen ergänzt; eingeschränkte und gelöschte Mandate), FR-007, FR-024
- [x] CHK019 Sind die Orte genannt, an denen Mandatsinhalte und Texte nicht stehen dürfen? [Completeness, Spec §FR-008, §FR-018]
  - Regelung: FR-008 (nicht in der Meldung), FR-018 (Logs, Adressen, Ereignisse, Browser-Speicher)
- [x] CHK020 Ist geregelt, ob Rückfragen im Datenexport stehen? [Coverage, Spec Out of Scope]
  - Regelung: Out of Scope (nicht im Export); Auskunft nach Art. 15 DSGVO in docs/data-retention.md

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
- Geprüft am 2026-12-29 von Claude im Auftrag von Jochen („Claude prüft und hakt ab“). Drei Lücken wurden dabei in der Spezifikation
  geschlossen: Zahlen der Grenzen (FR-017), Ende offener Meldungen (FR-019), Verweis in 001 FR-015. R-36 hat Jochen am 2026-12-29 mit Auflage akzeptiert.
