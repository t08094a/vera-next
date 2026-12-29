/**
 * Navigation between the pages of the administration (002 contracts/ui.md: Routen; 004
 * contracts/ui.md: Routen; 006 contracts/ui.md; 008 contracts/ui.md).
 */
import { useEffect, useState } from 'react';
import { Link, NavLink } from 'react-router';
import { useOrganisation } from '../../app/OrganisationContext';
import { formatDateTime } from '../../shared/format/date';
import { ActionMark } from '../../shared/ui/ActionMark';
import { BankDirectoryNotice } from './BankDirectoryNotice';
import { getContributionSettings } from './contributionSettingsApi';
import { getAdminOrganisation, type AdminOrganisation } from './organisationApi';
import { getRetentionOverview, needsAttention } from './retentionApi';

/** Properties of {@link AdminNav}. */
export interface AdminNavProps {
  /**
   * The state from the page „Aufbewahrung“, which knows it after each of its actions; without it the
   * navigation loads the overview itself.
   */
  readonly attention?: boolean | undefined;
  /**
   * The state from the page „Organisation“, which knows after a confirmation that no check is
   * pending; without it the navigation loads the organisation itself.
   */
  readonly reviewed?: boolean | undefined;
}

/**
 * Links to the pages of the administration. „Organisation“ comes first and carries a mark while
 * no organisation is created (006 US1). „Aufbewahrung“ carries a mark with text for screen
 * readers when an approval, a confirmation after a restore or a requested lifting waits. After
 * another administrator changed the organisation, a notice asks to check it until confirmed (R-19).
 * Conspicuous changes of the bank sort code directory show a notice until confirmed (R-20). The
 * notices follow the navigation, because beside the content it is too narrow for them (031 FR-007).
 *
 * @param props the properties
 * @param props.attention the state from the page „Aufbewahrung“
 * @param props.reviewed the state from the page „Organisation“
 * @returns the navigation and the notices
 */
export function AdminNav({ attention: known, reviewed }: AdminNavProps): React.JSX.Element {
  const [loaded, setLoaded] = useState(false);
  const attention = known ?? loaded;
  const { organisation } = useOrganisation();
  const [changed, setChanged] = useState<AdminOrganisation | undefined>(undefined);
  const [creditorChanged, setCreditorChanged] = useState(false);
  const review = reviewed === true || changed?.reviewPending !== true ? undefined : changed;

  useEffect(() => {
    let active = true;
    getAdminOrganisation().then(
      (loadedOrganisation) => {
        if (active && loadedOrganisation !== null) {
          setChanged(loadedOrganisation);
        }
      },
      () => {
        // The notice is a hint only; without an answer the navigation works as before.
      },
    );
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;
    getContributionSettings().then(
      (settings) => {
        if (active) {
          setCreditorChanged(settings.creditorNotice !== null);
        }
      },
      () => {
        // The mark is a hint only; without an answer the navigation works as before.
      },
    );
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (known !== undefined) {
      return undefined;
    }
    let active = true;
    getRetentionOverview().then(
      (overview) => {
        if (active) {
          setLoaded(needsAttention(overview));
        }
      },
      () => {
        // The mark is a hint only; without an answer the navigation works as before.
      },
    );
    return () => {
      active = false;
    };
  }, [known]);

  return (
    <>
      <nav aria-label="Verwaltung" className="admin-nav">
        <NavLink to="/verwaltung/organisation">
          Organisation
          {(organisation === null || review !== undefined) && <ActionMark />}
        </NavLink>{' '}
        <NavLink to="/verwaltung/freigaben">Freigaben</NavLink>{' '}
        <NavLink to="/verwaltung/einladungen">Einladungscodes</NavLink>{' '}
        <NavLink to="/verwaltung/konten">Konten und Rollen</NavLink>{' '}
        <NavLink to="/verwaltung/uebergaben">Übergaben bei Ausfall</NavLink>{' '}
        <NavLink to="/verwaltung/aufbewahrung">
          Aufbewahrung
          {attention && <ActionMark />}
        </NavLink>{' '}
        <NavLink to="/verwaltung/steuersaetze">Umsatzsteuersätze</NavLink>{' '}
        <NavLink to="/verwaltung/pruefgrenzen">Prüfgrenzen</NavLink>{' '}
        <NavLink to="/verwaltung/einzelstuecke">Einzelstücke</NavLink>{' '}
        <NavLink to="/verwaltung/positionsvorlagen">Positionsvorlagen</NavLink>{' '}
        <NavLink to="/verwaltung/aushaendigung">Aushändigung der Unterlagen</NavLink>{' '}
        <NavLink to="/verwaltung/ueberpruefung">Überprüfung der Summen</NavLink>{' '}
        <NavLink to="/verwaltung/anlagen">Anlagen zum Antrag</NavLink>{' '}
        <NavLink to="/verwaltung/sonderkuendigung">Sonderkündigung</NavLink>{' '}
        <NavLink to="/verwaltung/haeufige-fragen">Häufige Fragen</NavLink>{' '}
        <NavLink to="/verwaltung/beitragseinzug">
          Beitragseinzug
          {creditorChanged && <ActionMark />}
        </NavLink>
      </nav>
      <div className="admin-notices">
        {review !== undefined && (
          <p role="note" className="notice">
            Die Angaben der Organisation wurden am {formatDateTime(review.lastChangedAt)} von{' '}
            {review.lastChangedBy} geändert. Bitte prüfen Sie sie, vor allem den Kontakt für Fragen
            zum Zugang. <Link to="/verwaltung/organisation">Angaben prüfen</Link>
          </p>
        )}
        <BankDirectoryNotice />
      </div>
    </>
  );
}
