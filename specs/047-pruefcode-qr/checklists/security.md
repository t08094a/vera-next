# Security Requirements Checklist: Prüfcode als QR-Code

**Purpose**: Prüft die Anforderungen auf Vollständigkeit, Klarheit und Widersprüche vor der Umsetzung (nicht die Umsetzung selbst)
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md)
**Prüfer**: Reviewer; Punkte abhaken, wenn die Anforderung im genannten Abschnitt genügt

## Echtheit

- [x] CHK001 Ist festgelegt, welche Angaben die Signatur abdeckt und welche nicht? [Completeness, Spec FR-003, Assumptions]
- [x] CHK002 Ist gefordert, dass ohne Schlüssel kein gültiger Code entsteht, auch nicht aus vielen echten? [Clarity, Spec FR-003]
- [x] CHK003 Ist beschrieben, was „echt“ beweist und wozu die Geschäftsstelle die Angaben vergleicht? [Clarity, Spec FR-009, Assumptions]
- [x] CHK004 Ist festgelegt, wie überholte, aufgehobene und gekündigte Scheine erscheinen? [Coverage, Spec FR-009]
- [x] CHK005 Ist ein Schlüsselwechsel ohne Entwertung alter Ausdrucke gefordert? [Coverage, Spec FR-020]

## Zugriff und Auskunft

- [x] CHK006 Ist eindeutig, welche Rollen prüfen dürfen und dass der Server alle anderen abweist? [Clarity, Spec FR-006]
- [x] CHK007 Ist festgelegt, was ohne Anmeldung oder mit einem anderen Konto erscheint? [Completeness, Spec FR-007]
- [x] CHK008 Ist die Antwort bei falschem Code in allen Fällen gleich und ohne Angaben zu einem Mandat? [Consistency, Spec FR-010]
- [x] CHK009 Sind eingeschränkte, gelöschte, gekürzte und unlesbare Mandate geregelt? [Edge Case, Spec Edge Cases, FR-010]

## Daten im Browser und unterwegs

- [x] CHK010 Ist gefordert, dass Prüfdaten weder Server- noch Proxy-Log noch Browser-Speicher erreichen? [Completeness, Spec FR-002, FR-019]
- [x] CHK011 Sind Beginn und Ende der Kamera und der Verbleib der Bilder geregelt? [Completeness, Spec FR-011]
- [x] CHK012 Ist festgelegt, wie VERA mit fremden QR-Codes umgeht? [Coverage, Spec FR-012]

## Altes Verfahren

- [x] CHK013 Ist die Schwäche des alten Prüfcodes benannt und bei jedem Ergebnis sichtbar? [Clarity, Spec FR-014]
- [x] CHK014 Ist geregelt, woher das alte Geheimnis kommt und was ohne es gilt? [Completeness, Spec FR-015]

## Protokoll und Bremse

- [x] CHK015 Sind Inhalt und Zeitpunkt des Protokolls festgelegt, auch das Scheitern? [Completeness, Spec FR-016]
- [x] CHK016 Sind Grenzen für Prüfungen und Fehlversuche mit Zahlen angegeben und über beide Verfahren gezählt? [Measurability, Spec FR-017]
- [x] CHK017 Ist ausgeschlossen, dass Schlüssel, Codes, Namen oder Summen in Logs und Ereignissen stehen? [Consistency, Spec FR-019]
- [x] CHK018 Ist das Restrisiko des alten Verfahrens als R-37 beschrieben? [Traceability, Plan „Restrisiko“]

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Geprüft am 2026-12-30 von Claude im Auftrag von Jochen („Claude prüft und hakt ab“). Zwei Lücken wurden dabei in der Spezifikation
  geschlossen: das Geheimnis des Altsystems (FR-019) und der Umgang mit einem bekannt gewordenen Schlüssel (FR-020). Beides war schon so
  umgesetzt. R-37 hat Jochen am 2026-12-30 mit Auflage akzeptiert.
