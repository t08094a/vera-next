# ADR 0013: IBAN-Prüfung je Land und Bankleitzahlenverzeichnis im Programm

**Status**: Angenommen (2026-12-09, mit der Umsetzung von Feature 007-iban-pruefung; Grundlage
research R1–R12).

## Kontext

Bisher prüfte VERA die IBAN nur auf allgemeines Format, deutsche Länge und Prüfziffer, und
die Vertrauensperson erfuhr einen Fehler erst nach dem Speichern. Jochen hat am 2026-12-09
entschieden, dass IBANs schon bei der Eingabe geprüft und für deutsche IBANs Bankname und BIC
angezeigt werden, ohne dass Daten VERA verlassen. Übliche Lösungen nutzen externe IBAN-Dienste;
das widerspricht der Sicherheitslinie (Constitution I, ASVS V14).

## Entscheidung

- **Eigenes Modul `banking`** mit den veröffentlichten Schnittstellen `IbanRules` und
  `BankDirectory`; abhängig von `shared` und `audit`, mit eigener Sammlung
  `bank_directory_versions`. `mandate` gibt seine IBAN-Prüfung an `banking` ab (R3).
- **Länderregeln als eigene Tabelle** der SEPA-Länder (Länge und Aufbau nach dem IBAN-Register),
  keine Bibliothek. Andere Länder werden abgewiesen (R1).
- **Eine Quelle für Server und Formular**: die Tabelle liegt im Backend; die Regeln des
  Formulars werden daraus erzeugt und in CI verglichen; gemeinsame Testfälle (R2).
- **Bankleitzahlenverzeichnis**: nur bankleitzahlführende Sätze mit Kurzbezeichnung, Ort, BIC,
  dazu Gültigkeit und SHA-256 der Quelle. Die Textdatei der Bundesbank wird unverändert mit VERA
  ausgeliefert (fehlerhaft → kein Start; Nutzungsbedingungen: keine Veränderung, Angabe „Quelle:
  Deutsche Bundesbank“, R10); heruntergeladene Fassungen liegen unveränderlich in der Datenbank.
  In Gebrauch ist die jüngste bereits gültige (R4).
- **Ermittlung der Bank im Browser**: das Formular lädt den ganzen Auszug einmal je Sitzung;
  einzelne Bankleitzahlen gehen nie an den Server (R5).
- **Bank nur in der Antwort**: BIC und Bankname werden nicht gespeichert, sondern bei jeder
  Antwort ermittelt; Änderungsprotokoll und Export bleiben unverändert (R6).
- **Erneuerung durch VERA selbst** (Jochen, 2026-12-09): täglicher Abruf der Download-Seite der
  Bundesbank, Link und Gültigkeit aus der Seite, Download nur unter
  `https://www.bundesbank.de/`, ohne Weiterleitungen, mit Größen- und Zeitgrenzen; Übernahme nur
  nach Feldregeln und Plausibilität, mit Sicherheitsereignis; abschaltbar (R9, R12). Neben der
  Passwortprüfung (001 FR-054) der einzige HTTP-Client der Anwendung, per Architekturtest auf
  diese beiden Stellen beschränkt.

## Folgen

- Die Produktion braucht ausgehend HTTPS zu `www.bundesbank.de`. Ohne diese Freigabe oder bei
  geänderter Bundesbank-Seite bleibt die alte Fassung in Gebrauch, neue Bankleitzahlen sind
  „unbekannt“ (nur Hinweis), der Betrieb wird gewarnt.
- Restrisiko R-20: die Datei ist nicht signiert; eine gefälschte, plausible Fassung zeigt falsche
  Bankangaben an, ändert aber keine gespeicherten Daten. Abgemildert (Jochen, 2026-12-10): ändert
  eine Fassung Angaben bekannter Bankleitzahlen oder wird eine abgelehnt, sehen alle
  Administratoren einen Hinweis bis zur Bestätigung (FR-017, OpenAPI 1.9.0).
- Gespeicherte ausländische IBANs, die die Länderregeln verletzen, müssen bei der nächsten
  Änderung des Mandats korrigiert werden.
- Der Fehlercode `FORMAT` für `bankAccount.iban` entfällt zugunsten genauerer Codes
  (OpenAPI 1.8.0).

## Verworfen

Externe IBAN-Dienste (Datenabfluss), Bibliotheken wie iban4j (Abhängigkeit ohne Mehrwert),
Erneuerung per PR oder Upload durch Administratoren (Jochen), Abfrage je Bankleitzahl,
CI-Bot für Updates, Berechnung der IBAN aus Kontonummer und Bankleitzahl (Out of Scope).
