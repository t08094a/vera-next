# Security Checklist: Kontoverwaltung durch Administrator

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz (OWASP ASVS 5.0 Stufe 2, DSGVO) vor `/speckit-tasks` prüfen: Sperre, Rücksetzcode, Neueinrichtung, Schutz der Verwaltung, Notweg des Betreibers, Protokolle, Datenminimierung
**Created**: 2026-12-05 · **Bewertet**: 2026-12-05 (Nachweise vom Assistenten, Bestätigung durch den Prüfer)
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [asvs-level2.md](../asvs-level2.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Autorisierung und Schutz der Verwaltung

- [x] CHK001 Widerspricht die Annahme „Sperren und Zurücksetzen ändern daran nichts“ (keine Mandatsinhalte für Administratoren) dem im Plan benannten Restrisiko, dass ein Administrator ein Konto zurücksetzen und den Code selbst einlösen kann? [Conflict, Spec §Assumptions, §FR-003, Plan T-K2]
  - Nachweis: Annahme neu gefasst: keine Funktion zeigt Mandatsinhalte, Übernahme über das Zurücksetzen ist möglich und in FR-019 geregelt.
- [x] CHK002 Ist in der Spec selbst festgehalten, dass die Kontoübernahme über einen selbst erzeugten Rücksetzcode ein akzeptiertes Restrisiko ist, oder steht das nur im Plan? [Traceability, Gap, Plan research R16]
  - Nachweis: FR-019: Restrisiko in der Spec, schriftliche Akzeptanz durch den Verantwortlichen vor Produktivbetrieb; Plan T-K2 verweist auf FR-019.
- [x] CHK003 Ist eine Grenze oder Erkennung für massenhaftes Sperren durch einen übernommenen Administratorzugang festgelegt (Tagesgrenze gibt es nur für Rücksetzcodes)? [Gap, Spec §FR-015, §FR-005]
  - Nachweis: FR-015: höchstens 10 Sperren je Administrator und Kalendertag, jeder deswegen abgewiesene Versuch als Sicherheitsereignis; Betreiber ausgenommen.
- [x] CHK004 Ist „Administrator, der sich anmelden kann“ in FR-008, US1 Szenario 5 und SC-005 gleich definiert (freigeschaltet, nicht gesperrt, nicht „Zurücksetzen ausstehend“)? [Consistency, Spec §FR-008, §SC-005]
  - Nachweis: FR-008 definiert „handlungsfähig“; US1 Szenario 5, Edge Case „gleichzeitig gegenseitig“ und SC-005 verweisen darauf.
- [x] CHK005 Ist festgelegt, ob Rollenänderungen (002) für gesperrte oder auf ein Zurücksetzen wartende Konten erlaubt sind? [Gap, Spec §FR-002, §FR-018]
  - Nachweis: FR-002 letzter Satz: Rollen ändern nur bei freigeschalteten, nicht gesperrten Konten ohne ausstehendes Zurücksetzen; ui.md bietet die Aktion dort nicht an.
- [x] CHK006 Ist festgelegt, ob abgewiesene Versuche, das eigene Konto zu sperren oder zurückzusetzen, als verweigerter Zugriff protokolliert werden? [Clarity, Spec §FR-002, §FR-016]
  - Nachweis: FR-016: abgewiesene Versuche am eigenen Konto oder am letzten handlungsfähigen Administrator sind Sicherheitsereignisse (data-model: `ACCESS_DENIED`).
- [x] CHK007 Ist eindeutig, warum Widerrufen keine erneute Anmeldung verlangt, obwohl es die bisherigen Faktoren wieder gültig macht und damit Zugang schafft? [Consistency, Spec §FR-001, §FR-010, 002 Klärung „Zugang schaffende Funktionen“]
  - Nachweis: FR-001: auch Widerrufen verlangt erneute Anmeldung, mit Begründung; openapi 403 `REAUTHENTICATION_REQUIRED`, ui.md angepasst.

## Rücksetzcode und Neueinrichtung

- [x] CHK008 Ist festgelegt, ob ein beim abgewiesenen Anmeldeversuch (FR-007, FR-011) eingegebener Ersatzcode verbraucht bleibt? [Gap, Spec §FR-007, §FR-011]
  - Nachweis: FR-007: ein dabei verwendeter Ersatzcode bleibt verbraucht.
- [x] CHK009 Ist eindeutig, dass „beide richtigen Faktoren“ in FR-007 und FR-011 auch Passwort plus Ersatzcode umfasst, nicht nur Passwort plus Passkey? [Clarity, Spec §FR-007]
  - Nachweis: FR-007: „Passwort und Passkey oder Passwort und Ersatzcode“.
- [x] CHK010 Ist festgelegt, dass vorläufig registrierte Passkeys und das vorläufige Passwort vor dem Abschluss für keine Anmeldung gelten? [Completeness, Spec §FR-013, Plan T-K8]
  - Nachweis: FR-013: vor dem Abschluss gelten neues Passwort und neue Passkeys für keine Anmeldung; data-model `passkeys.pendingUntil`.
- [x] CHK011 Ist geregelt, was mit einer laufenden Neueinrichtung geschieht, wenn das Konto währenddessen gesperrt, der Code widerrufen oder durch einen neuen ersetzt wird? [Coverage, Gap, Spec §FR-010, §FR-013]
  - Nachweis: FR-013: Sperre, Widerruf oder Ersetzen beendet die Neueinrichtung spätestens mit der nächsten Anfrage wie ein Fristablauf; vorläufige Angaben werden entfernt.
- [x] CHK012 Ist festgelegt, ob die Wartezeit je Browser für Rücksetzcodes mit der Wartezeit der Kontoanlage geteilt wird oder nur die Obergrenze der Instanz? [Clarity, Spec §FR-012]
  - Nachweis: FR-012: Wartezeit je Browser und Obergrenze der Instanz gemeinsam für alle drei Codearten.
- [x] CHK013 Verlangen die Anforderungen, dass die Antwortzeit beim Einlösen nicht verrät, ob die Benutzerkennung existiert? [Gap, Spec §FR-012, Plan T-K5]
  - Nachweis: FR-012: auch die Antwortzeit darf nicht erkennen lassen, ob die Benutzerkennung existiert.
- [x] CHK014 Ist die Rechnung zu SC-003 nachvollziehbar angegeben (gemeinsame Obergrenze, Zahl gleichzeitig offener Rücksetzcodes, zusätzliche Benutzerkennung), sodass „unter 10⁻⁹“ prüfbar ist? [Measurability, Spec §SC-003]
  - Nachweis: SC-003: 876.000 Versuche je Jahr × 40 gültige Codes / 31¹² ≈ 4,5 · 10⁻¹¹, ohne Berücksichtigung der Benutzerkennung.
- [x] CHK015 Ist geregelt, wie viele Rücksetzcodes instanzweit gleichzeitig offen sein dürfen (für Einladungscodes gilt eine Grenze von 20)? [Gap, Spec §FR-010, §FR-015]
  - Nachweis: FR-010: höchstens 20 offene Rücksetzcodes je Instanz, zusätzlich zur Grenze für Einladungscodes; data-model `invitation_counter/open_resets`.

## Sperre und Sitzungen

- [x] CHK016 Ist die Abweichung zwischen der Beschreibung („Sitzungen enden sofort“) und FR-006 („spätestens mit der nächsten Anfrage“) bewusst entschieden und dokumentiert? [Consistency, Spec §Input, §FR-006]
  - Nachweis: FR-006: „sofort“ ausdrücklich als „spätestens mit der nächsten Anfrage“ ausgelegt, mit Verhalten bereits geöffneter Seiten.
- [x] CHK017 Ist festgelegt, dass bekannte Geräte nach dem Entsperren nicht wiederhergestellt werden und die Person sich mit voller Prüfung anmelden muss? [Clarity, Spec §FR-006, §FR-009]
  - Nachweis: FR-006: bekannte Geräte werden beim Entsperren nicht wiederhergestellt.
- [x] CHK018 Ist definiert, was „ausdrückliche Bestätigung“ beim Sperren des letzten Administrators über das Wartungswerkzeug konkret bedeutet? [Clarity, Spec §FR-014]
  - Nachweis: FR-014: ohne eigens vorgesehene zusätzliche Angabe beim Aufruf bricht der Befehl mit Grund ab.
- [x] CHK019 Sind die Anforderungen an die Authentisierung und Berechtigung des Betreibers für die neuen Wartungsbefehle festgelegt oder ausdrücklich auf 001 verwiesen? [Dependency, Spec §FR-014]
  - Nachweis: FR-014: Wartungswerkzeug mit eigenen Datenbank-Zugangsdaten, Verweis auf Mandatsverwaltung FR-046 und FR-055.

## Benachrichtigung der betroffenen Person

- [x] CHK020 Ist festgelegt, wie die Person erfährt, dass ihr Zugang ohne ihr Wissen zurückgesetzt und neu eingerichtet wurde (ASVS V6: Benachrichtigung nach Änderung von Faktoren), wenn die Anwendung keine Nachrichten versendet? [Gap, Spec §Assumptions, asvs-level2.md]
  - Nachweis: FR-020: Kontoseite zeigt letzte Neueinrichtung und letzten Sperrzeitraum; neutrale Fehlermeldung empfiehlt bei wiederholtem Scheitern den Administrator. Annahme zu Nachrichten verweist darauf.
- [x] CHK021 Ist festgelegt, ob nach Abschluss eines Zurücksetzens ein Hinweis (wie nach dem Entsperren) bei der nächsten Anmeldung erscheint? [Gap, Spec §FR-009, §FR-013]
  - Nachweis: FR-020 letzter Satz: nach selbst abgeschlossenem Zurücksetzen kein weiterer Hinweis, mit Begründung.
- [x] CHK022 Sind die Texte für gesperrte und zurückgesetzte Konten so festgelegt, dass sie weder den Vermerk noch den handelnden Administrator preisgeben? [Completeness, Spec §FR-007, §FR-011]
  - Nachweis: FR-007 und FR-009: weder Vermerk noch handelnder Administrator; FR-011 nennt nur den Zustand; ui.md-Texte entsprechend.

## Protokollierung

- [x] CHK023 Ist für jedes Ereignis aus FR-016 festgelegt, ob es zu einem Konto gehört (2 Jahre) oder nicht zugeordnet ist (1 Monat)? [Clarity, Spec §FR-016, §FR-017]
  - Nachweis: FR-017: Ereignisse mit bekanntem Konto 2 Jahre, nicht zugeordnete Eingaben und Wartezeiten 1 Monat samt Quelladresse.
- [x] CHK024 Ist festgelegt, welches Ereignis beim Ersetzen eines offenen Rücksetzcodes durch einen neuen entsteht? [Gap, Spec §FR-010, §FR-016, §SC-006]
  - Nachweis: FR-016: Erzeugen „mit Verweis auf einen dabei ersetzten Code“; data-model `RESET_CODE_CREATED` mit ID des ersetzten Codes.
- [x] CHK025 Ist die Pflicht „ohne Ereignis kein Vorgang“ auch für den Ablauf eines Rücksetzcodes und für die Abweisung an gesperrten Konten eindeutig geregelt? [Clarity, Spec §FR-016]
  - Nachweis: FR-016: Zustandsänderungen einschließlich Ablauf unterbleiben ohne Ereignis, Ablauf wird nachgeholt; Abweisungen bleiben bestehen, Ausfall im technischen Log.
- [x] CHK026 Hängt die Erkennung von T-K2 an der Protokollierung von Lesezugriffen (001-FR-045), und ist diese Abhängigkeit in der Spec genannt? [Dependency, Gap, Plan T-K2]
  - Nachweis: FR-019 nennt Mandatsverwaltung FR-045 als Teil der Begrenzung.

## Datenschutz (DSGVO)

- [x] CHK027 Ist festgelegt, wie lange Zeitpunkt und handelnder Administrator einer Sperre nach dem Entsperren gespeichert bleiben, insbesondere der Hinweis, wenn sich die Person nie wieder anmeldet? [Gap, Spec §FR-005, §FR-009]
  - Nachweis: FR-017: am Konto nur letzter Sperrzeitraum und letzte Neueinrichtung; Vermerk und handelnder Administrator werden beim Entsperren gelöscht (auch FR-005).
- [x] CHK028 Ist geklärt, wie das Auskunftsrecht der Person (Art. 15) zum Sperrvermerk zu ihrer Person mit FR-007 („Vermerk nicht anzeigen“) zusammenpasst? [Conflict, Spec §FR-005, §FR-007]
  - Nachweis: FR-005 letzter Satz: Auskunft nach Art. 15 erteilt der Verantwortliche außerhalb der Anwendung.
- [x] CHK029 Sind Datenschutzhinweise nach Art. 13 für die Seite „Zugang zurücksetzen“ gefordert, die wie die Kontoanlage Quelladressen anonymer Versuche verarbeitet? [Gap, Spec §FR-017, 002 FR-025]
  - Nachweis: FR-021: Datenschutzhinweise nach Art. 13 vor der Eingabe, wie Kontofreigabe FR-025, ergänzt um Quelladressen und Löschfrist; Plan-Risiko zum fehlenden Text.
- [x] CHK030 Ist festgelegt, dass der Vermerk keine besonderen Kategorien personenbezogener Daten und keine Angaben aus Mandaten enthalten soll, und wie darauf hingewiesen wird? [Completeness, Spec §FR-005]
  - Nachweis: FR-005: keine Mandatsangaben und keine Daten nach Art. 9 im Vermerk, Hinweis bei der Eingabe; ui.md-Dialogtext.

## Abhängigkeiten und Annahmen

- [x] CHK031 Ist die Annahme, dass Mandatsschlüssel nicht von den Faktoren der Person abhängen, mit ADR 0005 belegt? [Assumption, Spec §Assumptions]
  - Nachweis: Annahme zu Schlüsseln verweist auf ADR 0005 (ein Schlüsselsatz je Organisation, keine Schlüssel je Vertrauensperson).
- [x] CHK032 Benennt die Spec, welche Aussagen in 001 (FR-005 Startpasswort, Annahmen) und 002 (Annahme zum Zurücksetzen) durch dieses Feature ersetzt werden? [Dependency, Spec §Assumptions]
  - Nachweis: Annahme „Ersetzt werden“: Mandatsverwaltung FR-005 und Annahme zur Kontoanlage, Klärung und Annahme der Kontofreigabe zum Startpasswort.

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- Schwerpunkte nach Risiko: CHK001–CHK003 (Kontoübernahme und Missbrauch durch Administratoren), CHK020 (Benachrichtigung), CHK028 (Auskunftsrecht)
