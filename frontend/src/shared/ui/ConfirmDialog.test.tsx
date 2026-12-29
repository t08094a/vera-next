/**
 * Tests of the confirmation before irreversible actions (tasks.md T034, FR-072).
 */
import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { ConfirmDialog } from './ConfirmDialog';

/**
 * Renders the dialog of an exclusion.
 *
 * @returns the two callbacks
 */
function renderExclusion(): { onConfirm: () => void; onCancel: () => void } {
  const onConfirm = vi.fn();
  const onCancel = vi.fn();
  render(
    <ConfirmDialog
      title="Ausschluss wegen Nichtzahlung"
      mandateNumber="10042"
      policyholder="Erika Mustermann"
      consequences={[
        'Das Mandat wird sofort und endgültig archiviert.',
        'Keine Änderung oder Rücknahme möglich.',
      ]}
      confirmLabel="Endgültig ausschließen"
      onConfirm={onConfirm}
      onCancel={onCancel}
    />,
  );
  return { onConfirm, onCancel };
}

describe('ConfirmDialog', () => {
  it('nennt Mandatsnummer, Versicherungsnehmer und die Folgen', () => {
    renderExclusion();

    const dialog = screen.getByRole('alertdialog', { name: 'Ausschluss wegen Nichtzahlung' });
    expect(dialog).toHaveTextContent('10042');
    expect(dialog).toHaveTextContent('Erika Mustermann');
    expect(dialog).toHaveTextContent('Das Mandat wird sofort und endgültig archiviert.');
    expect(dialog).toHaveTextContent('Keine Änderung oder Rücknahme möglich.');
  });

  it('steht über der gesperrten Seite (031 FR-011)', () => {
    renderAbovePage(
      <ConfirmDialog
        title="Position löschen"
        consequences={[]}
        confirmLabel="Position löschen"
        onConfirm={vi.fn()}
        onCancel={vi.fn()}
      />,
    );

    expectPageLocked(screen.getByRole('alertdialog', { name: 'Position löschen' }));
  });

  it('zeigt eine Bestätigung ohne weitere Angabe als endgültige Aktion (031 FR-012)', () => {
    renderExclusion();

    expect(screen.getByRole('button', { name: 'Endgültig ausschließen' })).toHaveClass('danger', {
      exact: true,
    });
  });

  it('zeigt eine umkehrbare Bestätigung als Hauptaktion (031 FR-012)', () => {
    render(
      <ConfirmDialog
        title="Konto entsperren"
        consequences={[]}
        confirmLabel="Konto entsperren"
        reversible
        onConfirm={vi.fn()}
        onCancel={vi.fn()}
      />,
    );

    expect(screen.getByRole('button', { name: 'Konto entsperren' })).toHaveClass('primary', {
      exact: true,
    });
    expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
  });

  it('hat „Abbrechen“ voreingestellt', () => {
    renderExclusion();

    expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
  });

  it('bricht mit der Eingabetaste ab', async () => {
    const { onConfirm, onCancel } = renderExclusion();

    await userEvent.keyboard('{Enter}');

    expect(onCancel).toHaveBeenCalledOnce();
    expect(onConfirm).not.toHaveBeenCalled();
  });

  it('bricht in einer Auswahl nicht mit der Eingabetaste ab, sonst ginge die Eingabe verloren', () => {
    const cancel = vi.fn();
    render(
      <ConfirmDialog
        title="Dokument ablegen"
        consequences={[]}
        confirmLabel="Speichern"
        onConfirm={vi.fn()}
        onCancel={cancel}
      >
        <select aria-label="Art">
          <option>Eins</option>
        </select>
      </ConfirmDialog>,
    );

    fireEvent.keyDown(screen.getByLabelText('Art'), { key: 'Enter' });
    expect(cancel).not.toHaveBeenCalled();
    fireEvent.keyDown(screen.getByLabelText('Art'), { key: 'Escape' });
    expect(cancel).toHaveBeenCalledOnce();
  });

  it('bestätigt nicht mit der Eingabetaste, auch wenn die Bestätigung den Fokus hat', async () => {
    const { onConfirm, onCancel } = renderExclusion();
    screen.getByRole('button', { name: 'Endgültig ausschließen' }).focus();

    await userEvent.keyboard('{Enter}');

    expect(onConfirm).not.toHaveBeenCalled();
    expect(onCancel).toHaveBeenCalledOnce();
  });

  it('bricht mit Escape ab', async () => {
    const { onConfirm, onCancel } = renderExclusion();

    await userEvent.keyboard('{Escape}');

    expect(onCancel).toHaveBeenCalledOnce();
    expect(onConfirm).not.toHaveBeenCalled();
  });

  it('bestätigt nur über die eigens beschriftete Schaltfläche', async () => {
    const { onConfirm, onCancel } = renderExclusion();

    await userEvent.click(screen.getByRole('button', { name: 'Endgültig ausschließen' }));

    expect(onConfirm).toHaveBeenCalledOnce();
    expect(onCancel).not.toHaveBeenCalled();
  });

  it('bricht über die Schaltfläche ab', async () => {
    const { onConfirm, onCancel } = renderExclusion();

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(onCancel).toHaveBeenCalledOnce();
    expect(onConfirm).not.toHaveBeenCalled();
  });

  it('lässt sich während des Sendens weder abbrechen noch erneut bestätigen', () => {
    const cancel = vi.fn();
    render(
      <ConfirmDialog
        title="Schreiben ersetzen"
        consequences={[]}
        confirmLabel="Schreiben speichern"
        sending
        onConfirm={vi.fn()}
        onCancel={cancel}
      />,
    );

    fireEvent.keyDown(screen.getByRole('alertdialog'), { key: 'Escape' });
    fireEvent.keyDown(screen.getByRole('alertdialog'), { key: 'Enter' });

    expect(cancel).not.toHaveBeenCalled();
    expect(screen.getByRole('status')).toHaveTextContent('Wird gespeichert …');
    for (const button of screen.getAllByRole('button')) {
      expect(button).toBeDisabled();
    }
  });

  it('enthält kein Formular, das mit der Eingabetaste abgeschickt werden könnte', () => {
    renderExclusion();

    expect(document.querySelector('form')).toBeNull();
    for (const button of screen.getAllByRole('button')) {
      expect(button).toHaveAttribute('type', 'button');
    }
  });
});
