# Security Review: Gliederung der Versicherungspositionen in Gruppen

**Spec**: [spec.md](spec.md) · Grundlage: [010 security-review.md](../010-versicherungspositionen/security-review.md)

| Thema | Bewertung |
|-------|-----------|
| Neue Angriffsfläche | Keine; keine neuen Endpunkte oder Felder |
| Eingabeprüfung | Zusätzliche Regel auf dem Server (Einzelwerte ohne Positionen); die Oberfläche blendet sie nur aus |
| Vertraulichkeit | Unverändert; die Fehlermeldung `SINGLE_VALUE` enthält keine Eingabewerte |
| Zugriff | Unverändert (010 FR-001, SC-003) |
| Aufbewahrung | Unverändert; keine neuen Daten |
| Neue Risiken | keine |
