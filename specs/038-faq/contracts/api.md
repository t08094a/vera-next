# API-Delta 038 (openapi.yaml → 1.39.0)

- `GET /api/organisation/faq`: Rolle TRUSTED_PERSON. 200 `Faq`; 401; 403.
- `GET /api/admin/organisation/faq`: Rolle ADMINISTRATOR. 200 `AdminFaq` (Version 0 und ohne `lastChangedAt`, solange die
  mitgelieferten Fragen gelten); 401; 403.
- `PUT /api/admin/organisation/faq`: Rolle ADMINISTRATOR, erneute Anmeldung. Body `FaqChange`. 200 `AdminFaq`; 400; 401; 403
  `REAUTHENTICATION_REQUIRED` oder Rolle; 409 `STALE_VERSION`; 413; 422 mit den Fehlercodes aus
  [data-model.md](../data-model.md). Ohne Unterschied: 200 ohne neue Version.

```yaml
FaqEntry: { required: [topic, question, answer] }
Faq: { required: [entries] }
AdminFaq: { required: [entries, version], lastChangedAt?, lastChangedBy? }
FaqChange: { required: [entries, version] }
```

`OrganisationHistoryEntry.changes[].field`: zusätzlich `FAQ`.
