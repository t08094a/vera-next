# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 002

**Stand**: 2026-12-01 · **Grundlage**: [001 asvs-level2.md](../001-mandatsverwaltung/asvs-level2.md) ·
**Maßstab**: 001-FR-048 (ASVS Stufe 2 gilt für die ganze Anwendung)

**Umfang**: Nur die Kapitel, die 002 berührt. Alles, was 002 unverändert aus 001 übernimmt
(Passwortregeln, Passkeys, Sitzungen, Verschlüsselung, Header, Betrieb), bleibt mit den
Nachweisen aus 001 abgedeckt (FR-028). Der Abgleich ist **auf dem Papier** erfolgt; die
Anforderungsnummern sind bei der Umsetzung gegen die offizielle Liste ASVS 5.0.0 zu
bestätigen, und den Nachweis liefern erst Tests und Dokumente (wie 001-SC-015).

## A. Beim Abgleich gefundene Lücken des Entwurfs (jetzt eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V6 Registrierung, Erst-Zugangsdaten (6.4: zufällig, kurzlebig, einmalig) | Ersteinrichtung ohne Schutz hätte die Übernahme einer neuen Instanz erlaubt | Einrichtungscode, FR-026, FR-027 |
| V7.5 erneute Anmeldung vor sensiblen Vorgängen (7.5.1) | Code erzeugen, freischalten und Rollen ändern ohne erneute Anmeldung | FR-001, FR-016, FR-023 |
| V2.4 Schutz vor Automatisierung (2.4.1) | Code-Eingabe nur je Browser begrenzt | Obergrenze je Instanz, FR-022 |
| V16 Protokollierung, Schutz vor Überflutung | Einzelereignis je Abweisung auch während der Bremse | Zusammenfassung, FR-022 |
| V16 keine sensiblen Daten in Protokollen | Vermerk und eingegebene Kennung nicht ausgeschlossen | FR-021 |
| V11 Kryptografie, Speicherung von Geheimnissen | einfacher Hash eines 59-Bit-Codes wäre offline erratbar | FR-003, research R5 (HMAC, Schlüssel getrennt) |
| V14 Datenschutz, Aufbewahrung und Minimierung | Fristen für Vermerk, beendete Codes, abgelehnte Konten und anonyme Ereignisse fehlten | FR-004, FR-005, FR-017, FR-024 |
| V8 Autorisierung je Funktion und Rolle | Rollenkombination und Rechte der Admin-Rolle nicht geregelt | FR-023, FR-020 |

## B. Zuordnung der berührten Kapitel

| Kapitel | Was 002 verlangt | Anforderungen | Nachweis (geplant) |
|---------|------------------|---------------|--------------------|
| V2 Validierung und Geschäftslogik | Schemas für Code, Vermerk, Rollen; Zustandsübergänge nur aus erlaubten Zuständen; Mengen- und Bestandsgrenzen; Schutz vor Automatisierung | FR-002, FR-004, FR-007, FR-010, FR-012, FR-013, FR-019, FR-022 | Negativtests, Nebenläufigkeitstests |
| V3/V4 Frontend und API | gleiche Regeln wie 001 (CSRF, `no-store`, unbekannte Felder → 400); Code nie in URL | FR-003 | Sicherheitstests aus 001 erweitert |
| V6 Authentifizierung | Registrierung nur mit Code; Code zufällig, kurzlebig, einmalig; Passwort- und Passkey-Regeln aus 001; neutrale Fehlermeldungen | FR-002, FR-003, FR-005, FR-008, FR-009, FR-011, FR-026–FR-028 | `RegistrationIT`, `InvitationIT`, Matrixtest |
| V7 Sitzungen | neue Sitzungs-ID beim Einlösen; Inaktivität 15 min auch bei der Einrichtung; Ende aller Sitzungen bei Ablehnung; Wirkung von Freigabe und Rollenänderung mit der nächsten Anfrage | FR-012, FR-016, FR-017, FR-023 | `SessionLifetimeIT` erweitert |
| V8 Autorisierung | Verweigern als Standard; Schritt × Rolle je Endpunkt; Admin-Rolle ohne Mandatszugriff; nicht das eigene Konto; letzter Administrator geschützt | FR-001, FR-014, FR-019, FR-020, FR-023 | `AuthorizationMatrixIT` mit Konto beider Rollen |
| V11 Kryptografie | sichere Zufallsquelle; HMAC mit getrenntem Schlüssel; Startabbruch ohne Schlüssel | FR-002, FR-003 | Unit-Tests, Starttest |
| V14 Datenschutz | Minimierung und Löschfristen; Datenschutzhinweise | FR-004, FR-005, FR-017, FR-024, FR-025 | Integrationstests mit Uhr bzw. TTL |
| V16 Protokollierung | Ereignisse für alle Vorgänge und Abweisungen, ohne Geheimnisse; sicheres Scheitern; Zusammenfassung während der Bremse | FR-021, FR-022, SC-005 | Markerwert-Test, Ereignistests |

## C. Nicht zutreffend

V5 (Dateien), V9 (selbst enthaltene Token), V10 (OAuth/OIDC), V17 (WebRTC) – wie in 001.

## D. Auslegungen, die der Geschäftsführer mitträgt

- Kein Vier-Augen-Prinzip bei Freigabe und Rollenvergabe (Klärung; Plan T-A11).
- Die Freigabe stützt sich auf die Rückfrage des Administrators bei der Person, nicht auf eine
  technische Bindung des Codes (Klärung F1; Plan T-A2).
- Bei einem verteilten Angriff kann die Kontoanlage bis zum Ende der Stunde gesperrt sein
  (FR-022; Plan T-A9).

## E. Nachweise der Umsetzung (Stand 2026-12-01)

| Bereich | Nachweis |
|---------|----------|
| V2 Schutz vor Automatisierung | `InvitationThrottleIT` (Wartezeit je Browser, gemeinsame ohne Cookie, Obergrenze, Meldung); **Rechnung zu SC-001**: höchstens 100 geprüfte falsche Codes je Stunde × 8.760 Stunden × 20 offene Codes / 31¹² ≈ 2,2 · 10⁻¹¹ je Jahr, also unter 10⁻⁹ |
| V2 Zustandsübergänge | `InvitationRepositoryIT`, `RegistrationConcurrencyIT`, `FirstAdministratorSetupIT`, `ApprovalIT`, `RoleManagementIT` |
| V6 Registrierung | `RegistrationIT`, `FirstAdministratorSetupIT`, `InvitationCodesTest` |
| V7 Sitzungen | `RegistrationIT` (neue Sitzungs-ID, Inaktivität, Frist), `SessionLifetimeIT` (Ablehnung) |
| V8 Autorisierung | `AuthorizationMatrixIT` (Schritt × Rolle × Operation, CSRF, feindliche Eingaben), `AwaitingApprovalIT`, `ModuleStructureTest` |
| V11 Kryptografie | `InvitationCodesTest`, `InvitationKeyStartupTest`, `StartupSafetyTest` |
| V14 Datenschutz | `RegistrationExpiryJobIT`, `SecurityEventLogIT` (Ablauf), Datenschutzhinweise (FR-025) |
| V16 Protokollierung | `RegistrationMarkerLeakIT`, `InvitationIT`, `InvitationThrottleIT` |

**Abgleich der Nummern** (2026-12-01, Quelle: github.com/OWASP/ASVS, Tag v5.0.0, Kapitel V2, V6,
V7):

| Nummer | Stufe | Bestätigt | Anmerkung |
|--------|-------|-----------|-----------|
| 6.4.1 | 1 | ja: vom System erzeugte Erstpasswörter oder Aktivierungscodes zufällig, kurzlebig, nach erster Verwendung ungültig | Einladungs- und Einrichtungscodes erfüllen das (7 Tage bzw. 24 Stunden, einmalig) |
| 11.5.1 | 2 | nachgetragen 2026-12-06: mindestens 128 Bit für nicht erratbare Zufallswerte | Einladungs- und Einrichtungscodes haben etwa 59 Bit (research R5); Auslegung mitgetragen 2026-12-06, gemeinsam mit den Rücksetzcodes (003 asvs-level2.md Abschnitt D, 001 Abschnitt D) |
| 7.5.1 | 2 | ja: erneute Anmeldung vor Änderung von Merkmalen, die die Anmeldung betreffen | VERA verlangt sie darüber hinaus vor Code erzeugen, Freischalten und Rollen ändern (eigene, strengere Festlegung) |
| 2.4.1 | 2 | ja: Schutz vor Automatisierung gegen übermäßige Aufrufe | Wartezeit je Browser und Obergrenze je Instanz |

Die Kapitelverweise V8 und V16 in Abschnitt B nennen keine Einzelnummern; deren Nachweise stehen
in 001 asvs-level2.md, Abschnitt F.

