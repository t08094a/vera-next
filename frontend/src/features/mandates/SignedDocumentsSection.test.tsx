/**
 * Tests of the section „Unterschriebene Dokumente“ and its dialogs (044 tasks.md T013, T016, T020;
 * FR-001 to FR-021; contracts/ui.md).
 */
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import * as saving from '../../shared/ui/saveFile';
import type { Mandate } from './mandateFormValues';
import type { SignedDocument } from './signedDocumentsApi';
import { SignedDocumentsSection } from './SignedDocumentsSection';

/** Path of the documents. */
const PATH = `/api/mandates/${MANDATE_ID}/documents`;

/** A signed certificate. */
const CERTIFICATE: SignedDocument = {
  id: 'C'.repeat(22),
  kind: 'CERTIFICATE',
  versionNumber: 2,
  label: null,
  mediaType: 'application/pdf',
  bytes: 419_430,
  storedAt: '2026-12-28T23:30:00Z',
  removable: true,
  removableUntil: null,
};

/** Two closed versions, the newest first. */
const VERSIONS = [
  { number: 2, validFrom: '2027-01-01', lifted: false },
  { number: 1, validFrom: '2026-01-01', lifted: false },
];

/**
 * The answer with documents.
 *
 * @param documents the documents
 * @param extra fields to change
 * @returns the answer
 */
function list(documents: readonly SignedDocument[], extra: object = {}): StubAnswer {
  return { status: 200, body: { addable: true, versions: VERSIONS, documents, ...extra } };
}

/**
 * Renders the section.
 *
 * @param answers the answers of the server
 * @param mandate the mandate
 * @returns the recorded requests
 */
function show(
  answers: Readonly<Record<string, StubAnswer>>,
  mandate: Mandate = testMandate(),
): StubRequest[] {
  const requests = stubServer(answers);
  render(<SignedDocumentsSection mandate={mandate} />);
  return requests;
}

/** Opens the dialog for storing. */
async function openDialog(): Promise<void> {
  await userEvent.click(await screen.findByRole('button', { name: 'Dokument ablegen' }));
}

/** Chooses a PDF. */
async function choosePdf(): Promise<void> {
  fireEvent.change(screen.getByLabelText('Datei'), {
    target: { files: [new File(['%PDF'], 'scan.pdf', { type: 'application/pdf' })] },
  });
  await screen.findByText('Gewählt: scan.pdf');
}

/**
 * The details sent with a file.
 *
 * @param request the request
 * @returns the parsed JSON
 */
async function details(request: StubRequest | undefined): Promise<unknown> {
  const part = (request?.body as FormData).get('details') as Blob;
  return JSON.parse(await part.text()) as unknown;
}

describe('SignedDocumentsSection', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('listet Dokumente mit Art, Version, Format, Tag in Berlin und Aktionen', async () => {
    show({
      [`GET ${PATH}`]: list([
        CERTIFICATE,
        {
          ...CERTIFICATE,
          id: 'O'.repeat(22),
          kind: 'OTHER',
          label: 'Vollmacht',
          versionNumber: null,
          mediaType: 'image/jpeg',
          removable: false,
        },
      ]),
    });

    expect(
      await screen.findByRole('button', { name: 'Versicherungsschein, Version 2 (PDF, 0,4 MB)' }),
    ).toBeVisible();
    expect(screen.getAllByText('abgelegt am 29.12.2026')).toHaveLength(2);
    expect(screen.getByRole('button', { name: 'Vollmacht (Bild, 0,4 MB)' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Vollmacht herunterladen' })).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Vollmacht entfernen' })).toBeNull();
    expect(screen.queryByText(/möglich bis/)).toBeNull();
  });

  it('nennt die leere Liste und bietet ohne Frist kein Ablegen an', async () => {
    show({ [`GET ${PATH}`]: list([], { addable: false }) });

    expect(await screen.findByText('Noch kein unterschriebenes Dokument abgelegt.')).toBeVisible();
    expect(screen.queryByRole('button')).toBeNull();
  });

  it('meldet eine nicht geladene Liste und lädt sie auf Wunsch erneut', async () => {
    const requests = show({ [`GET ${PATH}`]: { status: 503, body: { code: 'X' } } });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die unterschriebenen Dokumente konnten nicht geladen werden.',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Erneut laden' }));
    await waitFor(() => {
      expect(requests).toHaveLength(2);
    });
  });

  it('legt einen Versicherungsschein zur letzten Version ab und meldet es mit Fokus', async () => {
    const requests = show({
      [`GET ${PATH}`]: list([]),
      [`POST ${PATH}`]: { status: 201, body: CERTIFICATE },
    });

    await openDialog();
    const dialog = screen.getByRole('alertdialog', { name: 'Unterschriebenes Dokument ablegen' });
    expect(within(dialog).getByLabelText('Art')).toHaveValue('CERTIFICATE');
    expect(within(dialog).getByLabelText('Version')).toHaveValue('2');
    expect(within(dialog).queryByRole('option', { name: 'keine Zuordnung' })).toBeNull();
    expect(within(dialog).queryByText(/24 Stunden/)).toBeNull();
    const save = within(dialog).getByRole('button', { name: 'Dokument speichern' });
    expect(save).toBeDisabled();
    await choosePdf();
    await userEvent.click(save);

    const message = await screen.findByText('Das Dokument ist abgelegt.');
    expect(message).toHaveFocus();
    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(
      screen.getByRole('button', { name: /^Versicherungsschein, Version 2 \(/ }),
    ).toBeVisible();
    // No further reading access for the list.
    expect(requests.map((request) => request.call)).toEqual([`GET ${PATH}`, `POST ${PATH}`]);
    expect(await details(requests[1])).toEqual({
      kind: 'CERTIFICATE',
      versionNumber: 2,
      label: null,
      confirmed: false,
    });
  });

  it('verlangt bei Sonstiges eine Bezeichnung; die Version bleibt freiwillig', async () => {
    const requests = show({
      [`GET ${PATH}`]: list([]),
      [`POST ${PATH}`]: {
        status: 422,
        body: {
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'label', code: 'INVALID_CHARACTERS' }],
        },
      },
    });

    await openDialog();
    await userEvent.selectOptions(screen.getByLabelText('Art'), 'Sonstiges');
    expect(screen.getByLabelText('Version')).toHaveValue('');
    await userEvent.selectOptions(
      screen.getByLabelText('Version'),
      'Version 1, gültig ab 01.01.2026',
    );
    await choosePdf();
    const save = screen.getByRole('button', { name: 'Dokument speichern' });
    expect(save).toBeDisabled();
    await userEvent.type(screen.getByLabelText('Bezeichnung'), ' Vollmacht ');
    await userEvent.click(save);

    // Everything entered and the chosen file stay.
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Bezeichnung enthält unzulässige Zeichen.',
    );
    expect(screen.getByLabelText('Bezeichnung')).toBeInvalid();
    expect(screen.getByLabelText('Bezeichnung')).toHaveValue(' Vollmacht ');
    expect(screen.getByText('Gewählt: scan.pdf')).toBeVisible();
    expect(save).toBeEnabled();
    expect(await details(requests[1])).toMatchObject({ label: 'Vollmacht', versionNumber: 1 });
  });

  it('zeigt eine abgewiesene Datei am Feld und andere Gründe unter dem Formular', async () => {
    const answers: Record<string, StubAnswer> = {
      [`GET ${PATH}`]: list([]),
      [`POST ${PATH}`]: {
        status: 422,
        body: { code: 'VALIDATION_FAILED', errors: [{ field: 'file', code: 'PAGES' }] },
      },
    };
    show(answers);

    await openDialog();
    await choosePdf();
    const save = screen.getByRole('button', { name: 'Dokument speichern' });
    await userEvent.click(save);
    expect(await screen.findByRole('alert')).toHaveTextContent('Das PDF hat mehr als 20 Seiten.');
    expect(screen.getByLabelText('Datei')).toBeInvalid();
    expect(screen.queryByText('Gewählt: scan.pdf')).toBeNull();

    answers[`POST ${PATH}`] = { status: 409, body: { code: 'DOCUMENT_LIMIT' } };
    await choosePdf();
    await userEvent.click(save);
    expect(await screen.findByRole('alert')).toHaveTextContent(
      /bereits 200 Dokumente oder zusammen 200 MB/,
    );
    expect(screen.getByText('Gewählt: scan.pdf')).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it('kennzeichnet eine aufgehobene Version und wählt die letzte geltende vor', async () => {
    const versions = VERSIONS.map((version) => ({ ...version, lifted: version.number === 2 }));
    show({ [`GET ${PATH}`]: list([], { versions }) });

    await openDialog();

    expect(screen.getByLabelText('Version')).toHaveValue('1');
    expect(
      screen.getByRole('option', { name: 'Version 2, gültig ab 01.01.2027 (aufgehoben)' }),
    ).toBeEnabled();
  });

  it('bietet ohne abgeschlossene Version keinen Versicherungsschein an', async () => {
    show({ [`GET ${PATH}`]: list([], { versions: [] }) });

    await openDialog();

    const kind = screen.getByLabelText('Art');
    expect(kind).toHaveValue('SEPA_MANDATE');
    expect(kind).toHaveAccessibleDescription(/erst ablegen, wenn eine Version abgeschlossen ist/);
    expect(screen.queryByRole('option', { name: 'Versicherungsschein' })).toBeNull();
    expect(screen.queryByLabelText('Version')).toBeNull();
  });

  it('warnt am archivierten Mandat und bestätigt beim Ablegen', async () => {
    const requests = show(
      {
        [`GET ${PATH}`]: list([]),
        [`POST ${PATH}`]: {
          status: 201,
          body: { ...CERTIFICATE, removableUntil: '2026-12-30T13:05:00Z' },
        },
      },
      testMandate({ status: 'ARCHIVED' }),
    );

    await openDialog();
    expect(screen.getByText(/nur 24 Stunden lang entfernen/)).toBeVisible();
    await choosePdf();
    await userEvent.click(screen.getByRole('button', { name: 'Dokument speichern' }));

    expect(await screen.findByText('möglich bis 30.12.2026, 14:05 Uhr')).toBeVisible();
    expect(await details(requests[1])).toMatchObject({ confirmed: true });
  });

  it('holt die Bestätigung nach, wenn das Mandat inzwischen archiviert wurde', async () => {
    const answers: Record<string, StubAnswer> = {
      [`GET ${PATH}`]: list([]),
      [`POST ${PATH}`]: {
        status: 422,
        body: { code: 'VALIDATION_FAILED', errors: [{ field: 'confirmed', code: 'REQUIRED' }] },
      },
    };
    const requests = show(answers);

    await openDialog();
    await choosePdf();
    const save = screen.getByRole('button', { name: 'Dokument speichern' });
    await userEvent.click(save);
    expect(await screen.findByRole('alert')).toHaveTextContent(/inzwischen archiviert/);
    expect(screen.getByText(/nur 24 Stunden lang entfernen/)).toBeVisible();

    answers[`POST ${PATH}`] = { status: 201, body: CERTIFICATE };
    await userEvent.click(save);
    expect(await screen.findByText('Das Dokument ist abgelegt.')).toHaveFocus();
    expect(await details(requests[1])).toMatchObject({ confirmed: false });
    expect(await details(requests[2])).toMatchObject({ confirmed: true });
  });

  it('entfernt erst nach der Rückfrage und meldet es mit Fokus', async () => {
    const remove = `DELETE ${PATH}/${CERTIFICATE.id}`;
    const requests = show({
      [`GET ${PATH}`]: list([CERTIFICATE]),
      [remove]: { status: 204 },
    });

    await userEvent.click(
      await screen.findByRole('button', { name: 'Versicherungsschein, Version 2 entfernen' }),
    );
    const dialog = screen.getByRole('alertdialog', { name: 'Dokument entfernen' });
    expect(dialog).toHaveTextContent('Versicherungsschein, Version 2');
    expect(dialog).toHaveTextContent('Die Datei wird gelöscht.');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Abbrechen' }));
    expect(requests).toHaveLength(1);
    await userEvent.click(
      screen.getByRole('button', { name: 'Versicherungsschein, Version 2 entfernen' }),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Dokument entfernen' }));

    expect(await screen.findByText('Das Dokument ist entfernt.')).toHaveFocus();
    expect(screen.getByText('Noch kein unterschriebenes Dokument abgelegt.')).toBeVisible();
    expect(requests.map((request) => request.call)).toEqual([`GET ${PATH}`, remove]);
  });

  it('lädt herunter; ein verschwundenes Dokument wird gemeldet und die Liste neu geladen', async () => {
    const save = vi.spyOn(saving, 'saveFile').mockImplementation(() => undefined);
    const file = `GET ${PATH}/${CERTIFICATE.id}`;
    const answers: Record<string, StubAnswer> = {
      [`GET ${PATH}`]: list([CERTIFICATE]),
      [file]: { status: 200, body: {} },
    };
    const requests = show(answers);
    const button = await screen.findByRole('button', {
      name: 'Versicherungsschein, Version 2 herunterladen',
    });

    await userEvent.click(button);
    await waitFor(() => {
      expect(save).toHaveBeenCalledWith(expect.anything(), 'Dokument-10042');
    });
    answers[file] = { status: 429, body: { code: 'USAGE_LIMIT_EXCEEDED' } };
    await userEvent.click(button);
    expect(await screen.findByRole('alert')).toHaveTextContent(/Zu viele Abrufe/);
    answers[file] = { status: 404, body: { code: 'NOT_FOUND' } };
    answers[`GET ${PATH}`] = list([]);
    await userEvent.click(button);

    expect(await screen.findByText('Dieses Dokument ist nicht mehr vorhanden.')).toBeVisible();
    expect(await screen.findByText('Noch kein unterschriebenes Dokument abgelegt.')).toBeVisible();
    expect(requests.filter((request) => request.call === `GET ${PATH}`)).toHaveLength(2);
  });

  it('öffnet die Vorschau mit Art, Mandat, Version und Tag', async () => {
    show({
      [`GET ${PATH}`]: list([CERTIFICATE]),
      [`GET ${PATH}/${CERTIFICATE.id}`]: { status: 404, body: { code: 'NOT_FOUND' } },
    });

    await userEvent.click(
      await screen.findByRole('button', { name: 'Versicherungsschein, Version 2 (PDF, 0,4 MB)' }),
    );

    const preview = await screen.findByRole('dialog', { name: /Versicherungsschein/ });
    expect(preview).toHaveTextContent('Mandat 10042');
    expect(preview).toHaveTextContent('Version 2');
    expect(preview).toHaveTextContent('abgelegt am 29.12.2026');
    expect(await within(preview).findByText(/nicht mehr vorhanden/)).toBeVisible();
  });
});
