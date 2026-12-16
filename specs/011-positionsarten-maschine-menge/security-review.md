# Security Review: Positionsarten Maschine und Menge mit Einheit

**Spec**: [spec.md](spec.md) · Grundlage: [010 security-review.md](../010-versicherungspositionen/security-review.md)

| Thema | Bewertung |
|-------|-----------|
| Neue Angriffsfläche | Keine neuen Endpunkte; bestehende Positions-Endpunkte nehmen zwei optionale Objekte mehr an |
| Eingabeprüfung | Allowlist je Feld auf dem Server (Textregeln 001, Muster für Seriennummer und Menge, Aufzählungen) |
| Vertraulichkeit | Werte im verschlüsselten Mandatsinhalt; `toString()` ohne Werte; Logs unverändert |
| Zugriff | Unverändert (010 FR-001, SC-003) |
| Aufbewahrung | Neue Felder in `RetentionFields` als aufbewahrungspflichtig (MANDATORY) eingetragen |
| Neue Risiken | keine |
