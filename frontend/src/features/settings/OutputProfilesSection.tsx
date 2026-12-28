/**
 * Section „Druck- und PDF-Profile“ of the settings (036 FR-001 to FR-005; contracts/ui.md). Every
 * change sends both lists with the version read before; the server checks everything.
 */
import { useEffect, useId, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import {
  favouriteWithout,
  withFavourite,
  withoutProfile,
  withProfile,
  type ProfileDraft,
} from './outputProfileChanges';
import { OutputProfileForm, type ProfileRefusal } from './OutputProfileForm';
import { profileErrors, profilesProblemText } from './outputProfileProblems';
import {
  compositionText,
  getOutputProfiles,
  saveOutputProfiles,
  type ListName,
  type OutputProfile,
  type OutputProfiles,
  type OutputProfilesInput,
} from './outputProfilesApi';

/** Longest name of a profile; a copy keeps to it. */
const MAX_NAME = 60;

/** Added to the name of a copy. */
const COPY = ' (Kopie)';

/** Texts of a list. */
interface ListTexts {
  /** Its heading. */
  readonly heading: string;
  /** The button and the title for a new profile. */
  readonly create: string;
  /** The mark of the preselected profile. */
  readonly mark: string;
  /** What follows after the favourite is deleted, before the name. */
  readonly article: string;
}

/** The lists in their order. */
const LISTS: readonly (readonly [ListName, ListTexts])[] = [
  [
    'print',
    {
      heading: 'Druckprofile',
      create: 'Neues Druckprofil',
      mark: 'Favorit',
      article: 'der Favorit',
    },
  ],
  [
    'pdf',
    {
      heading: 'PDF-Profile',
      create: 'Neues PDF-Profil',
      mark: 'Standard',
      article: 'der Standard',
    },
  ],
];

/** The open form. */
interface Editing {
  /** The list of the profile. */
  readonly list: ListName;
  /** Title of the form. */
  readonly title: string;
  /** The profile to begin with. */
  readonly draft: ProfileDraft;
}

/** The profile that is to be deleted. */
interface Deleting {
  /** Its list. */
  readonly list: ListName;
  /** Texts of the list. */
  readonly texts: ListTexts;
  /** The profile. */
  readonly profile: OutputProfile;
}

/**
 * The section.
 *
 * @returns the section
 */
export function OutputProfilesSection(): React.JSX.Element {
  const id = useId();
  const [profiles, setProfiles] = useState<OutputProfiles>();
  const [message, setMessage] = useState<Result>();
  const [editing, setEditing] = useState<Editing>();
  const [deleting, setDeleting] = useState<Deleting>();
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    getOutputProfiles().then(
      (found) => {
        if (active) {
          setProfiles(found);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused('Die Profile konnten nicht geladen werden.'));
        }
      },
    );
    return () => {
      active = false;
    };
  }, []);

  /**
   * Stores a change made outside of the form.
   *
   * @param input the change
   * @param done the message afterwards
   */
  async function store(input: OutputProfilesInput, done: string): Promise<void> {
    if (saving) {
      return;
    }
    setSaving(true);
    setMessage(undefined);
    try {
      setProfiles(await saveOutputProfiles(input));
      setMessage(succeeded(done));
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        setMessage(refused(profilesProblemText(error)));
      }
    } finally {
      setSaving(false);
      setDeleting(undefined);
    }
  }

  /**
   * Stores the profile of the form.
   *
   * @param stored the profiles read before
   * @param list the list
   * @param draft the profile
   * @returns why not, or nothing if it is stored
   */
  async function storeDraft(
    stored: OutputProfiles,
    list: ListName,
    draft: ProfileDraft,
  ): Promise<ProfileRefusal | undefined> {
    const { input, errorPath } = withProfile(stored, list, draft);
    setMessage(undefined);
    try {
      setProfiles(await saveOutputProfiles(input));
      setMessage(succeeded('Das Profil ist gespeichert.'));
      setEditing(undefined);
      return undefined;
    } catch (error: unknown) {
      return { text: profilesProblemText(error), errors: profileErrors(error, errorPath) };
    }
  }

  return (
    <section aria-labelledby={`${id}-heading`}>
      <h2 id={`${id}-heading`}>Druck- und PDF-Profile</h2>
      <p>
        Ein Profil legt fest, welche Dokumente eines abgeschlossenen Versicherungsscheins in welcher
        Reihenfolge und wie oft ausgegeben werden.
      </p>
      <ResultMessage result={message} />
      {profiles !== undefined &&
        LISTS.map(([list, texts]) => (
          <ProfileList
            key={list}
            texts={texts}
            profiles={profiles[list].profiles}
            favouriteId={profiles[list].favouriteId}
            saving={saving}
            onFavourite={(profile) => {
              void store(withFavourite(profiles, list, profile.id), 'Das Profil ist gespeichert.');
            }}
            onEdit={(title, draft) => {
              setEditing({ list, title, draft });
            }}
            onDelete={(profile) => {
              setDeleting({ list, texts, profile });
            }}
          />
        ))}
      {profiles !== undefined && editing !== undefined && (
        <OutputProfileForm
          title={editing.title}
          draft={editing.draft}
          onSave={(draft) => storeDraft(profiles, editing.list, draft)}
          onCancel={() => {
            setEditing(undefined);
          }}
        />
      )}
      {profiles !== undefined && deleting !== undefined && (
        <ConfirmDialog
          title="Profil löschen"
          subject={deleting.profile.name}
          consequences={consequencesOf(profiles, deleting)}
          confirmLabel="Profil löschen"
          sending={saving}
          onCancel={() => {
            setDeleting(undefined);
          }}
          onConfirm={() => {
            void store(
              withoutProfile(profiles, deleting.list, deleting.profile.id),
              'Das Profil ist gelöscht.',
            );
          }}
        />
      )}
    </section>
  );
}

/**
 * Names what deleting leads to.
 *
 * @param profiles the stored profiles
 * @param deleting the profile
 * @returns the sentences
 */
function consequencesOf(profiles: OutputProfiles, deleting: Deleting): readonly string[] {
  const { list, texts, profile } = deleting;
  const next = favouriteWithout(profiles, list, profile.id);
  return [
    'Das Profil wird endgültig gelöscht.',
    ...(profiles[list].favouriteId === profile.id && next !== undefined
      ? [`Danach ist „${next.name}“ ${texts.article}.`]
      : []),
  ];
}

/** Properties of {@link ProfileList}. */
interface ProfileListProps {
  /** Texts of the list. */
  readonly texts: ListTexts;
  /** The given and own profiles. */
  readonly profiles: readonly OutputProfile[];
  /** The marked profile. */
  readonly favouriteId: string;
  /** Whether a change is being stored. */
  readonly saving: boolean;
  /** Makes a profile the favourite. */
  readonly onFavourite: (profile: OutputProfile) => void;
  /** Opens the form with a title and the profile to begin with. */
  readonly onEdit: (title: string, draft: ProfileDraft) => void;
  /** Asks whether to delete a profile. */
  readonly onDelete: (profile: OutputProfile) => void;
}

/**
 * One list with its profiles.
 *
 * @param props the properties
 * @returns the list
 */
function ProfileList(props: ProfileListProps): React.JSX.Element {
  const { texts, profiles, favouriteId, saving, onFavourite, onEdit, onDelete } = props;
  return (
    <>
      <h3>{texts.heading}</h3>
      <ul className="profile-list">
        {profiles.map((profile) => (
          <ProfileEntry
            key={profile.id}
            profile={profile}
            mark={texts.mark}
            marked={profile.id === favouriteId}
            saving={saving}
            onFavourite={() => {
              onFavourite(profile);
            }}
            onEdit={() => {
              onEdit(profile.name, profile);
            }}
            onCopy={() => {
              onEdit(texts.create, copyOf(profile));
            }}
            onDelete={() => {
              onDelete(profile);
            }}
          />
        ))}
      </ul>
      <button
        type="button"
        onClick={() => {
          onEdit(texts.create, {
            name: '',
            predefined: false,
            blankPages: false,
            parts: [{ document: 'CERTIFICATE', copies: 1 }],
          });
        }}
      >
        {texts.create}
      </button>
    </>
  );
}

/**
 * Takes a profile as a template for an own one (FR-003).
 *
 * @param profile the profile
 * @returns the new profile
 */
function copyOf(profile: OutputProfile): ProfileDraft {
  const { name, blankPages, parts } = profile;
  return {
    name: `${name.slice(0, MAX_NAME - COPY.length)}${COPY}`,
    predefined: false,
    blankPages,
    parts,
  };
}

/** Properties of {@link ProfileEntry}. */
interface ProfileEntryProps {
  /** The profile. */
  readonly profile: OutputProfile;
  /** The mark of the preselected profile. */
  readonly mark: string;
  /** Whether it is preselected. */
  readonly marked: boolean;
  /** Whether a change is being stored. */
  readonly saving: boolean;
  /** Preselects it from now on. */
  readonly onFavourite: () => void;
  /** Changes it. */
  readonly onEdit: () => void;
  /** Takes it as a template. */
  readonly onCopy: () => void;
  /** Asks whether to delete it. */
  readonly onDelete: () => void;
}

/**
 * A profile with its actions.
 *
 * @param props the properties
 * @returns the entry
 */
function ProfileEntry(props: ProfileEntryProps): React.JSX.Element {
  const { profile, mark, marked, saving, onFavourite, onEdit, onCopy, onDelete } = props;
  const actions: readonly (readonly [string, () => void])[] = [
    ...(marked ? [] : [[`Als ${mark}`, onFavourite] as const]),
    ['Bearbeiten', onEdit],
    ['Kopieren', onCopy],
    ...(profile.predefined ? [] : [['Löschen', onDelete] as const]),
  ];
  return (
    <li className="box">
      <p>
        <strong>{profile.name}</strong> {marked && <span className="badge">{mark}</span>}{' '}
        {profile.predefined && <span className="badge">vorgegeben</span>}
      </p>
      <p>{compositionText(profile)}</p>
      <div className="actions">
        {actions.map(([text, onClick]) => (
          <button
            key={text}
            type="button"
            aria-label={`${text}, ${profile.name}`}
            aria-disabled={saving}
            onClick={() => {
              if (!saving) {
                onClick();
              }
            }}
          >
            {text}
          </button>
        ))}
      </div>
    </li>
  );
}
