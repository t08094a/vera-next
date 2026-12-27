# UI: Ansprechendes, einheitliches Erscheinungsbild (031)

Keine Änderung an der API und an sichtbaren Texten (FR-004). Werte:
[data-model.md](../data-model.md#gestaltungswerte).

## Schaltflächen und Links

| Art | Kennzeichen | Aussehen |
|---|---|---|
| Hauptaktion | `primary` | Fläche `accent`, weiße Schrift; höchstens eine je Formular oder Dialog |
| Nebenaktion | ohne Klasse | weiße Fläche, Rand `control` |
| endgültige Aktion | `danger` | Rand 2 Bildpunkte und Schrift `danger`, Zeichen davor; mindestens 1,5 rem Abstand zu „Abbrechen“, auch untereinander |
| Link | `a` | `accent`, unterstrichen |
| gesperrt | `:disabled`, `aria-disabled` | Schrift `muted`, gestrichelter Rand, kein Zeigerwechsel |

Fokus überall: Umriss 3 Bildpunkte `accent` mit 2 Bildpunkten Abstand.

`danger` trägt genau die Schaltfläche, die eine endgültige Aktion aus [FR-012](../spec.md#fr-012) auslöst, nicht die,
die erst die Rückfrage öffnet. `ConfirmDialog` ist deshalb ohne weitere Angabe `danger`; umkehrbare Bestätigungen geben
ausdrücklich an, dass sie es nicht sind, und erhalten `primary`: Konto freischalten, entsperren, sperren, Rollen ändern,
Rücksetzcode erzeugen oder widerrufen, Einladungscode widerrufen, Löschsperre aufheben, Aufhebung zurücknehmen und
Schreiben hinzufügen (nicht ersetzen). „Foto ersetzen“ und „Logo speichern“ bei vorhandenem Logo wirken ohne Rückfrage
und sind deshalb selbst `danger`.

## Formulare (FR-008, FR-009)

- Beschriftung über dem Feld; bei Auswahlknopf und Kontrollkästchen rechts daneben.
- `fieldset` ist ein Abschnitt mit `legend` als Überschrift.
- `hint` steht unter dem Feld in `muted`. `field-error` steht direkt am Feld; das Feld hat `aria-invalid` und einen
  2 Bildpunkte starken Rand in `danger`.
- Schaltflächen stehen am Ende in `actions`, in derselben Reihenfolge wie heute, sichtbar wie im Dokument.

## Meldungen

| Art | Kennzeichen | Fläche | Zeichen |
|---|---|---|---|
| Fehler | `role="alert"`, `field-error` | `danger-soft` | Kreuz |
| Warnung | `warning` | `mark-soft`, Rand `ink` | Dreieck |
| Hinweis | `notice` | `accent-soft` | i |
| Erfolg | `success` | `success-soft` | Haken |
| Status ohne Kasten | `role="status"` ohne Klasse | keine | keines |

`warning` hat Vorrang, wenn ein Element zugleich `role="alert"` trägt.

## Kopfzeile (FR-006)

- Links Logo (höchstens 2,5 rem hoch und 10 rem breit, Seitenverhältnis bleibt) und Titel, dann Menü, rechts
  „Abmelden“. Auf schmalen Bildschirmen bricht alles um; es gibt kein eingeklapptes Menü.
- Aktueller Menüpunkt: `aria-current="page"`, Fläche `accent-soft`, Balken darunter. „Meine Mandate“ gilt für alle
  Seiten unter `/mandate`, „Verwaltung“ für alle unter `/verwaltung`.

## Navigation der Verwaltung (FR-007)

- Ab 64 rem links neben dem Inhalt, 16 rem breit; darunter über dem Inhalt mit Umbruch.
- Hinweise der Verwaltung (Prüfung der Organisation, Bankleitzahlenverzeichnis) stehen über dem Inhalt, nicht in der
  Navigation: Neben dem Inhalt ist sie zu schmal dafür.
- Offene Aktion: „!“ auf `mark` mit Rand `ink`. „(Aktion erforderlich)“ wird bei Zeiger und Tastaturfokus im Eintrag
  sichtbar, ohne dass etwas springt.

## Mandatsliste (FR-010, FR-021, FR-022)

- Spalten, Reihenfolge und Sortieren wie 028. Kopfzeile haftet.
- Unter 64 rem haftet beim seitlichen Scrollen die Spalte „Versicherungsnehmer“, höchstens halb so breit wie der
  Bildschirm.
- Name oder Firma und Mandatsnummer sind Links auf dasselbe Mandat. Bei Touch-Bedienung sind sie mindestens 44
  Bildpunkte hoch; der Rest der Zeile reagiert nicht.
- Status als Marke mit dem Text aus 028. Die Marke unterscheidet laufend, gekündigt und archiviert auch durch den
  Rand (durchgezogen, gestrichelt, doppelt).

## Rückfragen und kurze Dialoge (FR-011, FR-012)

Betroffen: `ConfirmDialog` und seine Verwendungen, Abmelden, ungesicherte Eingaben, Kündigung, Rücknahme,
Ausschluss, Widerspruch, Version abschließen.

- Fenster in der Mitte, höchstens 36 rem breit und so hoch wie der Bildschirm minus Rand; der Inhalt scrollt.
- Ein Klick auf die abgedunkelte Seite bewirkt nichts. Die Schaltflächen scrollen mit dem Inhalt; beim Öffnen ist der
  Anfang mit Titel, Mandatsnummer und Versicherungsnehmer zu sehen.
- Erster Fokus und Tasten. Bis auf den Fokus auf der Überschrift ist alles wie heute:

| Dialog | Erster Fokus | Eingabetaste | Escape |
|---|---|---|---|
| `ConfirmDialog` (alle Verwendungen) | „Abbrechen“ | bricht ab, außer in einem Feld | bricht ab |
| Abmelden | „Abbrechen“ | löst die Schaltfläche mit Fokus aus | ohne Wirkung |
| Ungesicherte Änderungen | „Zurück zum Formular“ | löst die Schaltfläche mit Fokus aus | ohne Wirkung |
| Kündigung zurücknehmen | Eingangsdatum | löst die Schaltfläche mit Fokus aus | bricht ab |
| Kündigung, Ausschluss und Widerspruch (Datum), Version abschließen | Überschrift (neu) | löst die Schaltfläche mit Fokus aus | ohne Wirkung |

Während des Sendens lässt sich ein Dialog nicht abbrechen, wo das heute schon so ist.

## Formulare neben dem Mandat (FR-020)

Betroffen: Position, Gruppe/Raum, Gebäude.

- Ab 64 rem rechts, 30 rem breit, volle Höhe, eigener Bildlauf; darunter die ganze Fläche.
- `role="dialog"`; `aria-modal="true"` nur, wenn es die ganze Fläche füllt.
- Erster Fokus: das Angebot, einen Entwurf fortzusetzen, falls vorhanden, sonst die Überschrift (neu).
- „Abmelden“ bleibt ab 64 rem bedienbar; seine Rückfrage steht über dem Formular.
- Kopfzeile, Suche und Mandat sind gesperrt, das Mandat bleibt lesbar. Sein Bereich ist mit der Tastatur erreichbar
  und nach der Überschrift der Seite benannt. Tabellen und Trefferliste mit eigenem Bildlauf bleiben ab 64 rem ebenfalls
  mit der Tastatur erreichbar, damit sie sich lesen lassen; ihre Bedienelemente sind gesperrt.
- Gesperrt sind auch aufklappbare Angaben (`summary`): Sie bleiben, wie sie beim Öffnen waren.

## Geräte und Hilfsmittel (FR-015, FR-016)

- Ab 320 Bildpunkten und bei 200 % Schrift bricht alles um; seitlich scrollen nur Tabellen in `table-scroll`, der mit
  der Tastatur erreichbar ist.
- Kontrastmodus (`forced-colors`): Das System bestimmt die Farben. Jede Fläche mit Bedeutung hat deshalb auch einen
  Rand, der Fokus ist ein Umriss und kein Schatten; Zeichen und Text bleiben.
- „Bewegung reduzieren“: Übergänge gibt es nur bei Farben und nur ohne diese Einstellung. Nichts gleitet, dreht sich
  oder blinkt.

## Sitzungswarnung

Oben in der Mitte über allem, ohne Abdunkeln. Text, Ansage und Schaltflächen wie 025. Würde sie das Element mit dem Fokus
ganz verdecken, wechselt sie an den unteren Rand und bei Bedarf wieder zurück (FR-013).

## Drucken (FR-017)

Unverändert, auch bei offenem Dialog, Formular oder offener Sitzungswarnung. Neben einem offenen Formular erscheinen
gesperrte Schaltflächen blass und gesperrte Links ohne Linkfarbe; Inhalt, Reihenfolge und Aufteilung bleiben gleich.

Der zusätzliche Link am Namen erscheint im Ausdruck der Mandatsliste als gewöhnlicher Text.

## Seiten je Schritt (FR-019)

| Schritt | Seiten |
|---|---|
| 1 | `/anmelden`, `/anmelden/zweiter-faktor`, `/erstanmeldung/*` (2), `/konto-anlegen` mit 2 Unterseiten, `/zugang-zuruecksetzen` mit 2 Unterseiten, `/freigabe-ausstehend`, `/mandate` |
| 2 | `/mandate/neu`, `/mandate/uebernahme`, `/mandate/:id`, `…/bearbeiten`, `…/version/:number`, `/entwuerfe` |
| 3 | `/verwaltung/*` (9), `/einstellungen`, `/konto`, `/export`, `/beitragseinzug` |
