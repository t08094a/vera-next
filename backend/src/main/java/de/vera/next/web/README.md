# Modul `web`

Querschnitt der HTTP-Schnittstelle (FR-022, FR-031, FR-056; research R10, R11, R17).

**Veröffentlicht**: nichts; setzt `shared.UsageLimiter` um (`MongoUsageLimiter`).

**Daten**: `usage_limits` (TTL).

**Regeln**: einheitliche Problemantworten nach RFC 9457 ohne Eingabewerte und interne Details;
abgewiesene Eingaben als `INPUT_REJECTED`; strenges JSON (unbekannte Felder, Typumwandlungen und
doppelte Schlüssel abgewiesen); höchstens 64 KB je Anfrage, außer auf den
Pfaden in `RequestSizeLimitFilter`; `multipart/form-data` nur beim Import (024) und beim Ablegen unterschriebener Dokumente
(044), Teile nur im Speicher (`RestrictedMultipartResolver`); Korrelations-ID je Anfrage;
Sicherheitsheader (HSTS, CSP, `no-store`, `nosniff`, `no-referrer`); Weiterleitung der
Seitenpfade an die Oberfläche; Mengengrenzen 10 Anlagen und 20 Änderungen je Tag, 300 Abrufe je
10 Minuten.

**Tests**: `WebHardeningIT`, `UsageLimiterIT`, `RequestSizeLimitFilterTest`, `RestrictedMultipartResolverTest`.
