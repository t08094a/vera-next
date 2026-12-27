/**
 * Tests of the choice of the reference day (027 US2; FR-018, FR-019; contracts/ui.md).
 */
import { useState } from 'react';
import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { ContributionOverview, ContributionYear } from './contributionApi';
import { ReferenceDateChoice } from './ReferenceDateChoice';
import type { ReferenceChoice } from './referenceDay';

/**
 * A fiscal year.
 *
 * @param label the calendar year
 * @param change values that replace the defaults
 * @returns the year
 */
function year(label: string, change: Partial<ContributionYear> = {}): ContributionYear {
  return {
    start: `${label}-01-01`,
    end: `${label}-12-31`,
    label,
    premiumRate: { perMille: '0.6', validFrom: '2025-01-01', validUntil: null, note: null },
    reductionCutoff: `${label}-02-28`,
    formatVersions: ['pain.008.001.08'],
    runs: [],
    ...change,
  };
}

/** The answer of the server in January 2027. */
const OVERVIEW: ContributionOverview = {
  today: '2027-01-15',
  earliestReferenceDate: '2026-01-01',
  suggestedReferenceDate: '2026-12-31',
  earliestDueDate: '2027-01-19',
  latestDueDate: '2027-02-14',
  creditor: null,
  remittanceExample: '',
  creditorNotice: null,
  creditorChecked: true,
  fiscalYears: [year('2027'), year('2026')],
};

/**
 * Shows the choice with its own state.
 *
 * @param overview the answer of the server
 * @param refused whether the server refused the day
 * @returns called with every change
 */
function show(overview: ContributionOverview = OVERVIEW, refused = false) {
  const changed = vi.fn<(choice: ReferenceChoice) => void>();

  /**
   * Keeps the choice like the page.
   *
   * @returns the choice
   */
  function Page(): React.JSX.Element {
    const [choice, setChoice] = useState<ReferenceChoice>({ kind: 'today' });
    return (
      <ReferenceDateChoice
        overview={overview}
        choice={choice}
        refused={refused}
        onChange={(next) => {
          changed(next);
          setChoice(next);
        }}
      />
    );
  }

  render(<Page />);
  return changed;
}

describe('ReferenceDateChoice', () => {
  it('wählt „Heute“ vor und nennt Wirtschaftsjahr, Prämiensatz und Stichtag', () => {
    show();

    expect(screen.getByRole('group', { name: 'Welcher Stand soll zählen?' })).toBeVisible();
    expect(screen.getByRole('radio', { name: 'Heute (15.01.2027)' })).toBeChecked();
    expect(
      screen.getByText('Wirtschaftsjahr 2027').closest('[aria-live="polite"]'),
    ).toHaveTextContent(
      'Eingezogen wird für das Wirtschaftsjahr 2027 (01.01.2027 bis 31.12.2027).',
    );
    expect(screen.getByText(/Prämiensatz 0,6 ‰/)).toBeVisible();
    expect(screen.queryByLabelText('Stand vom')).toBeNull();
  });

  it('schlägt den letzten Tag des vorigen Jahres vor, mit Grenzen vom Server, per Tastatur', async () => {
    const changed = show();

    await userEvent.tab();
    await userEvent.keyboard('{ArrowDown}');

    expect(changed).toHaveBeenCalledWith({ kind: 'day', day: '2026-12-31' });
    const day = screen.getByLabelText('Stand vom');
    expect(day).toHaveValue('2026-12-31');
    expect(day).toHaveAttribute('min', '2026-01-01');
    expect(day).toHaveAttribute('max', '2027-01-15');
    expect(screen.getByText('Wirtschaftsjahr 2026')).toBeVisible();
    expect(screen.getByText('Stichtag für Reduzierungen: 28.02.2026')).toBeVisible();
    expect(screen.getByText(/um im Januar noch den Beitrag/)).toBeVisible();
  });

  it('meldet einen Tag außerhalb am Feld und nennt dann kein Wirtschaftsjahr', async () => {
    show();
    await userEvent.click(screen.getByRole('radio', { name: 'Bestimmter Tag' }));
    const day = screen.getByLabelText('Stand vom');

    for (const outside of ['2025-12-31', '2027-01-16']) {
      fireEvent.change(day, { target: { value: outside } });
      expect(day).toHaveAttribute('aria-invalid', 'true');
      expect(day).toHaveAccessibleDescription(
        /Bitte einen Tag zwischen 01\.01\.2026 und heute wählen\./,
      );
      expect(screen.queryByText(/^Wirtschaftsjahr/)).toBeNull();
    }
    fireEvent.change(day, { target: { value: '2026-01-01' } });
    expect(day).not.toHaveAttribute('aria-invalid');
    expect(screen.getByText('Wirtschaftsjahr 2026')).toBeVisible();
  });

  it('zeigt die Abweisung des Servers am Feld', async () => {
    show(OVERVIEW, true);
    await userEvent.click(screen.getByRole('radio', { name: 'Bestimmter Tag' }));

    expect(screen.getByLabelText('Stand vom')).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByText(/Bitte einen Tag zwischen/)).toBeVisible();
  });

  it('erklärt einen Stichtag nach dem gewählten Tag', () => {
    show();

    expect(
      screen.getByText(
        'Der Stichtag 28.02.2027 liegt nach dem gewählten Tag. Es zählt nur die Summe am gewählten Tag.',
      ),
    ).toBeVisible();
  });

  it('nennt fehlenden Prämiensatz und fehlenden Stichtag', () => {
    show({
      ...OVERVIEW,
      fiscalYears: [year('2027', { premiumRate: null, reductionCutoff: null }), year('2026')],
    });

    expect(screen.getByText(/kein Prämiensatz hinterlegt/)).toHaveClass('warning');
    expect(screen.getByText(/kein Stichtag für Reduzierungen hinterlegt/)).toHaveClass('warning');
  });
});
