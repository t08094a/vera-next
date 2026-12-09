# Oberfläche: Organisation

Ergänzt [001 ui](../../001-mandatsverwaltung/contracts/) und die Verwaltung aus 002 bis 004.

| Ort | Änderung | Story |
|-----|----------|-------|
| `app/Layout` | Kopfzeile und Fenstertitel „VERA next – Kurzname“; ohne Organisation „VERA next“ | US2 |
| Anmeldeseite, `/konto-anlegen`, `/zugang-zuruecksetzen` | unter der Überschrift Name der Organisation und Kasten „Fragen zum Zugang“ mit Bezeichnung, E-Mail, Telefon | US2 |
| `features/admin/AdminNav` | erster Eintrag „Organisation“; solange sie fehlt mit Hinweispunkt | US1 |
| `features/admin/OrganisationPage` (neu) | Formular Name, Kurzname, Kontakt; Fehler je Feld; Anzeige „zuletzt geändert am … von …“; Speichern verlangt bei Bedarf erneute Anmeldung (wie 003); bei `STALE_VERSION` Hinweis und Neuladen | US1, US3 |
| `features/admin/OrganisationPage`, Abschnitt Verlauf | Liste der Änderungen mit alten und neuen Werten, neueste zuerst | US3 |
| `features/admin/AdminNav`, `OrganisationPage` | nach Änderung durch einen anderen Administrator Hinweis mit Link und Hinweispunkt; auf der Seite „Angaben geprüft“ (`POST /api/admin/organisation/review`), danach kein Hinweis bis zur nächsten Änderung (R-19) | US3 |
| `features/admin/InvitationsPage` | bei `ORGANISATION_MISSING` Hinweis „Zuerst die Organisation anlegen“ mit Link; Schaltfläche gesperrt | US1 |

Regeln: Ausgabe nur als Text; `mailto:`/`tel:` nur nach erneuter Formatprüfung (research R10);
Formular prüft clientseitig nur zur Bedienung, maßgeblich ist der Server.
