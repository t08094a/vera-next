/**
 * Changes of the own profiles as bodies for the server (036 FR-003 to FR-005). They send everything
 * that stays, because a change replaces both lists.
 */
import {
  inputOf,
  type ListName,
  type OutputProfile,
  type OutputProfiles,
  type OutputProfilesInput,
} from './outputProfilesApi';

/** A profile in the form; a new one has no ID yet. */
export type ProfileDraft = Omit<OutputProfile, 'id'> & { readonly id?: string };

/**
 * Makes a profile the favourite of its list.
 *
 * @param profiles the stored profiles
 * @param list the list
 * @param id the profile
 * @returns the body
 */
export function withFavourite(
  profiles: OutputProfiles,
  list: ListName,
  id: string,
): OutputProfilesInput {
  const input = inputOf(profiles);
  return { ...input, [list]: { ...input[list], favouriteId: id } };
}

/**
 * Names the favourite after a profile was deleted: the first given one, if it was the favourite.
 *
 * @param profiles the stored profiles
 * @param list the list
 * @param id the deleted profile
 * @returns the favourite
 */
export function favouriteWithout(
  profiles: OutputProfiles,
  list: ListName,
  id: string,
): OutputProfile | undefined {
  const { favouriteId, profiles: all } = profiles[list];
  return favouriteId === id
    ? all.find(({ predefined }) => predefined)
    : all.find((one) => one.id === favouriteId);
}

/**
 * Deletes an own profile.
 *
 * @param profiles the stored profiles
 * @param list the list
 * @param id the profile
 * @returns the body
 */
export function withoutProfile(
  profiles: OutputProfiles,
  list: ListName,
  id: string,
): OutputProfilesInput {
  const input = inputOf(profiles);
  const favouriteId = favouriteWithout(profiles, list, id)?.id ?? profiles[list].favouriteId;
  const own = input[list].own.filter((one) => one.id !== id);
  return { ...input, [list]: { ...input[list], favouriteId, own } };
}

/** A changed profile with its place in the body. */
export interface ProfileChange {
  /** The body. */
  readonly input: OutputProfilesInput;
  /** Beginning of the field errors of this profile, for example `print.own[2].`. */
  readonly errorPath: string;
}

/**
 * Stores a new or changed profile; of a given one only the blank pages (FR-003).
 *
 * @param profiles the stored profiles
 * @param list the list
 * @param draft the profile from the form
 * @returns the body with the place of the profile
 */
export function withProfile(
  profiles: OutputProfiles,
  list: ListName,
  draft: ProfileDraft,
): ProfileChange {
  const input = inputOf(profiles);
  const { id = null, name, predefined, blankPages, parts } = draft;
  if (predefined && id !== null) {
    const others = input[list].blankPages.filter((one) => one !== id);
    const changed = blankPages ? [...others, id] : others;
    return {
      input: { ...input, [list]: { ...input[list], blankPages: changed } },
      errorPath: `${list}.blankPages`,
    };
  }
  const profile = { id, name, blankPages, parts };
  const { own } = input[list];
  const place = own.findIndex((one) => id !== null && one.id === id);
  const changed =
    place === -1 ? [...own, profile] : own.map((one, index) => (index === place ? profile : one));
  const index = place === -1 ? own.length : place;
  return {
    input: { ...input, [list]: { ...input[list], own: changed } },
    errorPath: `${list}.own[${String(index)}].`,
  };
}
