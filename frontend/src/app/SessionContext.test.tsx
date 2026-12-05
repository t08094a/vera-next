/**
 * Tests of the inactivity limit (tasks.md T042, T057, FR-004, contracts/ui.md; 003 tasks.md T017).
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { navigation } from '../shared/api/client';
import { stubServer } from '../test/session';
import { watchesInactivity, watchInactivity } from './SessionContext';

describe('watchInactivity', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('meldet nach 15 Minuten ohne Eingabe ab', () => {
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    const stop = watchInactivity();

    vi.advanceTimersByTime(14 * 60 * 1000);
    expect(toLogin).not.toHaveBeenCalled();
    vi.advanceTimersByTime(60 * 1000);

    expect(toLogin).toHaveBeenCalledOnce();
    stop();
  });

  it('Eingaben ohne Speichern gelten als Aktivität', () => {
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    stubServer({ 'GET /api/auth/session': { status: 200, body: { step: 'AUTHENTICATED' } } });
    const stop = watchInactivity();

    vi.advanceTimersByTime(10 * 60 * 1000);
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'a' }));
    vi.advanceTimersByTime(10 * 60 * 1000);

    expect(toLogin).not.toHaveBeenCalled();
    stop();
  });

  it('endet spätestens mit der Serversitzung, 15 Minuten nach der letzten Anfrage', () => {
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    const requests = stubServer({
      'GET /api/auth/session': { status: 200, body: { step: 'AUTHENTICATED' } },
    });
    const stop = watchInactivity();

    vi.advanceTimersByTime(30 * 1000);
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'a' }));
    vi.advanceTimersByTime(14 * 60 * 1000 + 14 * 1000);
    expect(requests).toHaveLength(0);
    expect(toLogin).not.toHaveBeenCalled();
    vi.advanceTimersByTime(16 * 1000);

    expect(toLogin).toHaveBeenCalledOnce();
    stop();
  });

  it('fragt den Server höchstens einmal je Minute', () => {
    const requests = stubServer({
      'GET /api/auth/session': { status: 200, body: { step: 'AUTHENTICATED' } },
    });
    const stop = watchInactivity();

    vi.advanceTimersByTime(61 * 1000);
    for (let i = 0; i < 20; i++) {
      window.dispatchEvent(new KeyboardEvent('keydown', { key: 'a' }));
    }
    vi.advanceTimersByTime(30 * 1000);
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'a' }));

    expect(requests.filter((r) => r.call === 'GET /api/auth/session')).toHaveLength(1);
    stop();
  });

  it('sendet ohne Eingaben keine Anfragen', () => {
    const requests = stubServer({});
    const stop = watchInactivity();

    vi.advanceTimersByTime(10 * 60 * 1000);

    expect(requests).toHaveLength(0);
    stop();
  });
});

describe('watchesInactivity', () => {
  it.each([
    ['RESET_PASSWORD', true],
    ['RESET_PASSKEY', true],
    ['REGISTRATION_PASSKEY', true],
    ['AUTHENTICATED', true],
    ['ANONYMOUS', false],
    [undefined, false],
  ] as const)('überwacht die Inaktivität im Schritt %s: %s', (step, expected) => {
    expect(watchesInactivity(step)).toBe(expected);
  });
});
