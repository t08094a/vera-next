/**
 * HTTP client of the frontend (contracts/ui.md, research R2).
 *
 * Talks only to the own origin with the session cookie; changing requests carry the CSRF token
 * from the cookie set by the server. Nothing is stored in the browser. A `401` means the session
 * has ended: the page is left with a full navigation to `/anmelden`, which discards all state.
 */

/** HTTP methods used by the contract. */
export type HttpMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';

/** A field error of a problem answer. */
export interface FieldError {
  /** Path of the field, for example `bankAccount.iban`. */
  readonly field: string;
  /** Error code, translated into German by the form. */
  readonly code: string;
}

/** Problem answer of contracts/openapi.yaml. */
interface ProblemBody {
  readonly status?: unknown;
  readonly code?: unknown;
  readonly correlationId?: unknown;
  readonly mandateId?: unknown;
  readonly errors?: unknown;
  readonly reason?: unknown;
}

/** Name of the CSRF cookie in production (`__Host-` prefix) and locally over HTTP. */
const CSRF_COOKIES = ['__Host-XSRF-TOKEN', 'XSRF-TOKEN'] as const;

/** Header that carries the CSRF token. */
const CSRF_HEADER = 'X-XSRF-TOKEN';

/** Methods that change state and therefore need the CSRF token. */
const CHANGING_METHODS: ReadonlySet<HttpMethod> = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

/** Status of an answer without content. */
const NO_CONTENT = 204;

/** Status of a missing or ended session. */
const UNAUTHORIZED = 401;

/**
 * Login steps whose `401` means a failed attempt (neutral message, FR-002), not an ended session.
 */
const LOGIN_ATTEMPTS: ReadonlySet<string> = new Set([
  '/api/auth/login',
  '/api/auth/recovery-code',
  '/login/webauthn',
  '/api/account/reauthentication',
]);

/**
 * Requests that only read, although they are sent with `POST` to keep their input out of the
 * address (026 FR-016, 028 FR-017). They need the CSRF token, but never count as a saved change.
 */
const READING_POSTS: ReadonlySet<string> = new Set([
  '/api/mandates/list',
  '/api/mandates/position-search',
]);

/** An error answer of the server in the problem format. */
export class ApiProblem extends Error {
  /** HTTP status of the answer. */
  readonly status: number;
  /** Problem code, for example `VALIDATION_FAILED` or `STALE_VERSION`. */
  readonly code: string;
  /** ID of the request for support; contains no data. */
  readonly correlationId: string | undefined;
  /** Rejected fields; empty if the problem concerns no field. */
  readonly fieldErrors: readonly FieldError[];

  /** Mandate a conflict refers to, for example with `ALREADY_CREATED`. */
  readonly mandateId: string | undefined;

  /** Seconds to wait from header `Retry-After`, for example after too many codes (002 FR-010). */
  retryAfterSeconds: number | undefined;

  /** Reason of a refusal as constant, for example of a package of the old system (024 FR-012). */
  reason: string | undefined;

  /**
   * Creates the error.
   *
   * @param status HTTP status
   * @param code problem code
   * @param correlationId ID of the request
   * @param fieldErrors rejected fields
   * @param mandateId mandate a conflict refers to
   */
  constructor(
    status: number,
    code: string,
    correlationId: string | undefined,
    fieldErrors: readonly FieldError[],
    mandateId?: string,
  ) {
    super(`HTTP ${String(status)} ${code}`);
    this.name = 'ApiProblem';
    this.status = status;
    this.code = code;
    this.correlationId = correlationId;
    this.fieldErrors = fieldErrors;
    this.mandateId = mandateId;
    this.retryAfterSeconds = undefined;
    this.reason = undefined;
  }
}

/** The session ended; the browser is already on its way to the login page. */
export class SessionEndedError extends Error {
  /** Creates the error. */
  constructor() {
    super('Session ended');
    this.name = 'SessionEndedError';
  }
}

/** Whether the application itself leaves the page right now (login page after a session end). */
let leavingApp = false;

/**
 * Tells whether the application itself leaves the page; then no form asks the browser to confirm
 * leaving, so the login page appears without delay after a session end (025 FR-014, FR-015).
 *
 * @returns true after a full navigation of the application started
 */
export function isLeavingApp(): boolean {
  return leavingApp;
}

/** Name of the window event after a successful changing request, for the guard of settings. */
export const REQUEST_SUCCEEDED_EVENT = 'vera:request-succeeded';

/** Name of the window event after a refused changing request, for the guard of settings. */
export const REQUEST_FAILED_EVENT = 'vera:request-failed';

/**
 * Tells listeners that a changing request succeeded (025 FR-014): the guard of the settings forms
 * then counts a submitted form as saved.
 *
 * @param method the HTTP method
 * @param path the path
 */
function changed(method: HttpMethod, path: string): void {
  if (CHANGING_METHODS.has(method) && !READING_POSTS.has(path)) {
    window.dispatchEvent(new Event(REQUEST_SUCCEEDED_EVENT));
  }
}

/**
 * Tells listeners that a changing request was refused (025 FR-014): the submitted form then stays
 * unsaved, even if another request succeeds later.
 *
 * @param method the HTTP method
 * @param path the path
 */
function refused(method: HttpMethod, path: string): void {
  if (CHANGING_METHODS.has(method) && !READING_POSTS.has(path)) {
    window.dispatchEvent(new Event(REQUEST_FAILED_EVENT));
  }
}

/** Full page navigations; an object so that tests can replace them. */
export const navigation = {
  /**
   * Leaves the application state completely and opens the login page.
   *
   * @param expired whether the session ended by itself; the login page then says that inputs in
   *     mandate forms are kept as draft (025 FR-013)
   */
  toLogin(expired = false): void {
    leavingApp = true;
    window.location.assign(expired ? '/anmelden?grund=abgelaufen' : '/anmelden');
  },
  /**
   * Leaves the application state and opens the start of the account creation (002); a full
   * navigation, so no page of the ended account creation redirects first.
   *
   * @param ended whether the account creation ended because of its deadline or code
   */
  toRegistration(ended: boolean): void {
    leavingApp = true;
    window.location.assign(ended ? '/konto-anlegen?beendet=1' : '/konto-anlegen');
  },
  /**
   * Leaves the application state and opens the start of the reset (003 US2); a full navigation.
   *
   * @param ended whether the reset ended because of its deadline or a change of the code
   */
  toReset(ended: boolean): void {
    leavingApp = true;
    window.location.assign(ended ? '/zugang-zuruecksetzen?beendet=1' : '/zugang-zuruecksetzen');
  },
  /** Opens the invitation codes after the first setup (002 US5), with a full navigation. */
  toFirstSetupDone(): void {
    leavingApp = true;
    window.location.assign('/verwaltung/einladungen?ersteinrichtung=1');
  },
};

/**
 * Sends a request to the backend.
 *
 * @param method the HTTP method
 * @param path absolute path on the own origin, for example `/api/mandates`
 * @param body request body, sent as JSON
 * @param signal ends the request early; it then fails with an `AbortError`
 * @returns the parsed JSON answer, or `undefined` for `204`
 * @throws {TypeError} if the path does not point to the own origin
 * @throws {SessionEndedError} on `401`, after starting the navigation to the login page; for a
 *     login attempt a `401` is an {@link ApiProblem} instead
 * @throws {ApiProblem} on any other error status
 */
export async function apiRequest<T = undefined>(
  method: HttpMethod,
  path: string,
  body?: unknown,
  signal?: AbortSignal,
): Promise<T> {
  if (!path.startsWith('/') || path.startsWith('//')) {
    throw new TypeError('Only absolute paths on the own origin are allowed');
  }
  const headers = new Headers({ Accept: 'application/json' });
  if (body !== undefined) {
    headers.set('Content-Type', 'application/json');
  }
  const token = csrfToken();
  if (CHANGING_METHODS.has(method) && token !== undefined) {
    headers.set(CSRF_HEADER, token);
  }
  const response = await fetch(path, {
    method,
    headers,
    credentials: 'same-origin',
    redirect: 'error',
    cache: 'no-store',
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    ...(signal === undefined ? {} : { signal }),
  });
  if (response.status === UNAUTHORIZED && !LOGIN_ATTEMPTS.has(path)) {
    navigation.toLogin(true);
    throw new SessionEndedError();
  }
  if (!response.ok) {
    refused(method, path);
    throw await problemOf(response);
  }
  changed(method, path);
  if (response.status === NO_CONTENT) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

/** A downloaded file. */
export interface DownloadedFile {
  readonly blob: Blob;
  /** File name from `Content-Disposition`, if the server sent one. */
  readonly fileName: string | undefined;
}

/**
 * Downloads a file from the backend with the same error handling as {@link apiRequest}.
 *
 * @param path absolute path on the own origin
 * @param body request body; if given, the file is requested with `POST`, the body as JSON and the
 *     CSRF token (009: the SEPA file is created by the request)
 * @returns the content and the file name
 * @throws {TypeError} if the path does not point to the own origin
 * @throws {SessionEndedError} on `401`, after starting the navigation to the login page
 * @throws {ApiProblem} on any other error status
 */
export async function apiDownload(path: string, body?: unknown): Promise<DownloadedFile> {
  if (!path.startsWith('/') || path.startsWith('//')) {
    throw new TypeError('Only absolute paths on the own origin are allowed');
  }
  const headers = new Headers();
  const token = csrfToken();
  if (body !== undefined) {
    headers.set('Content-Type', 'application/json');
    if (token !== undefined) {
      headers.set(CSRF_HEADER, token);
    }
  }
  const response = await fetch(path, {
    method: body === undefined ? 'GET' : 'POST',
    headers,
    credentials: 'same-origin',
    redirect: 'error',
    cache: 'no-store',
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  });
  if (response.status === UNAUTHORIZED) {
    navigation.toLogin(true);
    throw new SessionEndedError();
  }
  if (!response.ok) {
    throw await problemOf(response);
  }
  const disposition = response.headers.get('Content-Disposition') ?? '';
  const match = /filename="([^"]+)"/.exec(disposition);
  return { blob: await response.blob(), fileName: match?.[1] };
}

/**
 * Sends a binary body, for the photo of a position (010 FR-022) and logos (022 FR-001); same rules
 * as {@link apiRequest}. The content type is the type of the blob.
 *
 * @param path absolute path on the own origin
 * @param body the image
 * @param method `PUT` to store, `POST` to check
 * @returns the JSON answer
 * @throws {SessionEndedError} on `401`, after starting the navigation to the login page
 * @throws {ApiProblem} on any other error status
 */
export async function apiUpload<T>(
  path: string,
  body: Blob,
  method: 'PUT' | 'POST' = 'PUT',
): Promise<T> {
  if (!path.startsWith('/') || path.startsWith('//')) {
    throw new TypeError('Only absolute paths on the own origin are allowed');
  }
  const headers = new Headers({ Accept: 'application/json', 'Content-Type': body.type });
  const token = csrfToken();
  if (token !== undefined) {
    headers.set(CSRF_HEADER, token);
  }
  const response = await fetch(path, {
    method,
    headers,
    credentials: 'same-origin',
    redirect: 'error',
    cache: 'no-store',
    body,
  });
  if (response.status === UNAUTHORIZED) {
    navigation.toLogin(true);
    throw new SessionEndedError();
  }
  if (!response.ok) {
    refused(method, path);
    throw await problemOf(response);
  }
  changed(method, path);
  return (await response.json()) as T;
}

/**
 * Sends a `multipart/form-data` body, only for the import from the old system (024 FR-012); same
 * rules as {@link apiRequest}. The browser sets the content type with its boundary.
 *
 * @param path absolute path on the own origin
 * @param form the parts
 * @returns the JSON answer
 * @throws {TypeError} if the path does not point to the own origin
 * @throws {SessionEndedError} on `401`, after starting the navigation to the login page
 * @throws {ApiProblem} on any other error status
 */
export async function apiMultipart<T>(path: string, form: FormData): Promise<T> {
  if (!path.startsWith('/') || path.startsWith('//')) {
    throw new TypeError('Only absolute paths on the own origin are allowed');
  }
  const headers = new Headers({ Accept: 'application/json' });
  const token = csrfToken();
  if (token !== undefined) {
    headers.set(CSRF_HEADER, token);
  }
  const response = await fetch(path, {
    method: 'POST',
    headers,
    credentials: 'same-origin',
    redirect: 'error',
    cache: 'no-store',
    body: form,
  });
  if (response.status === UNAUTHORIZED) {
    navigation.toLogin(true);
    throw new SessionEndedError();
  }
  if (!response.ok) {
    refused('POST', path);
    throw await problemOf(response);
  }
  changed('POST', path);
  return (await response.json()) as T;
}

/**
 * Reads the CSRF token from its cookie.
 *
 * @returns the token, or `undefined` if the server has not set it yet
 */
function csrfToken(): string | undefined {
  const cookies = document.cookie.split(';').map((cookie) => cookie.trim());
  for (const name of CSRF_COOKIES) {
    const prefix = `${name}=`;
    const match = cookies.find((cookie) => cookie.startsWith(prefix));
    const value = match?.slice(prefix.length);
    if (value !== undefined && value !== '') {
      return decodeURIComponent(value);
    }
  }
  return undefined;
}

/**
 * Converts an error answer into an {@link ApiProblem}.
 *
 * @param response the error answer
 * @returns the problem
 */
async function problemOf(response: Response): Promise<ApiProblem> {
  const type = response.headers.get('Content-Type') ?? '';
  if (!type.startsWith('application/problem+json')) {
    return new ApiProblem(response.status, 'UNEXPECTED_RESPONSE', undefined, []);
  }
  const body = (await response.json()) as ProblemBody;
  const problem = new ApiProblem(
    response.status,
    typeof body.code === 'string' ? body.code : 'UNEXPECTED_RESPONSE',
    typeof body.correlationId === 'string' ? body.correlationId : undefined,
    fieldErrorsOf(body.errors),
    typeof body.mandateId === 'string' ? body.mandateId : undefined,
  );
  const retryAfter = Number.parseInt(response.headers.get('Retry-After') ?? '', 10);
  problem.retryAfterSeconds = Number.isFinite(retryAfter) ? retryAfter : undefined;
  problem.reason = typeof body.reason === 'string' ? body.reason : undefined;
  return problem;
}

/**
 * Keeps only well-formed field errors.
 *
 * @param errors the `errors` member of a problem answer
 * @returns the field errors
 */
function fieldErrorsOf(errors: unknown): FieldError[] {
  if (!Array.isArray(errors)) {
    return [];
  }
  return errors.flatMap((error: unknown) => {
    if (typeof error !== 'object' || error === null) {
      return [];
    }
    const { field, code } = error as { field?: unknown; code?: unknown };
    return typeof field === 'string' && typeof code === 'string' ? [{ field, code }] : [];
  });
}
