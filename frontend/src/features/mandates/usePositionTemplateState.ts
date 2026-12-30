/**
 * Loads whether a stored free position is proposed for all or assigned to a template (048 FR-003,
 * FR-019).
 */
import { useEffect, useState } from 'react';
import { getPositionTemplateState, type PositionTemplateState } from './proposalsApi';

/** A position nobody proposed or assigned. */
const FREE: PositionTemplateState = { proposed: false };

/**
 * Loads the state each time the form opens. Without an answer the position counts as free: the
 * server checks a proposal again and explains a refusal.
 *
 * @param mandateId the mandate
 * @param positionId the free position; undefined for a new one or one with an origin
 * @returns the state; undefined while it is loading
 */
export function usePositionTemplateState(
  mandateId: string,
  positionId: string | undefined,
): PositionTemplateState | undefined {
  const [state, setState] = useState<PositionTemplateState | undefined>(
    positionId === undefined ? FREE : undefined,
  );
  useEffect(() => {
    if (positionId === undefined) {
      return undefined;
    }
    let active = true;
    getPositionTemplateState(mandateId, positionId).then(
      (loaded) => {
        if (active) {
          setState(loaded);
        }
      },
      () => {
        if (active) {
          setState(FREE);
        }
      },
    );
    return () => {
      active = false;
    };
  }, [mandateId, positionId]);
  return state;
}
