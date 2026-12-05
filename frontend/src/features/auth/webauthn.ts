/**
 * Passkeys in the browser (FR-001, research R5, contracts/ui.md).
 *
 * Converts between the JSON of Spring Security's WebAuthn endpoints (binary values as Base64url)
 * and the browser interface `navigator.credentials`. Registration and login start only after an
 * explicit click of the user.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';

/** Credential descriptor as sent by the server. */
interface DescriptorJson {
  readonly id: string;
  readonly type: 'public-key';
  readonly transports?: readonly string[];
}

/** Creation options as sent by `POST /webauthn/register/options`. */
interface CreationOptionsJson {
  readonly challenge: string;
  readonly rp: { readonly id?: string; readonly name: string };
  readonly user: { readonly id: string; readonly name: string; readonly displayName: string };
  readonly pubKeyCredParams: readonly { readonly type: 'public-key'; readonly alg: number }[];
  readonly timeout?: number;
  readonly excludeCredentials?: readonly DescriptorJson[];
  readonly authenticatorSelection?: AuthenticatorSelectionCriteria;
  readonly attestation?: AttestationConveyancePreference;
}

/** Request options as sent by `POST /webauthn/authenticate/options`. */
interface RequestOptionsJson {
  readonly challenge: string;
  readonly rpId?: string;
  readonly timeout?: number;
  readonly allowCredentials?: readonly DescriptorJson[];
  readonly userVerification?: UserVerificationRequirement;
}

/** Why a passkey ceremony did not complete. */
export class PasskeyError extends Error {
  /** `UNSUPPORTED`, `CANCELLED` or `REJECTED` (by the server). */
  readonly reason: 'UNSUPPORTED' | 'CANCELLED' | 'REJECTED';

  /** Problem code of the server for `REJECTED`, if it sent one. */
  readonly code: string | undefined;

  /**
   * Creates the error.
   *
   * @param reason why the ceremony failed
   * @param code the problem code of the server, if any
   */
  constructor(reason: 'UNSUPPORTED' | 'CANCELLED' | 'REJECTED', code?: string) {
    super(`Passkey ${reason}`);
    this.name = 'PasskeyError';
    this.reason = reason;
    this.code = code;
  }
}

/**
 * Tells whether the browser offers passkeys.
 *
 * @returns true if WebAuthn is available
 */
export function supportsPasskeys(): boolean {
  return (
    typeof window.PublicKeyCredential === 'function' &&
    'credentials' in navigator &&
    typeof navigator.credentials.create === 'function' &&
    typeof navigator.credentials.get === 'function'
  );
}

/**
 * Registers a new passkey for the logged-in account.
 *
 * @param label name of the passkey chosen by the user
 * @throws {PasskeyError} if unsupported, cancelled or rejected
 */
export async function registerPasskey(label: string): Promise<void> {
  requireSupport();
  const options = await apiRequest<CreationOptionsJson>('POST', '/webauthn/register/options');
  const credential = await ask(() =>
    navigator.credentials.create({ publicKey: creationOptions(options) }),
  );
  const response = credential.response as AuthenticatorAttestationResponse;
  await send('/webauthn/register', {
    publicKey: {
      credential: {
        ...credentialJson(credential),
        response: {
          attestationObject: encode(response.attestationObject),
          clientDataJSON: encode(response.clientDataJSON),
          transports: response.getTransports(),
        },
      },
      label,
    },
  });
}

/**
 * Logs in with a passkey as second factor.
 *
 * @throws {PasskeyError} if unsupported, cancelled or rejected
 */
export async function loginWithPasskey(): Promise<void> {
  requireSupport();
  const options = await apiRequest<RequestOptionsJson>('POST', '/webauthn/authenticate/options');
  const credential = await ask(() =>
    navigator.credentials.get({ publicKey: requestOptions(options) }),
  );
  const response = credential.response as AuthenticatorAssertionResponse;
  await send('/login/webauthn', {
    ...credentialJson(credential),
    response: {
      authenticatorData: encode(response.authenticatorData),
      clientDataJSON: encode(response.clientDataJSON),
      signature: encode(response.signature),
      userHandle: response.userHandle === null ? null : encode(response.userHandle),
    },
  });
}

/**
 * Fails early if the browser has no passkey support.
 *
 * @throws {PasskeyError} with reason `UNSUPPORTED`
 */
function requireSupport(): void {
  if (!supportsPasskeys()) {
    throw new PasskeyError('UNSUPPORTED');
  }
}

/**
 * Runs the browser ceremony and maps a cancel to a {@link PasskeyError}.
 *
 * @param ceremony the call of `navigator.credentials`
 * @returns the public key credential
 */
async function ask(ceremony: () => Promise<Credential | null>): Promise<PublicKeyCredential> {
  try {
    const credential = await ceremony();
    if (credential === null) {
      throw new PasskeyError('CANCELLED');
    }
    return credential as PublicKeyCredential;
  } catch (error: unknown) {
    if (error instanceof PasskeyError) {
      throw error;
    }
    throw new PasskeyError('CANCELLED');
  }
}

/**
 * Posts the answer of a ceremony; any refusal of the server becomes `REJECTED`, with its problem
 * code if it sent one.
 *
 * @param path the endpoint
 * @param body the answer
 */
async function send(path: string, body: unknown): Promise<void> {
  try {
    await apiRequest<unknown>('POST', path, body);
  } catch (error: unknown) {
    throw new PasskeyError('REJECTED', error instanceof ApiProblem ? error.code : undefined);
  }
}

/**
 * Converts creation options for the browser.
 *
 * @param json the server options
 * @returns the browser options
 */
function creationOptions(json: CreationOptionsJson): PublicKeyCredentialCreationOptions {
  return {
    challenge: decode(json.challenge),
    rp: json.rp,
    user: { id: decode(json.user.id), name: json.user.name, displayName: json.user.displayName },
    pubKeyCredParams: [...json.pubKeyCredParams],
    ...(json.timeout === undefined ? {} : { timeout: json.timeout }),
    excludeCredentials: (json.excludeCredentials ?? []).map(descriptor),
    ...(json.authenticatorSelection === undefined
      ? {}
      : { authenticatorSelection: json.authenticatorSelection }),
    attestation: json.attestation ?? 'none',
  };
}

/**
 * Converts request options for the browser.
 *
 * @param json the server options
 * @returns the browser options
 */
function requestOptions(json: RequestOptionsJson): PublicKeyCredentialRequestOptions {
  return {
    challenge: decode(json.challenge),
    ...(json.rpId === undefined ? {} : { rpId: json.rpId }),
    ...(json.timeout === undefined ? {} : { timeout: json.timeout }),
    allowCredentials: (json.allowCredentials ?? []).map(descriptor),
    userVerification: json.userVerification ?? 'required',
  };
}

/**
 * Converts a credential descriptor.
 *
 * @param json the descriptor of the server
 * @returns the descriptor for the browser
 */
function descriptor(json: DescriptorJson): PublicKeyCredentialDescriptor {
  return {
    id: decode(json.id),
    type: 'public-key',
    ...(json.transports === undefined
      ? {}
      : { transports: [...json.transports] as AuthenticatorTransport[] }),
  };
}

/**
 * Common fields of a credential answer.
 *
 * @param credential the credential
 * @returns the JSON fields without the response
 */
function credentialJson(credential: PublicKeyCredential): Record<string, unknown> {
  return {
    id: credential.id,
    rawId: encode(credential.rawId),
    type: credential.type,
    clientExtensionResults: credential.getClientExtensionResults(),
    authenticatorAttachment: credential.authenticatorAttachment,
  };
}

/**
 * Decodes Base64url.
 *
 * @param text the encoded text
 * @returns the bytes
 */
export function decode(text: string): ArrayBuffer {
  const base64 = text.replaceAll('-', '+').replaceAll('_', '/');
  const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

/**
 * Encodes bytes as Base64url without padding.
 *
 * @param buffer the bytes
 * @returns the text
 */
export function encode(buffer: ArrayBuffer): string {
  let binary = '';
  for (const byte of new Uint8Array(buffer)) {
    binary += String.fromCharCode(byte);
  }
  // '=' occurs only as padding at the end, so removing every one needs no pattern.
  return btoa(binary).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
}
