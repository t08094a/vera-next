# Security Checklist: Eingaben als Entwurf auf dem Server sichern

**Purpose**: Vor `/speckit-tasks` prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind laufend gesicherte Formularwerte mit IBAN, Kontoinhaber und Versicherungswerten, ihre Verschlüsselung, die Trennung zwischen Konten, das Sitzungsende mit Warnung und Rückkehr ins Formular, nichts auf dem Endgerät, Grenzen gegen Missbrauch sowie Aufbewahrung und Löschung.
**Created**: 2026-12-23
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Trennung der Konten

- [x] CHK001 Ist eindeutig festgelegt, dass nur das anlegende Konto einen Entwurf auflisten, lesen, ändern und löschen darf, ausdrücklich auch nicht Konten mit anderen Rollen (Administrator, Export, Lastschrift)? [Completeness, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK002 Ist festgelegt, dass ein Entwurf nur zu Mandaten entstehen darf, die das Konto bearbeiten darf, und dass dies bei jeder Sicherung erneut geprüft wird, auch für Objekte (Position, Gebäude, Gruppe), die zu einem anderen Mandat gehören? [Coverage, Spec §FR-016, Plan T-D2]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK003 Ist festgelegt, dass ein fremder und ein nicht vorhandener Entwurf dieselbe Antwort ergeben, damit sich Entwürfe anderer nicht erkennen lassen? [Clarity, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK004 Ist festgelegt, was mit Entwürfen geschieht, wenn das Konto gesperrt (003) oder zurückgesetzt wird (003 FR-013)? Bleiben sie erhalten wie die Mandate? [Gap]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK005 Ist festgelegt, dass ein noch nicht freigeschaltetes Konto keine Entwürfe anlegen kann, und ist das mit 002 FR-014 abgestimmt? [Consistency, Spec §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK006 Ist festgelegt, was beim Verlust des Zugriffs auf ein Mandat geschieht (künftige Übergabe, #75), und ist klar, dass die Regel heute nur für eingeschränkte Mandate greift? [Clarity, Spec §FR-011, Edge Cases]
  - Regelung: [FR-011](../spec.md#fr-011), [Edge Cases](../spec.md#edge-cases)

## Verschlüsselung und Speicherung

- [x] CHK007 Ist „verschlüsselt wie Mandatsinhalte“ so konkret beschrieben, dass sich Verfahren, Schlüsselbindung an den einzelnen Entwurf und Schutz gegen Verschieben des Chiffretexts prüfen lassen? [Clarity, Spec §FR-015, Plan R2]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK008 Ist festgelegt, dass auch die Anzeige in „Meine Entwürfe“ (Name aus einem Entwurf für ein neues Mandat) nur verschlüsselt gespeichert wird und keine Klartextfelder neben den Werten entstehen? [Completeness, Spec §FR-006, §FR-015]
  - Regelung: [FR-006](../spec.md#fr-006), [FR-015](../spec.md#fr-015)
- [x] CHK009 Ist festgelegt, dass die Schlüsselpflege nach einem kompromittierten Schlüssel auch Entwürfe neu verschlüsselt? [Gap, Plan T-D10]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK010 Ist die Aussage zu Sicherungskopien (Entwürfe bleiben bis zu deren Ablauf erhalten) mit 004 und dem Sicherheitsinventar abgestimmt? [Consistency, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK011 Ist festgelegt, dass Werte aus Entwürfen nie in Fehlermeldungen, Logs, Sicherheitsereignissen oder Adressen erscheinen, auch nicht die Kennung des Mandats im Klartext einer Adresse, die Werte preisgibt? [Completeness, Spec §FR-016, §FR-017, Plan T-D5]
  - Regelung: [FR-016](../spec.md#fr-016), [FR-017](../spec.md#fr-017)

## Endgerät und Sitzung

- [x] CHK012 Ist festgelegt, dass weder Entwürfe noch Formularwerte noch das Ziel der Rückkehr auf dem Endgerät gespeichert werden (Web Storage, IndexedDB, Cache, Adresse)? [Completeness, Spec §FR-015, §FR-005]
  - Regelung: [FR-015](../spec.md#fr-015), [FR-005](../spec.md#fr-005)
- [x] CHK013 Ist eindeutig, ob „Sitzung verlängern“ als Benutzereingabe im Sinne von 001 FR-004 gilt, und widerspricht das nicht der Regel, dass ohne Eingabe nach 15 Minuten Schluss ist? [Consistency, Spec §FR-013]
  - Regelung: [FR-013](../spec.md#fr-013)
- [x] CHK014 Ist festgelegt, dass die harte Grenze von 8 Stunden durch nichts verlängert werden kann, auch nicht durch Sichern von Entwürfen? [Clarity, Spec §FR-013]
  - Regelung: [FR-013](../spec.md#fr-013)
- [x] CHK015 Ist festgelegt, dass eine Sicherung nach Sitzungsende abgewiesen wird und dabei keine Werte verloren gehen, die vorher gesichert waren? [Edge Case, Spec Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases)
- [x] CHK016 Ist die Rückkehr ins Formular nach der Anmeldung so begrenzt, dass sie nur zu Zielen innerhalb von VERA führt und nur für dasselbe Konto gilt? [Coverage, Spec §FR-005, Plan T-D8]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK017 Ist bedacht, dass der Hinweis nach der Anmeldung und die Seite „Meine Entwürfe“ Mitgliedernamen zeigen, und ist das mit dem Schutz vor Einblick auf geteilten Bildschirmen vereinbar (wie die Mandatsliste)? [Assumption, Spec §FR-005, §FR-006]
  - Regelung: [FR-005](../spec.md#fr-005), [FR-006](../spec.md#fr-006)

## Eingabeprüfung und Grenzen

- [x] CHK018 Ist die technische Prüfung der Entwurfswerte vollständig beschrieben: erlaubte Felder je Formular, Längen, Zeichen, Zeilenumbrüche nur in mehrzeiligen Feldern? [Completeness, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK019 Ist eindeutig, dass fachliche Regeln für Entwürfe nicht gelten, beim Speichern aber unverändert, sodass kein ungeprüfter Wert über einen Entwurf ins Mandat gelangt? [Consistency, Spec §FR-010, §FR-008]
  - Regelung: [FR-010](../spec.md#fr-010), [FR-008](../spec.md#fr-008)
- [x] CHK020 Sind die festen Grenzen (32 KB, 500 Entwürfe, 1.200 Sicherungen je Stunde) begründet und als technische Schutzgrenzen von fachlichen Werten abgegrenzt? [Clarity, Spec §FR-010, Assumptions]
  - Regelung: [FR-010](../spec.md#fr-010), [Assumptions](../spec.md#assumptions)
- [x] CHK021 Ist festgelegt, wie häufig abgewiesene Sicherungen Sicherheitsereignisse erzeugen dürfen, damit laufendes Sichern mit einem ungültigen Zeichen das Ereignisprotokoll nicht flutet? [Gap, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK022 Ist festgelegt, was die Vertrauensperson sieht, wenn eine Grenze erreicht ist, und dass ihre Eingaben im geöffneten Formular erhalten bleiben? [Coverage, Spec §FR-002, Edge Cases]
  - Regelung: [FR-002](../spec.md#fr-002), [Edge Cases](../spec.md#edge-cases)

## Aufbewahrung und Löschung (DSGVO)

- [x] CHK023 Ist für jede Aufbewahrungsstufe aus 004 (archiviert, reduziert, eingeschränkt, gelöscht, irrtümlich gelöscht) festgelegt, was mit dem Entwurf geschieht und dass das Löschen im selben Vorgang erfolgt? [Completeness, Spec §FR-011]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK024 Ist der Verzicht auf automatisches Löschen (FR-009) mit dem Grundsatz der Speicherbegrenzung (Art. 5 Abs. 1 lit. e DSGVO) begründet, etwa weil Entwürfe nie länger als ihr Mandat leben? [Conflict, Spec §FR-009, §FR-011]
  - Regelung: [FR-009](../spec.md#fr-009), [FR-011](../spec.md#fr-011)
- [x] CHK025 Ist festgelegt, wie lange ein Entwurf für ein nie gespeichertes neues Mandat höchstens besteht, wenn die Vertrauensperson ihn vergisst und kein Mandat ihn je löscht? [Gap, Spec §FR-009, §FR-012]
  - Regelung: [FR-009](../spec.md#fr-009), [FR-005](../spec.md#fr-005), [FR-006](../spec.md#fr-006), [FR-003](../spec.md#fr-003)
- [x] CHK026 Ist das künftige Löschen von Konten (FR-012) so beschrieben, dass das spätere Feature die Entwürfe nicht übersehen kann (Hinweis in Aufbewahrungsdoku und Datenmodell)? [Dependency, Spec §FR-012, §FR-018]
  - Regelung: [FR-012](../spec.md#fr-012), [FR-018](../spec.md#fr-018)

## Transparenz und Betroffenenrechte

- [x] CHK027 Ist festgelegt, dass Verzeichnis der Verarbeitungstätigkeiten, Aufbewahrungsdoku, Sicherheitsinventar und Release-Hinweise die Entwürfe beschreiben (Inhalt, Zweck, Verschlüsselung, Löschung)? [Completeness, Spec §FR-018]
  - Regelung: [FR-018](../spec.md#fr-018)
- [x] CHK028 Ist geklärt, wie eine Auskunft nach Art. 15 DSGVO an ein Mitglied Daten in Entwürfen erfasst, die noch in keinem Mandat stehen, oder dass dies bewusst #85 überlassen ist? [Gap, Spec Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions)
- [x] CHK029 Ist festgelegt, dass Entwürfe nicht im Export an die Finanzbehörde und nicht in Auswertungen erscheinen? [Consistency, Spec §FR-017]
  - Regelung: [FR-017](../spec.md#fr-017)

## Protokollierung und Nachweis

- [x] CHK030 Ist festgelegt, welche Vorgänge ein Sicherheitsereignis erzeugen (abgewiesener Zugriff, Grenze erreicht) und welche bewusst nicht (Sichern, Fortsetzen, Löschen), mit Begründung? [Clarity, Spec §FR-016, §FR-017]
  - Regelung: [FR-016](../spec.md#fr-016), [FR-017](../spec.md#fr-017)
- [x] CHK031 Lassen sich die Erfolgskriterien zu Sicherheit und Datenschutz objektiv nachweisen, insbesondere „keine Daten auf dem Gerät“ und „kein Entwurf nach jeder Aufbewahrungsstufe“? [Measurability, Spec §SC-003, §SC-004, §SC-005]
  - Regelung: [SC-003](../spec.md#sc-003), [SC-004](../spec.md#sc-004), [SC-005](../spec.md#sc-005)

## Konflikte und Datenintegrität

- [x] CHK032 Ist festgelegt, dass ein Entwurf das Mandat nie ändert und gleichzeitige Änderungen beim Speichern weiterhin erkannt werden, auch nach dem Fortsetzen eines veralteten Entwurfs? [Consistency, Spec §FR-008, §FR-017]
  - Regelung: [FR-008](../spec.md#fr-008), [FR-017](../spec.md#fr-017)
- [x] CHK033 Ist die Markierung abweichender Felder so beschrieben, dass der gespeicherte Wert sensibler Felder (IBAN) nur der Vertrauensperson und nur im geöffneten Formular erscheint? [Clarity, Spec §FR-008]
  - Regelung: [FR-008](../spec.md#fr-008)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-23: 23 Punkte waren durch die Spec abgedeckt; für CHK002, CHK004, CHK008, CHK009, CHK011, CHK017, CHK021, CHK024, CHK025 und CHK028 wurde die Spec mit Zustimmung von Jochen ergänzt (siehe Clarifications).
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
