import { render, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { testMandate } from '../../test/mandates';
import { DepreciationPlans } from './DepreciationPlan';
import type { Mandate } from './mandateFormValues';

/** The ID of the single item. */
const ITEM = 'i'.repeat(22);

/**
 * A mandate with the plan of example 1 of issue #92 on 29.11.2026.
 *
 * @param vatDeductible „optierend“
 * @returns the mandate
 */
function withPlan(vatDeductible: boolean | null = null): Mandate {
  const mandate = testMandate();
  const rows = [
    ['2022', '14000.00', false, '126000.00', '14000.00'],
    ['2023', '14000.00', false, '112000.00', '28000.00'],
    ['2024', '14000.00', false, '98000.00', '42000.00'],
    ['2025', '14000.00', false, '84000.00', '56000.00'],
    ['2026', '14000.00', false, '70000.00', '70000.00'],
    ['2027', '14000.00', false, '56000.00', '84000.00'],
    ['2028', '6000.00', true, '50000.00', '90000.00'],
  ] as const;
  return {
    ...mandate,
    content: { ...mandate.content, vatDeductible },
    positions: [
      {
        id: ITEM,
        kind: 'GENERAL',
        insuredSum: 'deadStockSingleItems',
        title: 'Mähdrescher',
        amount: '140000.00',
        quantity: '1',
        value: '140000.00',
        hasPhoto: false,
      },
    ],
    depreciation: {
      today: {
        date: '2026-11-29',
        deadStockSingleItems: '70000.00',
        precautionaryCover: '72000.00',
      },
      plans: [
        {
          positionId: ITEM,
          firstDepreciationOn: '2022-01-01',
          rules: {
            valueLimit: '50000.00',
            outsideSharePercent: '50',
            depreciationPercent: '10',
            floor: '50000.00',
          },
          rows: rows.map(([year, amount, capped, insuredSum, precautionaryTotal]) => ({
            from: `${year}-01-01`,
            amount,
            capped,
            insuredSum,
            precautionaryTotal,
          })),
        },
      ],
    },
  };
}

describe('Abschreibung der Einzelstücke (019 US2)', () => {
  it('zeigt je Plan die Tabelle, gekappte Zeile und die heute geltende Zeile', () => {
    render(<DepreciationPlans mandate={withPlan()} />);

    const section = screen.getByRole('region', { name: 'Abschreibung der Einzelstücke' });
    expect(within(section).getByRole('heading', { name: /Mähdrescher/ })).toBeVisible();
    expect(within(section).getByText(/Erste Abschreibung zum 01\.01\.2022/)).toBeVisible();
    expect(within(section).getByText(/10 % je Kalenderjahr, Untergrenze 50\.000 €/)).toBeVisible();
    const table = within(section).getByRole('table');
    for (const header of [
      'ab',
      'Abschreibung',
      'Versicherungssumme',
      'in die Vorsorge (kumuliert)',
    ]) {
      expect(within(table).getByRole('columnheader', { name: header })).toBeVisible();
    }
    const rows = within(table).getAllByRole('row');
    expect(rows).toHaveLength(8);
    expect(rows[7]).toHaveTextContent('6.000,00 € (gekappt)');
    expect(rows[7]).toHaveTextContent('50.000,00 €');
    expect(rows[7]).toHaveTextContent('90.000,00 €');
    expect(rows[5]).toHaveAttribute('aria-current', 'date');
    expect(rows[5]).toHaveTextContent('01.01.2026');
  });

  it('kennzeichnet bei optierend netto', () => {
    render(<DepreciationPlans mandate={withPlan(true)} />);
    expect(screen.getByText(/Beträge netto/)).toBeVisible();
  });

  it('zeigt ohne Plan nichts', () => {
    const { container } = render(<DepreciationPlans mandate={testMandate()} />);
    expect(container).toBeEmptyDOMElement();
  });
});
