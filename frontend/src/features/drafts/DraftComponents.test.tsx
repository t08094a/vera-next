/**
 * Tests of status line, offer and difference hint of drafts (025 FR-002, FR-004, FR-008).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { DraftDifference } from './DraftDifference';
import { DraftOffer } from './DraftOffer';
import { DraftStatus, draftStatusText } from './DraftStatus';

describe('DraftStatus', () => {
  it('zeigt Uhrzeit der Sicherung und Fehler', () => {
    render(<DraftStatus status={{ state: 'saved', savedAt: new Date('2026-12-23T13:05:00Z') }} />);
    expect(screen.getByText('Entwurf gesichert um 14:05')).toHaveAttribute('aria-live', 'polite');
    expect(draftStatusText({ state: 'failed' })).toContain('nicht gesichert');
    expect(draftStatusText({ state: 'limited' })).toContain('zu viele Sicherungen');
    expect(draftStatusText({ state: 'tooLarge' })).toContain('alte Entwürfe löschen');
    expect(draftStatusText({ state: 'idle' })).toBe('');
    expect(draftStatusText({ state: 'pending' })).toBe('Entwurf wird gesichert …');
  });
});

describe('DraftStatus', () => {
  it('sieht nur wie eine Warnung aus, wenn nichts gesichert ist (031 FR-009)', () => {
    const { rerender } = render(<DraftStatus status={{ state: 'pending' }} />);
    const line = screen.getByText('Entwurf wird gesichert …');
    expect(line).not.toHaveClass('warning');

    rerender(<DraftStatus status={{ state: 'failed' }} />);

    expect(line).toHaveTextContent('Entwurf nicht gesichert.');
    expect(line).toHaveClass('warning');
  });
});

describe('DraftOffer', () => {
  it('bietet Fortsetzen und Verwerfen an und nimmt den Fokus', async () => {
    const onContinue = vi.fn();
    const onDiscard = vi.fn(() => Promise.resolve());
    render(
      <DraftOffer
        savedAt="2026-12-23T13:05:00Z"
        mandateChanged={false}
        onContinue={onContinue}
        onDiscard={onDiscard}
      />,
    );

    expect(screen.getByRole('region')).toHaveTextContent(
      'Es gibt einen Entwurf vom 23.12.2026, 14:05 Uhr.',
    );
    expect(screen.getByRole('button', { name: 'Entwurf fortsetzen' })).toHaveFocus();
    expect(screen.queryByText(/Abweichende Felder/)).toBeNull();

    await userEvent.click(screen.getByRole('button', { name: 'Entwurf fortsetzen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Entwurf verwerfen' }));

    expect(onContinue).toHaveBeenCalledOnce();
    expect(onDiscard).toHaveBeenCalledOnce();
  });

  it('gibt den Fokus danach an die Überschrift des Formulars (031 FR-020)', () => {
    /**
     * A form with or without the offer.
     *
     * @param offer whether it is there
     * @returns the form
     */
    const form = (offer: boolean): React.JSX.Element => (
      <div role="dialog">
        <h2>Position ändern</h2>
        {offer && (
          <DraftOffer
            savedAt="2026-12-23T13:05:00Z"
            mandateChanged={false}
            onContinue={vi.fn()}
            onDiscard={() => Promise.resolve()}
          />
        )}
      </div>
    );
    const { rerender } = render(form(true));

    rerender(form(false));

    expect(screen.getByRole('heading', { name: 'Position ändern' })).toHaveFocus();
  });

  it('nennt eine Änderung des Mandats nach dem Entwurf', () => {
    render(
      <DraftOffer
        savedAt="2026-12-23T13:05:00Z"
        mandateChanged
        onContinue={vi.fn()}
        onDiscard={() => Promise.resolve()}
      />,
    );
    expect(
      screen.getByText(
        'Das Mandat wurde nach diesem Entwurf gespeichert. Abweichende Felder sind markiert.',
      ),
    ).toBeInTheDocument();
  });
});

describe('DraftDifference', () => {
  it('zeigt den gespeicherten Wert, leer als „leer“', () => {
    const { rerender } = render(<DraftDifference id="x" saved="0911 123" />);
    expect(screen.getByText('Gespeichert: 0911 123')).toBeInTheDocument();
    rerender(<DraftDifference id="x" saved="" />);
    expect(screen.getByText('Gespeichert: leer')).toBeInTheDocument();
  });
});
