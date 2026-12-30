/**
 * Proposals of all trusted persons for those who decide on them (048 contracts/api.md, tag
 * office-proposals).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { PositionTemplateInput } from '../admin/positionTemplatesApi';
import type { PositionTemplate } from '../mandates/positionTemplates';

/** A proposal with the name of the trusted person. */
export type OfficeProposal = components['schemas']['OfficeProposal'];

/** One page of the proposals. */
export type ProposalPage = components['schemas']['ProposalPage'];

/** Which proposals the list shows. */
export type ProposalSelection = 'OPEN' | 'DECIDED';

/** Path of the proposals. */
const BASE = '/api/office/position-proposals';

/** Name of the window event after which the number in the menu is read again. */
export const PROPOSALS_CHANGED_EVENT = 'vera:proposals-changed';

/**
 * Loads a page of the proposals (048 FR-005).
 *
 * @param selection open or decided ones
 * @param page number of the page, from 0
 * @returns the page
 */
export function listProposals(selection: ProposalSelection, page: number): Promise<ProposalPage> {
  return apiRequest('GET', `${BASE}?status=${selection}&page=${String(page)}`);
}

/**
 * Counts the open proposals (048 FR-012).
 *
 * @returns the number
 */
export async function countOpenProposals(): Promise<number> {
  const answer = await apiRequest<components['schemas']['OpenProposalCount']>(
    'GET',
    `${BASE}/count`,
  );
  return answer.open;
}

/**
 * Loads the templates a proposal or free positions can be assigned to.
 *
 * @returns the valid templates
 */
export async function listAssignableTemplates(): Promise<readonly PositionTemplate[]> {
  const answer = await apiRequest<components['schemas']['PositionTemplates']>(
    'GET',
    `${BASE}/templates`,
  );
  return answer.templates;
}

/**
 * Sends a decision and tells the menu; also a refused one may mean that somebody was faster.
 *
 * @param id the proposal
 * @param step the last part of the path
 * @param body the decision
 * @returns the decided proposal
 */
async function decide(id: string, step: string, body: unknown): Promise<OfficeProposal> {
  try {
    return await apiRequest<OfficeProposal>(
      'POST',
      `${BASE}/${encodeURIComponent(id)}/${step}`,
      body,
    );
  } finally {
    window.dispatchEvent(new Event(PROPOSALS_CHANGED_EVENT));
  }
}

/**
 * Accepts a proposal as a new template (048 FR-006).
 *
 * @param id the proposal
 * @param template the properties, changed or not
 * @returns the decided proposal
 */
export function acceptProposal(
  id: string,
  template: PositionTemplateInput,
): Promise<OfficeProposal> {
  return decide(id, 'acceptance', template);
}

/**
 * Merges a proposal with a template that exists already (048 FR-007).
 *
 * @param id the proposal
 * @param templateId the template
 * @returns the decided proposal
 */
export function mergeProposal(id: string, templateId: string): Promise<OfficeProposal> {
  return decide(id, 'merge', { templateId });
}

/**
 * Refuses a proposal (048 FR-008).
 *
 * @param id the proposal
 * @param reason the reason
 * @returns the decided proposal
 */
export function rejectProposal(id: string, reason: string): Promise<OfficeProposal> {
  return decide(id, 'rejection', { reason });
}

/** Refusals after which the shown proposal is out of date. */
export const DECIDED_CODES: readonly string[] = ['PROPOSAL_DECIDED', 'NOT_FOUND'];

/** Messages by field and code, or by code alone. */
const PROBLEMS: Readonly<Record<string, string>> = {
  PROPOSAL_DECIDED: 'Über diesen Vorschlag wurde inzwischen entschieden.',
  NOT_FOUND: 'Diesen Vorschlag gibt es nicht mehr.',
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Aktionen in kurzer Zeit. Bitte versuchen Sie es später noch einmal.',
  SECURITY_EVENT_NOT_RECORDED: 'Die Änderung konnte nicht protokolliert werden und unterbleibt.',
  'title:DUPLICATE':
    'Diese Vorlage gibt es schon. Bitte brechen Sie ab und führen Sie den Vorschlag mit ihr zusammen.',
  'templates:TOO_MANY': 'Der Katalog fasst höchstens 2.000 Vorlagen.',
  'templateId:UNKNOWN': 'Diese Vorlage gibt es nicht mehr. Bitte wählen Sie eine andere.',
  'templateId:SUM_MISMATCH': 'Diese Vorlage gehört zu einer anderen Summe.',
  'reason:TOO_LONG': 'Die Begründung darf höchstens 500 Zeichen haben.',
  'reason:INVALID_CHARACTERS': 'Die Begründung enthält Zeichen, die nicht erlaubt sind.',
  VALIDATION_FAILED: 'Bitte prüfen Sie die Angaben.',
};

/**
 * Describes why a decision or the list failed.
 *
 * @param error the error
 * @returns the German message
 */
export function proposalProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const [first] = error.fieldErrors;
    const message =
      (first === undefined ? undefined : PROBLEMS[`${first.field}:${first.code}`]) ??
      PROBLEMS[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion war nicht möglich. Bitte erneut versuchen.';
}
