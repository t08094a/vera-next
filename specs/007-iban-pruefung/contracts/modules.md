# Modulverträge – Ergänzung zu 001 bis 006

Neu ist das Modul `banking` (research R3).

## Abhängigkeiten (azyklisch)

| Modul | darf nutzen | Änderung | eigene Daten (neu) |
|-------|-------------|----------|--------------------|
| `banking` (neu) | `shared` | Länderregeln, IBAN-Prüfung, Bankleitzahlenverzeichnis, Endpunkt `/api/bank-directory` | Ressourcen `iban/`, `banking/` (keine Datenbank) |
| `mandate` | bisher + `banking` | Eingabeprüfung über `IbanRules`; Antwort mit `bankAccount.bank` über `BankDirectory`; `IbanValidator` entfällt | – |

`banking` kennt kein anderes Fachmodul und hat keinen HTTP-Client.

## `banking` (veröffentlicht)

```text
IbanRules
  Optional<IbanViolation> check(String iban)    // iban ohne Leerräume, Großbuchstaben
IbanViolation  (enum)
  INVALID_CHARACTERS, COUNTRY_NOT_ALLOWED, INVALID_LENGTH, INVALID_STRUCTURE, INVALID_CHECKSUM

BankDirectory
  Optional<Bank> findForIban(String validIban)   // nur DE, sonst leer
  Optional<Bank> findByBankCode(String bankCode) // 8 Ziffern
Bank(String bankCode, String name, String place, @Nullable String bic)
```

Alles Übrige (Tabellen, Lader, Ablaufprüfung, Controller) ist `internal`.

## Architekturtests

- `banking` hängt nur von `shared` ab.
- `mandate` nutzt von `banking` nur veröffentlichte Typen.
- Kein Typ in `banking` nutzt `java.net.http`, `RestClient`, `WebClient` oder `RestTemplate`
  (T-B1).
