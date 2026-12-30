/** Tests of the proposal in the position form (048 US1, FR-001 to FR-003, FR-019; contracts/ui.md). */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { GRUBBER_ID, TEMPLATES } from '../../test/positionTemplates';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { PositionForm } from './PositionForm';
import type { Position } from './positionsApi';

/** Label of the box. */
const BOX = 'Für alle Vertrauenspersonen vorschlagen';

/** A stored free position. */
const FREE = {
  id: 'p'.repeat(22),
  kind: 'GENERAL',
  insuredSum: 'deadStock',
  title: 'Hofkran',
  amount: '100.00',
  quantity: '1',
  value: '100.00',
} as Position;

/** Request that creates a position. */
const CREATE = `POST /api/mandates/${MANDATE_ID}/positions`;

/** Request that changes the position. */
const CHANGE = `PUT /api/mandates/${MANDATE_ID}/positions/${FREE.id}`;

/** Request of the state of the position. */
const STATE = `GET /api/mandates/${MANDATE_ID}/positions/${FREE.id}/template`;

/** A draft of the position in which the box was ticked. */
const DRAFT = {
  id: 'DDDDDDDDDDDDDDDDDDDDDD',
  form: 'POSITION',
  mandateId: MANDATE_ID,
  objectId: FREE.id,
  state: 'OPEN',
  savedAt: '2026-12-23T13:05:00Z',
};

/** Answers of a server that keeps the draft. */
const DRAFT_WITH_BOX: Readonly<Record<string, StubAnswer>> = {
  'GET /api/drafts': { status: 200, body: { drafts: [DRAFT] } },
  [`GET /api/drafts/${DRAFT.id}`]: {
    status: 200,
    body: {
      ...DRAFT,
      baseVersion: 0,
      mandateChanged: false,
      values: { proposeTemplate: 'yes' },
    },
  },
};

/**
 * Opens the form.
 *
 * @param position the position to change, if any
 * @param extra answers
 * @returns the recorded requests
 */
function open(
  position?: Position,
  extra: Readonly<Record<string, StubAnswer>> = {},
): StubRequest[] {
  const requests = stubServer({
    'GET /api/position-templates': { status: 200, body: { templates: TEMPLATES } },
    [CREATE]: { status: 200, body: testMandate() },
    [CHANGE]: { status: 200, body: testMandate() },
    ...extra,
  });
  render(
    <PositionForm
      mandate={testMandate()}
      position={position}
      onDone={vi.fn()}
      onCancel={vi.fn()}
    />,
  );
  return requests;
}

/**
 * The input of a saved position.
 *
 * @param requests the recorded requests
 * @param call the request
 * @returns the input
 */
async function sent(requests: readonly StubRequest[], call: string): Promise<unknown> {
  await vi.waitFor(() => {
    expect(requests.some((request) => request.call === call)).toBe(true);
  });
  return (requests.find((request) => request.call === call)?.body as { position: unknown })
    .position;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Vorschlag im Positionsformular', () => {
  it('schlägt eine neue freie Position nur mit Haken vor und sagt, wer den Titel liest', async () => {
    const requests = open();
    await userEvent.type(await screen.findByLabelText('Titel *'), 'Hofkran');
    await userEvent.type(screen.getByLabelText('Betrag je Stück in Euro *'), '100');
    const box = screen.getByRole('checkbox', { name: BOX });
    expect(box).not.toBeChecked();
    expect(box).toHaveAccessibleDescription(
      /Geschäftsführer und Administratoren sehen Titel.*keine Namen von Mitgliedern/,
    );
    await userEvent.click(box);
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(await sent(requests, CREATE)).toMatchObject({ title: 'Hofkran', proposeTemplate: true });
  });

  it('sendet ohne Haken keinen Vorschlag', async () => {
    const requests = open();
    await userEvent.type(await screen.findByLabelText('Titel *'), 'Hofkran');
    await userEvent.type(screen.getByLabelText('Betrag je Stück in Euro *'), '100');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(await sent(requests, CREATE)).not.toHaveProperty('proposeTemplate');
  });

  it('bietet mit einer Vorlage keinen Haken an und vergisst einen gesetzten', async () => {
    const requests = open();
    await userEvent.click(await screen.findByRole('checkbox', { name: BOX }));
    await userEvent.type(await screen.findByLabelText('Vorlage suchen'), 'Grubber');
    await userEvent.click(screen.getByRole('button', { name: /^Grubber/ }));
    expect(screen.queryByRole('checkbox', { name: BOX })).not.toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Betrag je Stück in Euro *'), '100');
    await userEvent.type(screen.getByLabelText('Fabrikat *'), 'Muster');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    const input = await sent(requests, CREATE);
    expect(input).toMatchObject({ templateId: GRUBBER_ID });
    expect(input).not.toHaveProperty('proposeTemplate');
  });

  it('schlägt eine vorhandene freie Position vor', async () => {
    const requests = open(FREE);
    await userEvent.click(await screen.findByRole('checkbox', { name: BOX }));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(await sent(requests, CHANGE)).toMatchObject({ proposeTemplate: true });
  });

  it('nennt einen offenen Vorschlag statt des Hakens', async () => {
    open(FREE, { [STATE]: { status: 200, body: { proposed: true } } });

    expect(
      await screen.findByText(
        'Diese Position ist für alle vorgeschlagen. Die Entscheidung steht noch aus.',
      ),
    ).toBeVisible();
    expect(screen.queryByRole('checkbox', { name: BOX })).not.toBeInTheDocument();
  });

  it('nennt die Vorlage einer zugeordneten Position', async () => {
    open(FREE, { [STATE]: { status: 200, body: { templateId: GRUBBER_ID, proposed: false } } });

    expect(await screen.findByText('Aus der Vorlage „Grubber“')).toBeVisible();
    expect(screen.queryByRole('checkbox', { name: BOX })).not.toBeInTheDocument();
  });

  it.each([
    ['inzwischen zugeordnet', { templateId: GRUBBER_ID, proposed: false }],
    ['inzwischen vorgeschlagen', { proposed: true }],
  ])('speichert einen fortgesetzten Entwurf mit Haken ohne Vorschlag: %s', async (_, state) => {
    const requests = open(FREE, {
      [STATE]: { status: 200, body: state },
      ...DRAFT_WITH_BOX,
    });
    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Speichern' }));

    expect(await sent(requests, CHANGE)).not.toHaveProperty('proposeTemplate');
  });

  it('bietet den Haken an, wenn der Stand nicht zu laden ist', async () => {
    open(FREE, { [STATE]: { status: 500, body: { status: 500, code: 'INTERNAL' } } });

    expect(await screen.findByRole('checkbox', { name: BOX })).toBeVisible();
  });

  it.each([
    ['ALREADY_PROPOSED', /bereits für alle vorgeschlagen/],
    ['ALREADY_ASSIGNED', /gehört inzwischen zu einer Vorlage/],
  ])('erklärt die Ablehnung %s', async (code, text) => {
    open(FREE, { [CHANGE]: { status: 409, body: { status: 409, code } } });
    await userEvent.click(await screen.findByRole('checkbox', { name: BOX }));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(await screen.findByText(text)).toBeVisible();
  });
});
