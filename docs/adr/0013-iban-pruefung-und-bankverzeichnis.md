# ADR 0013: IBAN-Prüfung je Land und Bankleitzahlenverzeichnis im Programm

**Status**: Vorgeschlagen (Feature 007-iban-pruefung; Grundlage research R1–R11). Wird mit der
Umsetzung angenommen.

## Kontext

Bisher prüfte VERA die IBAN nur auf allgemeines Format, deutsche Länge und Prüfziffer, und
die Vertrauensperson erfuhr einen Fehler erst nach dem Speichern. Jochen hat am 2026-12-09
entschieden, dass IBANs schon bei der Eingabe geprüft und für deutsche IBANs Bankname und BIC
angezeigt werden, ohne dass Daten VERA verlassen. Übliche Lösungen nutzen externe IBAN-Dienste;
das widerspricht der Sicherheitslinie (Constitution I, ASVS V14).

## Entscheidung

- **Eigenes Modul `banking`** mit den veröffentlichten Schnittstellen `IbanRules` und
  `BankDirectory`; abhängig nur von `shared`, ohne Datenbank und ohne HTTP-Client. `mandate`
  gibt seine IBAN-Prüfung an `banking` ab (R3).
- **Länderregeln als eigene Tabelle** der SEPA-Länder (Länge und Aufbau nach dem IBAN-Register),
  keine Bibliothek. Andere Länder werden abgewiesen (R1).
- **Eine Quelle für Server und Formular**: die Tabelle liegt im Backend; die Regeln des
  Formulars werden daraus erzeugt und in CI verglichen; gemeinsame Testfälle (R2).
- **Bankleitzahlenverzeichnis als Auszug im Programm**: nur bankleitzahlführende Sätze mit
  Kurzbezeichnung, Ort, BIC, dazu Gültigkeit und SHA-256 der Quelle. Fehlerhafter Auszug
  verhindert den Start; abgelaufener Auszug erzeugt eine Warnung und bleibt in Gebrauch (R4, R9).
- **Ermittlung der Bank im Browser**: das Formular lädt den ganzen Auszug einmal je Sitzung;
  einzelne Bankleitzahlen gehen nie an den Server (R5).
- **Bank nur in der Antwort**: BIC und Bankname werden nicht gespeichert, sondern bei jeder
  Antwort ermittelt; Änderungsprotokoll und Export bleiben unverändert (R6).
- **Erneuerung von Hand per PR** viermal im Jahr mit einem Werkzeug ohne Abhängigkeiten (R9).

## Folgen

- Viermal im Jahr ein kleiner PR mit der neuen Fassung (Betriebshandbuch). Bleibt er aus, sind
  neue Bankleitzahlen „unbekannt“ (nur Hinweis).
- Gespeicherte ausländische IBANs, die die Länderregeln verletzen, müssen bei der nächsten
  Änderung des Mandats korrigiert werden.
- Der Fehlercode `FORMAT` für `bankAccount.iban` entfällt zugunsten genauerer Codes
  (OpenAPI 1.8.0).

## Verworfen

Externe IBAN-Dienste (Datenabfluss), Bibliotheken wie iban4j (Abhängigkeit ohne Mehrwert),
Speicherung des Verzeichnisses in MongoDB, Abfrage je Bankleitzahl, automatische Updates durch
einen CI-Bot, Berechnung der IBAN aus Kontonummer und Bankleitzahl (Out of Scope).
