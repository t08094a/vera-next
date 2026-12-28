# Security Checklist: Auswahllisten für Versicherungspositionen

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind die Rechte zur Pflege, die Prüfung der Eingaben, die Herkunft an der Position, Verlauf und Ereignisse sowie der Schutz vor Mitgliederdaten im Katalog.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Jochen (Review des PR).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“. `/speckit-implement` liest den Stand und ändert ihn nicht.

## Rechte und Anmeldung

- [ ] CHK001 Ist für jede Aktion am Katalog festgelegt, welche Rolle sie ausführen darf, auch für Verlauf und Übernahme der Liste? [Completeness, Spec §FR-012]
- [ ] CHK002 Ist festgelegt, was Vertrauenspersonen und Personen ohne Anmeldung sehen und dass sie abgewiesen werden? [Clarity, Spec §FR-012, §SC-005]
- [ ] CHK003 Ist begründet, warum die Pflege anders als andere Einstellungen keine erneute Anmeldung verlangt, und ist das Restrisiko benannt? [Consistency, Spec Clarifications, Research R6, Plan T-V5]
- [ ] CHK004 Ist die spätere Rolle Geschäftsstelle ausdrücklich abgegrenzt? [Assumption, Spec Clarifications, Nicht Teil dieses Features]

## Eingabeprüfung

- [ ] CHK005 Sind für jedes Feld einer Vorlage erlaubte Werte, Längen und Zeichen festgelegt? [Completeness, Spec §FR-001, §FR-018, Data Model]
- [ ] CHK006 Sind die Regeln über Felder hinweg (Summe, Gruppe, Art, Eigenschaften) eindeutig und gleich denen der Positionen? [Consistency, Spec §FR-002]
- [ ] CHK007 Ist festgelegt, dass eine Vorlage keine Prüfung der Position ersetzt? [Clarity, Spec §FR-006]
- [ ] CHK008 Ist festgelegt, wie Fehler gemeldet werden, ohne den eingegebenen Wert zu wiederholen? [Completeness, Spec §FR-018]
- [ ] CHK009 Sind die Schutzgrenzen für Umfang und Zahl der Änderungen beziffert? [Measurability, Spec §FR-004, §FR-019, Data Model]

## Herkunft und Mandatsdaten

- [ ] CHK010 Ist festgelegt, wann der Server eine mitgeschickte Vorlage annimmt und dass die Herkunft später nicht änderbar ist? [Clarity, Spec §FR-009]
- [ ] CHK011 Ist festgelegt, dass Änderungen am Katalog keine bestehenden Positionen, Summen, Versionen und Entwürfe berühren? [Completeness, Spec §FR-013, §SC-003]
- [ ] CHK012 Ist die Herkunft einer Position als geschützter Inhalt eingeordnet, mit Regeln für Kürzung und beide Exporte? [Completeness, Spec §FR-011]
- [ ] CHK013 Ist festgelegt, dass die Suche keine Begriffe an Adressen, Protokolle oder den Browser-Speicher gibt? [Coverage, Plan T-V7, Research R5]

## Datenschutz (DSGVO)

- [ ] CHK014 Ist festgelegt, dass Titel keine Mandatsdaten sind, und wie verhindert wird, dass Namen von Mitgliedern in den Katalog gelangen? [Clarity, Spec §FR-018, Plan T-V6]
- [ ] CHK015 Ist belegt, dass die mitgelieferte Liste des Altsystems keine Mitgliederdaten enthält? [Assumption, Spec Assumptions, Research R7]
- [ ] CHK016 Ist festgelegt, welche Angaben über Administratoren der Verlauf speichert und wann sie enden? [Completeness, Spec §FR-014, Data Model]
- [ ] CHK017 Ist begründet, warum Vorlagen nie gelöscht werden, obwohl für andere Daten Fristen gelten? [Consistency, Spec §FR-004, Research R3]

## Protokoll, Nebenläufigkeit und Fehlerfälle

- [ ] CHK018 Ist festgelegt, welche Änderungen ein Sicherheitsereignis erzeugen und welche Angaben es nicht enthält? [Completeness, Spec §FR-014, Data Model]
- [ ] CHK019 Ist geregelt, was bei zwei gleichzeitigen Änderungen und bei gleichzeitigem Anlegen desselben Titels gilt? [Edge Case, Spec §FR-003, §FR-015, Plan T-V8]
- [ ] CHK020 Ist festgelegt, dass Katalog, Verlauf und Ereignis nur gemeinsam gespeichert werden? [Gap, Spec §FR-014, Research R7]
- [ ] CHK021 Ist geregelt, was gilt, wenn der Katalog nicht geladen werden kann oder eine gewählte Vorlage inzwischen zurückgezogen ist? [Exception Flow, Spec §FR-007, Edge Cases]
- [ ] CHK022 Sind die Rechte der Datenbankrolle für die neuen Sammlungen auf das Nötige begrenzt und beschrieben? [Completeness, Data Model, Research R3]
