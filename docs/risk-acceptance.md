# Risikoakzeptanz

**Verantwortlich**: Geschäftsführer · **Fällig**: vor dem Produktivbetrieb

Ein Risiko gilt erst als akzeptiert, wenn der Geschäftsführer Name und Datum eingetragen hat.
„Entschieden“ hält die inhaltliche Entscheidung fest; die Unterschrift steht dann noch aus.

| Nr. | Risiko | Ausgleichsmaßnahme und Auflagen | Status | Name, Datum |
|-----|--------|---------------------------------|--------|-------------|
| R-01 | Ersatzcodes sind nicht phishing-resistent | 128 Bit, Einmalnutzung, Wartezeiten, Protokoll, Hinweis nach Anmeldung. Auflage: Codes nur bei Ausfall des Passkeys nutzen, zweiten Passkey anlegen | entschieden 2026-11-28: akzeptiert mit Auflage | |
| R-02 | Ein anhaltender Angriff kann die Anmeldung von unbekannten Geräten verhindern, auch die Erstanmeldung innerhalb der Frist | bekannte Geräte bleiben unberührt, Meldung bei gehäuften Fehlversuchen, Begrenzung durch die Plattform. Auflage: Benutzerkennungen nicht aus Namen ableiten | entschieden 2026-11-28: akzeptiert mit Auflage | |
| R-03 | Datenbank-Administratoren können Daten löschen, auch Änderungsprotokoll und Sicherheitsereignisse (nicht entschlüsselt lesen) | Löschrecht der Administratoren ist gewollt; minimale Rechte der Anwendung, tägliche Sicherung. Kein zusätzlicher Schutz der Daten oder Sicherungen vor Administratoren | entschieden 2026-11-28: akzeptiert | |
| R-04 | Wer Laufzeit und Schlüssel verwaltet, kann die Daten aller Vertrauenspersonen der Organisation lesen | Auflage: wenige benannte Personen, Verpflichtung zur Vertraulichkeit, zweiter Faktor am Cloud-Konto, protokollierter Schlüsselzugriff; bei externem Betreiber Vertrag zur Auftragsverarbeitung | entschieden 2026-11-28: akzeptiert mit Auflage | |
| R-05 | Kontodaten und Sicherheitsereignisse sind nur auf Speicherebene verschlüsselt | Speicherverschlüsselung verpflichtend (FR-030) | entschieden 2026-11-28: akzeptiert | |
| R-06 | Bis zum Abschluss der Erstanmeldung genügt das Passwort, um den ersten Passkey zu registrieren | Frist von 7 Tagen (FR-005), Protokollierung. Auflage: Kennung und Startpasswort getrennt übergeben, Konto erst kurz vor Nutzung anlegen, Auffälligkeiten sofort melden | entschieden 2026-11-28: akzeptiert mit Auflage | |
| R-07 | Fortlaufende Mandatsnummern lassen grob auf die Gesamtzahl schließen | Nummer nicht in Links, Zugriff nur für Zuständige | entschieden 2026-11-28: akzeptiert | |
| R-08 | Ohne Passwortprüfdienst ist keine Passwortvergabe möglich | bewusstes sicheres Scheitern; die normale Anmeldung ist nicht betroffen | entschieden 2026-11-28: akzeptiert | |
| R-09 | Synchronisierte Passkeys hängen an der Sicherheit des Anbieterkontos | Auflage: Passwort, Passkey und Ersatzcodes getrennt aufbewahren (nicht im selben Passwortmanager oder Anbieterkonto); Anbieterkonto mit zweitem Faktor schützen. Technisch nicht erzwingbar | entschieden 2026-11-28: akzeptiert mit Auflage | |
| R-10 | Geht der Schlüssel verloren, sind alle Mandate der Organisation unlesbar | Auflage: Kopie des Schlüssels getrennt verwahren, Wiederherstellung einschließlich Schlüssel erproben (FR-041) | entschieden 2026-11-28: aufgenommen mit Auflage | |
| R-11 | Eine missbräuchliche oder versehentliche Löschung als Fehlanlage oder durch Widerspruch lässt sich nicht rückgängig machen; auch die Protokollwerte sind dann unlesbar | ausdrückliche Nachfrage mit Hinweis auf die Folgen (FR-072); nur eigene, nicht gekündigte Mandate, Fristen, einmal setzbare Aushändigung, Tagesgrenze, Protokoll ohne Werte; Sicherungen bis zu ihrem Ablauf | entschieden 2026-11-28: akzeptiert mit Ausgleichsmaßnahme | |
| R-12 | Ein versehentlich erfasster Ausschluss archiviert das Mandat endgültig | ausdrückliche Nachfrage mit Hinweis auf die Folgen (FR-072), Wirksamkeitstag nicht in der Zukunft; Korrektur nur durch Neuanlage mit neuer Nummer | entschieden 2026-11-28: akzeptiert mit Ausgleichsmaßnahme | |

Die Auslegungen in
[asvs-level2.md](../specs/001-mandatsverwaltung/asvs-level2.md), Abschnitt D, wurden am
2026-11-28 inhaltlich bestätigt.
