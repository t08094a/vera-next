# ADR 0041: Meldungen an die Geschäftsstelle

**Status**: Vorgeschlagen (Grundlage research R1 bis R12 in `specs/046-geschaeftsstelle-meldungen`). Ergänzt ADR 0007.

## Kontext

Schließt eine Vertrauensperson eine Version ab, erfuhr die Geschäftsstelle davon nur auf Papier. Kündigungen, ihre Rücknahme und
gelöschte Mandate blieben ihr verborgen. VERA kann keine E-Mails senden. Bisher sah nur die zuständige Vertrauensperson
Mandatsinhalte. Jochen hat am 2026-12-29 entschieden: Die Geschäftsstelle sieht den Versicherungsschein und eine Zusammenfassung ohne
Positionen, stellt Rückfragen als Text, und nur der Geschäftsführer erledigt.

## Entscheidung

- **Ereignisse in derselben Transaktion**: `mandate` veröffentlicht `VersionClosed`, `TerminationChanged`, `MandateRemoved` und
  `QueryAnswered`; das neue Modul `office` hört synchron zu. Änderung und Meldung gibt es nur zusammen, und `mandate` kennt `office`
  nicht.
- **Eine Meldung speichert keine Mandatsinhalte**, nur Verweis, Art, Zeitpunkt und Bearbeitungsstand. Namen und Summen liest `office`
  beim Anzeigen über die Schnittstelle `ReportedMandates` mit festen Feldern. Kürzung und Löschung nach 004 wirken damit von selbst.
- **Der Server trennt die Seite „Versicherungsschein“ ab** (wie ADR 0033). Der Inhalt mit den Positionen verlässt ihn nicht.
- **Unterschriebene Versicherungsscheine** (ADR 0039) zeigt die Meldung ihrer Version, wie sie abgelegt sind, über `SignedCertificates`.
  `office` prüft vorher Rolle, Grenze und Zugehörigkeit zur Version und protokolliert.
- **Zwei Rollen** `OFFICE_MANAGER` („Geschäftsführer“) und `OFFICE_CLERK` („Schreibkraft“), mit jeder anderen verbindbar, auch mit
  „Administrator“. Niemand gibt sie sich selbst; ein Administrator bekommt sie nur von einem anderen.
- **Gemeinsamer Stand** neu, gesehen, erledigt. „Gesehen“ setzt nur der Geschäftsführer. Eine Antwort macht die Meldung wieder neu; so
  geht keine ungelesen unter.
- **Rückfragen sind Mandatsinhalt**: Sie liegen im Modul `mandate`, verschlüsselt mit dem Schlüssel des Mandats, und enden mit ihm oder
  mit ihrer Meldung.

## Verworfen

- Meldung erst nach dem Commit: Sie könnte verloren gehen, ohne dass es jemand merkt.
- Meldungen aus den Versionen ableiten: Kündigung und Löschung fehlen, der Bearbeitungsstand braucht trotzdem eine Sammlung.
- Namen und Summen in der Meldung: zweiter Ort für Mandatsinhalte, der verschlüsselt, gekürzt und gelöscht werden müsste.
- Zugriff der Geschäftsstelle auf das Mandat selbst: öffnet Positionen, Fotos, Bemerkungen und Schreiben.
- Rückfrage als Feld im Mandat: Jede würde offene Formulare der Vertrauensperson abweisen.

## Folgen

- Erstmals lesen Konten Versicherungsscheine aller Vertrauenspersonen (R-36). Jeder Lesezugriff steht im Protokoll.
- Jede Zeile der Liste entschlüsselt den Schnappschuss ihrer Version. Bei 50 Zeilen je Seite bleibt das unter zwei Sekunden
  (`OfficeNoticesLoadIT`).
- Scheitert das Speichern der Meldung, scheitert auch der Abschluss der Version. Das ist gewollt.
- Neue Rechte der Datenbankrollen: `office_notices` und `mandate_queries` (docs/operations/atlas-rolle-veraapp.md).
- Weitere Anlässe meldet, wer in `mandate` ein Ereignis veröffentlicht und in `office` eine Art ergänzt.
