# Quickstart: Mandatsliste filtern und sortieren prüfen

## Automatisch

```bash
./gradlew -p backend check
./gradlew -p backend performanceTest --tests '*MandateListPerformanceTest'   # SC-002
cd frontend && npm run check
npx playwright test e2e/us46-mandatsliste.spec.ts
```

`performanceTest` gehört nicht zu `check`; in der CI läuft er nachts.

## Von Hand

Voraussetzung: **frisch angelegter** lokaler Stack wie für die E2E-Tests (alte Testmandate sind nicht
lesbar, research R8), ein Konto einer Vertrauensperson mit vollständigen Einstellungen.

**Vorbereitung**: A „Hans Huber“ in 91522 Ansbach, B „Huber GbR“ mit Hans Huber in 91541 Rothenburg, C
„Xaver Bauer“, D „Ähren GbR“, E „Anton Müller“. A abschließen, C kündigen, E ausschließen.

1. **Tippen:** „huber“ zeigt ohne weiteren Schritt A und B und „2 von 4 Mandaten“. „huber ansbach“: nur A.
2. **Schreibweise:** Mit Status „Alle“ findet „mueller“ E. „915“ findet A und B über die Postleitzahl.
3. **Zu kurz:** „h“ filtert nicht und nennt die Mindestlänge.
4. **Status:** „Nur gekündigte“: nur C. „Archivierte“: nur E, „ausgeschlossen zum …“. „Alle“: fünf.
5. **Sortierung:** Nach Versicherungsnehmer: D (Ähren), C (Bauer), A (Huber), B (Huber GbR). Nochmals
   wählen: umgekehrt.
6. **Entwurf:** Bei B steht „(Entwurf)“ an der Gesamtsumme, bei A nicht.
7. **Zurückkehren:** Filtern und sortieren, A öffnen, zurück, in die Einstellungen, zurück: Auswahl
   unverändert. Neu laden: Voreinstellung. Dasselbe nach Abmelden und mit einem zweiten Konto.
8. **Kein Treffer:** „zzz“ zeigt „Kein Mandat passt zum Filter.“; „Filter zurücksetzen“ zeigt wieder alle.
9. **Namensfelder:** Neues Mandat nur mit Vorname wird abgewiesen, mit Firma allein gespeichert. Der
   Versicherungsschein von B zeigt „Huber GbR, Hans Huber“.
10. **Übernahme:** Prüfdatei mit Firma, Vorname und Nachname übernehmen: alle drei Felder sind gefüllt.
11. **Keine Spuren:** Adresse, Verlauf und Speicher des Browsers enthalten keinen Begriff. In den
    Sicherheitsereignissen steht `MANDATE_LIST_READ` mit `scope=FILTERED`, ohne Begriff.
12. **Schmales Fenster und Tastatur:** Bei 400 Pixeln Breite sind alle Spalten erreichbar; Filtern,
    Sortieren und Blättern gehen ohne Maus.

Erwartete Texte: [contracts/ui.md](contracts/ui.md).
