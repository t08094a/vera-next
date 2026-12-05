# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 003

**Stand**: 2026-12-05 · **Grundlage**: [001 asvs-level2.md](../001-mandatsverwaltung/asvs-level2.md),
[002 asvs-level2.md](../002-kontofreigabe/asvs-level2.md) · **Maßstab**: 001-FR-048

**Umfang**: Nur die Kapitel, die 003 berührt. Alles, was 003 unverändert aus 001 und 002
übernimmt, bleibt mit den dortigen Nachweisen abgedeckt (FR-018). Der Abgleich ist **auf dem
Papier** erfolgt; Nummern sind bei der Umsetzung gegen ASVS 5.0.0 zu bestätigen, den Nachweis
liefern Tests und Dokumente.

## A. Beim Abgleich gefundene Lücken des Entwurfs (eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V6 Wiederherstellung von Zugängen (6.4: sicherer Rücksetzweg ohne Preisgabe vorhandener Faktoren, Benachrichtigung) | Startpasswort war dem Betreiber bekannt; Verlust aller Faktoren ohne Weg | Rücksetzcode, FR-010 bis FR-013; Hinweise bei Anmeldung, FR-007, FR-009 |
| V6 Wiederherstellung umgeht keine stärkeren Faktoren | Neueinrichtung nur mit Passwort wäre schwächer als Passwort + Passkey | Passkey-Pflicht beim Abschluss, FR-013 |
| V7 Sitzungen nach Sperre oder Zurücksetzen beenden (7.4) | in 001 als Anforderung, aber ohne Funktion | FR-006, FR-011, research R3 |
| V7.5 erneute Anmeldung vor sensiblen Vorgängen | – | FR-001 |
| V2.4 Schutz vor Automatisierung | eigenes Ratebudget für Rücksetzcodes hätte das Budget verdoppelt | gemeinsame Obergrenze, FR-012 |
| V8 Autorisierung, Schutz vor Aussperren der Verwaltung | gegenseitiges Sperren zweier Administratoren | FR-008, research R7 |
| V16 keine sensiblen Daten in Protokollen | Vermerk zur Sperre | FR-005, FR-016 |
| V14 Datenschutz, Minimierung | Vermerk ohne Löschfrist | Löschung beim Entsperren, FR-005 |

## B. Zuordnung der berührten Kapitel

| Kapitel | Anforderungen 003 | Nachweis |
|---------|-------------------|----------|
| V6 Authentifizierung (Wiederherstellung) | FR-010 bis FR-013, FR-007 | `ResetIT`, `LockedLoginIT`, E2E `us15` |
| V7 Sitzungen | FR-006, FR-011 | `AccountLockIT`, `ResetCodeIT` |
| V8 Autorisierung | FR-001, FR-002, FR-003, FR-008 | `AuthorizationMatrixIT`, `MutualLockIT`, Architekturtest |
| V2 Geschäftslogik, Missbrauchsgrenzen | FR-012, FR-015 | `ResetThrottleIT`, `UsageLimitIT` |
| V11 Kryptografie | FR-010 (HMAC wie 002) | `InvitationCodesTest` (unverändert) |
| V16 Protokollierung | FR-016, FR-017 | `SecurityEventLogIT`, Markerwert-Test |
| V14 Datenschutz | FR-005, FR-017 | `AccountLockIT.unlockDeletesNote`, TTL-Test |

## C. Restrisiko

Kontoübernahme durch einen Administrator über einen selbst erzeugten Rücksetzcode (research
R16, plan.md T-K2): ASVS verlangt für Stufe 2 kein Vier-Augen-Prinzip; die Abweichung vom
Schutzziel der ursprünglichen Beschreibung („Administrator ohne Zugriff auf Mandatsinhalte“)
braucht die Akzeptanz des Geschäftsführers (R-16).
