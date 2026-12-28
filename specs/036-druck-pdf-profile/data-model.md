# Data Model: Druck- und PDF-Profile

## Sammlung `trusted_person_output_profiles`

Ein Dokument je Konto, angelegt beim ersten Speichern. Rechte der Anwendung: lesen, einfügen, ändern (kein Löschen).

| Feld | Typ | Bedeutung |
|------|-----|-----------|
| `_id` | Text | Konto-ID |
| `version` | Zahl | Stand, beginnt mit 1; ohne Dokument gilt 0 |
| `print`, `pdf` | Liste (unten) | Druckprofile, PDF-Profile |
| `updatedAt` | Zeitpunkt | letzte Änderung |

Liste:

| Feld | Typ | Bedeutung |
|------|-----|-----------|
| `favouriteId` | Text | Kennung des Favoriten bzw. Standards |
| `blankPages` | Texte | Kennungen der vorgegebenen Profile mit Leerseiten |
| `own` | Profile | eigene Profile in der Reihenfolge der Anlage |

Eigenes Profil: `id` (UUID, vom Server), `name`, `blankPages`, `parts` mit `document` und `copies`.

## Vorgegebene Profile (im Code)

| Liste | Kennung | Name | Abfolge |
|-------|---------|------|---------|
| print | `complete` | Gesamtausdruck | 3× CERTIFICATE, 2× CONTENTS |
| print | `single` | Einzeldruck | 1× CERTIFICATE, 1× CONTENTS |
| print | `member-and-trusted-person` | Mandant und Vertrauensperson | 1× CERTIFICATE, 1× CONTENTS, 1× CERTIFICATE, 1× CONTENTS |
| pdf | `certificate-and-contents` | Versicherungsschein und Inhalt | 1× CERTIFICATE, 1× CONTENTS |

`CERTIFICATE` heißt in der Oberfläche „Versicherungsschein“, `CONTENTS` „Inhalt“.

## Prüfregeln (422 mit Feldfehlern)

| Feld | Regel | Code |
|------|-------|------|
| `version` | vorhanden, ab 0 | `REQUIRED` |
| `print`, `pdf` | vorhanden | `REQUIRED` |
| `<liste>.favouriteId` | vorhanden; vorgegebene Kennung oder Kennung eines mitgeschickten eigenen Profils | `REQUIRED`, `NOT_ALLOWED` |
| `<liste>.blankPages` | vorhanden, darf leer sein; nur vorgegebene Kennungen dieser Liste, jede einmal | `REQUIRED`, `NOT_ALLOWED` |
| `<liste>.own` | vorhanden, höchstens 20 | `REQUIRED`, `TOO_MANY` |
| `<liste>.own[i].id` | leer oder Kennung eines gespeicherten eigenen Profils dieser Liste, jede einmal | `NOT_ALLOWED` |
| `<liste>.own[i].name` | nach dem Kürzen von Leerraum am Rand 1 bis 60 Zeichen; nur druckbare Zeichen ohne Zeilenumbruch; eindeutig ohne Groß/klein | `REQUIRED`, `LENGTH`, `INVALID_CHARACTERS`, `DUPLICATE` |
| `<liste>.own[i].blankPages` | vorhanden | `REQUIRED` |
| `<liste>.own[i].parts` | 1 bis 10 Einträge, zusammen höchstens 20 Exemplare | `REQUIRED`, `TOO_MANY` |
| `<liste>.own[i].parts[j].document` | `CERTIFICATE` oder `CONTENTS` | `REQUIRED`, `NOT_ALLOWED` |
| `<liste>.own[i].parts[j].copies` | 1 bis 9 | `REQUIRED`, `RANGE` |

409 `STALE_VERSION`, wenn der gelesene Stand nicht mehr gilt. 429 ab dem 61. Speichern in einer Stunde.

## Zusammenstellung (nicht gespeichert)

Eingabe: gespeichertes PDF mit `n` Seiten, Profil. `CERTIFICATE` ist Seite 1, `CONTENTS` Seite 2 bis `n`.

1. Je Eintrag und Exemplar die Seiten des Dokuments anhängen.
2. Mit Leerseiten: Vor jedem weiteren Exemplar eine Leerseite, wenn bisher eine ungerade Zahl von Seiten ausgegeben ist.
3. Ist die Folge genau 1 bis `n`, wird die gespeicherte Datei unverändert ausgegeben (FR-012).

Beispiel „Gesamtausdruck“ mit Leerseiten, Inhalt 3 Seiten: `V – V – V – I1 I2 I3 – I1 I2 I3` (– ist die Leerseite), 14 Seiten.
