/** Tests of the choice of a mandate in the form of a question (050 US3, FR-005; contracts/ui.md). */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { FIRST_REQUEST, LIST, listLine, listPage } from '../../test/mandateList';
import { problem } from '../../test/questions';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { MandatePicker } from './MandatePicker';

/**
 * The picker with the state of a form around it.
 *
 * @returns the form
 */
function Form(): React.JSX.Element {
  const [value, setValue] = useState('');
  return (
    <form
      onSubmit={() => {
        throw new Error('sent');
      }}
    >
      <MandatePicker value={value} error={undefined} onChoose={setValue} />
      <output>{value}</output>
    </form>
  );
}

/**
 * Shows the picker.
 *
 * @param answers the changeable answers of the server
 * @returns the recorded requests
 */
function show(answers: Record<string, StubAnswer>): StubRequest[] {
  const requests = stubServer(answers);
  render(<Form />);
  return requests;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('MandatePicker', () => {
  it('bietet sofort die ersten Mandate an, auch gekündigte und archivierte', async () => {
    const requests = show({ [LIST]: listPage([listLine(10001)]) });

    await userEvent.selectOptions(await screen.findByLabelText('Mandat'), 'id-10001');

    expect(screen.getByRole('status')).toHaveTextContent('id-10001');
    expect(requests.map(({ body }) => body)).toEqual([{ ...FIRST_REQUEST, status: 'ALL' }]);
  });

  it('sucht mit der Eingabetaste, ohne das Formular zu senden, und verwirft die Auswahl', async () => {
    const answers = { [LIST]: listPage([listLine(10001)]) };
    const requests = show(answers);
    await userEvent.selectOptions(await screen.findByLabelText('Mandat'), 'id-10001');

    answers[LIST] = listPage([listLine(10007)]);
    await userEvent.type(screen.getByLabelText('Nummer oder Name'), ' 10007 {Enter}');

    expect(
      await screen.findByRole('option', { name: '10007, Versicherungsnehmer 10007' }),
    ).toBeInTheDocument();
    expect(screen.getByLabelText('Mandat')).toHaveValue('');
    expect(requests.at(-1)?.body).toMatchObject({ query: '10007', status: 'ALL' });
  });

  it('sucht mit „Suchen“ und sagt, wenn es keinen Treffer gibt', async () => {
    const answers = { [LIST]: listPage([listLine(10001)]) };
    show(answers);
    await screen.findByLabelText('Mandat');

    answers[LIST] = listPage([]);
    await userEvent.type(screen.getByLabelText('Nummer oder Name'), 'Niemand');
    await userEvent.click(screen.getByRole('button', { name: 'Suchen' }));

    expect(await screen.findByText('Kein Mandat gefunden.')).toBeVisible();
    expect(screen.queryByLabelText('Mandat')).toBeNull();
  });

  it('sagt, wenn nicht alle Treffer gezeigt werden', async () => {
    show({ [LIST]: listPage([listLine(10001), listLine(10002)], { totalItems: 320 }) });

    expect(
      await screen.findByText(
        'Es werden 2 von 320 Mandaten gezeigt. Bitte grenzen Sie die Suche ein.',
      ),
    ).toBeVisible();
  });

  it('weist einen Suchbegriff ab, der nichts finden kann', async () => {
    const requests = show({ [LIST]: listPage([listLine(10001)]) });
    await screen.findByLabelText('Mandat');
    await userEvent.type(screen.getByLabelText('Nummer oder Name'), '--{Enter}');

    expect(screen.getByLabelText('Nummer oder Name')).toHaveAccessibleDescription(/.+/);
    expect(requests).toHaveLength(1);
  });

  it('nennt einen Fehler beim Laden', async () => {
    show({ [LIST]: problem(500, 'INTERNAL') });

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        'Die Mandate konnten nicht geladen werden. Bitte später erneut versuchen.',
      );
    });
    expect(screen.getByRole('button', { name: 'Erneut versuchen' })).toBeVisible();
  });
});
