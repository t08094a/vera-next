/** Profiles for printing and PDF as a server without own ones answers them (036 data-model.md). */
import type { OutputProfiles } from '../features/settings/outputProfilesApi';

/** The given profiles, nothing changed yet. */
export const GIVEN_PROFILES: OutputProfiles = {
  version: 0,
  print: {
    favouriteId: 'complete',
    profiles: [
      {
        id: 'complete',
        name: 'Gesamtausdruck',
        predefined: true,
        blankPages: false,
        parts: [
          { document: 'CERTIFICATE', copies: 3 },
          { document: 'CONTENTS', copies: 2 },
        ],
      },
      {
        id: 'single',
        name: 'Einzeldruck',
        predefined: true,
        blankPages: false,
        parts: [
          { document: 'CERTIFICATE', copies: 1 },
          { document: 'CONTENTS', copies: 1 },
        ],
      },
    ],
  },
  pdf: {
    favouriteId: 'certificate-and-contents',
    profiles: [
      {
        id: 'certificate-and-contents',
        name: 'Versicherungsschein und Inhalt',
        predefined: true,
        blankPages: false,
        parts: [
          { document: 'CERTIFICATE', copies: 1 },
          { document: 'CONTENTS', copies: 1 },
        ],
      },
    ],
  },
};

/** The same with an own profile for printing, which is the favourite and has blank pages. */
export const OWN_PROFILES: OutputProfiles = {
  ...GIVEN_PROFILES,
  version: 4,
  print: {
    favouriteId: 'own-1',
    profiles: [
      ...GIVEN_PROFILES.print.profiles,
      {
        id: 'own-1',
        name: 'Für das Büro',
        predefined: false,
        blankPages: true,
        parts: [
          { document: 'CERTIFICATE', copies: 2 },
          { document: 'CONTENTS', copies: 1 },
        ],
      },
    ],
  },
};
