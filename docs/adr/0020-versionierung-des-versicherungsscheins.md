# ADR 0020: Versionen des Versicherungsscheins als unveränderliche Schnappschüsse

**Status**: Angenommen (2026-12-22, mit der Umsetzung von Feature 020-versionierung-versicherungsschein;
Grundlage research R1 bis R13, Issues #54, #55, #56).

## Kontext

Jede Änderung am Versicherungsschein soll nachvollziehbar sein: in welcher Version eine Position,
Gruppe, ein Raum oder Gebäude hinzukam, geändert oder entfernt wurde, mit Datum, netto gegen den
Stand zu Beginn der Version. Abgeschlossene Versionen dürfen sich nie mehr ändern; Beitrag und
Export dürfen nur abgeschlossene, am Stichtag geltende Versionen sehen. Stammdaten bleiben
jederzeit änderbar und werden beim Abschluss mit der Version festgehalten (Jochen 2026-12-18,
2026-12-21).

## Entscheidung

- **Arbeitsstand im Mandat, Schnappschüsse daneben**: Der verschlüsselte Mandatsinhalt bleibt der
  Arbeitsstand, bei offener Version der Entwurf. `openVersion` am Mandatsdokument kennzeichnet die
  offene Version. Jeder Abschluss speichert den ganzen Inhalt (Versicherungsschein und Stammdaten)
  und die Zusammenfassung verschlüsselt in `mandate_versions`, gebunden an Mandat und Nummer
  (zugeordnete Daten der AEAD-Verschlüsselung).
- **Unveränderlichkeit in der Datenbank**: Die Rolle der Anwendung darf `mandate_versions` nur
  einfügen, lesen und mit dem Mandat löschen (Fehlanlage, Widerspruch), nie ändern. Ändern dürfen
  nur der Löschprozess (Kürzung nach 004) und die Schlüsselpflege (Wartungsrolle).
- **Eine Rechenstelle**: `VersionChanges.between(base, draft)` vergleicht netto gegen den letzten
  Schnappschuss. Vorschau, gespeicherte Zusammenfassung, Historie und das Zurücksetzen nutzen sie.
- **Sperre an einer Stelle**: `MandateService.changeContent` verlangt eine offene Version; das
  Mandatsformular weist geänderte Felder des Versicherungsscheins ohne offene Version am Feld ab.
- **Wirksamer Stand**: `MandateVersions.effective(…, stichtag)` setzt den Versicherungsschein der
  Version mit dem höchsten „gültig ab“ ≤ Stichtag mit den aktuellen Stammdaten zusammen.
  Beitragseinzug und Export lesen nur ihn.
- **Grenze in den Einstellungen**: Wie weit „gültig ab“ in der Zukunft liegen darf, pflegt der
  Administrator auf der Seite „Prüfgrenzen“ (Voreinstellung 12 Monate).

## Folgen

- Das Änderungsprotokoll hält weiter jede Speicherung fest; dazu kommen `VERSION_OPENED`,
  `VERSION_CLOSED`, `VERSION_DISCARDED`, `VERSION_ITEM_RESET`.
- Mandate ohne abgeschlossene Version 1 zählen nicht für Beitrag und Export an die Finanzbehörde;
  der Vollexport enthält sie mit `entwurf: true`.
- Eine Aufhebung (#94) wird als eigener Eintrag gespeichert, nicht als Änderung einer Version.
- Fotos sind kein Teil des Versicherungsscheins: Eine wiederhergestellte Position verliert ein
  Foto, das mit ihrer Entfernung gelöscht wurde.
- Bestandsmandate ohne Version erhalten beim Start der Webanwendung eine abgeschlossene Version 1.
