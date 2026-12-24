/**
 * Tests of the saving of drafts while the user types (025 FR-002, FR-014, research R7).
 */
import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { navigation } from '../../shared/api/client';
import { stubServer, type StubAnswer } from '../../test/session';
import type { DraftValues } from './draftsApi';
import { KEPT_EVENT, RETRY_DELAY_MS, SAVE_DELAY_MS, requestDraftFlush, useDraft } from './useDraft';

/** Answer of a successful save. */
const SAVED: StubAnswer = { status: 200, body: { id: 'd1', savedAt: '2026-12-23T10:05:00Z' } };

/** A target of the tests. */
const TARGET = { form: 'BUILDING' as const, mandateId: 'm1' };

/**
 * Renders the hook with changing values.
 *
 * @param initial the values the form starts with
 * @returns the rendered hook
 */
function renderDraft(initial: DraftValues) {
  return renderHook(
    ({ values }: { values: DraftValues }) =>
      useDraft({ target: TARGET, values, initial, baseVersion: 2 }),
    { initialProps: { values: initial } },
  );
}

/**
 * Lets timers and pending promises run.
 *
 * @param ms milliseconds to advance
 */
async function advance(ms: number): Promise<void> {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(ms);
  });
}

beforeEach(() => {
  vi.useFakeTimers();
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('useDraft', () => {
  it('sichert 2 Sekunden nach der letzten Änderung, nicht vorher', async () => {
    const requests = stubServer({ 'PUT /api/drafts': SAVED });
    const { result, rerender } = renderDraft({ name: '' });

    rerender({ values: { name: 'W' } });
    await advance(SAVE_DELAY_MS - 500);
    rerender({ values: { name: 'Wo' } });
    await advance(SAVE_DELAY_MS - 500);
    expect(requests).toHaveLength(0);
    expect(result.current.status.state).toBe('pending');
    expect(result.current.outstanding).toBe(true);

    await advance(500);

    expect(requests).toHaveLength(1);
    expect(requests[0]?.body).toMatchObject({ values: { name: 'Wo' }, baseVersion: 2 });
    expect(result.current.status.state).toBe('saved');
    expect(result.current.status.savedAt).toEqual(new Date('2026-12-23T10:05:00Z'));
  });

  it('sichert nichts ohne Änderung', async () => {
    const requests = stubServer({ 'PUT /api/drafts': SAVED });
    const { rerender } = renderDraft({ name: 'A' });

    rerender({ values: { name: 'A' } });
    await advance(SAVE_DELAY_MS * 2);

    expect(requests).toHaveLength(0);
  });

  it('wiederholt nach einem Fehler spätestens nach 30 Sekunden', async () => {
    const requests = stubServer({ 'PUT /api/drafts': { status: 503, body: { code: 'X' } } });
    const { result, rerender } = renderDraft({ name: '' });

    rerender({ values: { name: 'A' } });
    await advance(SAVE_DELAY_MS);
    expect(result.current.status.state).toBe('failed');

    stubServer({ 'PUT /api/drafts': SAVED });
    await advance(RETRY_DELAY_MS);

    expect(requests).toHaveLength(1);
    expect(result.current.status.state).toBe('saved');
  });

  it('zeigt die Nutzungsgrenze und zu viele Entwürfe eigens', async () => {
    stubServer({ 'PUT /api/drafts': { status: 429, body: { code: 'USAGE_LIMIT_EXCEEDED' } } });
    const { result, rerender } = renderDraft({ name: '' });
    rerender({ values: { name: 'A' } });
    await advance(SAVE_DELAY_MS);
    expect(result.current.status.state).toBe('limited');

    stubServer({
      'PUT /api/drafts': {
        status: 422,
        body: { code: 'VALIDATION_FAILED', errors: [{ field: 'values', code: 'TOO_MANY_DRAFTS' }] },
      },
    });
    rerender({ values: { name: 'AB' } });
    await advance(SAVE_DELAY_MS);
    expect(result.current.status.state).toBe('tooLarge');
  });

  it('sichert sofort beim Verlassen und auf Anforderung vor dem Sitzungsende', async () => {
    const requests = stubServer({ 'PUT /api/drafts': SAVED });
    const { result, rerender } = renderDraft({ name: '' });

    rerender({ values: { name: 'A' } });
    await act(async () => {
      await result.current.flush();
    });
    expect(requests).toHaveLength(1);

    rerender({ values: { name: 'AB' } });
    await act(async () => {
      void requestDraftFlush();
      await vi.advanceTimersByTimeAsync(0);
    });
    expect(requests).toHaveLength(2);
  });

  it('meldet das Speichern des Formulars und verwirft den Entwurf', async () => {
    const requests = stubServer({
      'PUT /api/drafts': SAVED,
      'POST /api/drafts/d1/saved': { status: 204 },
      'DELETE /api/drafts/d1': { status: 204 },
    });
    const { result, rerender } = renderDraft({ name: '' });
    rerender({ values: { name: 'A' } });
    await advance(SAVE_DELAY_MS);

    await act(async () => {
      await result.current.markSaved({ mandateId: 'm1', objectId: 'b1' });
    });
    expect(requests.at(-1)).toEqual({
      call: 'POST /api/drafts/d1/saved',
      body: { mandateId: 'm1', objectId: 'b1' },
    });

    await act(async () => {
      await result.current.discard();
    });
    expect(requests.at(-1)?.call).toBe('DELETE /api/drafts/d1');
    expect(result.current.status.state).toBe('idle');
  });

  it('sendet übernommene Werte eines fortgesetzten Entwurfs nicht erneut', async () => {
    const requests = stubServer({ 'PUT /api/drafts': SAVED });
    const { result, rerender } = renderDraft({ name: '' });

    act(() => {
      result.current.adopt('d1', { name: 'aus dem Entwurf' });
    });
    rerender({ values: { name: 'aus dem Entwurf' } });
    await advance(SAVE_DELAY_MS);

    expect(requests).toHaveLength(0);
  });

  it('fragt beim Schließen nur nach, solange eine Sicherung aussteht', async () => {
    stubServer({ 'PUT /api/drafts': SAVED });
    const { rerender } = renderDraft({ name: '' });
    rerender({ values: { name: 'A' } });
    const pending = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(pending);
    expect(pending.defaultPrevented).toBe(true);

    await advance(SAVE_DELAY_MS);
    const done = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(done);
    expect(done.defaultPrevented).toBe(false);
  });

  it('sichert beim Verlassen sofort und meldet, dass die Eingaben erhalten bleiben', async () => {
    const requests = stubServer({ 'PUT /api/drafts': SAVED });
    const kept = vi.fn();
    window.addEventListener(KEPT_EVENT, kept);
    const { rerender, unmount } = renderDraft({ name: '' });

    rerender({ values: { name: 'A' } });
    unmount();
    await act(async () => {
      await vi.advanceTimersByTimeAsync(0);
    });

    expect(requests).toHaveLength(1);
    expect(kept).toHaveBeenCalledOnce();
    window.removeEventListener(KEPT_EVENT, kept);
  });

  it('meldet nach dem Speichern des Formulars beim Verlassen nichts', async () => {
    stubServer({ 'PUT /api/drafts': SAVED, 'POST /api/drafts/d1/saved': { status: 204 } });
    const kept = vi.fn();
    window.addEventListener(KEPT_EVENT, kept);
    const { result, rerender, unmount } = renderDraft({ name: '' });
    rerender({ values: { name: 'A' } });
    await advance(SAVE_DELAY_MS);
    await act(async () => {
      await result.current.markSaved();
    });

    unmount();

    expect(kept).not.toHaveBeenCalled();
    window.removeEventListener(KEPT_EVENT, kept);
  });

  it('fragt nach dem Ende der Sitzung (401) beim Verlassen nicht mehr', async () => {
    stubServer({ 'PUT /api/drafts': { status: 401, body: { code: 'UNAUTHORIZED' } } });
    vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    const { result, rerender } = renderDraft({ name: '' });
    rerender({ values: { name: 'A' } });
    await advance(SAVE_DELAY_MS);

    expect(result.current.outstanding).toBe(false);
    const leaving = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(leaving);
    expect(leaving.defaultPrevented).toBe(false);
    vi.restoreAllMocks();
  });

  it('sichert beim Speichern des Formulars zuletzt und meldet erst danach „gespeichert“', async () => {
    // The first save waits until the test lets it answer.
    let held: { resolve: (response: Response) => void; response: Response } | undefined;
    const calls: string[] = [];
    vi.stubGlobal(
      'fetch',
      vi.fn((url: string, init: RequestInit) => {
        const call = `${init.method ?? 'GET'} ${url}`;
        calls.push(call);
        /**
         * The answer of the stubbed server.
         *
         * @returns the response
         */
        const answer = (): Response =>
          call.endsWith('/saved')
            ? new Response(null, { status: 204 })
            : new Response(JSON.stringify({ id: 'd1', savedAt: '2026-12-23T10:05:00Z' }), {
                status: 200,
                headers: { 'Content-Type': 'application/json' },
              });
        if (calls.length === 1) {
          return new Promise<Response>((resolve) => {
            held = { resolve, response: answer() };
          });
        }
        return Promise.resolve(answer());
      }),
    );
    const { result, rerender } = renderDraft({ name: '' });
    rerender({ values: { name: 'A' } });
    await advance(SAVE_DELAY_MS);
    rerender({ values: { name: 'AB' } });
    // The second change waits for the running save (again).
    await advance(SAVE_DELAY_MS);

    let marked: Promise<void> = Promise.resolve();
    act(() => {
      marked = result.current.markSaved();
    });
    await act(async () => {
      held?.resolve(held.response);
      await marked;
    });

    expect(calls.at(-1)).toBe('POST /api/drafts/d1/saved');
    expect(calls.filter((c) => c === 'PUT /api/drafts')).toHaveLength(2);
  });

  it('vergleicht Werte unabhängig von der Reihenfolge der Schlüssel', async () => {
    const requests = stubServer({ 'PUT /api/drafts': SAVED });
    const { result, rerender } = renderDraft({ name: '', city: '' });

    act(() => {
      result.current.adopt('d1', { city: 'Augsburg', name: 'Erika' });
    });
    rerender({ values: { name: 'Erika', city: 'Augsburg' } });
    await advance(SAVE_DELAY_MS);

    expect(requests).toHaveLength(0);
  });

  it('meldet beim Sichern auf Anforderung, ob Eingaben ungesichert blieben', async () => {
    stubServer({ 'PUT /api/drafts': { status: 503, body: { code: 'X' } } });
    const { rerender } = renderDraft({ name: '' });
    rerender({ values: { name: 'A' } });

    let saved = true;
    await act(async () => {
      saved = await requestDraftFlush();
    });

    expect(saved).toBe(false);
  });
});
