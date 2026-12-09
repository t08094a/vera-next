# ADR 0012: Organisation der Instanz

**Status**: Angenommen (Feature 006-organisation; Grundlage research R1–R11)

## Kontext

Jede Instanz dient genau einer Organisation (001 FR-009). Bisher gab es dafür keine Angaben in
VERA: Kopfzeile und Anmeldeseite nannten nur das Produkt, Personen ohne Zugang fanden keinen
Ansprechpartner, und die Passwortregel kannte die Wörter der Organisation nur aus einer festen
Datei. Eine Konfiguration durch den Betreiber kam nicht in Frage, weil die Angaben in der
Verantwortung des Vereins liegen (006 FR-017).

## Entscheidung

- **Eigenes Modul `organisation`** mit einem Dokument fester ID `organisation` und Versionsfeld;
  Anlage nur einmal, Änderungen nur mit der gelesenen Version (R1, R3).
- **Abhängigkeitsrichtung**: `identity` veröffentlicht die Ports `InvitationPrerequisite` und
  `ContextWordSource`, `organisation` setzt sie um. So bleibt der Modulgraph azyklisch; ein
  Architekturtest prüft, dass die Beans in der Anwendung aus `organisation` kommen (R2).
- **Umfang der Angaben**: Name, Kurzname und ein öffentlicher Kontakt für Fragen zum Zugang
  (Bezeichnung, E-Mail und/oder Telefon). Weitere Stammdaten (Anschrift, Verantwortlicher der
  Datenschutzhinweise) gehören nicht dazu; die Datenschutzhinweise bleiben statisch.
- **Sperre der Einladungscodes**: ohne Organisation antwortet `POST /api/admin/invitations` mit
  `409 ORGANISATION_MISSING`; Einrichtungscode und Ersteinrichtung bleiben möglich, damit der
  erste Administrator die Organisation anlegen kann (R8).
- **Nachvollziehbarkeit**: alte und neue Werte im eigenen Verlauf `organisation_history` (nur
  anhängen, 731 Tage); das Sicherheitsereignis nennt nur die geänderten Feldgruppen und die ID
  des Verlaufseintrags, weil Sicherheitsereignisse keinen freien Text tragen (R4).
- **Eingabeprüfung**: Positivliste aus Buchstaben, Ziffern, Leerzeichen und wenigen
  Satzzeichen nach NFC; damit sind `<`, `>`, Steuer- und Richtungszeichen ausgeschlossen. Die
  Oberfläche gibt alles nur als Text aus und bildet `mailto:`/`tel:` erst nach erneuter
  Formatprüfung (R5, R10).
- **Öffentliche Angaben** über `GET /api/organisation` ohne Anmeldung, nur Name, Kurzname und
  Kontakt, `Cache-Control: no-cache` (R6).
- **Kein Zwischenspeicher**: öffentliche Angaben und Kontextwörter werden je Aufruf mit einem
  Zugriff per ID gelesen. Ein Zwischenspeicher im Prozess würde bei mehreren Instanzen veraltete
  Angaben zeigen; die Last ist gering (Abweichung von der ersten Planung, research R6, R7).
- **Kontextwörter**: Kurzname und Wörter ab 4 Zeichen aus Name und Kurzname, ohne Füllwörter, mit
  Umschreibung der Umlaute; die festen Organisationswörter wurden aus
  `identity/context-words.txt` entfernt (R7).
- **Entwicklung und Test**: eine Testorganisation nur im Quellsatz `localDev` (Profil `local`,
  nicht mit `VERA_SEED=none`) und in den Testdaten der Integrationstests (R9).

## Folgen

- Bestehende Instanzen müssen nach dem Einspielen die Organisation anlegen, bevor neue
  Einladungscodes möglich sind (Release-Hinweise 006).
- Neue Sammlungen `organisation` (ohne Entfernen) und `organisation_history` (nur anhängen) in
  der Rolle `veraApp`.
- Restrisiko R-19: ein übernommenes Administratorkonto kann den öffentlichen Kontakt ändern
  (docs/risk-acceptance.md). Abgemildert durch einen Hinweis an alle anderen Administratoren in
  der Verwaltung, bis jeder die Prüfung bestätigt (Sammlung `organisation_reviews`, nur die
  zuletzt bestätigte Version je Administrator); VERA hat keinen Mailversand.
