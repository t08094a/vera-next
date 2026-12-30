# Research: Mandate an eine andere Vertrauensperson übergeben

## R1 Was sich am Mandat ändert

**Entscheidung**: Die Annahme setzt `ownerId` des Mandats um, erhöht die Version und setzt `updatedAt`. Sonst ändert sich nichts.

**Begründung**: Jeder Zugriff filtert schon nach `ownerId` (`MandateRepository`), auch der auf Versionen, Fotos, Schreiben, Dokumente und
Rückfragen, die nur über das Mandat erreichbar sind. Mit einem Feld wechseln alle Rechte zugleich. Der Datenschlüssel hängt am Mandat,
nicht an der Person; nichts wird neu verschlüsselt. Wer das Mandat noch offen hat, scheitert beim Speichern am Filter und bekommt die
Antwort für ein unbekanntes Mandat.

**Verworfen**: eigene Tabelle der Zuständigkeiten (zweite Wahrheit neben `ownerId`); Kopie des Mandats für die neue Person (Nummer und
SEPA-Mandatsreferenz wären doppelt, die Historie geteilt).

## R2 Wo eine Übergabe gespeichert ist

**Entscheidung**: Sammlung `mandate_transfers` im Modul `mandate`, Paket `internal.transfer`. Eine Übergabe nennt Personen, Grund, Stand und
je Mandat Kennung und Nummer, keine Namen und Inhalte (FR-022).

**Begründung**: `mandate` besitzt die Zuständigkeit. Ein eigenes Modul bräuchte eine Schnittstelle, mit der es Zuständigkeiten umsetzen kann;
das wäre ein gefährlicher Zugang für jedes andere Modul.

## R3 Höchstens ein offenes Angebot je Mandat (FR-005)

**Entscheidung**: Eindeutiger Teilindex auf `mandates.id`, nur für `status` = `OPEN`. Verletzt ein Angebot ihn, antwortet der Server mit 409
`ALREADY_OFFERED`.

**Begründung**: Der Index gilt auch bei gleichzeitigen Anfragen. MongoDB prüft ihn zwischen Dokumenten; doppelte Kennungen innerhalb einer
Anfrage weist die Eingabeprüfung ab.

## R4 Annahme

**Entscheidung**: Eine Transaktion mit `TransactionRetries`: Übergabe laden, Mandate laden und einteilen, Zuständigkeit mit einem
`updateMulti` umsetzen, Entwürfe löschen, je Mandat ein Eintrag im Änderungsprotokoll, Übergabe bedingt schließen, Ereignis und
Sicherheitsereignis. Der Filter des `updateMulti` wiederholt Person, Status und, bei eigenen Angeboten, „keine offene Version“.

**Begründung**: Alles oder nichts (FR-009, SC-004). Ändert jemand gleichzeitig ein Mandat, bricht MongoDB eine der beiden Transaktionen ab;
die Wiederholung teilt neu ein. Annehmen und Zurückziehen schreiben dasselbe Dokument, es gewinnt genau eines (FR-011).

**Mandate, die nicht übergehen**: `OPEN_VERSION`, `DRAFT` (nur bei eigenen Angeboten) und `NOT_AVAILABLE` (gelöscht, eingeschränkt oder nicht
mehr bei der bisherigen Person). Sie bleiben unverändert und stehen mit Nummer und Grund an der Übergabe.

**Kein Ablauf offener Angebote**: Ein Angebot gibt keinen Zugriff. Ein Ablauf bräuchte eine Frist in den Einstellungen und einen Lauf, ohne
etwas zu schützen.

## R5 Entwürfe (FR-004, FR-017)

**Entscheidung**: `DraftStore` nennt zu Mandaten, welche einen Entwurf haben. Beim Übergang löscht `removeAllOf` in derselben Transaktion.

**Restlücke**: Speichert die bisherige Person genau während der Annahme einen Entwurf, kann er übrig bleiben, weil das Speichern eines
Entwurfs das Mandat nicht schreibt. Er enthält nur, was sie selbst eingetippt hat, und lässt sich nicht mehr in das Mandat übernehmen.
Die nächste Kürzung oder Löschung des Mandats entfernt ihn. Dafür jeden Entwurf in eine Transaktion mit dem Mandat zu legen, würde
offene Formulare anderer Fenster stören.

## R6 Ausfall einer Vertrauensperson (FR-013 bis FR-016)

**Entscheidung**: Eigener Pfad `/api/absence-transfers` mit den Rollen „Geschäftsführer“ oder „Administrator“ und beiden Faktoren. Der Dienst
prüft Rolle und Sperre erneut, die Sperre ein zweites Mal bei der Annahme. Nur ein Konto mit Rolle „Geschäftsführer“ bekommt Namen; für den
Administrator entschlüsselt der Server nichts.

**Begründung**: Jochens Antwort vom 2026-12-29. Eine Schnittstelle für beide Rollen hält die Regeln an einer Stelle. „Gesperrt“ ist das Feld
`lock` des Kontos, das nur ein Administrator oder der Betrieb setzt; die Drosselung nach Fehlversuchen ist davon getrennt. Niemand kann also
durch falsche Anmeldungen eine Übergabe ermöglichen.

**Verworfen**: Pfade unter `/api/office` und `/api/admin` mit doppelten Operationen; Übergabe ohne Annahme durch die neue Person.

**Folge**: Ein Administrator kann allein ein Konto sperren und dessen Mandate anbieten. Lesen kann er sie dadurch nicht, aber er bestimmt, wer
sie bekommt. Siehe R-39 im Plan.

## R7 Empfänger

**Entscheidung**: `AccountDirectory` liefert zusätzlich die Konten mit Rolle „Vertrauensperson“, Status `ACTIVE` und ohne Sperre sowie die
gesperrten Konten. Name und Telefon kommen aus `TrustedPersonContact`; ohne vollständige Angaben fehlt die Person in der Auswahl.

**Begründung**: Beide Angaben stehen auf jedem Versicherungsschein. Benutzerkennungen bleiben verborgen (FR-002). Konten werden mit ihrer
zufälligen Kennung angesprochen.

## R8 Änderungsprotokoll (FR-018)

**Entscheidung**: `ChangeAction.TRANSFERRED` mit den Feldern `ownerId` (alt, neu), `transferReason` und `transferredBy`; handelnde Person ist die
annehmende. Im Export heißt die Aktion `UEBERGEBEN`.

**Begründung**: `ownerId` steht schon im Eintrag `CREATED`. Alle drei Felder sind in `RetentionFields` technisch: Sie enthalten Kennungen und
eine Konstante und bleiben so lange wie das Mandat.

## R9 Meldung an die Geschäftsstelle (FR-019)

**Entscheidung**: Ereignis `MandatesTransferred` in der Transaktion der Annahme. `office` legt daraus eine Meldung der Art `TRANSFERRED` an. Statt
eines Mandats trägt sie Personen, Grund und die Mandate mit Kennung und Nummer. Rückfrage und Versicherungsschein weist der Server ab.

**Begründung**: Bis zu 1.000 Meldungen für eine Nachfolge würden die übrigen verdecken. Die Nummer ist kein Inhalt; auch die Meldung „Mandat
gelöscht“ nennt sie.

## R10 Protokoll und Grenzen (FR-020, FR-021)

**Entscheidung**: `MANDATE_TRANSFERS_READ` vor jeder Ausgabe von Nummern oder Namen, `MANDATE_TRANSFER_CHANGED` mit `action` in der Transaktion.
`UsageKind.TRANSFER_CHANGE` 50 je Kalendertag, `TRANSFER_READ` 300 je 10 Minuten, beides feste Schutzgrenzen. Die Zahl wartender Angebote
nennt kein Mandat und wird nur gezählt.

## R11 Erneute Anmeldung (FR-006)

**Entscheidung**: Anbieten verlangt `RecentReauthentication.bothFactorsWithin5Minutes`, für Vertrauensperson, Geschäftsführer und Administrator.
Annehmen, Ablehnen und Zurückziehen nicht: Sie nehmen niemandem außer der handelnden Person Zugriff.

**Begründung**: Eine übernommene Sitzung könnte sonst alle Mandate weggeben. Das Annehmen bringt fremde Daten nur dem, dem sie angeboten sind.

## R12 Leistung (SC-005)

**Entscheidung**: Zuständigkeit in einem Befehl, Protokolleinträge einzeln in derselben Transaktion. Entschlüsselt wird beim Übergang nichts.
Der Integrationstest nimmt 1.000 Mandate an und misst.

## R13 Risiken R-26 und R-28

Beide sagen, dass VERA hochgeladene Fotos, Schreiben und unterschriebene Dokumente nicht auf Schadsoftware prüft, und wurden mit der Auflage
akzeptiert, sie neu zu bewerten, bevor weitere Personen Dateien öffnen. Mit der Übergabe öffnet die neue Vertrauensperson Dateien, die eine
andere hochgeladen hat. **Bewertung**: Eintritt bleibt „gering“. Hochladen kann nur ein freigeschaltetes Konto mit beiden Faktoren; Größe,
Format und Inhalt werden geprüft, Bilder neu kodiert, PDF mit aktiven Inhalten abgewiesen, Dateien nur als Anhang oder in der abgeschotteten
Vorschau gezeigt. Neu ist nur der Kreis der Öffnenden, um eine Person je Übergabe. Jochen hat beide am 2026-12-30 erneut akzeptiert.
