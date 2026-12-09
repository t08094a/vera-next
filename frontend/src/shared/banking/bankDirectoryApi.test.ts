/** Tests of the lookup and loading of the directory (007 T026, FR-006, FR-012, SC-002). */
import { renderHook, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { lookupBank, type BankDirectory } from './bankDirectoryApi';
import { resetBankDirectory, useBankDirectory } from './useBankDirectory';

const DIRECTORY: BankDirectory = {
  validFrom: '2026-12-07',
  validUntil: '2027-03-07',
  banks: {
    '37040044': { name: 'Commerzbank Köln', place: 'Köln', bic: 'COBADEFFXXX' },
  },
};

describe('lookupBank', () => {
  it('findet die Bank einer gültigen deutschen IBAN, auch mit Leerzeichen', () => {
    expect(lookupBank(DIRECTORY, 'de89 3704 0044 0532 0130 00')).toEqual({
      kind: 'bank',
      bank: DIRECTORY.banks['37040044'],
    });
  });

  it('meldet unbekannte Bankleitzahl, nichts bei ausländischer oder ungültiger IBAN', () => {
    expect(lookupBank(DIRECTORY, 'DE97990000000123456789')).toEqual({ kind: 'unknown' });
    expect(lookupBank(DIRECTORY, 'AT611904300234573201')).toEqual({ kind: 'none' });
    expect(lookupBank(DIRECTORY, 'DE89370400440532013001')).toEqual({ kind: 'none' });
  });

  it('braucht für Prüfung und Ermittlung unter 20 ms je Eingabe', () => {
    const banks: BankDirectory['banks'] = {};
    for (let code = 20_000_000; code < 23_600_000; code += 1_000) {
      banks[String(code)] = { name: 'Testbank', place: 'Teststadt', bic: null };
    }
    const big = { ...DIRECTORY, banks: { ...banks, ...DIRECTORY.banks } };
    const start = performance.now();
    for (let i = 0; i < 100; i++) {
      lookupBank(big, 'DE89370400440532013000');
    }
    expect((performance.now() - start) / 100).toBeLessThan(20);
  });
});

describe('useBankDirectory', () => {
  afterEach(() => {
    resetBankDirectory();
    vi.unstubAllGlobals();
  });

  it('lädt einmal je Sitzung, ohne IBAN in der Anfrage', async () => {
    const fetch = vi.fn(() =>
      Promise.resolve(new Response(JSON.stringify(DIRECTORY), { status: 200 })),
    );
    vi.stubGlobal('fetch', fetch);

    const first = renderHook(() => useBankDirectory(true));
    const second = renderHook(() => useBankDirectory(true));

    await waitFor(() => {
      expect(first.result.current).toEqual(DIRECTORY);
      expect(second.result.current).toEqual(DIRECTORY);
    });
    expect(fetch).toHaveBeenCalledTimes(1);
    expect(fetch.mock.calls[0]).toEqual([
      '/api/bank-directory',
      expect.objectContaining({ credentials: 'same-origin', cache: 'no-cache' }),
    ]);
  });

  it('lädt nichts, solange nicht gebraucht, und bleibt nach Fehler leer', async () => {
    const fetch = vi.fn(() => Promise.resolve(new Response('', { status: 500 })));
    vi.stubGlobal('fetch', fetch);

    const unused = renderHook(() => useBankDirectory(false));
    expect(fetch).not.toHaveBeenCalled();
    unused.unmount();

    const failing = renderHook(() => useBankDirectory(true));
    await waitFor(() => {
      expect(fetch).toHaveBeenCalledTimes(1);
    });
    expect(failing.result.current).toBeUndefined();
  });
});
