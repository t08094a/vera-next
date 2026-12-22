/**
 * Tests of the download of the document of a version (spec 021 FR-013, FR-015).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import { DocumentDownload } from './DocumentDownload';

/** Path of the document of version 2. */
const PATH = '/api/mandates/m-1/versions/2/document';

describe('DocumentDownload', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('lädt das gespeicherte Dokument und speichert es als Datei', async () => {
    const created = vi.fn(() => 'blob:dokument');
    Object.assign(URL, { createObjectURL: created, revokeObjectURL: vi.fn() });
    const requests = stubServer({ [`GET ${PATH}`]: { status: 200, body: {} } });
    render(<DocumentDownload mandateId="m-1" mandateNumber={10042} number={2} label="Dokument" />);

    await userEvent.click(screen.getByRole('button', { name: 'Dokument' }));

    await vi.waitFor(() => {
      expect(created).toHaveBeenCalled();
    });
    expect(requests.some((r) => r.call === `GET ${PATH}`)).toBe(true);
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('meldet ein beschädigtes Dokument (FR-015)', async () => {
    stubServer({
      [`GET ${PATH}`]: { status: 409, body: { status: 409, code: 'DOCUMENT_DAMAGED' } },
    });
    render(<DocumentDownload mandateId="m-1" number={2} label="Dokument" />);

    await userEvent.click(screen.getByRole('button', { name: 'Dokument' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Dokument beschädigt, bitte Administrator informieren.',
    );
  });

  it('meldet ein fehlendes Dokument', async () => {
    stubServer({});
    render(<DocumentDownload mandateId="m-1" number={2} label="Dokument" />);

    await userEvent.click(screen.getByRole('button', { name: 'Dokument' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('kein Dokument vorhanden');
  });
});
