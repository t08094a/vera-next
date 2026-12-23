# ADR 0023: Angaben der Vertrauensperson – eigenes Modul, verschlüsselt, Sperre je Person

**Status**: Angenommen (2026-12-23, mit der Umsetzung von Feature 023-vertrauensperson-daten;
Grundlage research R1 bis R11, Issue #74).

## Kontext

Der Versicherungsschein (021) zeigte unter „Vertrauensperson“ nur die Benutzerkennung, das Feld
„Telefon Vertrauensperson“ blieb leer. Die Vertrauensperson pflegt ihre Angaben jetzt selbst: Name
und Telefon (Pflicht), Anschrift, Mobil, E-Mail und die Bankverbindung für die Einhebegebühr
(#88, freiwillig). Nur sie selbst darf sie ändern; Administratoren sehen Name und Telefon (Jochen
2026-12-23). Die Angaben sind personenbezogen, die Bankverbindung ist ein Zahlungsziel.

## Entscheidung

- **Eigenes Modul `trustedperson`** mit eigener Sammlung `trusted_person_details`; erlaubt sind
  `shared`, `audit`, `protection`, `identity`, `banking`. `mandate` liest über den Port
  `TrustedPersonContact` (Zeile für den Versicherungsschein, Vollständigkeit). `identity` bekommt
  Name und Telefon für die Kontenübersicht über den eigenen Port `AccountContactSource`, den
  `trustedperson` umsetzt; so entsteht kein Zyklus.
- **Verschlüsselt mit eigenem Datenschlüssel je Konto** (Tink über `DataProtector`), Verlauf im
  Änderungsprotokoll mit verschlüsselten Werten, die IBAN dort nur gekürzt. Die Schlüsselpflege des
  Wartungswerkzeugs verschlüsselt Angaben und Verlauf neu.
- **Zugriff nur auf das eigene Konto**: Die Endpunkte nehmen keine Konto-ID an.
- **Erneute Anmeldung bei jeder Änderung der Bankverbindung** (hinzufügen, ändern, entfernen) und
  Sicherheitsereignis ohne IBAN und Kontoinhaber; feste Nutzungsgrenze von 60 Speichervorgängen je
  Stunde.
- **Sperre je Vertrauensperson**: Ohne lesbaren Namen und Telefon kein Mandat anlegen und keine
  Version abschließen (`TRUSTED_PERSON_INCOMPLETE`, nach `SETTINGS_INCOMPLETE` des Briefkopfs).
  Nachträgliche Dokumente (021 FR-015a) warten darauf.
- **Versicherungsschein**: Name und Telefon in Zeile 1, eine Zeile mit E-Mail und Mobil nur mit den
  gefüllten Angaben. Damit Seite 1 auch mit den längsten Eingaben eine Seite bleibt, ist der
  Feldblock enger gesetzt: Zeilenabstand 1,15 statt 1,5 der Schriftgröße, Innenabstand 2 statt 3
  Punkt, Schrift unverändert 9 Punkt (Jochen 2026-12-23, Option B). Die Version hält die Angaben
  über ihr beim Abschluss gespeichertes PDF fest.

## Alternativen

- Angaben am Konto in `identity`: vermischt Anmeldung und personenbezogene Stammdaten.
- Mobil und E-Mail in der Zelle des Telefons ohne eigene Zeile: hätte die E-Mail auf 50 Zeichen
  begrenzt (abgelehnt).
- Kürzere öffentliche Bemerkung des Mandats statt engerem Feldblock: ändert eine Regel aus 001/021.

## Folgen

- Nach dem Einspielen sind alle Vertrauenspersonen gesperrt, bis sie Name und Telefon gepflegt
  haben; ein Hinweis auf jeder Seite führt zu den Einstellungen.
- Neue Versicherungsscheine haben einen etwas engeren Feldblock; gespeicherte Dokumente bleiben
  unverändert.
- Das Löschen von Konten (eigenes Feature) muss Angaben und Verlauf mitlöschen.
