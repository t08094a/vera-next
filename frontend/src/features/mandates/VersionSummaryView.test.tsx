/**
 * Test of the summary of a version: the name of the policyholder field by field (028).
 */
import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { VersionSummaryView } from './VersionSummaryView';

describe('VersionSummaryView', () => {
  it('nennt Firma, Vorname und Nachname einzeln (028 contracts/ui.md)', () => {
    render(
      <VersionSummaryView
        summary={{
          positions: [],
          groups: [],
          buildings: [],
          values: [
            { field: 'policyholder.company', before: null, after: 'Huber GbR' },
            { field: 'policyholder.firstName', before: 'Hans', after: null },
            { field: 'policyholder.lastName', before: 'Huber', after: 'Maier' },
          ],
          totals: { before: '100.00', after: '100.00' },
        }}
      />,
    );

    const shown = screen.getAllByRole('listitem').map((item) => item.textContent);
    expect(shown).toEqual(['Firma: – → Huber GbR', 'Vorname: Hans → –', 'Nachname: Huber → Maier']);
  });
});
