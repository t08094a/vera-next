/**
 * Tests of the area around a wide table (031 FR-010, FR-015).
 */
import { render, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { TableScroll } from './TableScroll';

describe('TableScroll', () => {
  it('ist mit der Tastatur erreichbar und benannt', () => {
    render(
      <TableScroll label="Tabelle der Konten">
        <table />
      </TableScroll>,
    );

    const area = screen.getByRole('region', { name: 'Tabelle der Konten' });
    expect(area).toHaveAttribute('tabindex', '0');
    expect(area).toHaveClass('table-scroll', { exact: true });
    expect(within(area).getByRole('table')).toBeInTheDocument();
  });

  it('nimmt eine Klasse für Besonderheiten eines Bereichs an', () => {
    render(
      <TableScroll label="Tabelle der Mandate" className="mandate-table">
        <table />
      </TableScroll>,
    );

    expect(screen.getByRole('region')).toHaveClass('table-scroll mandate-table', { exact: true });
  });
});
