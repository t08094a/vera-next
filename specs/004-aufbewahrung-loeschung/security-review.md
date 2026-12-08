# Sicherheitsprüfung 004 – Aufbewahrung und Löschung

**Stand**: 2026-12-08 · **Anlass**: Constitution I, neue Datenbankrolle `veraRetention`, neue
Prozessart mit Entfernrechten (`RetentionApplication`), geänderte Zugriffsregeln für
`/api/mandates/**` (Einschränkung, Sperre während einer Wiederherstellung) · **Grundlage**:
[plan.md §Threat Model](plan.md), [checklists/security.md](checklists/security.md),
[asvs-level2.md](asvs-level2.md) · **Durchgeführt**: vom Assistenten bei der Umsetzung (tasks.md
T073); Bestätigung durch einen menschlichen Prüfer steht aus.

## Vorgehen

Für jede Bedrohung aus dem Threat Model wurde der Code der Maßnahme gelesen. Beim nachweisenden
Test wurde geprüft, ob er die Maßnahme tatsächlich erzwingt, nicht nur, ob er grün ist. Die 40
Punkte der Checkliste (alle vom Prüfer als erfüllt markiert) wurden gegen die Umsetzung
gehalten. Fehlende Nachweise wurden als Test ergänzt und zuerst ausgeführt. Bewertet wurde erst
danach.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|-----------|-----------------------------|----------|-----------|
| T-L1 | Programmfehler oder übernommene Webanwendung entfernt Mandate oder Protokolle | `app-role.js` ohne `remove` auf `mandates`, `change_log`, `security_events`, `deletion_records`; Entfernen nur in `RetentionApplication` mit `veraRetention`, dessen Verbindung Vorrang vor der Umgebung hat; `internal.run` nur mit `vera.retention.process=true` geladen | `DatabaseRoleIT` (004-Fälle für Anwendung und Löschlauf), `RetentionProcessIT`, `RetentionApplicationStartIT` (neu), `StartupSafetyTest` | erfüllt nach Behebung (siehe unten) |
| T-L2 | Löschung trotz Löschsperre, auch bei gleichzeitigem Setzen | `RetentionRun.executeOne` erhöht den Wächter und prüft `HoldGuard.held` in derselben Transaktion; `DeletionHolds.set` erhöht den Wächter ebenfalls; Konflikt → Wiederholung | `HoldRaceIT`, `HoldGuardIT`, `RetentionRunIT` (Sperre für Nummer und Instanz) | erfüllt |
| T-L3 | Übernommenes Administratorkonto hebt Sperren auf und löst Massenlöschung aus | erneute Anmeldung; `liftEffectiveAt` = Antrag + 7 Tage; Rücknahme durch jeden Administrator; Hinweis „Aufhebung angesetzt“ und Hinweispunkt; Ereignisse | `HoldLiftIT`, `HoldLiftRunIT`, Frontend `RetentionPage.test.tsx` | erfüllt |
| T-L4 | Übernommene Webanwendung fälscht den Zeitpunkt der Aufhebung | der Lauf zählt die 7 Tage ab seiner eigenen ersten Beobachtung in `retention_observations` (kein Zugriff für `veraApp`); ein neuer Antrag beginnt von vorn | `HoldLiftRunIT.forgedEffectiveDateIgnored`, `DatabaseRoleIT` | erfüllt |
| T-L5 | Fehler in Fristberechnung, Altbestand oder Uhr löscht viele Mandate auf einmal | Freigabe beim ersten Lauf und über 100 Mandaten, nur genau die freigegebenen IDs; Fristen in Europe/Berlin aus den Daten berechnet | `RetentionRunIT` (erster Lauf, über 100, Grenztage), `DueDatesTest`, `MandateRetentionFindDueIT`, `RetentionAdministrationIT.approval` | erfüllt |
| T-L6 | Administrator erkundet den Bestand über Löschsperren oder Freigabe | `DeletionHolds` liest keine Mandate; jede gültige Nummer gleiche Antwort; Freigabe ohne Mandats-IDs | `DeletionHoldIT.sameAnswerForUnknownNumber`, `ModuleStructureTest.retentionWebPartKnowsNoMandates`, `RetentionAdministrationIT.approval` | erfüllt; Antwortzeit nur strukturell geprüft (kein Lesezugriff), nicht gemessen |
| T-L7 | Löschung unvollständig | eine Transaktion je Mandat mit Protokoll, Nachweis und Wächter; bedingt auf `version` | `EraseIT.failureRollsBack` (Fehlerinjektion), `EraseIT`, `ReduceIT` | erfüllt |
| T-L8 | Wiederhergestellte Sicherung gibt fällige Daten aus | `restored` setzt den Zustand vor dem Start; `RestoreFilter` beantwortet `/api/mandates/**` mit 503, bis der Lauf nachgeholt hat; Sicherungen höchstens 35 Tage | `RestoreIT` (einschließlich Pfadvarianten, neu), `RestoreRunIT`; backup-restore.md | erfüllt nach Behebung (siehe unten); Aufbewahrungsdauer der Sicherungen organisatorisch (P-19/P-20) |
| T-L9 | Löschlauf fällt unbemerkt aus | `RunMonitor` stündlich in der Webanwendung, nach 36 Stunden Ereignis und ERROR-Log, höchstens einmal je Tag | `RetentionAdministrationIT.missedRun` | erfüllt; Weiterleitung an das Protokollsystem organisatorisch (001 FR-061) |
| T-L10 | Vermerk oder Inhalt in Ereignissen, Logs, Status oder Nachweisen | Ereignisdetails nur Konstanten und Zahlen; `HoldInput.toString` ohne Vermerk; Status und Laufbericht nur Zahlen | `HoldNoteLeakIT` (neu), `RetentionMarkerLeakIT` (neu), `DeletionHoldIT.listAndEvent`, `RetentionRunIT` (Laufprotokoll und Übersicht) | erfüllt |
| T-L11 | Vertrauensperson oder Betreiber setzt Sperren oder gibt frei | `/api/admin/**` nur `ADMINISTRATOR` mit beiden Faktoren; das Wartungswerkzeug und `RetentionApplication` haben keinen Befehl dafür | `AuthorizationMatrixIT` (6 Operationen), `RetentionAdministrationIT.trustedPersonDenied`, `MaintenanceCommandTest.noRetentionCommands`, `RetentionApplicationTest` | erfüllt |
| T-L12 | CSRF auf Sperre, Freigabe oder Bestätigung | Token und `SameSite=Strict` wie 001 | `RetentionCsrfIT` (alle fünf ändernden Operationen, als Administrator) | erfüllt |
| T-L13 | Neues Mandatsfeld ohne Klasse bleibt nach X+4 erhalten | `RetentionFields` mit Vollständigkeitsprüfung gegen `MandateContent.values()` und die Dokumentfelder | `RetentionFieldsTest` | erfüllt |

## Bei der Prüfung gefundene Lücken (behoben)

1. **Sperre der Mandatsendpunkte ließ sich mit kodiertem Pfad umgehen.** `RestoreFilter`
   verglich den rohen Pfad (`getRequestURI`), Spring MVC ordnet die Anfrage aber dem dekodierten
   Pfad zu. `/api/%6Dandates` passierte den Filter und lieferte während einer Wiederherstellung
   die Mandatsliste (200). Der Filter vergleicht jetzt den Pfad, nach dem auch der Dispatcher
   zuordnet (`UrlPathHelper`, dekodiert und ohne Pfadparameter). `RestoreIT` prüft
   `/api/%6Dandates`, `/api/mandates/`, `/api/mandates;x=1` und `/api/./mandates`; der Test schlug
   vor der Änderung fehl.
2. **Löschprozess verband sich mit der Rolle der Webanwendung** (gefunden mit den E2E-Tests,
   T074). `RetentionApplication` übergab die Verbindung als Standardwert mit dem niedrigsten
   Vorrang. Im Container setzt das Profil `local` `spring.mongodb.uri` auf `vera_app`; dieser
   Wert gewann, und der Prozess scheiterte an fehlenden Rechten. Im Produktivbetrieb hätte eine
   gesetzte `SPRING_MONGODB_URI` dasselbe bewirkt, also den Löschlauf als `veraApp` (T-L1). Die
   Werte des Prozesses haben jetzt Vorrang vor allen anderen Quellen;
   `RetentionApplicationStartIT` setzt eine fremde Verbindung und schlug vor der Änderung fehl.
3. **Passwort der Datenbank in Fehlermeldungen der E2E-Hilfen.** `retention.mjs` und
   `maintenance.ts` gaben die Verbindung samt Passwort im Aufruf an `docker compose exec`
   weiter; bei einem Fehler stand es im Log (auch in der CI). Sie reichen den Wert jetzt über
   die Umgebung weiter. Betroffen waren nur erzeugte lokale Testpasswörter.
4. **Ersteinrichtung direkt nach dem Start einer Instanz** (002, gefunden mit `e2e:setup`).
   `setup-code` scheiterte an einem vorübergehenden Schreibkonflikt mit dem Anlegen von
   Sammlungen und Indizes durch die gleichzeitig startende Webanwendung. `replaceSetupCode`
   wiederholt jetzt vorübergehende Konflikte, auch beim Commit (`SetupCodeRetryTest`).
5. **Markerwerttest deckte den Löschlauf nicht ab.** Ergänzt um `HoldNoteLeakIT`
   (Webanwendung: Vermerk in Ereignissen, Log, Fehlerantworten, Headern) und
   `RetentionMarkerLeakIT` (Löschprozess: Inhalte und Vermerk in Ereignissen, Log, Ausgabe von
   `run` und `status`, Laufberichten, Nachweisen, Beobachtungen, Freigaben, Zustand). Beide
   liegen im Kontext ihres Prozesses statt in `MarkerValueLeakIT`.

## Befunde des Code-Reviews (2026-12-08, behoben)

| # | Befund | Behebung | Nachweis |
|---|--------|----------|----------|
| C1 | Eine Freigabe enthielt nur Mandats-IDs. War ein Mandat beim Lauf inzwischen für eine weitere Regel fällig (z. B. `ERASE` statt der freigegebenen `REDUCE`), wurde es vollständig gelöscht (T-L5) | Freigabe speichert Paare aus Regel und Mandat (`items`); ausgeführt wird nur, was noch mit derselben Regel fällig ist; sonst `SUPERSEDED` und neue Freigabe | `RetentionRunIT.approvalCoversShownRuleOnly` |
| C2 | Während einer Wiederherstellung ohne Bestätigung verbrauchte der Lauf eine Freigabe und vermerkte die erste Freigabe als erledigt, ohne zu löschen; danach entfiel die Freigabe des ersten Laufs (FR-005a) | ausgesetzter Lauf lässt Freigaben unberührt und führt Einschränkungen nur ohne Freigabepflicht aus | `RestoreRunIT.suspendedRunKeepsApproval` |
| C3 | Freigabe und Bestätigung scheiterten bei einem Schreibkonflikt am Wächter mit einem laufenden Lauf (500) | gemeinsame `GuardedTransactions` mit Wiederholung für Lauf, Sperren, Aufhebungen, Freigabe, Bestätigung und `restored` | `RetentionConflictIT`, `GuardedTransactionsTest` |
| C4 | `restored` hielt einen laufenden Lauf nicht an (FR-016) | `restored` erhöht den Wächter; jede Löschung liest den Zustand in ihrer Transaktion | `HoldRaceIT.restoreDuringRunStopsDeletions` |
| C5 | Vorübergehende Fehler beim Commit brachen den Lauf ab | wie C3, Wiederholung bei `TransientTransactionError` auch beim Commit | `GuardedTransactionsTest` |
| C6 | Der Hinweispunkt in der Navigation blieb nach einer Aktion stehen | die Seite gibt ihren Stand an die Navigation | `RetentionPage.test.tsx` |
| C7 | Mehrere Instanzen meldeten einen ausgebliebenen Lauf mehrfach am Tag; nach `restored` ohne bisherigen Zustand brach die Überwachung ab | bedingtes Setzen von `lastMissedReportOn`; fehlendes `monitorSince` wird ergänzt | `RetentionAdministrationIT.missedRunReportedOnceByConcurrentChecks`, `monitorAfterRestoredWithoutState` |

Die Nachweise zu C1 bis C4, C6 und C7 schlugen vor der Behebung fehl; `GuardedTransactionsTest` prüft die neu eingeführte Hilfe (C3, C5) direkt.

## Weitere Feststellungen

- **Rolle der Webanwendung auf `retention_state`.** `veraApp` darf `retention_state` ändern
  (Wächter, Bestätigung, Überwachung). Eine übernommene Webanwendung könnte daher den Zustand
  einer Wiederherstellung entfernen und die Mandatsendpunkte vorzeitig öffnen. Das schwächt
  T-L8 nur gegenüber einem Angreifer, der die Webanwendung bereits kontrolliert und damit
  ohnehin Schlüssel und Mandate lesen kann. Es entsteht kein neues Risiko, das über R-17
  hinausgeht; R-17 ist um diesen Fall zu ergänzen.
- **Zeitverhalten der Löschsperre.** Weil der Webteil keine Mandate liest (Architekturtest),
  unterscheiden sich die Abläufe für vorhandene und unbekannte Nummern nicht. Gemessen wurde
  das Zeitverhalten nicht.
- **Leistung.** `RetentionPerformanceTest`: 10.000 fällige Mandate mit je 20 Einträgen in
  171 s. Während des Laufs lag das p95 der Liste bei 57 ms und das der Ansicht bei 37 ms
  (2.775 Aufrufe je Art, lokale Testumgebung). SC-005 und 001 SC-004 sind damit eingehalten;
  die Wiederholung auf der Zielplattform gehört zu P-14.
- **Abhängigkeiten.** Keine neuen.

## Offene Punkte (organisatorisch)

| Punkt | Zuständig |
|-------|-----------|
| R-17 entscheiden und um den Fall „Zustand der Wiederherstellung entfernt“ ergänzen (docs/risk-acceptance.md) | Geschäftsführer |
| P-12 Vorabprüfung der Fristen und Feldklassen | Datenschutz oder Kanzlei |
| P-16 Datenschutzhinweise mit der Speicherdauer aus 004 freigeben (Entwurf `drafts/datenschutzhinweise-speicherdauer.entwurf.md`) | Geschäftsführer |
| Aufbewahrung der Sicherungen auf 35 Tage einstellen, Zeitplaner für `run` einrichten, Übung der Wiederherstellung mit Prüfliste (backup-restore.md) | Betrieb |
| Bestätigung dieser Prüfung durch einen menschlichen Prüfer | Verantwortlicher |
