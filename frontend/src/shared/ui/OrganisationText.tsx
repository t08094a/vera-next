/**
 * Shows the name of the organisation and its contact for access questions on the pages without
 * login (006 US2, FR-010, contracts/ui.md, research R10).
 *
 * All values are output as text only. Links with `mailto:` or `tel:` are built only after the
 * format was checked again in the browser; otherwise the value is shown as plain text.
 */
import { programLogoUrl, useOrganisation } from '../../app/OrganisationContext';
import type { PublicOrganisation } from '../../app/OrganisationContext';

/** Contact for access questions (AccessContact). */
export type AccessContact = PublicOrganisation['accessContact'];

/** Same rule as the server: ASCII local part, domain with at least one dot, no IP literals. */
const EMAIL =
  /^[A-Za-z0-9._%+-]{1,64}@(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\.)+[A-Za-z]{2,63}$/;

/** Same rule as the server: optional leading plus, digits and separators. */
const PHONE = /^\+?[0-9 ()/-]{5,30}$/;

/** Longest e-mail address (RFC 5321). */
const MAX_EMAIL = 254;

/** Fewest digits of a telephone number. */
const MIN_PHONE_DIGITS = 5;

/**
 * Builds the `mailto:` link of an e-mail address.
 *
 * @param email the address
 * @returns the link, or `undefined` if the address does not have the expected format
 */
export function mailtoHref(email: string | undefined): string | undefined {
  if (email === undefined || email.length > MAX_EMAIL || !EMAIL.test(email)) {
    return undefined;
  }
  return `mailto:${email}`;
}

/**
 * Builds the `tel:` link of a telephone number; separators are removed.
 *
 * @param phone the number
 * @returns the link, or `undefined` if the number does not have the expected format
 */
export function telHref(phone: string | undefined): string | undefined {
  if (phone === undefined || !PHONE.test(phone)) {
    return undefined;
  }
  const digits = phone.replace(/[^0-9+]/g, '');
  if (digits.replace('+', '').length < MIN_PHONE_DIGITS) {
    return undefined;
  }
  return `tel:${digits}`;
}

/**
 * A value as link if it has the expected format, otherwise as text.
 *
 * @param props the properties
 * @param props.value the value
 * @param props.href the link, or `undefined`
 * @returns the value
 */
function LinkOrText({
  value,
  href,
}: {
  readonly value: string;
  readonly href: string | undefined;
}): React.JSX.Element {
  return href === undefined ? <>{value}</> : <a href={href}>{value}</a>;
}

/**
 * The box „Fragen zum Zugang“ with label, e-mail and telephone.
 *
 * @param props the properties
 * @param props.contact the contact
 * @returns the box
 */
export function AccessContactBox({
  contact,
}: {
  readonly contact: AccessContact;
}): React.JSX.Element {
  return (
    <aside aria-label="Fragen zum Zugang" className="access-contact">
      <h2>Fragen zum Zugang</h2>
      <p>{contact.label}</p>
      <ul>
        {contact.email !== undefined && (
          <li>
            E-Mail: <LinkOrText value={contact.email} href={mailtoHref(contact.email)} />
          </li>
        )}
        {contact.phone !== undefined && (
          <li>
            Telefon: <LinkOrText value={contact.phone} href={telHref(contact.phone)} />
          </li>
        )}
      </ul>
    </aside>
  );
}

/**
 * Name of the organisation and its contact, shown under the heading of the pages without login.
 * Without an organisation nothing is shown.
 *
 * @returns the details, or nothing
 */
export function OrganisationIntro(): React.JSX.Element | null {
  const { organisation } = useOrganisation();
  if (organisation === null || organisation === undefined) {
    return null;
  }
  const logo = programLogoUrl(organisation);
  return (
    <>
      <p className="organisation-name">
        {logo !== undefined && (
          <>
            <img
              className="organisation-logo"
              src={logo}
              alt={organisation.name}
              height={48}
            />{' '}
          </>
        )}
        {organisation.name}
      </p>
      <AccessContactBox contact={organisation.accessContact} />
    </>
  );
}
