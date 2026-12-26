/**
 * Tests of the confirmation before irreversible actions (tasks.md T034, FR-072).
 */
import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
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
