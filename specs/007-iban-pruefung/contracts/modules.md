# Modulverträge – Ergänzung zu 001 bis 006

Neu ist das Modul `banking` (research R3).

## Abhängigkeiten (azyklisch)

| Modul | darf nutzen | Änderung | eigene Daten (neu) |
|-------|-------------|----------|--------------------|
| `banking` (neu) | `shared`, `audit` | Länderregeln, IBAN-Prüfung, Bankleitzahlenverzeichnis mit täglichem Abruf, Endpunkt `/api/bank-directory` | `bank_directory_versions`; Ressourcen `iban/`, `banking/` |
| `audit` | wie bisher | neue Ereignistypen `BANK_DIRECTORY_UPDATED`, `BANK_DIRECTORY_REJECTED` | – |
| `mandate` | bisher + `banking` | Eingabeprüfung über `IbanRules`; Antwort mit `bank` über `BankDirectory`; `IbanValidator` entfällt | – |

`banking` kennt kein anderes Fachmodul. Neben der Passwortprüfung (001 FR-054) ist der Abruf in
`banking.internal.download` der einzige HTTP-Client der Anwendung (research R12).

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

Alles Übrige (Tabellen, Parser, Ablaufprüfung, Abruf, Controller) ist `internal`.

## Architekturtests

- `banking` hängt nur von `shared` und `audit` ab.
- `mandate` nutzt von `banking` nur veröffentlichte Typen.
- `java.net.http`, `RestClient`, `WebClient`, `RestTemplate` und `java.net.URL#openConnection`
  werden nur in `de.vera.next.banking.internal.download` genutzt (T-B1, T-B11).
