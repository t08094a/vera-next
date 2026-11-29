# Security Checklist: Mandatsverwaltung für Vertrauenspersonen

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz vor `/speckit-tasks` prüfen (Anmeldung, Zugriffsschutz, Verschlüsselung, Protokolle, Löschung); Bewertung vor `/speckit-implement`
**Created**: 2026-11-27 · **Bewertet**: 2026-11-29 (Vorschlag des Assistenten, Bestätigung durch den Prüfer)
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor.
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Anmeldung, Zugangsdaten und Sitzungen

- [x] CHK001 Ist festgelegt, wann der Fehlversuchszähler zurückgesetzt wird, insbesondere ob ein korrektes Passwort allein ihn zurücksetzt? [Completeness, Spec §FR-003, Gap]
  - Nachweis: FR-003: nur vollständige Anmeldung auf demselben Weg oder 24 h ohne Fehlversuch; ein korrektes Passwort allein setzt nicht zurück.
- [x] CHK002 Ist eindeutig, ob falsche Codes bei der Einrichtung des zweiten Faktors als Fehlversuche zählen? [Clarity, Spec §FR-003, §FR-005, Gap]
  - Nachweis: FR-003 zählt Fehlversuche mit Passwort, Passkey und Ersatzcode ausdrücklich auch bei der Erstanmeldung; bei der Passkey-Registrierung wird kein Code eingegeben.
- [x] CHK003 Sind Gültigkeitsdauer, Stärke und Übergabeweg des Startpassworts als Anforderung oder als benannte Abhängigkeit festgelegt? [Completeness, Spec §FR-005, Assumption]
  - Nachweis: FR-005 (7 Tage), FR-057 (128 Bit Zufall); Übergabeweg als Abhängigkeit in Assumptions (sicher, getrennt von der Kennung).
- [x] CHK004 Sind Anforderungen für eine nach dem Passwortwechsel abgebrochene Erstanmeldung definiert (Frist, Absicherung der Fortsetzung)? [Coverage, Exception Flow, Spec §FR-005, Plan §Threat Model]
  - Nachweis: FR-005: dieselbe Frist von 7 Tagen, danach Zurücksetzen; Edge Cases; Risiko R-06 mit Auflagen.
- [x] CHK005 Stimmen Spec und Plan darin überein, ab wann die Erstanmeldung abgeschlossen ist (Quittierung der Ersatzcodes)? [Consistency, Spec §US1 Szenario 6, §FR-007]
  - Nachweis: FR-007 und US1 Szenario 6 übereinstimmend; data-model `accounts.status`.
- [x] CHK006 Ist festgelegt, was bei der Passwortvergabe gilt, wenn die Prüfung auf kompromittierte Passwörter nicht möglich ist? [Edge Case, Spec §FR-006, Gap]
  - Nachweis: FR-006: Vergabe wird abgewiesen; Risiko R-08.
- [x] CHK007 Ist „Inaktivität“ so definiert, dass klar ist, ob Eingaben ohne Speichern zählen und was nach Ablauf am Bildschirm sichtbar bleiben darf? [Clarity, Spec §FR-004, §FR-032]
  - Nachweis: FR-004: Eingaben ohne Speichern zählen als Aktivität; nach Sitzungsende keine Mandatsdaten sichtbar.
- [x] CHK008 Ist gefordert, dass laufende Sitzungen enden, wenn ein Konto gesperrt oder zurückgesetzt wird? [Gap, Spec §Assumptions]
  - Nachweis: FR-038; zusätzlich FR-062 für bekannte Geräte.
- [x] CHK009 Sind gleichzeitige Sitzungen derselben Vertrauensperson ausdrücklich erlaubt, begrenzt oder ausgeschlossen? [Coverage, Gap]
  - Nachweis: FR-039 erlaubt mehrere Sitzungen; FR-052 Übersicht und Beenden.
- [x] CHK010 Sind Anforderungen gegen massenhafte Anmeldeversuche über viele Konten oder aus einer Quelle definiert, einschließlich der Zuständigkeit (Anwendung oder Plattform)? [Gap, Spec §FR-003, Plan §T13]
  - Nachweis: FR-003 je Konto, FR-047 je Quelladresse durch die Plattform (Betriebsvoraussetzung), FR-044 begrenzte Parallelität.

## Zuständigkeit und Zugriffsschutz

- [x] CHK011 Ist messbar, was „nicht unterscheidbar“ umfasst (Inhalt, Statusangabe, Antwortzeit)? [Measurability, Spec §FR-013]
  - Nachweis: FR-013: gleicher Status, gleicher Inhalt außer Vorgangskennung, gleicher Verarbeitungsweg. Antwortzeit ist über den gleichen Verarbeitungsweg geregelt, nicht als Zahl; prüfbar per Test (Status, Inhalt) und Review (Weg).
- [x] CHK012 Ist der Ausschluss des Administrators klar abgegrenzt zwischen Zugriff über die Oberfläche und Zugriff auf Datenbank, Schlüssel und Betrieb? [Clarity, Spec §FR-015, Plan §Threat Model]
  - Nachweis: FR-015 (Oberfläche); Assumptions: Laufzeit- und Schlüsselverwaltung organisatorisch; Risiken R-03, R-04.
- [x] CHK013 Ist bewertet, ob die fortlaufende Mandatsnummer schutzwürdige Informationen preisgibt, und ist das Ergebnis dokumentiert? [Assumption, Spec §FR-020, §Assumptions]
  - Nachweis: Assumptions (fortlaufend, Lücken zulässig); FR-014 (Nummer nicht in Links); Risiko R-07.
- [x] CHK014 Ist die Trennung zwischen Instanzen verschiedener Organisationen mit prüfbaren Kriterien beschrieben (Daten, Zugangsdaten, Schlüssel)? [Measurability, Spec §FR-009]
  - Nachweis: FR-009, SC-011; Tests in tasks.md (andere Instanz: Schlüsselsatz, Sitzung, Passkey).

## Datenschutz und Verschlüsselung

- [x] CHK015 Ist „personenbezogene Daten“ abschließend definiert, auch für Benutzerkennung, Quelladressen und Versicherungssummen? [Ambiguity, Spec §FR-030, §FR-031, §Begriffe]
  - Nachweis: Begriffe: Mandatsdaten (alle Felder einschließlich Summen und Bemerkungen) und Kontodaten (Kennung, Quelladresse, Sicherheitsereignisse); personenbezogene Daten umfassen beide.
- [x] CHK016 Ist das Verbot personenbezogener Daten im Protokoll der Sicherheitsereignisse vereinbar mit der Pflicht, Benutzer (und laut Plan Quelladressen) festzuhalten? [Conflict, Spec §FR-031, §FR-037, §SC-008]
  - Nachweis: FR-031 verbietet nur Mandatsdaten in Sicherheitsereignissen; Benutzer und Quelladresse sind Kontodaten und erlaubt.
- [x] CHK017 Deckt die Verschlüsselungsanforderung alle im Datenmodell vorgesehenen Speicherorte ab, einschließlich Konten, Sitzungen und Sicherheitsereignissen? [Consistency, Spec §FR-030, Plan §Threat Model]
  - Nachweis: FR-030: Mandatsdaten, Protokollwerte und Anmeldegeheimnisse in der Anwendung verschlüsselt, alles Übrige auf Speicherebene; Assumptions zu Verwaltungsangaben; Risiko R-05.
- [x] CHK018 Sind Anforderungen an Verwaltung, Wechsel, Sicherung und Verlust des Schlüsselsatzes definiert? [Gap, Plan §Risiken]
  - Nachweis: FR-040 (getrennt verwahrt, gesichert, wechselbar, Startabbruch), FR-046 (Kompromittierung), FR-041 (Wiederherstellung des Schlüssels); Risiko R-10.
- [x] CHK019 Ist geklärt, wie ein Schlüsselwechsel mit dem unveränderlichen Änderungsprotokoll vereinbar ist (alte Schlüssel behalten oder neu verschlüsseln)? [Conflict, Spec §FR-035, Plan §R7/R9]
  - Nachweis: FR-040: alte Schlüssel bleiben zum Lesen; FR-046: Neuverschlüsselung nur durch das Wartungsverfahren des Betreibers, nicht über die Anwendung (FR-035); research R7, R20.
- [x] CHK020 Sind Anforderungen an Datensicherung und Wiederherstellung beschrieben, einschließlich Schutz der Sicherungen? [Gap]
  - Nachweis: FR-041: tägliche verschlüsselte Sicherung, halbjährliche Probe einschließlich Schlüssel; SC-012 für Sicherungen.
- [x] CHK021 Ist festgelegt, ob der Browser Eingaben aus Mandatsformularen (z. B. IBAN) zur späteren Vervollständigung speichern darf? [Gap, Spec §FR-032]
  - Nachweis: FR-032: keine Speicherung zur späteren Vervollständigung.
- [x] CHK022 Sind Aufbewahrungsfristen, Auskunft und Löschansprüche (DSGVO) mit Verantwortlichem und Zeitpunkt als Voraussetzung für den Produktivbetrieb benannt? [Dependency, Spec §Assumptions, §FR-029]
  - Nachweis: Assumptions: Geschäftsführer verantwortlich; Aufbewahrungs- und Löschregeln sowie Verfahren für Löschverlangen sind Voraussetzung für den Produktivbetrieb; docs/data-retention.md.

## Protokollierung und Nachvollziehbarkeit

- [x] CHK023 Ist ausdrücklich entschieden, ob lesende Zugriffe auf Mandate protokolliert werden? [Coverage, Spec §FR-033, §FR-037, Gap]
  - Nachweis: FR-045, SC-013.
- [x] CHK024 Gelten Unveränderlichkeit und Schutz ausdrücklich auch für die Sicherheitsereignisse? [Completeness, Spec §FR-035, §FR-037]
  - Nachweis: FR-035 nennt Sicherheitsereignisse und Lesezugriffe ausdrücklich.
- [x] CHK025 Ist festgelegt, wie sich das System verhält, wenn ein Sicherheitsereignis nicht gespeichert werden kann? [Edge Case, Spec §FR-037, Gap]
  - Nachweis: FR-037 (ergänzt 2026-11-29): Anmeldung verweigert, Änderungen an Passwort, Passkeys und Ersatzcodes unterbleiben, Abmelden und Beenden von Sitzungen gelingen, Abweisungen bleiben bestehen, Ausfall im technischen Protokoll.
- [x] CHK026 Ist definiert, wer die Protokolle auf welchem Weg auswertet und wann auffällige Ereignisse gemeldet werden? [Gap, Spec §Assumptions]
  - Nachweis: Assumptions: Geschäftsführer, Vorgehen mit Meldung mindestens bei gehäuften Fehlversuchen und Zugriffsverweigerungen; FR-061 Übertragung an getrenntes System.

## Erfolgskriterien, Bedrohungsmodell und Abhängigkeiten

- [x] CHK027 Haben Sperre, Sitzungsende, Erstanmeldung und Verschlüsselung prüfbare Abnahmekriterien in Szenarien oder Erfolgskriterien? [Acceptance Criteria, Spec §FR-003, §FR-004, §FR-005, §FR-030]
  - Nachweis: Szenarien US1 (Wartezeit, Sitzungsende, Erstanmeldung), SC-012 (Verschlüsselung), SC-001.
- [x] CHK028 Ist für „bei Prüfung null Vorkommen“ festgelegt, welche Ausgaben mit welchen Testdaten geprüft werden? [Measurability, Spec §SC-008]
  - Nachweis: SC-008: eindeutige Markerwerte in allen Mandatsfeldern; geprüft werden technische Protokolle, Sicherheitsereignisse, Fehlerantworten und Links.
- [x] CHK029 Stehen die Schutzanforderungen des Bedrohungsmodells (z. B. gegen Anfragenfälschung, Einbettung fremder Seiten, Überlastung) auch in der Spec, wie es Constitution I verlangt? [Consistency, Plan §T7–T9, §T13, Constitution §I]
  - Nachweis: FR-042 (Anfragefälschung), FR-043 (Einbettung, fremde Inhalte), FR-044 und FR-047 (Überlastung).
- [x] CHK030 Ist festgelegt, welche OWASP-ASVS-Stufe als Maßstab gilt? [Clarity, Constitution §I, Gap]
  - Nachweis: FR-048: OWASP ASVS 5.0 Stufe 2; SC-015.
- [x] CHK031 Ist geregelt, wer die Restrisiken bis wann schriftlich akzeptiert, und ist diese Akzeptanz dokumentiert? [Completeness, Plan §Threat Model, Constitution §Governance]
  - Nachweis: FR-048 und docs/risk-acceptance.md: Geschäftsführer, fällig vor dem Produktivbetrieb; Entscheidungen festgehalten. Die Unterschriften fehlen noch und sind Punkt der Freigabeliste (tasks.md), nicht Mangel der Anforderung.
- [x] CHK032 Sind Sicherheitsanforderungen an das fehlende Anlegen, Entsperren und Zurücksetzen von Konten (einschließlich Identitätsprüfung) als Abhängigkeit festgehalten? [Dependency, Spec §Assumptions, Plan §Risiken]
  - Nachweis: Assumptions: künftiges Feature zur Kontoverwaltung mit Identitätsprüfung, getrennter Übergabe und Protokoll.
- [x] CHK033 Sind Anforderungen für den Fall eines Sicherheitsvorfalls definiert (Sitzungen beenden, Konten sperren, Schlüssel wechseln, Meldepflichten)? [Gap, Recovery Flow]
  - Nachweis: Assumptions: Vorgehen bei Sicherheitsvorfällen (Sitzungen beenden, Konten sperren, Schlüssel wechseln, Meldung nach Art. 33 DSGVO); FR-055, FR-046.

## Löschung, Ausschluss und Nachfrage (ergänzt 2026-11-29)

- [x] CHK034 Sind die Löschwege so begrenzt, dass sich die Aufbewahrungspflicht nicht umgehen lässt (wer, welche Mandate, welche Frist)? [Coverage, Spec §FR-029, §FR-066, §FR-068, Plan §T26]
  - Nachweis: nur die anlegende Vertrauensperson, nur aktive, nicht gekündigte Mandate, 20 × 24 h bzw. Aushändigung nur einmal und bis 20 Tage nach Anlage (FR-071), Tagesgrenze (FR-056), Nachfrage (FR-072); Risiko R-11.
- [x] CHK035 Ist festgelegt, was nach einer Löschung vom Änderungsprotokoll erhalten bleibt und was unlesbar wird? [Clarity, Spec §FR-067, §FR-035]
  - Nachweis: FR-067 (erhalten: Vorgangsart, Benutzer, Zeitpunkt, Feldnamen, beim Widerspruch Aushändigung und Eingang); SC-019; research R20.
- [x] CHK036 Ist der Schlüssel je Mandat mit der Vorgabe „ein Schlüssel je Organisation, keiner je Vertrauensperson“ vereinbar und dokumentiert? [Consistency, Spec §FR-040, Plan §R20]
  - Nachweis: research R20: Datenschlüssel je Mandat, umhüllt vom Organisationsschlüssel; kein Schlüssel je Vertrauensperson; ADR 0001.
- [x] CHK037 Ist die Nachfrage vor unumkehrbaren Vorgängen so beschrieben, dass sie nicht versehentlich und nicht unter Umgehung der Oberfläche ausgelöst werden kann? [Completeness, Spec §FR-072, §SC-020]
  - Nachweis: FR-072 (keine Voreinstellung, nicht über Standardschaltfläche oder Eingabetaste, Bestätigung in der Anfrage verlangt); SC-020; Risiken R-11, R-12.
- [x] CHK038 Sind Datumsangaben, die eine Archivierung oder Löschung auslösen, gegen falsche oder manipulierte Werte begrenzt? [Edge Case, Spec §FR-027, §FR-063, §FR-069, §FR-071, Plan §T25]
  - Nachweis: nicht in der Zukunft, nicht vor 1.1. des Vorjahres; Vertragsende nur vom Server; Aushändigung einmal setzbar; Protokoll; SC-016.

## Notes

- `[x]` nur setzen, wenn die Prüfung bestätigt, dass das Kriterium erfüllt ist.
- Offene Punkte bleiben unmarkiert, solange Klärung, Korrektur oder Bewertung fehlt.
- `/speckit-implement` liest den Stand der Kästchen als Gate und ändert ihn nicht.
- `checklists/requirements.md` wird separat von `/speckit-specify` und `/speckit-clarify` gepflegt.
- Anmerkungen können direkt unter dem jeweiligen Punkt ergänzt werden.
