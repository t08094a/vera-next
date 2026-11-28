# Bewertung der Sicherheits-Checkliste

**Stand**: 2026-11-27 · **Grundlage**: [checklists/security.md](checklists/security.md)

**Umgesetzt am 2026-11-27**: Nach den Entscheidungen E1–E8 sind die Vorschläge in Spec, Plan,
Datenmodell und Verträge eingearbeitet (FR-038 bis FR-048, SC-011 bis SC-014). Abweichend vom
Vorschlag gilt: E4 = Lesezugriffe werden protokolliert; E5 = ASVS Stufe 3 (Folgen in
später am 2026-11-28 durch **Stufe 2** ersetzt, siehe
[asvs-level2.md](asvs-level2.md); Passkeys, Wartezeiten statt Sperre und die Zugangsverwaltung
sind seither Teil der Spec). Die Befunde unten beschreiben den Stand **davor**. In der
Checkliste ist nichts markiert.

✅ erfüllt · 🟡 teilweise (oft nur im Plan geregelt) · ❌ offen

**Ergebnis**: 1 erfüllt, 20 teilweise, 12 offen.

Neue Anforderungen werden ab FR-038 nummeriert, damit bestehende Verweise gültig bleiben.
„E1“ bis „E8“ verweisen auf die Entscheidungen am Ende.

## Anmeldung, Zugangsdaten und Sitzungen

| CHK | | Befund | Vorschlag |
|-----|--|--------|-----------|
| 001 | 🟡 | Rücksetzen steht nur in R6 und im Datenmodell. | FR-003 ergänzen: „Der Zähler wird nur nach vollständiger Anmeldung mit beiden Faktoren oder nach Ablauf einer Sperre zurückgesetzt.“ |
| 002 | ❌ | Weder Spec noch Plan; die API kennt bei der Bestätigung keinen Fehlversuch. | FR-003 ergänzen: falsche Codes bei der Einrichtung zählen ebenfalls. Der Sicherheitsgewinn ist gering, die Regel aber einheitlich. API-Vertrag anpassen. |
| 003 | 🟡 | „Zeitlich begrenzt“ ohne Dauer in der Spec; Stärke nirgends geregelt. | FR-005: höchstens 7 Tage gültig (E1). Annahme: zufällig erzeugt, mindestens 15 Zeichen. |
| 004 | ❌ | Nach dem Passwortwechsel genügt das Passwort ohne Frist, um den zweiten Faktor einzurichten. | FR-005: Erstanmeldung muss innerhalb der Startpasswortfrist abgeschlossen sein, sonst Zurücksetzen (E1). Datenmodell: Frist auch für `PENDING_MFA`. |
| 005 | 🟡 | Plan verlangt Quittierung der Ersatzcodes, die Spec nennt sie nicht. | FR-007 und US1 Szenario 6: abgeschlossen erst nach Bestätigung, dass die Codes gesichert sind. |
| 006 | 🟡 | Abweisung bei Ausfall nur in R4. | FR-006: „Ist die Prüfung nicht möglich, MUSS die Passwortvergabe abgewiesen werden.“ |
| 007 | 🟡 | `ui.md` regelt es, FR-004 definiert „Inaktivität“ nicht. | FR-004: Inaktivität = keine Benutzereingabe; Tippen zählt; nach Ablauf sind keine Mandatsdaten mehr sichtbar. |
| 008 | 🟡 | Statusprüfung je Anfrage nur in T3. | FR-038: Sperren oder Zurücksetzen beendet alle Sitzungen spätestens mit der nächsten Anfrage. |
| 009 | ❌ | Nirgends geregelt. | FR-039 nach E2. |
| 010 | 🟡 | T13 verweist auf die Plattform; lokal und im Eigenbetrieb fehlt der Schutz. | Nach E3 als Betriebsanforderung oder Funktion aufnehmen. |

## Zuständigkeit und Zugriffsschutz

| CHK | | Befund | Vorschlag |
|-----|--|--------|-----------|
| 011 | 🟡 | „Nicht unterscheidbar“ ist nicht messbar. | FR-013: gleicher Status und Inhalt bis auf die Korrelations-ID, gleicher Verarbeitungsweg; kein gemessenes Zeitkriterium. |
| 012 | 🟡 | Grenze steht nur bei den Restrisiken. | Annahme in der Spec: Wer Laufzeit und Schlüssel verwaltet, kann technisch zugreifen; Schutz dort organisatorisch. |
| 013 | ✅ | Als Restrisiko dokumentiert, Nummer ist in Links verboten (FR-014). Die Akzeptanz läuft unter CHK031. | – |
| 014 | 🟡 | FR-009 nennt Schlüssel nicht, kein Abnahmekriterium. | FR-009 um eigene Schlüssel ergänzen; SC-011: Zugangsdaten, Sitzungen und Chiffretexte einer Instanz sind in einer anderen wertlos. |

## Datenschutz und Verschlüsselung

| CHK | | Befund | Vorschlag |
|-----|--|--------|-----------|
| 015 | ❌ | „Personenbezogene Daten“ ist nicht definiert. | Begriffe festlegen: **Mandatsdaten** = alle erfassten Mandatsfelder und Summen; **Kontodaten** = Benutzerkennung, Quelladresse, Sicherheitsereignisse. |
| 016 | ❌ | Widerspruch zwischen FR-031 und FR-037. | FR-031: „Mandatsdaten“ statt „personenbezogene Daten“. Passt dann zu SC-008. |
| 017 | 🟡 | Kontodaten sind nur durch Speicherverschlüsselung geschützt; lokal fehlt sie. | FR-030: Mandatsdaten und Geheimnisse in der Anwendung, übrige Daten mindestens auf Speicherebene; ohne diese nur erfundene Testdaten. |
| 018 | 🟡 | Bezug und Verlustrisiko nur im Plan; kein Ablauf für Wechsel und Sicherung. | FR-040: Schlüssel je Instanz, getrennt von den Daten, gesichert, wechselbar; Start ohne Schlüssel scheitert. |
| 019 | ❌ | Normaler Wechsel geht, wenn alte Schlüssel erhalten bleiben. Für einen **kompromittierten** Schlüssel fehlt eine Regel. (Genauer als zuvor: kein strenger Widerspruch, da FR-035 nur Änderungen über die Anwendung verbietet.) | Nach E8. |
| 020 | ❌ | „Datensicherung“ wird nur im Quickstart erwähnt. | FR-041 nach E6. |
| 021 | ❌ | Browser könnten Formulareingaben wie die IBAN speichern. | FR-032 ergänzen: Mandatsfelder fordern keine Speicherung an; `ui.md`: `autocomplete="off"`. Browser befolgen das nicht in jedem Fall. |
| 022 | 🟡 | „Außerhalb geklärt“, ohne Verantwortliche und Zeitpunkt. | Abhängigkeit „vor Produktivbetrieb“ mit verantwortlicher Rolle (E7). |

## Protokollierung und Nachvollziehbarkeit

| CHK | | Befund | Vorschlag |
|-----|--|--------|-----------|
| 023 | ❌ | Lesezugriffe sind nicht entschieden. | Nach E4 ausdrücklich festhalten. |
| 024 | 🟡 | Unveränderlichkeit der Sicherheitsereignisse nur in R9. | FR-035 auf Sicherheitsereignisse ausdehnen. |
| 025 | 🟡 | `modules.md` regelt nur die erfolgreiche Anmeldung. | FR-037: ohne Ereignis keine Anmeldung; Abweisungen bleiben bestehen; Ausfall erscheint im technischen Log. |
| 026 | ❌ | Auswertung und Meldung sind offen. | Abhängigkeit mit verantwortlicher Rolle (E7); Alarm mindestens bei Sperren und gehäuften Zugriffsverweigerungen. |

## Erfolgskriterien, Bedrohungsmodell und Abhängigkeiten

| CHK | | Befund | Vorschlag |
|-----|--|--------|-----------|
| 027 | 🟡 | Szenario für 8 Stunden und Kriterium zur Verschlüsselung fehlen. | US1 Szenario für die Höchstdauer; SC-012: in Datenbank und Sicherungen sind keine Mandatsdaten lesbar. |
| 028 | 🟡 | Prüfumfang nur in R11. | SC-008: Markerwerte in allen Mandatsfeldern; geprüft werden technische Logs, Sicherheitsereignisse, Fehlerantworten und URLs. |
| 029 | 🟡 | Schutz gegen CSRF, Einbettung und Überlastung steht nur im Plan. | FR-042 bis FR-044: Anfragefälschung, Einbettung und fremde Inhalte, Größen- und Mengenbegrenzung. |
| 030 | ❌ | Keine ASVS-Stufe. | Nach E5 in Spec und Plan nennen. |
| 031 | 🟡 | „Vor Produktivbetrieb zu bestätigen“, ohne Person und Ablage. | `docs/risk-acceptance.md` mit Risiko, Person, Datum (E7). |
| 032 | 🟡 | Fehlendes Feature ist benannt, Sicherheitsanforderungen daran nicht. | Abhängigkeit: Identitätsprüfung vor Zurücksetzen, sichere Übergabe, Protokollierung. |
| 033 | ❌ | Kein Vorgehen bei Vorfällen. | Abhängigkeit „vor Produktivbetrieb“: Sitzungen beenden, Konten sperren, Schlüssel wechseln, Meldung nach DSGVO Art. 33 (in der Regel binnen 72 Stunden) (E7). |

## Offene Entscheidungen

| Nr. | Frage | Empfehlung |
|-----|-------|------------|
| E1 | Frist für Startpasswort und Abschluss der Erstanmeldung? | 7 Tage für beides |
| E2 | Mehrere gleichzeitige Sitzungen je Vertrauensperson? | erlauben (Arbeitsplatz und Mobilgerät) |
| E3 | Ratenbegrenzung je Quelladresse in Anwendung oder Plattform? | Plattform, als verbindliche Betriebsanforderung |
| E4 | Lesezugriffe auf Mandate protokollieren? | nein; nur der Zuständige kann lesen, Anmeldungen werden protokolliert |
| E5 | ASVS-Stufe? | Stufe 2 |
| E6 | Datensicherung? | täglich, verschlüsselt, höchstens 24 h Datenverlust, Wiederherstellung regelmäßig erprobt |
| E7 | Wer verantwortet DSGVO, Protokollauswertung, Risikoakzeptanz und Vorfälle? | Rolle oder Person benennen |
| E8 | Kompromittierter Schlüssel? | dokumentierte Wartung des Betreibers mit erhöhten Rechten: neu verschlüsseln, protokollieren |
