/**
 * Choice of the day whose state counts for the collection (027 US2; FR-018, FR-019;
 * contracts/ui.md): today, or a certain day, for example 31 December to collect in January for the
 * year before. Below it names the fiscal year that follows, with premium rate and cutoff.
 */
import { useId } from 'react';
import { formatDate } from '../../shared/format/date';
import { formatPerMille } from '../../shared/format/perMille';
import type { ContributionOverview, ContributionYear } from './contributionApi';
import { allowedDay, chosenYear, referenceDay, type ReferenceChoice } from './referenceDay';

/** Properties of {@link ReferenceDateChoice}. */
interface ReferenceDateChoiceProps {
  /** The allowed days and fiscal years of the server. */
  readonly overview: ContributionOverview;
  /** The current choice. */
  readonly choice: ReferenceChoice;
  /** Whether the server refused the current day. */
  readonly refused: boolean;
  /** Called with every change. */
  readonly onChange: (choice: ReferenceChoice) => void;
}

/**
 * The choice of the reference day.
 *
 * @param props the properties
 * @returns the group with the details of the fiscal year
 */
export function ReferenceDateChoice(props: ReferenceDateChoiceProps): React.JSX.Element {
  const { overview, choice, onChange } = props;
  const id = useId();
  const year = chosenYear(choice, overview);
  return (
    <>
      <fieldset>
        <legend>Welcher Stand soll zählen?</legend>
        <label>
          <input
            type="radio"
            name={`${id}-kind`}
            checked={choice.kind === 'today'}
            onChange={() => {
              onChange({ kind: 'today' });
            }}
          />{' '}
          Heute ({formatDate(overview.today)})
        </label>
        <label>
          <input
            type="radio"
            name={`${id}-kind`}
            checked={choice.kind === 'day'}
            onChange={() => {
              onChange({ kind: 'day', day: overview.suggestedReferenceDate });
            }}
          />{' '}
          Bestimmter Tag
        </label>
        {choice.kind === 'day' && <DayField {...props} day={choice.day} id={id} />}
      </fieldset>
      <div aria-live="polite">
        {year !== undefined && (
          <YearDetails year={year} referenceDate={referenceDay(choice, overview)} />
        )}
      </div>
    </>
  );
}

/**
 * The date field for a certain day.
 *
 * @param props the properties
 * @param props.overview the allowed days
 * @param props.refused whether the server refused the day
 * @param props.onChange called with every change
 * @param props.day the entered day
 * @param props.id prefix of the element IDs
 * @returns the field with hint and error
 */
function DayField({
  overview,
  refused,
  onChange,
  day,
  id,
}: ReferenceDateChoiceProps & { readonly day: string; readonly id: string }): React.JSX.Element {
  const outside = refused || (day !== '' && !allowedDay(day, overview));
  return (
    <>
      <p className="field">
        <label htmlFor={`${id}-day`}>Stand vom</label>{' '}
        <input
          id={`${id}-day`}
          type="date"
          required
          min={overview.earliestReferenceDate}
          max={overview.today}
          value={day}
          aria-invalid={outside ? true : undefined}
          aria-describedby={outside ? `${id}-error ${id}-hint` : `${id}-hint`}
          onChange={(event) => {
            onChange({ kind: 'day', day: event.target.value });
          }}
        />
      </p>
      {outside && (
        <p id={`${id}-error`} className="field-error" role="alert">
          Bitte einen Tag zwischen {formatDate(overview.earliestReferenceDate)} und heute wählen.
        </p>
      )}
      <p id={`${id}-hint`} className="hint">
        Zum Beispiel der 31.12., um im Januar noch den Beitrag für das vorige Jahr einzuziehen.
      </p>
    </>
  );
}

/**
 * Fiscal year, premium rate and cutoff that follow from the chosen day.
 *
 * @param props the properties
 * @param props.year the fiscal year
 * @param props.referenceDate the chosen day
 * @returns the details
 */
function YearDetails({
  year,
  referenceDate,
}: {
  readonly year: ContributionYear;
  readonly referenceDate: string;
}): React.JSX.Element {
  const cutoff = year.reductionCutoff;
  return (
    <>
      <p className="notice">
        Eingezogen wird für das <strong>Wirtschaftsjahr {year.label}</strong> (
        {formatDate(year.start)} bis {formatDate(year.end)}).
      </p>
      <p className={year.premiumRate === null ? 'warning' : undefined}>
        {year.premiumRate === null
          ? 'Für dieses Wirtschaftsjahr ist kein Prämiensatz hinterlegt.'
          : `Prämiensatz ${formatPerMille(year.premiumRate.perMille)} der aufgerundeten Summe${
              year.premiumRate.note === null ? '' : ` (${year.premiumRate.note})`
            }.`}
      </p>
      <p className={cutoff === null ? 'warning' : undefined}>
        {cutoff === null
          ? 'Für dieses Wirtschaftsjahr ist kein Stichtag für Reduzierungen hinterlegt.'
          : `Stichtag für Reduzierungen: ${formatDate(cutoff)}`}
      </p>
      {cutoff !== null && cutoff > referenceDate && (
        <p className="hint">
          Der Stichtag {formatDate(cutoff)} liegt nach dem gewählten Tag. Es zählt nur die Summe am
          gewählten Tag.
        </p>
      )}
      {year.runs.length > 0 && (
        <p className="hint">
          Für dieses Wirtschaftsjahr wurde bereits {year.runs.length}-mal eine Datei erzeugt.
        </p>
      )}
    </>
  );
}
