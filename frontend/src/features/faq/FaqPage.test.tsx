/**
 * Tests of the page „Häufige Fragen“ for trusted persons (038 US1, FR-002 to FR-004;
 * contracts/ui.md; plan T-F1).
 */
import { screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { holdAnswer, renderPage, stubServer, type StubAnswer } from '../../test/session';
import { FaqPage } from './FaqPage';

/** The address of the questions. */
const FAQ = 'GET /api/organisation/faq';

/**
 * Renders the page with an answer of the server.
 *
 * @param faq the answer to the request of the questions
 */
async function show(faq: StubAnswer): Promise<void> {
  stubServer({
    'GET /api/auth/session': {
      status: 200,
      body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['TRUSTED_PERSON'] },
    },
    [FAQ]: faq,
  });
  await renderPage(<FaqPage />, 'Häufige Fragen');
}

/**
 * The folded question with this text.
 *
 * @param question the question
 * @returns the element
 */
async function folded(question: string): Promise<HTMLElement> {
  const details = (await screen.findByText(question)).closest('details');
  if (details === null) {
    throw new Error(`„${question}“ is not in a details element`);
  }
  return details;
}

describe('FaqPage (038 US1)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('fasst Fragen je Thema zusammen, in der Reihenfolge der Verwaltung und zugeklappt', async () => {
    await show({
      status: 200,
      body: {
        entries: [
          { topic: 'Versionen', question: 'Wie schließe ich ab?', answer: 'So.' },
          { topic: 'Beträge', question: 'Netto oder brutto?', answer: 'Je nachdem.' },
          { topic: 'Versionen', question: 'Ab wann gilt sie?', answer: 'Ab dem Tag.' },
        ],
      },
    });

    const versions = await screen.findByRole('region', { name: 'Versionen' });
    expect(screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent)).toEqual([
      'Versionen',
      'Beträge',
    ]);
    expect([...versions.querySelectorAll('summary')].map((summary) => summary.textContent)).toEqual(
      ['Wie schließe ich ab?', 'Ab wann gilt sie?'],
    );
    expect(document.querySelectorAll('details')).toHaveLength(3);
    expect(document.querySelectorAll('details[open]')).toHaveLength(0);
    expect(within(versions).getByText('So.')).toBeInTheDocument();
  });

  it('zeigt Antworten als Text mit Zeilenumbrüchen, ohne Auszeichnung und Links', async () => {
    const answer = 'Erster <b>Absatz</b>.\n\nSiehe https://example.org <script>alert(1)</script>';
    await show({
      status: 200,
      body: { entries: [{ topic: 'Text', question: 'Was wirkt?', answer }] },
    });

    const details = await folded('Was wirkt?');
    const text = details.querySelector('.preserve-lines');
    expect(text?.textContent).toBe(answer);
    expect(details.querySelector('b, a, script')).toBeNull();
  });

  it('verweist auf die Geschäftsstelle, wenn eine Frage fehlt', async () => {
    await show({
      status: 200,
      body: { entries: [{ topic: 'Text', question: 'Frage?', answer: 'Antwort.' }] },
    });

    expect(await screen.findByText(/Ihre Frage ist nicht dabei\?/)).toHaveTextContent(
      'Ihre Frage ist nicht dabei? Stellen Sie eine Frage an die Geschäftsstelle.',
    );
    expect(
      screen.getByRole('link', { name: 'Stellen Sie eine Frage an die Geschäftsstelle' }),
    ).toHaveAttribute('href', '/fragen/neu');
  });

  it('sagt, wenn keine Fragen hinterlegt sind', async () => {
    await show({ status: 200, body: { entries: [] } });

    expect(await screen.findByText('Es sind noch keine Fragen hinterlegt.')).toBeVisible();
    expect(screen.getByText(/Ihre Frage ist nicht dabei/)).toBeVisible();
  });

  it('sagt, dass die Fragen geladen werden', async () => {
    stubServer({
      'GET /api/auth/session': {
        status: 200,
        body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['TRUSTED_PERSON'] },
      },
      [FAQ]: { status: 200, body: { entries: [] } },
    });
    const release = holdAnswer(FAQ);
    await renderPage(<FaqPage />, 'Häufige Fragen');

    expect(screen.getByText('Häufige Fragen werden geladen …')).toBeVisible();
    release();
    expect(await screen.findByText('Es sind noch keine Fragen hinterlegt.')).toBeVisible();
    expect(screen.queryByText('Häufige Fragen werden geladen …')).toBeNull();
  });

  it('meldet, wenn die Fragen nicht geladen werden konnten', async () => {
    await show({ status: 500 });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die häufigen Fragen konnten nicht geladen werden. Bitte später erneut versuchen.',
    );
    expect(screen.queryByText('Es sind noch keine Fragen hinterlegt.')).toBeNull();
    expect(screen.getByText(/Ihre Frage ist nicht dabei/)).toBeVisible();
  });
});
