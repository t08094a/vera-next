# Security Checklist: Export an die Finanzbehörde

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz (OWASP ASVS 5.0 Stufe 2, DSGVO) vor `/speckit-tasks` prüfen: Rolle „Export“ und Rollenvergabe, Inhalt und Datenminimierung, Verschlüsselung und Passwort, Ablage und Ablauf, Protokollierung, Vollexport, Begrenzung und Fehlerfälle, Zusammenspiel mit 004
**Created**: 2026-12-08 · **Bewertet**: 2026-12-08 (Nachweise vom Assistenten, Bestätigung durch den Prüfer)
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [asvs-level2.md](../asvs-level2.md) · [contracts/](../contracts/)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Rolle „Export“ und Rollenvergabe

- [x] CHK001 Ist eindeutig festgelegt, dass die Rolle „Export“ keinen Zugang zu einzelnen Mandaten in der Oberfläche gewährt, und ist das mit 001 (nur Zuständige sehen Mandate) und 003 FR-003 (Administratoren ohne Mandatsinhalte) widerspruchsfrei begründet? [Consistency, Spec §FR-001]
  - Nachweis: FR-001 (Rolle gewährt keinen Zugang zu einzelnen Mandaten; Administrator allein genügt nicht); Abweichung von 003 FR-003 nur über die bewusst vergebene Rolle, Restrisiko R-18 (plan Threat Model).
- [x] CHK002 Ist bewusst entschieden und begründet, dass ein Administrator sich die Rolle „Export“ selbst geben kann, obwohl 002 Rollenänderungen am eigenen Konto sonst verbietet? [Assumption, Conflict, Spec §FR-018, research R5]
  - Nachweis: FR-018 („auch an das eigene Konto“), Clarifications; Abweichung von 002 begrenzt auf `EXPORT` (research R5, data-model `accounts`).
- [x] CHK003 Ist festgelegt, ob beim Vergeben der Rolle „Export“ die übrigen Administratoren informiert werden oder ob die Kontenübersicht allein als Kontrolle genügt? [Gap, Spec §FR-019, Clarifications]
  - Nachweis: Clarifications (Sichtbarkeit): keine eigene Benachrichtigung; Kontrolle über Kontenübersicht (FR-019) und Ereignisse `ROLE_GRANTED` (FR-018).
- [x] CHK004 Ist festgelegt, welche Konten die Rolle erhalten dürfen (nur freigeschaltete; gesperrte, zurückzusetzende, abgelehnte nicht) und was mit der Rolle beim Sperren eines Kontos geschieht? [Completeness, Spec §FR-018, §FR-020]
  - Nachweis: FR-018 (nur freigeschaltete Konten), FR-020 (Sperre beendet Export ab nächster Anfrage); die Rolle bleibt am gesperrten Konto, wirkt aber nicht.
- [x] CHK005 Ist definiert, wie ein Konto nur mit der Rolle „Export“ (ohne Vertrauensperson und Administrator) angelegt bzw. erreicht wird und welche Seiten es sieht? [Gap, Spec §FR-018, contracts/ui.md]
  - Befund: Spec sagt nicht, ob ein Konto nur mit der Rolle „Export“ zulässig ist; nur data-model und contracts/ui.md (Startseite `/export`). Ergänzung in FR-018 vorgeschlagen.
  - Nachweis (nach Ergänzung): FR-018 erlaubt ein Konto nur mit „Export“; es sieht nur die Seite für Exporte und sein Konto (contracts/ui.md).
- [x] CHK006 Sind abgewiesene Versuche der Rollenvergabe (fehlende Rolle, fehlende erneute Anmeldung, eigenes Konto mit anderer Rolle) als Sicherheitsereignis gefordert? [Completeness, Spec §FR-018, US5]
  - Befund: US5-4 deckt nur fehlende Rolle ab; fehlende erneute Anmeldung und `OWN_ACCOUNT` für andere Rollen sind nicht als protokolliert gefordert. Ergänzung in FR-018 vorgeschlagen.
  - Nachweis (nach Ergänzung): FR-018 fordert Ereignisse auch für abgewiesene Versuche (fehlende Rolle, fehlende erneute Anmeldung, unzulässige Änderung am eigenen Konto).

## Inhalt und Datenminimierung

- [x] CHK007 Ist die Feldliste des Exports für die Finanzbehörde abschließend und deckungsgleich mit den pflichtigen Angaben aus 004 FR-002 festgelegt, einschließlich der Versicherungssummen je Art und der Beendigung? [Consistency, Spec §FR-003, contracts/export-format.md]
  - Nachweis: FR-003 nennt die Felder aus 004 FR-002; contracts/export-format.md „Mandat (beide Arten)“ deckungsgleich.
- [x] CHK008 Ist begründet, warum der Export für die Finanzbehörde den Verlauf mit alten und neuen Werten (z. B. frühere IBAN oder Anschrift) enthält, und ist das mit dem Grundsatz der Datenminimierung vereinbar? [Assumption, Spec §FR-006, US2]
  - Befund: US2 begründet den Verlauf nur mit den Versicherungssummen; frühere Anschriften und Bankverbindungen sind ohne Begründung enthalten. Vorschlag: Begründung mit der Nachvollziehbarkeit von Änderungen (§ 146 Abs. 4 AO) in FR-006 aufnehmen.
  - Nachweis (nach Ergänzung): FR-006 begründet den Verlauf früherer Anschriften und Bankverbindungen mit der Nachvollziehbarkeit von Änderungen (§ 146 Abs. 4 AO).
- [x] CHK009 Ist eindeutig, welche Mandate ein Export ausschließt (Grabsteine, Fehlanlagen, widersprochene) und ob Reste nach 004 FR-012 dazugehören? [Clarity, Spec §FR-005]
  - Nachweis: FR-005 schließt Grabsteine, Fehlanlagen und widersprochene Mandate aus; deren Reste nach 004 FR-012 gehören zu diesen Mandaten und sind damit ebenfalls ausgeschlossen.
- [x] CHK010 Ist der Umfang „Zeitraum“ für Mandate ohne Vertragsende, mit rückwirkender Kündigung und mit Ausschluss im Jahr eindeutig bestimmt? [Clarity, Spec §FR-007, research R7]
  - Nachweis: FR-007 (c), Clarifications: ab „gültig ab“ bis Vertragsende bzw. ohne Ende; das Vertragsende ist bei Kündigung und Ausschluss das gespeicherte `endsOn` (research R7).
- [x] CHK011 Ist festgelegt, ob der Umfang „Mandate einer Vertrauensperson“ Mandate einschließt, die früher von ihr betreut wurden, oder nur die aktuelle Zuständigkeit? [Ambiguity, Spec §FR-007]
  - Nachweis: US1-6 „für die diese Person zuständig ist“; 001 kennt keine Übertragung von Mandaten, es gibt nur die aktuelle Zuständigkeit.
- [x] CHK012 Ist für den Umfang „Mandate einer Vertrauensperson“ geklärt, dass die Person mit der Rolle „Export“ dafür die Liste aller Benutzerkennungen sieht, und ist das als zulässige Offenlegung begründet? [Gap, contracts/openapi.yaml `/api/exports/trusted-persons`]
  - Befund: Die Liste aller Benutzerkennungen für die Rolle „Export“ steht nur in contracts/openapi.yaml. Vorschlag: in FR-007 aufnehmen, ohne weitere Kontodaten.
  - Nachweis (nach Ergänzung): FR-007 nennt die Liste der Benutzerkennungen, ohne weitere Kontodaten.
- [x] CHK013 Ist festgelegt, ob Werte im Verlauf, die nach 004 FR-003 schon entfernt sind, im Export als fehlend gekennzeichnet oder weggelassen werden? [Clarity, Spec §FR-006, §FR-022]
  - Befund: Nicht festgelegt, was mit Verlaufseinträgen geschieht, deren Werte nach 004 FR-003 entfernt sind (betrifft den Vollexport). Vorschlag: solche Einträge entfallen (FR-022).
  - Nachweis (nach Ergänzung): FR-022: Verlaufseinträge mit nach 004 entfernten Werten entfallen; beim Export für die Finanzbehörde betrifft das keine pflichtigen Felder.

## Verschlüsselung und Passwort

- [x] CHK014 Sind Verfahren (AES-256 nach WinZip-AES), Länge und Zeichenvorrat des Passworts so festgelegt, dass die Stärke messbar ist (z. B. in Bit)? [Measurability, Spec §FR-012, research R4]
  - Nachweis: FR-012 (AES-256 WinZip-AES, mindestens 20 Zeichen, zufällig); research R4 (24 Zeichen aus 32, 120 Bit).
- [x] CHK015 Ist festgelegt, wie die auslösende Person das Passwort an die Behörde übergibt (getrennter Weg, nicht in derselben E-Mail oder auf demselben Datenträger) und ob VERA dazu einen Hinweis gibt? [Gap, Spec §FR-012]
  - Nachweis: FR-012 (getrennt vom Download angezeigt); contracts/ui.md Hinweis „getrennt von der Datei übergeben“. Der Übergabeweg an die Behörde ist organisatorisch.
- [x] CHK016 Ist geregelt, dass das Passwort weder in Antworten nach dem ersten Aufruf noch in Browser-Speicher, Verlauf, Logs oder Fehlermeldungen vorkommt, und ist das in Spec oder Plan prüfbar beschrieben? [Completeness, Spec §FR-012, §FR-014, contracts/ui.md]
  - Nachweis: FR-012 (nicht gespeichert, protokolliert oder erneut angezeigt), FR-014; contracts/ui.md (nur Zustand der Seite, kein Browser-Speicher); openapi `no-store`.
- [x] CHK017 Ist der Fall „Seite nach dem Erzeugen geschlossen, bevor das Passwort notiert wurde“ als Anforderung abgedeckt (neuer Export statt Wiederanzeige)? [Edge Case, Spec Edge Cases „Passwort verloren“]
  - Nachweis: Spec Randfall „Passwort verloren“ (neuer Export); contracts/ui.md (beim Verlassen der Seite weg).
- [x] CHK018 Sind Zeichensatz und Kodierung der Dateinamen im Archiv und die Kompatibilität mit den genannten Programmen als Anforderung festgehalten? [Gap, Spec §FR-012]
  - Nachweis: contracts/export-format.md: feste ASCII-Namen `export.json`, `schema.json`, `LIESMICH.txt`; Inhalt UTF-8 (FR-009).

## Ablage, Download und Ablauf

- [x] CHK019 Ist die Abholfrist von 24 Stunden eindeutig bestimmt (ab Anforderung oder ab Fertigstellung) und mit dem Ablauf in data-model.md konsistent? [Consistency, Spec §FR-013, data-model `exports.expiresAt`]
  - Nachweis: FR-013 („nach seiner Erzeugung“) und data-model `expiresAt = finishedAt + 24 h` stimmen überein; Erzeugung endet mit der fertigen Datei.
- [x] CHK020 Ist die Anforderung „Sicherungen enthalten ihn nicht“ prüfbar formuliert und mit der Ablage außerhalb der Datenbank (research R2) sowie dem Betrieb (P-21) abgestimmt? [Measurability, Spec §FR-013, research R2]
  - Nachweis: FR-013; research R2 (Verzeichnis außerhalb der Datenbank, nicht gesichert); plan P-21. Prüfbar am Ablageort, nicht am Inhalt der Sicherung.
- [x] CHK021 Ist festgelegt, dass auch die Metadaten eines Exports (Umfang, Kontrollsummen, Prüfwert) nach einer bestimmten Frist entfernt werden, und wie lange? [Completeness, data-model `exports.removeAt`]
  - Nachweis: data-model `exports.removeAt` (weitere 24 h, TTL); nachvollziehbar bleibt der Export über die Ereignisse.
- [x] CHK022 Ist festgelegt, wer einen Export abrufen darf, wenn die auslösende Person ausfällt, und ist die Beschränkung auf die auslösende Person begründet? [Assumption, Spec §FR-013]
  - Nachweis: FR-013 (nur die auslösende Person); Begründung: nur sie kennt das Passwort; bei Ausfall erzeugt eine andere Person mit der Rolle einen neuen Export.
- [x] CHK023 Sind Anforderungen für einen abgebrochenen oder unvollständigen Download definiert (erneuter Download, Prüfwert zum Abgleich)? [Coverage, Spec §FR-011, §FR-013]
  - Nachweis: Clarifications (beliebig oft innerhalb von 24 h); Prüfwert im Ereignis und in der Antwort des Status (openapi `Export.sha256`).

## Protokollierung und Nachvollziehbarkeit

- [x] CHK024 Ist abschließend festgelegt, welche Angaben die Ereignisse zu Erzeugung, Download, Fehler und Abweisung enthalten und dass Benutzerkennung und Zeitraum des Umfangs keine Mandatsinhalte sind? [Clarity, Spec §FR-011, data-model `security_events`]
  - Nachweis: FR-011, data-model `security_events`: nur IDs, Konstanten, Zahlen, Benutzerkennung und Datumsangaben; keine Mandatsinhalte, kein Passwort.
- [x] CHK025 Ist festgelegt, wie der Verantwortliche die Exporte auswertet, wenn es keine Liste in der Verwaltung gibt (Weg, Häufigkeit, zuständige Person)? [Gap, Spec §FR-011, Clarifications]
  - Befund: Ohne Liste in der Verwaltung ist der Weg der Kontrolle nicht beschrieben. Vorschlag: Exportereignisse in das Verfahren zur Protokollauswertung (P-17) aufnehmen und das in FR-011 nennen.
  - Nachweis (nach Ergänzung): FR-011 verweist auf das Verfahren zur Protokollauswertung (P-17), in das die Export- und Rollenereignisse aufzunehmen sind.
- [x] CHK026 Ist geregelt, ob ein Export als meldepflichtiges Ereignis an das getrennte Protokollsystem geht (001 FR-061)? [Gap, Spec §FR-011]
  - Nachweis: 001 FR-061 gilt für alle Sicherheitsereignisse im Produktivbetrieb, also auch für die neuen Typen.
- [x] CHK027 Ist die Aufbewahrung der Exportereignisse (731 Tage nach 004 FR-013) mit dem Bedarf der Nachvollziehbarkeit für Außenprüfungen über 10 Jahre abgestimmt? [Consistency, Spec §SC-005]
  - Befund: Die Ereignisse verschwinden nach 731 Tagen (004 FR-013); ob das für die Rechenschaft über Exporte genügt, ist nicht entschieden. Vorschlag: in den Annahmen festhalten, dass 2 Jahre genügen, oder eine längere Frist für Exportereignisse.
  - Nachweis (nach Ergänzung): Annahmen: 2 Jahre genügen, weil Missbrauch über P-17 zeitnah auffallen soll.

## Vollexport und Rechtsgrundlage

- [x] CHK028 Ist der Zweck des Vollexports so eng beschrieben, dass eine Nutzung für andere Zwecke (z. B. Beitragsabrechnung) erkennbar ausgeschlossen ist? [Clarity, Spec §FR-024, Assumptions]
  - Nachweis: FR-024 (Zweck „Systemwechsel“, Bestätigung); Annahmen schließen laufende Zwecke wie die Beitragsabrechnung aus.
- [x] CHK029 Ist festgelegt, wer die Rechtsgrundlage des Vollexports prüft und ob der Vollexport bis dahin gesperrt bleibt (z. B. eigener Schalter)? [Gap, Spec Assumptions, plan Risiken]
  - Befund: Die Rechtsgrundlage des Vollexports ist offen, der Vollexport aber sofort nutzbar. Vorschlag: Vollexport hinter einem Schalter des Betreibers, standardmäßig aus, bis der Verantwortliche ihn freigibt (wie 004 FR-010a).
  - Nachweis (nach Ergänzung): FR-025 und Clarifications: Vollexport standardmäßig aus, Freigabe durch den Betreiber auf Anweisung des Verantwortlichen; research R12 (`vera.export.full-enabled`), US6-4.
- [x] CHK030 Ist begründet, dass der Vollexport dieselbe Rolle nutzt wie der Export für die Finanzbehörde, obwohl er mehr Daten (Kontaktdaten, Bemerkungen, Zuständigkeit) enthält? [Assumption, Spec §FR-021, §FR-023]
  - Befund: Dieselbe Rolle für beide Arten ist eine Annahme des Assistenten (Clarifications Q5), nicht begründet. Vorschlag: bestätigen oder eigene Rolle; mit dem Schalter aus CHK029 bleibt das Risiko bis zur Freigabe begrenzt.
  - Nachweis (nach Ergänzung): Clarifications: dieselbe Rolle „Export“ (Entscheidung 2026-12-08); Risiko bis zur Freigabe durch FR-025 begrenzt.
- [x] CHK031 Ist festgelegt, ob der Vollexport Konten und Rollen ausschließt und welche Kontodaten außer der Benutzerkennung ausdrücklich fehlen? [Clarity, Spec §FR-022]
  - Nachweis: FR-022 (keine Zugangs- oder Kontodaten außer der Benutzerkennung); Rollen sind Kontodaten und damit ausgeschlossen.
- [x] CHK032 Ist geregelt, was nach einem erfolgreichen Systemwechsel mit den Daten in VERA geschieht (Löschung, Aufbewahrung nach 004)? [Gap, US6]
  - Befund: Was nach einem Systemwechsel mit den Daten in VERA geschieht, ist nicht gesagt. Vorschlag: Annahme „Stilllegung ist ein eigenes Verfahren; bis dahin gilt 004 unverändert“.
  - Nachweis (nach Ergänzung): Annahmen: Stilllegung ist ein eigenes Verfahren, bis dahin gilt 004 unverändert.

## Begrenzung, Last und Fehlerfälle

- [x] CHK033 Sind die Grenzen „ein Export gleichzeitig“ und „10 je Person und Tag“ in der Spec verankert oder nur im Plan, und sind sie für Instanz oder Person eindeutig? [Consistency, Spec §FR-015, research R9]
  - Befund: „ein Export gleichzeitig“ steht in FR-015, „10 je Person und Tag“ nur in research R9. Vorschlag: in FR-015 aufnehmen; „gleichzeitig“ gilt für die ganze Instanz.
  - Nachweis (nach Ergänzung): FR-015: ein Export gleichzeitig in der ganzen Instanz, 10 je Person und Kalendertag.
- [x] CHK034 Ist festgelegt, wie sich ein Export auf die Antwortzeiten der Vertrauenspersonen auswirken darf, und ist das messbar (001 SC-004)? [Measurability, Spec §SC-001]
  - Nachweis: SC-001 (10.000 Mandate unter 10 Minuten, 001 SC-004 währenddessen eingehalten).
- [x] CHK035 Sind Anforderungen für Fehler während der Erzeugung (Entschlüsselung scheitert, Speicherplatz voll, Neustart) und deren Rückmeldung an die Person definiert? [Coverage, Spec Edge Cases „Abbruch“, research R9]
  - Nachweis: Randfall „Abbruch“ (keine Teildatei); research R9 (Neustart → `FAILED`); data-model `EXPORT_FAILED`; contracts/ui.md Meldung bei `FAILED`.
- [x] CHK036 Ist der Fall „Rolle während eines laufenden Exports entzogen“ konsistent zwischen Randfällen und FR-020 beschrieben? [Consistency, Spec Edge Cases, §FR-020]
  - Nachweis: Randfall „Rolle während eines Exports entzogen“ und FR-020 stimmen überein (Erzeugung endet, Abruf nur mit Rolle).

## Zusammenspiel mit 004 und Annahmen

- [x] CHK037 Ist eindeutig, ab wann „der Export in Betrieb ist“ im Sinne von 004 FR-010a, und wer das festhält (Betreiber, Verantwortlicher)? [Clarity, Spec §FR-016]
  - Nachweis: FR-016: mit diesem Feature gilt der Export als in Betrieb; das Einschalten der Einschränkung entscheidet der Betreiber.
- [x] CHK038 Ist das Verhalten während einer Wiederherstellung (004 FR-016) für laufende und bereitliegende Exporte festgelegt, nicht nur für neue Anfragen? [Coverage, Spec Edge Cases, §FR-015]
  - Befund: Randfall und FR-015 regeln nur neue Exporte während einer Wiederherstellung. Vorschlag: auch Download gesperrt; Exporte von vor der Wiederherstellung verfallen.
  - Nachweis (nach Ergänzung): FR-015: während einer Wiederherstellung weder Erzeugen noch Herunterladen; ein Neustart beendet alle Exporte, damit auch solche von vor der Wiederherstellung (research R9).
- [x] CHK039 Ist die Annahme, dass die Behörde JSON annimmt, als Risiko mit Folge und Ausweg dokumentiert, und ist ihre Bestätigung einem Punkt der Betriebsreife zugeordnet? [Assumption, Spec Assumptions, plan Risiken]
  - Nachweis: Annahmen (JSON nicht Beschreibungsstandard, Bestätigung über P-12); plan Risiken (Folge und Ausweg).
- [x] CHK040 Ist das Restrisiko „Übernahme eines Kontos mit Rolle Export“ einschließlich Selbstvergabe als R-18 beschrieben und eine Entscheidung vor dem Produktivbetrieb verlangt? [Traceability, plan Threat Model]
  - Nachweis: plan Threat Model, Restrisiken (R-18 einschließlich Selbstvergabe); plan Risiken: Entscheidung vor Produktivbetrieb.

## Notes

- `[x]` nur nach Prüfung setzen; offene Punkte inline mit „Nachweis:“ oder „Befund:“ ergänzen.
- `/speckit-implement` liest den Stand der Kästchen als Schranke und ändert sie nicht.
- `checklists/requirements.md` folgt eigenen Regeln (`/speckit-specify`, `/speckit-clarify`).
