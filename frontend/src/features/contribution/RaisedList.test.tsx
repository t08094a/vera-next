/**
 * Tests of the list of mandates with a higher contribution basis (027 US3; FR-009; contracts/ui.md).
 */
import { render, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { ContributionRaisedEntry } from './contributionApi';
import { RaisedList, RaisedSheet } from './RaisedList';

/** What the list needs of a preview. */
const PREVIEW = {
  fiscalYear: { start: '2026-01-01', end: '2026-12-31', label: '2026' },
  referenceDate: '2026-12-31',
  reductionCutoff: '2026-02-28',
};

/**
 * An entry.
 *
 * @param mandateNumber the mandate number
 * @param payment how the contribution is paid
 * @returns the entry
 */
function entry(
  mandateNumber: number,
  payment: ContributionRaisedEntry['payment'],
): ContributionRaisedEntry {
  return {
    mandateNumber,
    policyholder: 'Erika Mustermann',
    totalInsuredSum: '120000.00',
    contributionBasis: '150000.00',
    contribution: '90.00',
    payment,
  };
}

/** One entry per kind of payment. */
const ENTRIES = [
  entry(30012, 'DIRECT_DEBIT'),
  entry(30013, 'CASH'),
  entry(30014, 'INVALID_BANK_ACCOUNT'),
];

describe('RaisedList', () => {
  it('erklärt die höhere Summe und zeigt beide Summen, Beitrag und Art der Zahlung', () => {
    render(<RaisedList preview={{ ...PREVIEW, raised: ENTRIES }} />);

    expect(
      screen.getByText(
        'Diese Mandate wurden nach dem 28.02.2026 reduziert. Für den Beitrag zählt noch die Summe vom Stichtag.',
      ),
    ).toBeVisible();
    expect(screen.getAllByRole('columnheader').map((cell) => cell.textContent)).toEqual([
      'Mandat',
      'Versicherungsnehmer',
      'Gesamtsumme am 31.12.2026',
      'Beitragsrelevante Summe',
      'Beitrag',
      'Zahlung',
    ]);
    expect(document.querySelectorAll('th.amount')).toHaveLength(3);
    expect(document.querySelectorAll('td.amount')).toHaveLength(9);
    const rows = screen.getAllByRole('row').slice(1);
    expect(
      rows.map((row) =>
        within(row)
          .getAllByRole('cell')
          .map((cell) => cell.textContent),
      ),
    ).toEqual([
      ['30012', 'Erika Mustermann', '120.000,00 €', '150.000,00 €', '90,00 €', 'Lastschrift'],
      ['30013', 'Erika Mustermann', '120.000,00 €', '150.000,00 €', '90,00 €', 'Barzahler'],
      [
        '30014',
        'Erika Mustermann',
        '120.000,00 €',
        '150.000,00 €',
        '90,00 €',
        'Bankverbindung unvollständig',
      ],
    ]);
  });

  it('sagt, wenn bei allen Mandaten die Gesamtsumme zählt', () => {
    render(<RaisedList preview={{ ...PREVIEW, raised: [] }} />);

    expect(
      screen.getByText('Keine. Bei allen Mandaten zählt die Gesamtsumme am gewählten Tag.'),
    ).toBeVisible();
    expect(screen.queryByRole('table')).toBeNull();
  });
});

describe('RaisedSheet', () => {
  it('trägt Überschrift, Erklärung, Vermerk und Tabelle', () => {
    const { container } = render(<RaisedSheet preview={{ ...PREVIEW, raised: ENTRIES }} />);

    const sheet = container.querySelector('.print-sheet');
    expect(sheet).toHaveTextContent('Beitrag 2026: Mandate mit höherer beitragsrelevanter Summe');
    expect(sheet).toHaveTextContent('nach dem 28.02.2026 reduziert');
    expect(sheet).toHaveTextContent('Vertraulich – nur für den Beitragseinzug, danach vernichten');
    expect(sheet?.querySelectorAll('tbody tr')).toHaveLength(3);
  });
});
