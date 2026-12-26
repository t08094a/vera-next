/**
 * Tests of the choice of a letter (030 tasks.md T030; FR-011; contracts/ui.md: Schreiben).
 */
import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { LetterField, useLetterChoice } from './LetterField';
import * as photoResize from './photoResize';

/**
 * The field with its own choice.
 *
 * @returns the field
 */
function Field(): React.JSX.Element {
  const choice = useLetterChoice();
  return (
    <>
      <LetterField kind="termination" voluntary choice={choice} disabled={false} />
      <output>{choice.content === undefined ? 'nichts' : choice.content.type}</output>
    </>
  );
}

/**
 * Chooses a file without the filter of the browser.
 *
 * @param file the file
 */
function choose(file: File): void {
  fireEvent.change(screen.getByLabelText('Kündigungsschreiben (freiwillig)'), {
    target: { files: [file] },
  });
}

describe('LetterField', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('nennt Formate, Grenzen und was nicht hineingehört', () => {
    render(<Field />);

    const field = screen.getByLabelText('Kündigungsschreiben (freiwillig)');
    expect(field).toHaveAttribute('accept', 'application/pdf,image/jpeg,image/png');
    expect(field).toHaveAccessibleDescription(
      /PDF bis 20 Seiten oder ein Bild, höchstens 10 MB\..*als ein PDF scannen\..*keine Sterbeurkunde/,
    );
  });

  it('weist ein anderes Format am Feld ab und nimmt danach eine richtige Datei', async () => {
    render(<Field />);

    choose(new File(['x'], 'brief.docx', { type: 'application/msword' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Bitte ein PDF, JPEG oder PNG wählen.',
    );
    const field = screen.getByLabelText('Kündigungsschreiben (freiwillig)');
    expect(field).toHaveAccessibleDescription(/Bitte ein PDF, JPEG oder PNG wählen/);
    expect(field).toBeInvalid();
    expect(screen.getByText('nichts')).toBeVisible();

    choose(new File(['%PDF'], 'brief.pdf', { type: 'application/pdf' }));

    expect(await screen.findByText('Gewählt: brief.pdf')).toBeVisible();
    expect(screen.queryByRole('alert')).toBeNull();
    expect(screen.getByText('application/pdf')).toBeVisible();

    await userEvent.click(screen.getByRole('button', { name: 'Auswahl entfernen' }));
    expect(screen.queryByText('Gewählt: brief.pdf')).toBeNull();
    expect(screen.getByText('nichts')).toBeVisible();
  });

  it('nimmt nur die letzte Wahl, auch wenn ein früheres Bild später fertig ist', async () => {
    const done = new EventTarget();
    const shrinking = new Promise<Blob>((resolve) => {
      done.addEventListener('ready', () => {
        resolve(new Blob(['y'], { type: 'image/jpeg' }));
      });
    });
    vi.spyOn(photoResize, 'shrinkPhoto').mockReturnValue(shrinking);
    render(<Field />);

    choose(new File(['x'], 'bild.png', { type: 'image/png' }));
    expect(await screen.findByText('Datei wird geprüft …')).toBeVisible();
    choose(new File(['%PDF'], 'brief.pdf', { type: 'application/pdf' }));
    expect(await screen.findByText('Gewählt: brief.pdf')).toBeVisible();
    done.dispatchEvent(new Event('ready'));
    await shrinking;

    expect(screen.getByText('Gewählt: brief.pdf')).toBeVisible();
    expect(screen.getByText('application/pdf')).toBeVisible();
  });
});
