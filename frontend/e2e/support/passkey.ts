/**
 * Virtual WebAuthn authenticator of Chromium for end-to-end tests (research R13).
 *
 * The authenticator behaves like a platform passkey with user verification (PIN or biometrics,
 * FR-001, research R5): it stores discoverable credentials and confirms presence and
 * verification automatically.
 */
import type { CDPSession, Page } from '@playwright/test';

/** A credential as stored by the virtual authenticator. */
export interface VirtualCredential {
  /** Credential ID, Base64-encoded. */
  readonly credentialId: string;
  /** Whether the credential is discoverable (resident). */
  readonly isResidentCredential: boolean;
  /** Signature counter after the last use. */
  readonly signCount: number;
}

/** Handle to a virtual authenticator attached to one page. */
export interface VirtualPasskey {
  /** Lists the credentials currently stored in the authenticator. */
  credentials(): Promise<readonly VirtualCredential[]>;
  /**
   * Sets whether the next ceremonies succeed with user verification.
   *
   * @param verified false simulates a failed PIN or biometric check
   */
  setUserVerified(verified: boolean): Promise<void>;
  /** Removes the authenticator and all of its credentials. */
  remove(): Promise<void>;
}

/** Response of `WebAuthn.getCredentials`, reduced to the fields used here. */
interface GetCredentialsResponse {
  readonly credentials: readonly VirtualCredential[];
}

/** Virtual authenticator controlled over the Chrome DevTools Protocol. */
class ChromiumVirtualPasskey implements VirtualPasskey {
  /**
   * Wraps an authenticator that already exists in the given session.
   *
   * @param session DevTools session of the page
   * @param authenticatorId ID returned by `WebAuthn.addVirtualAuthenticator`
   */
  constructor(
    private readonly session: CDPSession,
    private readonly authenticatorId: string,
  ) {}

  /**
   * Lists the stored credentials.
   *
   * @returns the credentials of this authenticator
   */
  async credentials(): Promise<readonly VirtualCredential[]> {
    const response = (await this.session.send('WebAuthn.getCredentials', {
      authenticatorId: this.authenticatorId,
    })) as GetCredentialsResponse;
    return response.credentials;
  }

  /**
   * Sets whether the next ceremonies pass user verification.
   *
   * @param verified false simulates a failed PIN or biometric check
   */
  async setUserVerified(verified: boolean): Promise<void> {
    await this.session.send('WebAuthn.setUserVerified', {
      authenticatorId: this.authenticatorId,
      isUserVerified: verified,
    });
  }

  /** Removes the authenticator and detaches from the page. */
  async remove(): Promise<void> {
    await this.session.send('WebAuthn.removeVirtualAuthenticator', {
      authenticatorId: this.authenticatorId,
    });
    await this.session.detach();
  }
}

/**
 * Attaches a new virtual authenticator to the page.
 *
 * @param page the page whose browser context gets the authenticator
 * @returns a handle to inspect and remove the authenticator
 */
export async function addVirtualPasskey(page: Page): Promise<VirtualPasskey> {
  const session: CDPSession = await page.context().newCDPSession(page);
  await session.send('WebAuthn.enable');
  const { authenticatorId } = await session.send('WebAuthn.addVirtualAuthenticator', {
    options: {
      protocol: 'ctap2',
      transport: 'internal',
      hasResidentKey: true,
      hasUserVerification: true,
      isUserVerified: true,
      automaticPresenceSimulation: true,
    },
  });
  return new ChromiumVirtualPasskey(session, authenticatorId);
}
