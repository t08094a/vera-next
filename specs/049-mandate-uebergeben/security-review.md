# Sicherheitsprüfung 049: Mandate an eine andere Vertrauensperson übergeben

**Stand**: 2026-12-30, nach der Umsetzung (tasks.md T029). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-H1 bis T-H14),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-H1 | Jemand gibt fremde Mandate weg oder holt sie sich | Angebot nur für eigene Mandate, Annahme nur durch die genannte Person; Prüfung im Dienst und im Filter der Änderung; fremd, unbekannt und falsch geformt gleich beantwortet | `TransferIT.foreignMandates`, `.wrongPerson`, `.sameForm`, `AuthorizationMatrixIT` | erfüllt |
| T-H2 | Übernommene Sitzung gibt alle Mandate weg | erneute Anmeldung mit beiden Faktoren, 50 Änderungen je Tag, Zurückziehen bis zur Annahme, Meldung an die Geschäftsstelle | `TransferIT.needsRenewedLogin`, `UsageLimiterIT` | gemindert |
| T-H3 | Falsche Person ausgewählt, sie liest Mitgliedsdaten | Annahme nötig, davor nur Nummern; Name und Telefon in der Auswahl | `TransferIT.offers`, `TransferAccessIT.offerOpensNothing` | erfüllt |
| T-H4 | Bisherige Person liest oder ändert nach der Annahme weiter | alle Zugriffe filtern nach `ownerId`; offene Formulare scheitern beim Speichern; Entwürfe gelöscht | `TransferAccessIT.readingMoves`, `.changingMoves` | erfüllt, eine Restlücke bei Entwürfen (unten) |
| T-H5 | Halb übergegangene Mandate, zwei oder keine Zuständigen | eine Transaktion, bedingte Änderung, Wiederholung bei Konflikt | `TransferIT.decidedOnce`, `.allOrNothing` | erfüllt |
| T-H6 | Mandat in zwei Angeboten | eindeutiger Teilindex | `TransferIT.onceOnly` | erfüllt |
| T-H7 | Geschäftsführer oder Administrator nimmt einer aktiven Person Mandate weg | nur bei gesperrtem Konto, geprüft beim Anbieten und bei der Annahme; Drosselung nach Fehlversuchen zählt nicht | `AbsenceTransferIT.lockedOnly`, `.unlockedBefore` | erfüllt |
| T-H8 | Geschäftsführer oder Administrator verschafft sich selbst Mandate | sich selbst wählen geht nicht; die neue Person nimmt mit eigenem Konto an; Protokoll, Meldung | `AbsenceTransferIT.validates` | gemindert, Restrisiko R-39 |
| T-H9 | Administrator liest Namen von Mitgliedern | für ihn wird nichts entschlüsselt | `AbsenceTransferIT.handsOver` | erfüllt |
| T-H10 | Übergabe ohne Nachweis | Eintrag je Mandat, Meldung und Ereignis in derselben Transaktion; Lesen erst nach dem Ereignis, sonst 503 | `TransferIT.accepts`, `.allOrNothing`, `.recordedFirst` | erfüllt |
| T-H11 | Auswahl verrät Konten oder ihren Zustand | nur wählbare Personen mit Name und Telefon; jede nicht wählbare gleich abgewiesen | `TransferIT.candidates`, `.validates` | erfüllt |
| T-H12 | Mandatsinhalte in Übergabe, Logs, Adressen oder Browser-Speicher | nur Kennung und Nummer gespeichert; Vorwahl im Zustand der Navigation; `toString` ohne Inhalt | `MarkerValueLeakIT.transferMarkersNowhere`, `us69` | erfüllt |
| T-H13 | Überlastung mit großen Angeboten | höchstens 1.000 Mandate, 64 KB je Anfrage, Grenzen je Tag und je 10 Minuten | `TransferIT.limited`, `TransferLoadIT` | erfüllt |
| T-H14 | Rücksicherung stellt eine alte Zuständigkeit her | gilt wie für jede andere Änderung: Während des Abgleichs sperrt `RestoreFilter` auch die Übergaben; die Rücksicherung holt den Stand der Sicherung zurück | `RestoreIT` | erfüllt |

## Weitere Punkte

- **Restrisiko R-39** steht in docs/risk-acceptance.md; Jochen hat es am 2026-12-30 akzeptiert.
- **R-26 und R-28** (Dateien anderer Personen öffnen): Mit der Übergabe öffnet die neue Vertrauensperson Schreiben, Fotos und unterschriebene
  Dokumente, die eine andere hochgeladen hat. Prüfung beim Ablegen, Auslieferung als Anhang und Vorschau als bloßes Bild gelten unverändert. Der
  Kreis wächst um eine Person je Übergabe, und diese liest nur ihre eigenen Mandate. Jochen hat beide am 2026-12-30 erneut akzeptiert.
- **Restlücke bei Entwürfen** (research R5): Speichert die bisherige Person genau während der Annahme einen Entwurf, kann er bei ihr stehen
  bleiben. Er enthält nur, was sie selbst eingegeben hat, lässt sich nicht mehr übernehmen und endet mit Kürzung oder Löschung des Mandats.
- **Vor der Annahme** gibt der Server der neuen Person nur Absender, Grund, Zeitpunkt und Mandatsnummern. Die Adresse eines angebotenen Mandats
  antwortet wie die eines unbekannten.
- **Geschäftsführer mit der Rolle „Administrator“** sehen Namen, weil die Rolle „Geschäftsführer“ sie ihnen gibt. Diese Rolle gibt sich niemand
  selbst (046 FR-004).
- **Bemerkungen**: Die neue Vertrauensperson liest auch frühere interne Bemerkungen. Das Formular sagt
  der bisherigen Person das vor dem Angebot.
- **Neue Rechte in der Datenbank**: `veraApp` auf `mandate_transfers`, ohne Entfernen (`DatabaseRoleIT`).
- **Keine neuen Abhängigkeiten, Umgebungsvariablen oder ausgehenden Verbindungen.**
