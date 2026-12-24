/**
 * Requests of the drafts of the mandate forms (025 contracts/api.md, tag drafts). Drafts live only
 * on the server; nothing is kept in the browser (FR-015).
 */
import type { components } from '../../shared/api/schema';
import { apiRequest } from '../../shared/api/client';

/** The forms with drafts (DraftForm). */
export type DraftForm = components['schemas']['DraftForm'];

/** Raw values of a form (DraftValues). */
export type DraftValues = Readonly<Record<string, string | boolean>>;

/** State of a draft as shown (DraftState). */
export type DraftState = components['schemas']['DraftState'];

/** A draft in the list (DraftSummary). */
export type DraftSummary = components['schemas']['DraftSummary'];

/** A draft with its values (Draft). */
export type Draft = Omit<components['schemas']['Draft'], 'values'> & {
  readonly values: DraftValues;
};

/** Numbers of drafts (DraftCount). */
export type DraftCount = components['schemas']['DraftCount'];

/** The target of a form: form, mandate and object, or new (025 FR-003). */
export interface DraftTarget {
  /** The form. */
  readonly form: DraftForm;
  /** The mandate; missing only when a mandate is created. */
  readonly mandateId?: string;
  /** The building, position or group; missing for a new one and for the mandate forms. */
  readonly objectId?: string;
}

/** Base path of the drafts. */
const DRAFTS = '/api/drafts';

/**
 * Saves the draft of a form target (FR-002).
 *
 * @param target form, mandate and object
 * @param values raw values of the form
 * @param baseVersion version of the mandate the input is based on
 * @returns ID and time of the save
 */
export function saveDraft(
  target: DraftTarget,
  values: DraftValues,
  baseVersion?: number,
): Promise<components['schemas']['DraftSaved']> {
  return apiRequest('PUT', DRAFTS, {
    form: target.form,
    mandateId: target.mandateId ?? null,
    objectId: target.objectId ?? null,
    baseVersion: baseVersion ?? null,
    values,
  });
}

/**
 * All own drafts, newest first (FR-006).
 *
 * @returns the drafts
 */
export async function listDrafts(): Promise<readonly DraftSummary[]> {
  const answer = await apiRequest<components['schemas']['DraftList']>('GET', DRAFTS);
  return answer.drafts;
}

/**
 * Numbers of own drafts (FR-005, FR-014).
 *
 * @returns the numbers
 */
export function countDrafts(): Promise<DraftCount> {
  return apiRequest<DraftCount>('GET', `${DRAFTS}/count`);
}

/**
 * An own draft with its values (FR-004).
 *
 * @param id the draft
 * @returns the draft
 */
export function getDraft(id: string): Promise<Draft> {
  return apiRequest<Draft>('GET', `${DRAFTS}/${encodeURIComponent(id)}`);
}

/**
 * Notes that the form was saved; a draft of a new mandate or object is bound to what was created
 * (FR-003, FR-007).
 *
 * @param id the draft
 * @param created the created mandate and object, for a new target
 * @param created.mandateId the created mandate or the mandate of the created object
 * @param created.objectId the created object
 */
export async function markDraftSaved(
  id: string,
  created?: { readonly mandateId: string; readonly objectId?: string },
): Promise<void> {
  await apiRequest(
    'POST',
    `${DRAFTS}/${encodeURIComponent(id)}/saved`,
    created === undefined
      ? {}
      : { mandateId: created.mandateId, objectId: created.objectId ?? null },
  );
}

/**
 * Removes an own draft for good (FR-006).
 *
 * @param id the draft
 */
export async function deleteDraft(id: string): Promise<void> {
  await apiRequest('DELETE', `${DRAFTS}/${encodeURIComponent(id)}`);
}

/**
 * Tells whether a draft of the list belongs to a target.
 *
 * @param draft the draft
 * @param target the target
 * @returns true for the same form, mandate and object
 */
export function isDraftOf(draft: DraftSummary, target: DraftTarget): boolean {
  return (
    draft.form === target.form &&
    (draft.mandateId ?? undefined) === target.mandateId &&
    (draft.objectId ?? undefined) === target.objectId
  );
}

/**
 * Tells whether a draft may be continued (FR-007).
 *
 * @param state the state
 * @returns true for open and saved drafts
 */
export function isContinuable(state: DraftState): boolean {
  return state === 'OPEN' || state === 'SAVED';
}

/**
 * The page that continues a draft (research R8): the form of a mandate, or the mandate page that
 * opens the dialog of a building, position or group.
 *
 * @param draft the draft
 * @returns the path with `?entwurf=<id>`
 */
export function draftPath(draft: DraftSummary): string {
  const query = `?entwurf=${encodeURIComponent(draft.id)}`;
  const mandate =
    draft.mandateId === null || draft.mandateId === undefined
      ? undefined
      : encodeURIComponent(draft.mandateId);
  if (draft.form === 'MANDATE_CREATE' || mandate === undefined) {
    return `/mandate/neu${query}`;
  }
  if (draft.form === 'MANDATE_EDIT') {
    return `/mandate/${mandate}/bearbeiten${query}`;
  }
  return `/mandate/${mandate}${query}`;
}
