/**
 * State of the filter of a shown list of positions (029 data-model.md: Positionsfilter).
 *
 * The page already has all positions, so the filter works in the browser only: the term reaches
 * neither the server nor an address or storage, and it ends with the page (029 FR-015, FR-016).
 */
import { useCallback, useEffect, useMemo, useState } from 'react';
import type { Building } from '../mandates/buildings';
import type { PositionGroup } from '../mandates/positionGroups';
import type { Position } from '../mandates/positionsApi';
import {
  matchPosition,
  searchable,
  type Match,
  type Searchable,
  type Surrounding,
} from './positionMatch';
import { queryProblem } from './searchApi';
import { words } from './searchText';

/** Time from the last input until list and count follow (029 FR-004, research R4). */
export const FILTER_DELAY_MS = 300;

/** Message of a term without comparable word or with invisible characters (029 FR-003). */
const INVALID = 'Bitte Buchstaben oder Ziffern eingeben.';

/** What a page shows: a mandate or one of its closed versions. */
export interface FilteredState {
  /** The positions. */
  readonly positions?: readonly Position[] | undefined;
  /** The groups and rooms. */
  readonly positionGroups?: readonly PositionGroup[] | undefined;
  /** The buildings. */
  readonly buildings?: readonly Building[] | undefined;
}

/** The position that a hit of the search opened (026 FR-011). */
export interface FilterTarget {
  /** Its ID, if the page shows it. */
  readonly id?: string | undefined;
  /** Changes with every jump, even to the same position. */
  readonly key?: string | undefined;
}

/** The filter as the pages use it. */
export interface PositionFilter {
  /** The content of the field. */
  readonly text: string;
  /** Whether positions are filtered. */
  readonly active: boolean;
  /** Why the entered term does not filter. */
  readonly problem: string | undefined;
  /** Number of matching positions; all without active filter. */
  readonly count: number;
  /** Number of all positions of the page. */
  readonly total: number;
  /** Changes the content of the field. */
  readonly setText: (text: string) => void;
  /** Empties field and filter at once. */
  readonly reset: () => void;
  /** Whether a position is visible. */
  readonly shows: (positionId: string) => boolean;
  /** Why a position matches; undefined without active filter. */
  readonly matchOf: (positionId: string) => Match | undefined;
}

/**
 * The names of group and building of a position (026 FR-002).
 *
 * @param position the position
 * @param state the shown state
 * @returns the names
 */
function surroundingsOf(position: Position, state: FilteredState): readonly Surrounding[] {
  const group = state.positionGroups?.find((entry) => entry.id === position.groupId);
  if (group === undefined) {
    return [];
  }
  const building = state.buildings?.find((entry) => entry.id === group.buildingId);
  return [
    { label: 'Raum oder Gruppe', name: group.name },
    ...(building === undefined ? [] : [{ label: 'Gebäude', name: building.name }]),
  ];
}

/**
 * Why a term cannot filter.
 *
 * @param term the term without outer spaces
 * @returns the message; undefined for an empty or valid term
 */
function problemOf(term: string): string | undefined {
  if (term === '') {
    return undefined;
  }
  const refused = queryProblem(term);
  if (refused !== undefined) {
    return refused;
  }
  // The characters that the server refuses, for example invisible ones from a pasted text.
  return /[\p{C}\p{Zl}\p{Zp}]/u.test(term) || words(term).length === 0 ? INVALID : undefined;
}

/** The input of the filter: what the field shows and what takes effect. */
interface FilterInput {
  /** The content of the field. */
  readonly text: string;
  /** The term in effect, without outer spaces. */
  readonly term: string;
  /** Changes the content of the field; the term follows after {@link FILTER_DELAY_MS}. */
  readonly setText: (text: string) => void;
  /** Empties both at once. */
  readonly reset: () => void;
}

/**
 * The input, which ends with the page: also when the browser kept the page while another was shown
 * (FR-015).
 *
 * @returns the input
 */
function useFilterInput(): FilterInput {
  const [text, setText] = useState('');
  const [term, setTerm] = useState('');
  const reset = useCallback((): void => {
    setText('');
    setTerm('');
  }, []);

  useEffect(() => {
    const timer = setTimeout(() => {
      setTerm(text.trim());
    }, FILTER_DELAY_MS);
    return () => {
      clearTimeout(timer);
    };
  }, [text]);

  useEffect(() => {
    /**
     * Empties the filter of a page that the browser kept.
     *
     * @param event tells whether the page was kept
     */
    const restored = (event: PageTransitionEvent): void => {
      if (event.persisted) {
        reset();
      }
    };
    window.addEventListener('pageshow', restored);
    return () => {
      window.removeEventListener('pageshow', restored);
    };
  }, [reset]);

  return { text, term, setText, reset };
}

/** The prepared positions by ID. */
type Subjects = ReadonlyMap<string, Searchable>;

/**
 * Prepares the positions; typing does not repeat it.
 *
 * @param state the shown state
 * @returns the positions with the names around them
 */
function useSubjects(state: FilteredState): Subjects {
  const { positions, positionGroups, buildings } = state;
  return useMemo(
    () =>
      new Map(
        (positions ?? []).map((position) => [
          position.id,
          searchable(position, surroundingsOf(position, { positionGroups, buildings })),
        ]),
      ),
    [positions, positionGroups, buildings],
  );
}

/**
 * The matching positions of a term.
 *
 * @param term the term without outer spaces
 * @param subjects the prepared positions
 * @returns why each position matches by ID, or undefined if the term does not filter
 */
function matchesOf(term: string, subjects: Subjects): ReadonlyMap<string, Match> | undefined {
  // Without positions there is no field to reset the filter, so it must not hide empty groups.
  if (term === '' || problemOf(term) !== undefined || subjects.size === 0) {
    return undefined;
  }
  const wanted = words(term);
  const found = new Map<string, Match>();
  for (const [id, subject] of subjects) {
    const match = matchPosition(wanted, subject);
    if (match !== undefined) {
      found.set(id, match);
    }
  }
  return found;
}

/**
 * Tells once per jump to a position that it happened.
 *
 * @param key the key of the last jump
 * @returns true while rendering for the first time after a jump
 */
function useJumped(key: string | undefined): boolean {
  const [seen, setSeen] = useState(key);
  if (key === seen) {
    return false;
  }
  setSeen(key);
  return true;
}

/**
 * The filter of a page.
 *
 * @param state the shown positions, groups and buildings
 * @param target the position a hit of the search opened, if any
 * @returns the filter
 */
export function usePositionFilter(state: FilteredState, target: FilterTarget = {}): PositionFilter {
  const { text, term, setText, reset } = useFilterInput();
  const subjects = useSubjects(state);
  const matches = useMemo(() => matchesOf(term, subjects), [term, subjects]);
  const { id } = target;
  if (useJumped(target.key) && id !== undefined) {
    // While rendering, so the position is visible before the page scrolls to it (research R5). An
    // input that has not taken effect yet could hide it a moment later.
    const pending = matchesOf(text.trim(), subjects);
    if ([matches, pending].some((found) => found?.has(id) === false)) {
      reset();
    }
  }

  /**
   * Whether a position is visible.
   *
   * @param positionId its ID
   * @returns true without active filter or if it matches
   */
  const shows = (positionId: string): boolean => matches?.has(positionId) !== false;

  /**
   * Why a position matches.
   *
   * @param positionId its ID
   * @returns the places, or undefined if it does not match or nothing is filtered
   */
  const matchOf = (positionId: string): Match | undefined => matches?.get(positionId);

  return {
    text,
    active: matches !== undefined,
    problem: problemOf(term),
    count: matches?.size ?? subjects.size,
    total: subjects.size,
    setText,
    reset,
    shows,
    matchOf,
  };
}
