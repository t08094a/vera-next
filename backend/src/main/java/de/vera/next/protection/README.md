# Modul `protection`

Ver- und Entschlüsselung mit Tink AES-256-GCM (research R7, R20; ADR 0005).

**Veröffentlicht**: `DataProtector` (`newDataKey`, `encrypt`, `decrypt`), `WrappedDataKey`
(Datenschlüssel, mit dem Schlüssel der Organisation verschlüsselt), `ProtectionContext`
(Zusatzdaten aus Datentyp und Dokument-ID), `DataProtectionException`.

**Daten**: keine eigenen; der Schlüsselsatz kommt aus `VERA_ENCRYPTION_KEYSET` bzw.
`vera.encryption.keyset-location`. Ohne ihn startet die Anwendung nicht.

**Regeln**: Chiffretexte sind an Datentyp und Dokument gebunden; falscher Kontext oder fremder
Schlüsselsatz führt zu `DataProtectionException`. `toString()` zeigt keine Schlüssel.

**Tests**: `DataProtectorTest`, `ProtectionModuleTest`, `StoredDataEncryptionIT`.
