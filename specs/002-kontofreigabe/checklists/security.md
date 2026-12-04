# Security Checklist: Kontofreigabe durch Administrator

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz (OWASP ASVS 5.0 Stufe 2, DSGVO) vor `/speckit-tasks` prüfen: Einladungscodes, Kontoanlage, Missbrauchsschutz, Freigabe, Rolle Administrator, Protokolle, Datenminimierung
**Created**: 2026-12-01 · **Bewertet**: 2026-12-01 (Vorschlag des Assistenten, Bestätigung durch den Prüfer)
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Einladungscodes

- [x] CHK001 Ist eindeutig festgelegt, was „nicht im Klartext oder wiederherstellbar gespeichert“ für einen Code mit nur rund 59 Bit bedeutet, insbesondere ob ein einfacher Hash ohne geheimen Schlüssel ausreicht? [Clarity, Spec §FR-003, Plan research R5]
  - Nachweis: FR-003: nicht durch Durchprobieren mit Datenbankzugriff allein ermittelbar, Schlüssel getrennt von der Datenbank; research R5.
- [x] CHK002 Stimmen die Angaben zur Stärke des Codes in Klärung („rund 60 Bit“) und FR-002 („31 Zeichen, rund 59 Bit“) überein? [Consistency, Spec §Clarifications, §FR-002]
  - Nachweis: Klärungszeile verweist auf FR-002 (31 Zeichen, rund 59 Bit).
- [x] CHK003 Ist festgelegt, ob der Codewert nach der einmaligen Anzeige auch vor Zwischenspeichern im Browser, in Verläufen oder in Exporten geschützt sein muss? [Completeness, Spec §FR-003, Gap]
  - Nachweis: FR-003: Codewert nicht in URLs, nicht im Browser gespeichert.
- [x] CHK004 Ist definiert, ob und wie lange benutzte, widerrufene und abgelaufene Codes (ohne Wert) aufbewahrt werden? [Gap, Spec §FR-005, §FR-006]
  - Nachweis: FR-005: beendete Codes ohne Wert und Vermerk 2 Jahre, dann gelöscht.
- [x] CHK005 Sind die Grenzen „10 je Tag“ und „20 gleichzeitig offen“ eindeutig hinsichtlich Zeitzone, Kalendertag und Zählung widerrufener Codes? [Clarity, Spec §FR-007]
  - Nachweis: FR-007: Kalendertag Europe/Berlin, jede Erzeugung zählt, auch widerrufene.
- [x] CHK006 Ist festgelegt, ob ein Administrator einen bereits benutzten Code noch widerrufen kann, solange das zugehörige Konto auf Freigabe wartet? [Coverage, Spec §FR-005, §US1]
  - Nachweis: FR-005 erlaubt den Widerruf nur „vor seiner Verwendung“; danach lehnt der Administrator das wartende Konto ab (FR-016, Edge Case „Code abgefangen“).

## Kontoanlage und Missbrauchsschutz

- [x] CHK007 Ist „je Browser bzw. Gerät“ für anonyme Personen ohne Konto so definiert, dass die Wartezeit eindeutig zuordenbar ist und das Verhalten ohne Cookie feststeht? [Clarity, Spec §FR-010, Plan research R6]
  - Nachweis: FR-010: Browser ohne Kennung teilen sich eine gemeinsame Wartezeit; research R6.
- [x] CHK008 Ist festgelegt, ob Eingaben während einer Wartezeit oder der Bremse für die Instanz auf die Obergrenze von 100 Fehlversuchen angerechnet werden? [Clarity, Spec §FR-022]
  - Nachweis: FR-022: nur geprüfte falsche Codes zählen; Abweisungen wegen Wartezeit oder Bremse nicht.
- [x] CHK009 Ist das Restrisiko dokumentiert, dass ein Angreifer die Kontoanlage durch 100 Fehlversuche je Stunde dauerhaft blockieren kann, und ist eine Gegenmaßnahme oder Risikoakzeptanz gefordert? [Gap, Spec §FR-022, §Edge Cases, Plan T-A9]
  - Nachweis: Edge Case „Bot“ nennt die Wartezeit für berechtigte Personen; Plan T-A9 führt es als Restrisiko zur Akzeptanz durch den Geschäftsführer vor dem Produktivbetrieb.
- [x] CHK010 Ist „Meldung an den Verantwortlichen“ bei Überschreiten der Obergrenze nach Empfänger, Weg und Frist bestimmt? [Clarity, Spec §FR-022]
  - Nachweis: Klärung „Meldung ab 10.000“; FR-022: einmal je Stundenfenster ab 10.000 abgewiesenen Code-Eingaben ein meldepflichtiges Ereignis an den Geschäftsführer (`INVITATION_ATTACK_REPORTABLE`), darunter keine Meldung. Die Meldefrist legt das Verfahren zur Protokollauswertung fest (Voraussetzung für den Produktivbetrieb aus 001).
- [x] CHK011 Sind SC-001 (10.000 zufällige Code-Eingaben ohne Treffer) und die Wartezeiten bzw. die Obergrenze so formuliert, dass das Kriterium ohne Widerspruch prüfbar ist? [Measurability, Consistency, Spec §SC-001, §FR-010, §FR-022]
  - Nachweis: SC-001 neu: Wahrscheinlichkeitsgrenze unter 10⁻⁹ je Jahr bei ausgeschöpfter Obergrenze, nachgewiesen durch Rechnung und Tests der Grenzen (Rechnung: 876.000 Versuche × 20/31¹² ≈ 2 · 10⁻¹¹).
- [x] CHK012 Ist die Frist von 60 Minuten für die Kontoeinrichtung mit der Sitzungsregel aus 001 (15 Minuten Inaktivität) abgestimmt? [Consistency, Spec §FR-012, 001 §FR-004]
  - Nachweis: FR-012: 15 Minuten Inaktivität gelten auch während der Einrichtung; Sitzungsende beendet sie, Code bleibt gültig.
- [x] CHK013 Ist gefordert, dass die Sitzung beim Einlösen des Codes eine neue Kennung erhält (Schutz gegen Sitzungsfixierung)? [Gap, Spec §FR-008, Plan research R4]
  - Nachweis: Plan research R4 (neue Sitzungs-ID beim Einlösen) und 001 Plan T3 (neue ID je Anmeldeschritt). Eine eigene FR ist nicht nötig, da Anmeldeschritte in 001 dieselbe Regel haben.
- [x] CHK014 Ist definiert, ob Daten, die bei einer abgebrochenen Einrichtung vorläufig angefallen sind, sofort oder innerhalb einer benannten Frist zu entfernen sind, und ob Sicherheitsereignisse davon ausgenommen sind? [Clarity, Spec §US2 Szenario 5, Plan research R4]
  - Nachweis: FR-012: vorläufige Angaben bei Abbruch sofort, bei Frist- oder Sitzungsende spätestens 5 Minuten danach entfernt; Ereignisse nach FR-021/FR-024; US2-5 verweist darauf.
- [x] CHK015 Sind die Fehlermeldungen der Kontoanlage über alle Schritte neutral gefordert, auch wenn ein Code zwischen Einlösen und Abschluss ungültig wird? [Coverage, Spec §FR-009, §Edge Cases]
  - Nachweis: FR-009: gleiche Antwort beim Abschluss für Fristablauf und ungültig gewordenen Code.
- [x] CHK016 Ist festgelegt, ob eine Person während der Einrichtung die vergebene Benutzerkennung ändern oder eine neue anfordern kann? [Gap, Spec §FR-011]
  - Nachweis: FR-011: Benutzerkennung weder wählbar noch änderbar.

## Freigabe, Ablehnung und Rollen

- [x] CHK017 Ist FR-019 („Administrator DARF sein eigenes Konto nicht freischalten“) aussagekräftig, obwohl neu angelegte Konten immer die Rolle Vertrauensperson haben, oder fehlt eine Regel, die eine Rollenkombination ausschließt? [Clarity, Ambiguity, Spec §FR-013, §FR-019]
  - Nachweis: Klärung „beide Rollen möglich“; FR-019 (Rollen bleiben bei Freigabe unverändert, eigenes Konto abgewiesen), FR-023 (Vergabe durch Administratoren, nicht für das eigene Konto, letzter Administrator geschützt).
- [x] CHK018 Ist festgelegt, was gilt, wenn Freigabe durch den Administrator und automatische Ablehnung nach 30 Tagen zeitgleich eintreten? [Edge Case, Gap, Spec §FR-016, §FR-018]
  - Nachweis: Edge Case: zuerst wirksame Entscheidung gilt, die andere wird als bereits entschieden abgewiesen; research R8.
- [x] CHK019 Ist definiert, ob Freischalten, Ablehnen sowie Erzeugen und Widerrufen von Codes eine erneute Anmeldung des Administrators verlangen, wie bei Änderungen am eigenen Zugang in 001? [Gap, Spec §FR-001, §FR-016, 001 §FR-051]
  - Nachweis: Klärung: erneute Anmeldung für alles, was Zugang schafft (FR-001 Code erzeugen, FR-016 Freischalten, FR-023 Rollen); nicht für Ablehnen und Widerrufen. research R7, openapi `REAUTHENTICATION_REQUIRED`, ui.md.
- [x] CHK020 Ist festgelegt, welche Antwort eine abgelehnte Person bei der nächsten Anmeldung erhält und ob sie über die Ablehnung informiert wird? [Coverage, Spec §FR-017]
  - Nachweis: FR-017 (keine Anmeldung mehr) mit neutraler Fehlermeldung nach 001-FR-002; Assumptions: die Anwendung versendet keine Nachrichten, die Person erfährt es durch den Administrator.
- [x] CHK021 Ist bestimmt, was mit einem wartenden Konto geschieht, wenn die Person ihre Faktoren verliert und einen neuen Code erhält (zweites Konto, Ablehnung des ersten)? [Edge Case, Gap, Spec §US4]
  - Nachweis: Edge Case: Administrator lehnt das wartende Konto ab und erzeugt einen neuen Code; sonst automatische Ablehnung nach 30 Tagen.
- [x] CHK022 Ist die Rückfrage des Administrators bei der Person vor der Freigabe als Anforderung oder nur als Annahme formuliert, und ist das für die zweite Schranke gegen abgefangene Codes ausreichend? [Assumption, Spec §Assumptions, Plan T-A2]
  - Nachweis: Bewusst als Annahme (Klärung F1: Vermerk nur Gedächtnisstütze); die Oberfläche empfiehlt die Rückfrage (ui.md, Freigaben); Restrisiko T-A2 im Plan.
- [x] CHK023 Ist das bewusst fehlende Vier-Augen-Prinzip als Restrisiko mit Verantwortlichem und Frist für die Akzeptanz festgehalten? [Traceability, Spec §Clarifications, Plan T-A11]
  - Nachweis: Klärung „kein Vier-Augen-Prinzip“, FR-016; Plan T-A11 als Restrisiko, verantwortlich Geschäftsführer, fällig vor dem Produktivbetrieb.

## Administratorzugang

- [x] CHK024 Sind Anmeldung, zweiter Faktor, Sitzungsregeln und Wartezeiten für Administratoren als Anforderung festgelegt statt nur als Annahme? [Completeness, Spec §Assumptions, Gap]
  - Nachweis: FR-028: Anmeldung, Sitzungen, Wartezeiten, bekannte Geräte und Zugangsverwaltung aus 001 gelten für jedes Konto unabhängig von der Rolle; Annahme entfernt.
- [x] CHK025 Sind Anlage und Übergabe des ersten Administratorkontos sowie der Ersatz bei dessen Verlust als Anforderung oder benannte Abhängigkeit beschrieben (Startpasswort, Übergabeweg, Protokoll)? [Dependency, Spec §Assumptions, §Edge Cases, Plan research R3]
  - Nachweis: Klärung „der Erste wird Administrator“, US5, FR-026, FR-027 (Einrichtungscode, nur Konsole, 24 h, höchstens eine Ersteinrichtung); Notweg `admin grant` (Edge Cases, FR-023).
- [x] CHK026 Ist ausgeschlossen, dass Verwaltungsübersichten (Codes, ausstehende Konten) Mandatsinhalte, Zugangsdaten oder Sicherheitsereignisse anderer Personen preisgeben? [Coverage, Spec §FR-020, 001 §FR-015]
  - Nachweis: FR-020 (keine Zugangsdaten, keine Mandatsinhalte), FR-023 (Admin-Rolle ohne Mandatszugriff), FR-015/FR-006 nennen die angezeigten Felder abschließend; eine Oberfläche für Sicherheitsereignisse ist nicht Teil des Features (Assumptions).
- [x] CHK027 Ist festgelegt, ob ein Konto genau eine Rolle hat oder Administrator und Vertrauensperson kombiniert sein dürfen? [Ambiguity, Spec §Key Entities, Plan research R2]
  - Nachweis: Klärung „ein Konto kann beide Rollen haben“; FR-023, Key Entities, research R2.

## Protokollierung

- [x] CHK028 Ist festgelegt, ob jeder abgewiesene Versuch während einer Bremse einzeln protokolliert wird, und ist das Risiko eines überlaufenden Protokolls berücksichtigt? [Clarity, Spec §FR-021, §FR-022]
  - Nachweis: Klärung: während der Bremse nur das erste Ereignis, weitere Abweisungen gezählt und nach Fensterende zusammengefasst (FR-022, `INVITATION_INSTANCE_LIMIT_ENDED`, research R6).
- [x] CHK029 Schließt FR-021 neben Code und Passwort auch den Vermerk und die eingegebene Benutzerkennung aus den Ereignissen aus? [Completeness, Spec §FR-021, §FR-004]
  - Nachweis: FR-021: nie mit Codewert, Passwort, Vermerk oder eingegebener Benutzerkennung.
- [x] CHK030 Ist SC-005 („lückenlos nachvollziehbar“) so definiert, dass klar ist, welche Ereignisfolge je Code und je Konto vollständig ist, einschließlich Ablauf und automatischer Ablehnung? [Measurability, Spec §SC-005, §FR-021]
  - Nachweis: SC-005 neu: je Code eine Erzeugung und höchstens ein Endereignis; je Konto Anlage und genau eine Entscheidung; jede Rollenänderung mit Akteur und Zielkonto.
- [x] CHK031 Ist festgelegt, ob ein nicht speicherbares Sicherheitsereignis auch die abweisende Antwort auf einen falschen Code verhindert oder nur erfolgreiche Vorgänge? [Clarity, Spec §FR-021, §Edge Cases, 001 Plan §audit]
  - Nachweis: FR-021: genannte Vorgänge unterbleiben; Abweisungen bleiben bestehen, Ausfall im technischen Log (wie 001).

## Datenschutz (DSGVO)

- [x] CHK032 Sind Zweck, Inhalt, Sichtbarkeit und Löschzeitpunkt des Vermerks (personenbezogen) in der Spec festgelegt und nicht nur im Plan? [Gap, Spec §FR-004, Plan research R9]
  - Nachweis: FR-004: höchstens 60 Zeichen, nur für Administratoren, gelöscht nach Entscheidung bzw. Widerruf oder Ablauf.
- [x] CHK033 Ist die Aufbewahrung des Rests eines abgelehnten Kontos (Benutzerkennung, Zeitpunkte) mit Zweck und Dauer begründet? [Gap, Spec §FR-017]
  - Nachweis: Klärung „1 Monat“; FR-017 (Rest nach 1 Monat gelöscht, nur gesperrte Benutzerkennung bleibt, Zweck: keine Neuvergabe).
- [x] CHK034 Ist geregelt, wie lange Quelladressen und Ereignisse anonymer Kontoanlage-Versuche (Personen ohne Konto) aufbewahrt werden, und gelten dafür die 2 Jahre aus 001? [Gap, Spec §Assumptions, 001 §Clarifications]
  - Nachweis: Klärung „1 Monat“; FR-024, Assumptions (Ausnahme von den 2 Jahren), research R15.
- [x] CHK035 Ist gefordert, dass die künftige Vertrauensperson bei der Kontoanlage Datenschutzhinweise nach Art. 13 DSGVO erhält? [Gap]
  - Nachweis: FR-025 (Hinweise vor der Code-Eingabe, Inhalt vom Verantwortlichen); fehlender Text ist im Plan als Risiko für den Produktivbetrieb geführt (research R16).
- [x] CHK036 Ist der Verantwortliche für Datenschutz, Risikoakzeptanz und Auswertung der neuen Ereignisse benannt (wie in 001 der Geschäftsführer)? [Traceability, Spec §Assumptions, Plan §Threat Model]
  - Nachweis: 001 Clarifications (Geschäftsführer verantwortet Datenschutz, Protokollauswertung, Risikoakzeptanz, Vorfälle) gelten für die ganze Anwendung; Plan 002 nennt ihn für die Restrisiken.

## Abgleich und Abhängigkeiten

- [x] CHK037 Gibt es für 002 einen Abgleich der neuen Anforderungen mit den betroffenen ASVS-Stufe-2-Kapiteln (Registrierung, Autorisierung, Geschäftslogik), vergleichbar mit asvs-level2.md in 001? [Traceability, Gap, Plan §Technical Context]
  - Nachweis: Neue Datei [asvs-level2.md](../asvs-level2.md) mit Lücken, Zuordnung der Kapitel V2, V3/V4, V6, V7, V8, V11, V14, V16 und Auslegungen; Nummern bei der Umsetzung gegen ASVS 5.0.0 zu bestätigen.
- [x] CHK038 Ist jede Bedrohung T-A1 bis T-A14 im Plan mindestens einer Anforderung oder Annahme der Spec zugeordnet, und umgekehrt jede sicherheitsrelevante Anforderung einer Bedrohung? [Traceability, Plan §Threat Model]
  - Nachweis: Plan §Threat Model: Tabelle „Zuordnung Bedrohung → Anforderung“ für T-A1 bis T-A15 mit Rückrichtung.
- [x] CHK039 Sind die Änderungen an 001 (Admin-Rolle ersetzt 001-T14, erweiterte Zugriffsregel, Startpasswort nur für Zurücksetzen und erstes Administratorkonto) widerspruchsfrei in beiden Specs dokumentiert? [Consistency, Spec §Assumptions, 001 §Assumptions, Plan research R14]
  - Nachweis: 001 spec: Abgrenzung und Annahme verweisen auf 002 (Ersteinrichtung, Rollenmenge, Admin-Rolle ohne Mandatszugriff); 001 plan T14 verweist auf 002 T-A5.

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- Befunde als eingerückte Zeile „Nachweis:“ bzw. „Befund:“ unter dem Punkt ergänzen (wie in 001)
