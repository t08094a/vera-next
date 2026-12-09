/** Tests of the bank line (007 T026, FR-006, FR-007). */
import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { BankInfo } from './BankInfo';

describe('BankInfo', () => {
  it('zeigt Name, Ort und BIC mit Quelle', () => {
    render(
      <BankInfo
        lookup={{
          kind: 'bank',
          bank: { name: 'Commerzbank Köln', place: 'Köln', bic: 'COBADEFFXXX' },
        }}
      />,
    );

    expect(screen.getByText(/Commerzbank Köln, Köln · COBADEFFXXX/)).toBeVisible();
    expect(screen.getByText(/Quelle: Deutsche Bundesbank/)).toBeVisible();
  });

  it('zeigt Namen wörtlich als Text, ohne Markup', () => {
    const { container } = render(
      <BankInfo
        lookup={{ kind: 'bank', bank: { name: '<b>Bank</b>', place: 'Ort', bic: null } }}
      />,
    );

    expect(screen.getByText(/<b>Bank<\/b>, Ort/)).toBeVisible();
    expect(container.querySelector('b')).toBeNull();
    expect(container.textContent).not.toContain('·');
  });

  it('weist auf unbekannte Bankleitzahl hin und zeigt sonst nichts', () => {
    const { container, rerender } = render(<BankInfo lookup={{ kind: 'unknown' }} />);
    expect(
      screen.getByText('Bank unbekannt, bitte IBAN mit dem Mitglied abgleichen'),
    ).toBeVisible();

    rerender(<BankInfo lookup={{ kind: 'none' }} />);
    expect(container).toBeEmptyDOMElement();
  });
});
