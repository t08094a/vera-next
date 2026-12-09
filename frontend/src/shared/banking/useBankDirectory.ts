import { useEffect, useState } from 'react';
import { fetchBankDirectory, type BankDirectory } from './bankDirectoryApi';

/** The directory of this page load, shared by all forms; reset after an error. */
let loading: Promise<BankDirectory> | undefined;

/**
 * Loads the directory once per page load (007 FR-012).
 *
 * @returns the pending or finished load
 */
function load(): Promise<BankDirectory> {
  loading ??= fetchBankDirectory().catch((error: unknown) => {
    loading = undefined;
    throw error;
  });
  return loading;
}

/** Forgets the loaded directory; for tests. */
export function resetBankDirectory(): void {
  loading = undefined;
}

/**
 * Provides the bank sort code directory while `enabled`. Until it is loaded and after an error
 * there is none; the form stays usable (contracts/ui.md).
 *
 * @param enabled whether the directory is needed, for example with direct debit
 * @returns the directory, or `undefined`
 */
export function useBankDirectory(enabled: boolean): BankDirectory | undefined {
  const [directory, setDirectory] = useState<BankDirectory | undefined>(undefined);
  useEffect(() => {
    if (!enabled || directory !== undefined) {
      return undefined;
    }
    let active = true;
    load().then(
      (loaded) => {
        if (active) {
          setDirectory(loaded);
        }
      },
      () => {
        // Without the directory no bank line is shown; saving stays possible.
      },
    );
    return () => {
      active = false;
    };
  }, [enabled, directory]);
  return directory;
}
