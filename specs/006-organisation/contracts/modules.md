# Modulverträge – Ergänzung zu 001 bis 005

Neu ist das Modul `organisation` (research R1, R2).

## Abhängigkeiten (azyklisch)

| Modul | darf nutzen | Änderung | eigene Daten (neu) |
|-------|-------------|----------|--------------------|
| `organisation` (neu) | `shared`, `audit`, `identity` | Anlage, Änderung, öffentliche Angaben, Verlauf, Umsetzung der Ports aus `identity` | `organisation`, `organisation_history` |
| `identity` | `shared`, `audit` | veröffentlicht `InvitationPrerequisite` und `ContextWordSource`; `InvitationService` und `PasswordPolicy` nutzen sie; Zugriffsregeln für `/api/organisation` und `/api/admin/organisation/**` | – |
| `audit` | `shared`, `protection` | neue Ereignistypen `ORGANISATION_CREATED`, `ORGANISATION_CHANGED` | – |

`identity` kennt `organisation` nicht.

## `identity` (neu veröffentlicht)

```text
InvitationPrerequisite                 // umgesetzt von organisation
  boolean organisationPresent()

ContextWordSource                      // umgesetzt von organisation
  Set<String> contextWords()           // kleingeschrieben, ohne Füllwörter, mit Umschreibung (R7)
```

Ohne Umsetzung (nur Modultest `identity`): `organisationPresent() == true`, leere Menge.

## `organisation` (veröffentlicht)

```text
OrganisationDirectory
  Optional<PublicOrganisation> current()     // ohne Anmeldung nutzbar; name, shortName, accessContact
PublicOrganisation(String name, String shortName, AccessContact accessContact)
AccessContact(String label, @Nullable String email, @Nullable String phone)
```

Alles Übrige (`OrganisationService`, Repository, Controller, Prüfung) ist `internal`.

## Architekturtests

- `organisation` greift nur auf veröffentlichte Typen von `identity`, `audit`, `shared` zu.
- `identity` hat keine Abhängigkeit zu `organisation`.
- In der Anwendung kommen die Beans `InvitationPrerequisite` und `ContextWordSource` aus
  `organisation` (verhindert den Rückfall auf die Testvorgabe).
