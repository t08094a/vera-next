/**
 * Tests of the fields of the cutoffs for reductions (027 US4; FR-006; contracts/ui.md).
 */
import { useState } from 'react';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ReductionCutoffFields, type CutoffDraft } from './ReductionCutoffFields';

/** The cutoff VERA ships with. */
const SHIPPED: CutoffDraft = {
  key: 0,
  month: '2',
  day: '',
  validFrom: '2000-01-01',
  validUntil: '',
  note: '',
};

/** Called with the inputs after every change. */
const reported = vi.fn<(cutoffs: readonly CutoffDraft[]) => void>();

/**
 * The fields with their state, as the page keeps it.
 *
 * @param props the properties
 * @param props.initial the first inputs
 * @param props.errors the errors by field
 * @returns the fields
 */
function Fields(props: {
  readonly initial: readonly CutoffDraft[];
  readonly errors?: Readonly<Record<string, string>>;
}): React.JSX.Element {
  const [cutoffs, setCutoffs] = useState(props.initial);
  return (
    <ReductionCutoffFields
      cutoffs={cutoffs}
      errors={props.errors ?? {}}
      onChange={(changed) => {
        reported(changed);
        setCutoffs(changed);
      }}
    />
  );
}

describe('ReductionCutoffFields', () => {
  afterEach(() => {
    reported.mockReset();
  });

  it('zeigt den letzten Tag im Februar und lässt einen festen Tag wählen', async () => {
    render(<Fields initial={[SHIPPED]} />);

    expect(screen.getByRole('group', { name: 'Stichtag für Reduzierungen' })).toHaveTextContent(
      'Reduzierungen, die nach diesem Tag gelten, senken den Beitrag des laufenden Wirtschaftsjahres nicht. Erhöhungen zählen immer. Ein neuer Stichtag gilt ab dem Wirtschaftsjahr, das in seinem Zeitraum beginnt.',
    );
    const row = screen.getByRole('group', { name: 'Stichtag 1' });
    expect(within(row).getByLabelText('Monat')).toHaveDisplayValue('Februar');
    expect(within(row).getByLabelText('Tag')).toHaveDisplayValue('letzter Tag');
    expect(within(row).getByLabelText('Tag').querySelectorAll('option')).toHaveLength(32);

    await userEvent.selectOptions(within(row).getByLabelText('Monat'), 'März');
    await userEvent.selectOptions(within(row).getByLabelText('Tag'), '31');
    await userEvent.type(within(row).getByLabelText('Gültig bis (leer = offen)'), '2027-12-31');
    await userEvent.type(within(row).getByLabelText('Vermerk (freiwillig)'), 'Satzung');

    expect(reported).toHaveBeenLastCalledWith([
      {
        key: 0,
        month: '3',
        day: '31',
        validFrom: '2000-01-01',
        validUntil: '2027-12-31',
        note: 'Satzung',
      },
    ]);
  });

  it('fügt Einträge hinzu und entfernt sie, aber nie den letzten', async () => {
    render(<Fields initial={[SHIPPED]} />);
    expect(screen.queryByRole('button', { name: /entfernen/ })).toBeNull();

    await userEvent.click(screen.getByRole('button', { name: 'Stichtag hinzufügen' }));

    const next = `${String(new Date().getFullYear() + 1)}-01-01`;
    const added = screen.getByRole('group', { name: 'Stichtag 2' });
    expect(within(added).getByLabelText('Gültig ab')).toHaveValue(next);
    const both = reported.mock.lastCall?.[0] ?? [];
    expect(new Set(both.map((cutoff) => cutoff.key)).size).toBe(2);

    await userEvent.click(screen.getByRole('button', { name: 'Stichtag 1 entfernen' }));

    expect(reported).toHaveBeenLastCalledWith([both[1]]);
    expect(screen.queryByRole('button', { name: /entfernen/ })).toBeNull();
  });

  it('erlaubt höchstens 50 Einträge', () => {
    const many = Array.from({ length: 50 }, (_, key) => ({ ...SHIPPED, key }));
    render(<Fields initial={many} />);

    expect(screen.getByRole('button', { name: 'Stichtag hinzufügen' })).toBeDisabled();
  });

  it('nennt Fehler am Feld des richtigen Eintrags', () => {
    render(
      <Fields
        initial={[SHIPPED, { ...SHIPPED, key: 7 }]}
        errors={{ 'cutoff-7.day': 'Diesen Tag gibt es nicht.', reductionCutoffs: 'Zu viele.' }}
      />,
    );

    const second = screen.getByRole('group', { name: 'Stichtag 2' });
    expect(within(second).getByLabelText('Tag')).toHaveAccessibleDescription(
      'Diesen Tag gibt es nicht.',
    );
    expect(within(second).getByLabelText('Tag')).toBeInvalid();
    expect(
      within(screen.getByRole('group', { name: 'Stichtag 1' })).getByLabelText('Tag'),
    ).toBeValid();
    expect(screen.getByText('Zu viele.')).toBeVisible();
  });
});
