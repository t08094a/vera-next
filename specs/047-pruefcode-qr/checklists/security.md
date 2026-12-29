# Security Requirements Checklist: Prüfcode als QR-Code

**Purpose**: Prüft die Anforderungen auf Vollständigkeit, Klarheit und Widersprüche vor der Umsetzung (nicht die Umsetzung selbst)
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md)
**Prüfer**: Reviewer; Punkte abhaken, wenn die Anforderung im genannten Abschnitt genügt

## Echtheit

- [ ] CHK001 Ist festgelegt, welche Angaben die Signatur abdeckt und welche nicht? [Completeness, Spec FR-003, Assumptions]
- [ ] CHK002 Ist gefordert, dass ohne Schlüssel kein gültiger Code entsteht, auch nicht aus vielen echten? [Clarity, Spec FR-003]
- [ ] CHK003 Ist beschrieben, was „echt“ beweist und wozu die Geschäftsstelle die Angaben vergleicht? [Clarity, Spec FR-009, Assumptions]
- [ ] CHK004 Ist festgelegt, wie überholte, aufgehobene und gekündigte Scheine erscheinen? [Coverage, Spec FR-009]
- [ ] CHK005 Ist ein Schlüsselwechsel ohne Entwertung alter Ausdrucke gefordert? [Coverage, Spec FR-020]

## Zugriff und Auskunft

- [ ] CHK006 Ist eindeutig, welche Rollen prüfen dürfen und dass der Server alle anderen abweist? [Clarity, Spec FR-006]
- [ ] CHK007 Ist festgelegt, was ohne Anmeldung oder mit einem anderen Konto erscheint? [Completeness, Spec FR-007]
- [ ] CHK008 Ist die Antwort bei falschem Code in allen Fällen gleich und ohne Angaben zu einem Mandat? [Consistency, Spec FR-010]
- [ ] CHK009 Sind eingeschränkte, gelöschte, gekürzte und unlesbare Mandate geregelt? [Edge Case, Spec Edge Cases, FR-010]

## Daten im Browser und unterwegs

- [ ] CHK010 Ist gefordert, dass Prüfdaten weder Server- noch Proxy-Log noch Browser-Speicher erreichen? [Completeness, Spec FR-002, FR-019]
- [ ] CHK011 Sind Beginn und Ende der Kamera und der Verbleib der Bilder geregelt? [Completeness, Spec FR-011]
- [ ] CHK012 Ist festgelegt, wie VERA mit fremden QR-Codes umgeht? [Coverage, Spec FR-012]

## Altes Verfahren

- [ ] CHK013 Ist die Schwäche des alten Prüfcodes benannt und bei jedem Ergebnis sichtbar? [Clarity, Spec FR-014]
- [ ] CHK014 Ist geregelt, woher das alte Geheimnis kommt und was ohne es gilt? [Completeness, Spec FR-015]

## Protokoll und Bremse

- [ ] CHK015 Sind Inhalt und Zeitpunkt des Protokolls festgelegt, auch das Scheitern? [Completeness, Spec FR-016]
- [ ] CHK016 Sind Grenzen für Prüfungen und Fehlversuche mit Zahlen angegeben und über beide Verfahren gezählt? [Measurability, Spec FR-017]
- [ ] CHK017 Ist ausgeschlossen, dass Schlüssel, Codes, Namen oder Summen in Logs und Ereignissen stehen? [Consistency, Spec FR-019]
- [ ] CHK018 Ist das Restrisiko des alten Verfahrens als R-37 beschrieben? [Traceability, Plan „Restrisiko“]
