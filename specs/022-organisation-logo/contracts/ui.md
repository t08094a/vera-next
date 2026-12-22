# UI-Delta 022

- **Kopfzeile** (`app/Layout.tsx`): mit `programLogo` ein `<img src="/api/organisation/logo?v=…">`
  links neben „VERA next – <Kurzname>“, Höhe 32 px, `alt` = Name der Organisation; ohne Logo
  unverändert.
- **Ohne Anmeldung** (`shared/ui/OrganisationText.tsx` `OrganisationIntro`, genutzt auf Anmeldung,
  Kontoanlage, Zurücksetzen): Logo neben dem Namen der Organisation, Höhe 48 px.
- **Seite „Organisation“** (`features/admin/OrganisationPage.tsx`), neuer Abschnitt „Logos“
  (`LogoSection.tsx`) je Verwendung:
  - aktuelles Logo als Bild oder „Kein Logo“, mit Typ, Abmessungen, Größe;
  - „Datei auswählen“ (PNG, SVG); nach Auswahl Prüfung durch den Server, bei Erfolg Vorschau
    (`data:`-Adresse in `<img>`), bei Fehler die Meldung am Feld (Texte aus spec US3);
  - nur beim Versicherungsschein: „Probedokument herunterladen (PDF)“ nutzt die ausgewählte Datei,
    sonst das gespeicherte Logo;
  - „Speichern“ (aktiv nach erfolgreicher Prüfung) und „Logo entfernen“, beide mit erneuter
    Anmeldung wie die übrigen Änderungen;
  - Feld „Höchstgröße für Logos (MB)“, 0,1 bis 2,0, mit eigenem „Speichern“.
- Meldungen deutsch, Fehler am Feld mit `aria-describedby`, Bilder mit Alternativtext.
