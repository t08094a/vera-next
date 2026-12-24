/**
 * Tests of the API client (tasks.md T032, contracts/ui.md).
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiProblem, apiRequest, navigation, SessionEndedError } from './client';

/** Captured arguments of the last fetch call. */
interface FetchCall {
  readonly url: string;
  readonly init: RequestInit;
}

/**
 * Replaces fetch with a stub that answers with the given response.
 *
 * @param response the response to return
 * @returns the list of captured calls
 */
function stubFetch(response: Response): FetchCall[] {
  const calls: FetchCall[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn((url: string, init: RequestInit) => {
      calls.push({ url, init });
      return Promise.resolve(response);
    }),
  );
  return calls;
}

/**
 * Builds a JSON response.
 *
 * @param status HTTP status
 * @param body the body
 * @param contentType media type of the body
 * @returns the response
 */
function json(status: number, body: unknown, contentType = 'application/json'): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': contentType } });
}

/**
 * Returns the headers of a captured call.
 *
 * @param call the call
 * @returns the headers
 */
function headersOf(call: FetchCall | undefined): Headers {
  return new Headers(call?.init.headers);
}

describe('apiRequest', () => {
  beforeEach(() => {
    document.cookie = '__Host-XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('sendet nur an die eigene Herkunft mit Sitzungs-Cookie', async () => {
    const calls = stubFetch(json(200, { step: 'ANONYMOUS' }));

    const state = await apiRequest<{ step: string }>('GET', '/api/auth/session');

    expect(state.step).toBe('ANONYMOUS');
    expect(calls[0]?.url).toBe('/api/auth/session');
    expect(calls[0]?.init.credentials).toBe('same-origin');
    expect(calls[0]?.init.redirect).toBe('error');
  });

  it('weist fremde Herkunft und relative Pfade ab', async () => {
    stubFetch(json(200, {}));

    await expect(apiRequest('GET', 'https://evil.example/api')).rejects.toThrow(TypeError);
    await expect(apiRequest('GET', '//evil.example/api')).rejects.toThrow(TypeError);
    await expect(apiRequest('GET', 'api/mandates')).rejects.toThrow(TypeError);
  });

  it('setzt bei Änderungen den CSRF-Header aus __Host-XSRF-TOKEN', async () => {
    // jsdom refuses __Host- cookies over HTTP, so the cookie string is stubbed.
    vi.spyOn(document, 'cookie', 'get').mockReturnValue('other=1; __Host-XSRF-TOKEN=token-123');
    const calls = stubFetch(new Response(null, { status: 204 }));

    await apiRequest('POST', '/api/auth/logout');

    expect(headersOf(calls[0]).get('X-XSRF-TOKEN')).toBe('token-123');
  });

  it('nutzt lokal das Cookie ohne Präfix', async () => {
    document.cookie = 'XSRF-TOKEN=local-token';
    const calls = stubFetch(new Response(null, { status: 204 }));

    await apiRequest('DELETE', '/api/account/sessions/abc');

    expect(headersOf(calls[0]).get('X-XSRF-TOKEN')).toBe('local-token');
  });

  it('sendet bei GET kein CSRF-Token', async () => {
    vi.spyOn(document, 'cookie', 'get').mockReturnValue('__Host-XSRF-TOKEN=token-123');
    const calls = stubFetch(json(200, {}));

    await apiRequest('GET', '/api/mandates');

    expect(headersOf(calls[0]).has('X-XSRF-TOKEN')).toBe(false);
  });

  it('sendet den Inhalt als JSON', async () => {
    const calls = stubFetch(json(200, { ok: true }));

    await apiRequest('POST', '/api/auth/login', { username: 'a', password: 'b' });

    expect(headersOf(calls[0]).get('Content-Type')).toBe('application/json');
    expect(calls[0]?.init.body).toBe('{"username":"a","password":"b"}');
  });

  it('liefert bei 204 nichts', async () => {
    stubFetch(new Response(null, { status: 204 }));

    await expect(apiRequest('POST', '/api/auth/logout')).resolves.toBeUndefined();
  });

  it('wertet Problem-Antworten mit Feldfehlern aus', async () => {
    stubFetch(
      json(
        400,
        {
          status: 400,
          code: 'VALIDATION_FAILED',
          correlationId: 'c-1',
          errors: [{ field: 'bankAccount.iban', code: 'INVALID_CHECKSUM' }],
        },
        'application/problem+json',
      ),
    );

    const failure = await apiRequest('POST', '/api/mandates', {}).catch((error: unknown) => error);

    expect(failure).toBeInstanceOf(ApiProblem);
    const problem = failure as ApiProblem;
    expect(problem.status).toBe(400);
    expect(problem.code).toBe('VALIDATION_FAILED');
    expect(problem.correlationId).toBe('c-1');
    expect(problem.fieldErrors).toEqual([{ field: 'bankAccount.iban', code: 'INVALID_CHECKSUM' }]);
  });

  it('meldet Antworten ohne Problem-Format mit allgemeinem Code', async () => {
    stubFetch(new Response('Bad Gateway', { status: 502 }));

    const failure = await apiRequest('GET', '/api/mandates').catch((error: unknown) => error);

    expect(failure).toBeInstanceOf(ApiProblem);
    expect((failure as ApiProblem).code).toBe('UNEXPECTED_RESPONSE');
    expect((failure as ApiProblem).fieldErrors).toEqual([]);
  });

  it('führt bei 401 per vollständigem Seitenwechsel zu /anmelden', async () => {
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    stubFetch(json(401, { status: 401, code: 'UNAUTHORIZED' }, 'application/problem+json'));

    await expect(apiRequest('GET', '/api/mandates')).rejects.toBeInstanceOf(SessionEndedError);
    expect(toLogin).toHaveBeenCalledExactlyOnceWith(true);
  });

  it('meldet 401 eines Anmeldeversuchs als Fehlschlag ohne Seitenwechsel', async () => {
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    stubFetch(json(401, { status: 401, code: 'LOGIN_FAILED' }, 'application/problem+json'));

    const failure: unknown = await apiRequest('POST', '/api/auth/login', {}).catch(
      (error: unknown) => error,
    );

    expect(failure).toBeInstanceOf(ApiProblem);
    expect((failure as ApiProblem).code).toBe('LOGIN_FAILED');
    expect(toLogin).not.toHaveBeenCalled();
  });

  it('speichert nichts im Browser-Speicher', async () => {
    const setItem = vi.spyOn(Storage.prototype, 'setItem');
    const openDatabase = vi.fn();
    vi.stubGlobal('indexedDB', { open: openDatabase });
    stubFetch(json(200, { step: 'AUTHENTICATED', username: 'vertrauensperson.a' }));

    await apiRequest('GET', '/api/auth/session');

    expect(setItem).not.toHaveBeenCalled();
    expect(openDatabase).not.toHaveBeenCalled();
  });
});

describe('navigation', () => {
  it('lädt die Anmeldeseite vollständig neu', () => {
    const assign = vi.fn();
    vi.stubGlobal('location', { assign });

    navigation.toLogin();

    expect(assign).toHaveBeenCalledWith('/anmelden');
    navigation.toLogin(true);
    expect(assign).toHaveBeenLastCalledWith('/anmelden?grund=abgelaufen');
    vi.unstubAllGlobals();
  });
});
