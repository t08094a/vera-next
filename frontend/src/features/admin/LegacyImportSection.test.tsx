/**
 * Tests of the section „Import aus dem Altsystem“ (spec 024 tasks.md T025; FR-001,
 * contracts/ui.md).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import { LegacyImportSection } from './LegacyImportSection';

/** Path of the switch. */
const PATH = '/api/admin/organisation/legacy-import';

/** The switch while it is off. */
const OFF = { enabled: false, keyConfigured: true, version: 0 };

describe('LegacyImportSection', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('schaltet nach erneuter Anmeldung ein und nennt die letzte Änderung', async () => {
    const requests = stubServer({
      [`GET ${PATH}`]: { status: 200, body: OFF },
      [`PUT ${PATH}`]: {
        status: 200,
        body: {
          enabled: true,
          keyConfigured: true,
          version: 1,
          lastChangedAt: '2026-12-23T10:00:00Z',
          lastChangedBy: 'admin.a',
        },
      },
    });
    render(<LegacyImportSection renewed onRenewalNeeded={vi.fn()} />);

    await userEvent.click(
      await screen.findByRole('checkbox', { name: 'Import aus dem Altsystem eingeschaltet' }),
    );

    expect(await screen.findByRole('status')).toHaveTextContent('eingeschaltet');
    expect(requests.find((r) => r.call === `PUT ${PATH}`)?.body).toEqual({
      enabled: true,
      version: 0,
    });
    expect(screen.getByText(/von admin\.a/)).toBeVisible();
  });

  it('sperrt den Schalter ohne erneute Anmeldung', async () => {
    stubServer({ [`GET ${PATH}`]: { status: 200, body: OFF } });
    render(<LegacyImportSection renewed={false} onRenewalNeeded={vi.fn()} />);

    expect(
      await screen.findByRole('checkbox', { name: 'Import aus dem Altsystem eingeschaltet' }),
    ).toBeDisabled();
    expect(screen.getByText('Zum Ändern bitte zuerst erneut anmelden.')).toBeVisible();
  });

  it('sperrt den Schalter, wenn im Betrieb kein Schlüssel hinterlegt ist', async () => {
    stubServer({ [`GET ${PATH}`]: { status: 200, body: { ...OFF, keyConfigured: false } } });
    render(<LegacyImportSection renewed onRenewalNeeded={vi.fn()} />);

    expect(await screen.findByRole('note')).toHaveTextContent(
      'Im Betrieb ist kein Schlüssel hinterlegt.',
    );
    expect(
      screen.getByRole('checkbox', { name: 'Import aus dem Altsystem eingeschaltet' }),
    ).toBeDisabled();
  });

  it('meldet eine abgelaufene erneute Anmeldung', async () => {
    const renewal = vi.fn();
    stubServer({
      [`GET ${PATH}`]: { status: 200, body: OFF },
      [`PUT ${PATH}`]: {
        status: 403,
        body: { status: 403, code: 'REAUTHENTICATION_REQUIRED' },
      },
    });
    render(<LegacyImportSection renewed onRenewalNeeded={renewal} />);

    await userEvent.click(
      await screen.findByRole('checkbox', { name: 'Import aus dem Altsystem eingeschaltet' }),
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('erneut an');
    expect(renewal).toHaveBeenCalled();
  });
});
