/**
 * Tests of the passkey ceremonies in the browser (tasks.md T042, research R5).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import {
  decode,
  encode,
  loginWithPasskey,
  PasskeyError,
  registerPasskey,
  supportsPasskeys,
} from './webauthn';

/**
 * Creates bytes from text.
 *
 * @param text the text
 * @returns its UTF-8 bytes
 */
function bytes(text: string): ArrayBuffer {
  return new TextEncoder().encode(text).buffer;
}

/**
 * Installs a fake WebAuthn browser interface.
 *
 * @param credentials the fake `navigator.credentials`
 * @param credentials.create fake of `navigator.credentials.create`
 * @param credentials.get fake of `navigator.credentials.get`
 */
function stubBrowser(credentials: { create?: unknown; get?: unknown }): void {
  vi.stubGlobal('PublicKeyCredential', function PublicKeyCredential() {
    return undefined;
  });
  vi.stubGlobal('navigator', { credentials: { create: vi.fn(), get: vi.fn(), ...credentials } });
}

/**
 * Client extension results of the fake credentials.
 *
 * @returns no extension results
 */
function noExtensions(): AuthenticationExtensionsClientOutputs {
  return {};
}

/**
 * Transports of the fake platform authenticator.
 *
 * @returns the internal transport
 */
function internalTransport(): string[] {
  return ['internal'];
}

describe('webauthn', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('kodiert Base64url verlustfrei', () => {
    const original = bytes('ÿþ>?~ Passkey');

    expect(new Uint8Array(decode(encode(original)))).toEqual(new Uint8Array(original));
    expect(encode(bytes('>>>???'))).not.toMatch(/[+/=]/);
  });

  it('erkennt fehlende Unterstützung', async () => {
    vi.stubGlobal('PublicKeyCredential', undefined);

    expect(supportsPasskeys()).toBe(false);
    await expect(loginWithPasskey()).rejects.toEqual(new PasskeyError('UNSUPPORTED'));
  });

  it('registriert einen Passkey mit Namen', async () => {
    const create = vi.fn(() =>
      Promise.resolve({
        id: 'cred',
        rawId: bytes('cred'),
        type: 'public-key',
        authenticatorAttachment: 'platform',
        getClientExtensionResults: noExtensions,
        response: {
          attestationObject: bytes('att'),
          clientDataJSON: bytes('client'),
          getTransports: internalTransport,
        },
      }),
    );
    stubBrowser({ create });
    const requests = stubServer({
      'POST /webauthn/register/options': {
        status: 200,
        body: {
          challenge: encode(bytes('challenge')),
          rp: { id: 'localhost', name: 'VERA next' },
          user: { id: encode(bytes('user')), name: 'vp', displayName: 'vp' },
          pubKeyCredParams: [{ type: 'public-key', alg: -7 }],
          authenticatorSelection: { residentKey: 'required', userVerification: 'required' },
        },
      },
      'POST /webauthn/register': { status: 200, body: { success: true } },
    });

    await registerPasskey('Laptop');

    expect(create).toHaveBeenCalledOnce();
    const sent = requests.find((r) => r.call === 'POST /webauthn/register')?.body as {
      publicKey: {
        label: string;
        credential: { rawId: string; response: { transports: string[] } };
      };
    };
    expect(sent.publicKey.label).toBe('Laptop');
    expect(sent.publicKey.credential.rawId).toBe(encode(bytes('cred')));
    expect(sent.publicKey.credential.response.transports).toEqual(['internal']);
  });

  it('meldet sich mit Passkey an und verlangt Benutzerprüfung', async () => {
    const get = vi.fn((options: CredentialRequestOptions) => {
      expect(options.publicKey?.userVerification).toBe('required');
      return Promise.resolve({
        id: 'cred',
        rawId: bytes('cred'),
        type: 'public-key',
        authenticatorAttachment: 'platform',
        getClientExtensionResults: noExtensions,
        response: {
          authenticatorData: bytes('data'),
          clientDataJSON: bytes('client'),
          signature: bytes('sig'),
          userHandle: bytes('user'),
        },
      });
    });
    stubBrowser({ get });
    const requests = stubServer({
      'POST /webauthn/authenticate/options': {
        status: 200,
        body: {
          challenge: encode(bytes('challenge')),
          rpId: 'localhost',
          allowCredentials: [{ id: encode(bytes('cred')), type: 'public-key' }],
          userVerification: 'required',
        },
      },
      'POST /login/webauthn': { status: 200, body: { authenticated: true } },
    });

    await loginWithPasskey();

    const sent = requests.find((r) => r.call === 'POST /login/webauthn')?.body as {
      response: { signature: string };
    };
    expect(sent.response.signature).toBe(encode(bytes('sig')));
  });

  it('meldet einen Abbruch im Browser', async () => {
    stubBrowser({ get: vi.fn(() => Promise.reject(new DOMException('abort', 'NotAllowedError'))) });
    stubServer({
      'POST /webauthn/authenticate/options': {
        status: 200,
        body: { challenge: encode(bytes('c')) },
      },
    });

    await expect(loginWithPasskey()).rejects.toEqual(new PasskeyError('CANCELLED'));
  });

  it('meldet eine Ablehnung des Servers', async () => {
    stubBrowser({
      get: vi.fn(() =>
        Promise.resolve({
          id: 'cred',
          rawId: bytes('cred'),
          type: 'public-key',
          authenticatorAttachment: null,
          getClientExtensionResults: noExtensions,
          response: {
            authenticatorData: bytes('d'),
            clientDataJSON: bytes('c'),
            signature: bytes('s'),
            userHandle: null,
          },
        }),
      ),
    });
    stubServer({
      'POST /webauthn/authenticate/options': {
        status: 200,
        body: { challenge: encode(bytes('c')) },
      },
      'POST /login/webauthn': { status: 401, body: { status: 401, code: 'LOGIN_FAILED' } },
    });

    await expect(loginWithPasskey()).rejects.toEqual(new PasskeyError('REJECTED', 'LOGIN_FAILED'));
  });
});
