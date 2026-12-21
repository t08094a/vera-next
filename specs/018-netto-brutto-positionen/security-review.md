# Sicherheitsprüfung: Netto oder brutto bei optierenden Mandaten

**Feature**: 018-netto-brutto-positionen · **Stand**: 2026-12-21 · **Grundlage**: Threat Model in
[plan.md](plan.md), Konstitution I und II · Selbstprüfung des Autors (Solo-Maintainer)

| # | Bedrohung | Umsetzung | Nachweis | Status |
|---|-----------|-----------|----------|--------|
| T-N1 | Bruttowert bei einem optierenden Mandat eingegeben (Überversicherung) | Hinweis mit Stil `notice` vor dem Betrag (bzw. Preis bei Erntewerten), abhängig von der gewählten Summe, per `aria-describedby` am Feld; Hinweis im Mandatsformular für alle Bereiche; Kennzeichnung auf der Mandatsseite | `PositionForm.test.tsx`, `MandateForm.test.tsx`, E2E `us37` | erledigt; Restrisiko: eine falsche Eingabe trotz Hinweis erkennt VERA nicht (Entscheidung Jochen 2026-12-21) |
| T-N2 | Widersprüchliche Angaben zwischen Formular, Mandatsseite und Druck | eine Ableitung `valueBasis` für alle Anzeigen; Zusätze werden mitgedruckt | `sumGroups.test.ts`, `MandateDetailPage.test.tsx`, `PositionsSection.test.tsx`, E2E `us37` (Druck) | erledigt |
| T-N3 | Hinweis bei nicht optierendem Mandat verleitet zu Nettowerten | Hinweis und Kennzeichnung nur bei `vatDeductible === true`; „Nein“ und keine Angabe ohne Anzeige | `sumGroups.test.ts`, `PositionForm.test.tsx`, `MandateDetailPage.test.tsx`, E2E `us37` | erledigt |
| T-N4 | „Optierend“ länger gespeichert als bisher (Datenminimierung) | nur `vatDeductible`, Zweck Auslegung der aufbewahrungspflichtigen Summen; Löschung ab X+11 mit den Summen, auch aus dem Änderungsprotokoll; Speicherdauer in `docs/data-retention.md`, 004 und im Entwurf der Datenschutzhinweise angepasst | `RetentionFieldsTest`, `ReduceIT` | erledigt; Entwurf der Datenschutzhinweise angepasst |
| T-N5 | Gekürztes Mandat zeigt netto gespeicherte Summen ohne Kennzeichnung | `vatDeductible` bleibt bei der Kürzung erhalten und wird angezeigt (FR-008) | `ReduceIT`, `MandateDetailPage.test.tsx`, E2E `us20` | erledigt |

Keine neue Eingabe, kein Endpunkt, kein neues gespeichertes Feld, keine Abhängigkeit; die Texte sind
statisch und werden über React ausgegeben. CSP unverändert.
