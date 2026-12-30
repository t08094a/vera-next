# Sicherheitsprüfung 048: „Sonstige“ Positionen vorschlagen und auswerten

**Stand**: 2026-12-29, nach der Umsetzung (tasks.md T026). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-S1 bis T-S13),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| #     | Bedrohung                                                   | Umsetzung                                                                                   | Nachweis                                                                                             | Ergebnis                   |
| ----- | ----------------------------------------------------------- | ------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------- | -------------------------- |
| T-S1  | Konto ohne Recht liest oder entscheidet                     | Filterkette für beide Pfade, auch `GET`; `Author` prüft Rolle und Faktoren im Dienst erneut | `AuthorizationMatrixIT`, `PositionProposalsIT.onlyDeciders`, `OtherPositionsIT.onlyDeciders`, `us68` | erfüllt                    |
| T-S2  | Auswertung verrät Mandat, Person oder Bemerkungen           | `FreePositions.Found` hat feste Felder; Kennungen bleiben in `catalog`                      | `OtherPositionsIT.withoutReferences`, `MarkerValueLeakIT.otherPositionMarkersNowhere`                | erfüllt                    |
| T-S3  | Name eines Mitglieds im freien Titel                        | Hinweis am Haken; nur zwei Rollen, protokolliert                                            | `ProposalField.test.tsx`, `OtherPositionsIT.recordsTheRead`                                          | gemindert, Restrisiko R-38 |
| T-S4  | Übernommenes Konto liest die Auswertung ab                  | 60 je 10 Minuten, Ereignis vor der Ausgabe                                                  | `OtherPositionsIT.limitsEvaluations`                                                                 | gemindert, Restrisiko R-38 |
| T-S5  | Zuordnung verändert ein Mandat                              | Sammlung neben dem Mandat, kein Schreibweg in `mandate`                                     | `OtherPositionsIT.mandatesUnchanged`, `us68`                                                         | erfüllt                    |
| T-S6  | Fremde Vorschläge lesen oder zurückziehen                   | Konto im Datenbankfilter, gleiche 404                                                       | `PositionProposalsIT.withdraws`, `.stateIsPrivate`                                                   | erfüllt                    |
| T-S7  | Vorschlag ohne Position oder umgekehrt                      | Ereignis in der Transaktion der Position                                                    | `PositionProposalsIT.togetherOrNotAtAll`                                                             | erfüllt                    |
| T-S8  | Zwei entscheiden gleichzeitig                               | bedingte Änderung auf `OPEN`, eindeutige Indizes, Wiederholung über `TransactionRetries`    | `PositionProposalsIT.simultaneousDecisions`, `.repeatsAfterConflict`                                 | erfüllt                    |
| T-S9  | Vorschläge fluten Katalog oder Liste                        | 50 je Tag und Konto, ein offener je Position, 2.000 Vorlagen                                | `PositionProposalsIT.limitsProposals`, `.acceptanceFollowsTheRules`                                  | erfüllt                    |
| T-S10 | Titel oder Begründung führen Code oder fälschen die Anzeige | React gibt Text als Text aus; Länge, Steuer- und Richtungszeichen geprüft                   | `PositionProposalsIT.reasonRules`, `AuthorizationMatrixIT.hostileInput`                              | erfüllt                    |
| T-S11 | Inhalte in Logs, Adressen, Ereignissen, Browser-Speicher    | Zeilen nur im Rumpf, `toString` ohne Inhalt, `no-store`                                     | `MarkerValueLeakIT.otherPositionMarkersNowhere`, `us68`                                              | erfüllt                    |
| T-S12 | Zuordnungen überleben ihr Mandat                            | nächtlicher Lauf                                                                            | `AssignmentCleanupIT`                                                                                | erfüllt                    |
| T-S13 | Viele verschiedene Titel legen die Auswertung lahm          | Vergleich auf 2.000 Zeilen je Summe begrenzt, 1.000 Zeilen Ausgabe, Mengengrenze            | `TitleGroupsTest.limitsComparisons`, `OtherPositionsLoadIT`                                          | erfüllt                    |

## Weitere Punkte

- **Restrisiko R-38** steht in docs/risk-acceptance.md; von Jochen am 2026-12-30 akzeptiert.
- **Ohne erneute Anmeldung**: Entscheidungen und Zuordnungen verlangen sie wie die Pflege der Vorlagen nicht (R-29). Sie ändern weder Beträge noch
  Mandate, stehen im Verlauf, und Zuordnungen lassen sich aufheben.
- **Kennung des Mandats im Vorschlag**: Sie wird für die Zuordnung gebraucht, nie ausgegeben und endet mit dem Vorschlag (731 Tage).
- **Neue Rechte in der Datenbank**: nur `veraApp` auf `position_template_proposals` und `position_assignments` (`DatabaseRoleIT`).
- **Keine neuen Abhängigkeiten, Umgebungsvariablen oder ausgehenden Verbindungen.**
