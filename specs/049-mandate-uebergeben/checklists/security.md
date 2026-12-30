# Security Checklist: Mandate an eine andere Vertrauensperson übergeben

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind der Wechsel des Zugriffs auf ganze Mandate, das Angebot durch Geschäftsführer oder Administrator bei gesperrtem Konto und der Nachweis der Übergabe.
**Created**: 2026-12-30
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist abschließend festgelegt, wer anbieten, annehmen, ablehnen und zurückziehen darf? [Completeness, Spec §FR-001, §FR-011, §FR-013, §FR-016]
  - Regelung: FR-001 (anbieten), FR-007 und FR-011 (annehmen und ablehnen nur die neue Person; zurückziehen die bisherige, auch nach dem Entsperren, hier ergänzt), FR-013, FR-016 (Geschäftsführer und Administrator), FR-014 (Schreibkraft nie)
- [x] CHK002 Ist eindeutig, ab wann die bisherige Person keinen Zugriff mehr hat und worauf sich das erstreckt? [Clarity, Spec §FR-010, §SC-002]
  - Regelung: FR-010 (ab der nächsten Anfrage, mit Aufzählung), SC-002 (auch Versionen und Entwürfe), FR-017
- [x] CHK003 Ist „gesperrt“ so beschrieben, dass eine Drosselung nach falschen Anmeldungen nicht darunter fällt? [Clarity, Spec §FR-013]
  - Regelung: FR-013 (nur gesperrte Konten; vorübergehende Sperre nach Fehlversuchen zählt nicht), Assumptions
- [x] CHK004 Ist geregelt, was gilt, wenn das Konto vor der Annahme entsperrt wird? [Coverage, Spec §FR-013, Edge Cases]
  - Regelung: FR-013 (Prüfung auch bei der Annahme), Edge Cases (nur noch ablehnen oder zurückziehen), FR-011
- [x] CHK005 Ist ausgeschlossen, dass Geschäftsführer oder Administrator sich selbst Mandate geben, und ist das verbleibende Risiko benannt? [Completeness, Spec §FR-014, Plan R-39]
  - Regelung: FR-014 (keiner wählt sich selbst); Restrisiko R-39 in docs/risk-acceptance.md, am 2026-12-30 akzeptiert
- [x] CHK006 Ist für jede Rolle festgelegt, welche Angaben sie bei einer Übergabe sieht? [Completeness, Spec §FR-008, §FR-014]
  - Regelung: FR-002 (Auswahl), FR-008 (neue Person vor der Annahme), FR-014 (Geschäftsführer mit, Administrator ohne Namen, Schreibkraft nicht), FR-019 (Meldung)
- [x] CHK007 Sind die Anforderungen an die erneute Anmeldung für alle Anbietenden gleich und beziffert, und ist begründet, wo sie fehlt? [Consistency, Spec §FR-006, §FR-013, Research R11]
  - Regelung: FR-006 (beide Faktoren, höchstens 5 Minuten alt), FR-013 (nach denselben Regeln); research R11 begründet, warum Annehmen, Ablehnen und Zurückziehen sie nicht verlangen

## Unversehrtheit

- [x] CHK008 Ist festgelegt, dass Mandate einer Annahme zusammen oder gar nicht übergehen? [Completeness, Spec §FR-009, §SC-004]
  - Regelung: FR-009 (alle zusammen oder gar nicht), SC-004
- [x] CHK009 Sind gleichzeitige Entscheidungen und zwei Angebote für dasselbe Mandat eindeutig geregelt? [Coverage, Spec §FR-005, §FR-011]
  - Regelung: FR-005 (höchstens ein offenes Angebot), FR-011 (genau eine Entscheidung gilt), Edge Cases (gleichzeitige Anfragen)
- [x] CHK010 Ist geregelt, was mit offenen Versionen und Entwürfen geschieht, getrennt nach eigenem Angebot und Ausfall? [Consistency, Spec §FR-004, §FR-015, §FR-017]
  - Regelung: FR-004 (eigenes Angebot: beides hindert, mit Ausnahme gespeicherter Entwürfe), FR-015 (Ausfall: geht über), FR-017 (Entwürfe gelöscht)
- [x] CHK011 Ist festgelegt, was mit Mandaten geschieht, die zwischen Angebot und Annahme gelöscht oder eingeschränkt werden? [Coverage, Spec §FR-009, Edge Cases]
  - Regelung: FR-009 (erneute Prüfung, Rest wird genannt), Edge Cases (gelöscht, eingeschränkt, Fehlanlage; kein Mandat übrig)

## Nachweis

- [x] CHK012 Sind die Angaben des Eintrags im Änderungsprotokoll abschließend genannt und an die Übergabe gebunden? [Completeness, Spec §FR-018, §SC-003]
  - Regelung: FR-018 (Zeitpunkt, beide Personen, Grund, wer anbot und annahm; mit dem Übergang oder gar nicht), SC-003
- [x] CHK013 Ist festgelegt, welche Schritte und Abrufe protokolliert werden und dass das vor der Ausgabe geschieht? [Completeness, Spec §FR-020]
  - Regelung: FR-020 (alle vier Schritte und jeder Abruf von Nummern oder Namen, vor der Ausgabe; ohne Protokoll keine Daten, hier ergänzt)
- [x] CHK014 Ist festgelegt, wann die Geschäftsstelle von einer Übergabe erfährt und wann nicht? [Clarity, Spec §FR-019]
  - Regelung: FR-019 (genau eine je angenommener Übergabe), User Story 5 (2) (Angebot, Ablehnung und Zurückziehen melden nichts)

## Eingaben und Grenzen

- [x] CHK015 Sind Anzahl der Mandate, Änderungen je Tag und Abrufe beziffert? [Measurability, Spec §FR-001, §FR-021]
  - Regelung: FR-001 (1.000 Mandate je Angebot), FR-021 (50 Änderungen je Tag, 300 Abrufe je 10 Minuten)
- [x] CHK016 Ist festgelegt, dass fremde, unbekannte und falsch geformte Kennungen gleich beantwortet werden? [Coverage, Spec §FR-021]
  - Regelung: FR-021 (unbekannt, fremd und falsch geformt verhalten sich gleich)
- [x] CHK017 Ist begründet, warum es keinen Freitext gibt? [Clarity, Spec §FR-003]
  - Regelung: FR-003 (keine Angaben zu Personen im Angebot); ADR 0044, Verworfen

## Datenschutz

- [x] CHK018 Ist begrenzt, welche Angaben über andere Vertrauenspersonen sichtbar werden? [Completeness, Spec §FR-002, Assumptions]
  - Regelung: FR-002 (nur Name und Telefon wählbarer Konten, keine Benutzerkennung), Assumptions (beides steht auf jedem Versicherungsschein)
- [x] CHK019 Sind die Orte genannt, an denen Namen und Mandatsinhalte nicht stehen dürfen? [Completeness, Spec §FR-022]
  - Regelung: FR-022 (gespeicherte Übergabe, Logs, Adressen, Sicherheitsereignisse, Browser-Speicher)
- [x] CHK020 Ist die Aufbewahrung beendeter und offener Übergaben und des Eintrags am Mandat festgelegt? [Measurability, Spec §FR-023]
  - Regelung: FR-023 (beendete zwei Jahre, offene ohne Ende, Eintrag so lange wie das Mandat)
- [x] CHK021 Ist benannt, dass interne Bemerkungen und hochgeladene Dateien mit übergehen, und erfährt die anbietende Person davon? [Coverage, Spec Assumptions, contracts/ui.md]
  - Regelung: Assumptions (um Schreiben, Fotos und Dokumente ergänzt), contracts/ui.md (Hinweis vor dem Anbieten)
- [x] CHK022 Sind R-26 und R-28 für den erweiterten Kreis der Öffnenden neu bewertet? [Dependency, Research R13]
  - Regelung: research R13, ADR 0031 (Neubewertung für #75); beide am 2026-12-30 von Jochen akzeptiert

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
- Geprüft am 2026-12-30 von Claude im Auftrag von Jochen („Ja, Claude prüft und hakt ab“). Drei Lücken wurden dabei in der Spezifikation
  geschlossen: Zurückziehen nach dem Entsperren (FR-011), keine Ausgabe ohne Protokoll (FR-020), Schreiben, Fotos und Dokumente beim Übergang
  (Assumptions). Der Server verhielt sich schon so.
