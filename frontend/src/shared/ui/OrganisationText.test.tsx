/**
 * Tests of the public details of the organisation (006 tasks.md T024; FR-010, research R10).
 */
import { render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { OrganisationProvider } from '../../app/OrganisationContext';
import { stubServer } from '../../test/session';
import { AccessContactBox, mailtoHref, OrganisationIntro, telHref } from './OrganisationText';

describe('OrganisationText', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('gibt Sonderzeichen wörtlich als Text aus', async () => {
    stubServer({
      'GET /api/organisation': {
        status: 200,
        body: {
          name: '<b>Verein</b> & „Freunde“ "der" Feuerwehr',
          shortName: 'Verein',
          accessContact: { label: 'Büro <i>Nord</i>', phone: '+49 911 123456' },
        },
      },
    });
    const { container } = render(
      <OrganisationProvider>
        <OrganisationIntro />
      </OrganisationProvider>,
    );

    expect(await screen.findByText('<b>Verein</b> & „Freunde“ "der" Feuerwehr')).toBeVisible();
    expect(screen.getByText('Büro <i>Nord</i>')).toBeVisible();
    expect(container.querySelector('b, i')).toBeNull();
    expect(screen.getByRole('link', { name: '+49 911 123456' })).toHaveAttribute(
      'href',
      'tel:+49911123456',
    );
  });

  it('zeigt ohne Organisation nichts', async () => {
    const requests = stubServer({ 'GET /api/organisation': { status: 204 } });
    const { container } = render(
      <OrganisationProvider>
        <OrganisationIntro />
      </OrganisationProvider>,
    );

    await vi.waitFor(() => {
      expect(requests).toHaveLength(1);
    });
    expect(container).toBeEmptyDOMElement();
  });

  it('verlinkt E-Mail und Telefon nur bei gültigem Format', () => {
    render(
      <AccessContactBox
        contact={{
          label: 'Geschäftsstelle',
          email: 'javascript:alert(1)//@example.org',
          phone: 'tel:1234',
        }}
      />,
    );

    expect(screen.getByRole('complementary', { name: 'Fragen zum Zugang' })).toBeVisible();
    expect(screen.queryByRole('link')).toBeNull();
    expect(screen.getByText(/javascript:alert/)).toBeVisible();
  });

  it('prüft die Formate wie der Server', () => {
    expect(mailtoHref('zugang@example.org')).toBe('mailto:zugang@example.org');
    expect(mailtoHref('zugang@example')).toBeUndefined();
    expect(mailtoHref('a b@example.org')).toBeUndefined();
    expect(mailtoHref('zugang@example.org?cc=x@example.org')).toBeUndefined();
    expect(mailtoHref(undefined)).toBeUndefined();
    expect(telHref('0911 / 123-45')).toBe('tel:091112345');
    expect(telHref('12')).toBeUndefined();
    expect(telHref('(((( ))))')).toBeUndefined();
    expect(telHref('0911;ext=1')).toBeUndefined();
  });

  it('zeigt das Programm-Logo neben dem Namen, nur als Bild (022 FR-007)', async () => {
    const checksum = 'b'.repeat(64);
    stubServer({
      'GET /api/organisation': {
        status: 200,
        body: {
          name: 'Beispielverein',
          shortName: 'BV',
          accessContact: { label: 'Büro', phone: '+49 911 123456' },
          programLogo: checksum,
        },
      },
    });
    render(
      <OrganisationProvider>
        <OrganisationIntro />
      </OrganisationProvider>,
    );

    const logo = await screen.findByRole('img', { name: 'Beispielverein' });
    expect(logo).toHaveAttribute('src', `/api/organisation/logo?v=${checksum}`);
    expect(screen.getByText('Beispielverein')).toBeVisible();
  });
});
