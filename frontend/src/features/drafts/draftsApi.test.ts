/**
 * Tests of the requests of the drafts (025 contracts/api.md).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import {
  countDrafts,
  deleteDraft,
  getDraft,
  isContinuable,
  isDraftOf,
  listDrafts,
  markDraftSaved,
  saveDraft,
} from './draftsApi';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('draftsApi', () => {
  it('sichert mit Ziel, Werten und Stand des Mandats', async () => {
    const requests = stubServer({
      'PUT /api/drafts': { status: 200, body: { id: 'd1', savedAt: '2026-12-23T10:00:00Z' } },
    });

    const saved = await saveDraft({ form: 'POSITION', mandateId: 'm1' }, { title: 'Pflug' }, 3);

    expect(saved.id).toBe('d1');
    expect(requests[0]?.body).toEqual({
      form: 'POSITION',
      mandateId: 'm1',
      objectId: null,
      baseVersion: 3,
      values: { title: 'Pflug' },
    });
  });

  it('liest Liste, Anzahl und Entwurf und löscht', async () => {
    const requests = stubServer({
      'GET /api/drafts': { status: 200, body: { drafts: [{ id: 'd1' }] } },
      'GET /api/drafts/count': { status: 200, body: { count: 2, newMandates: 1, open: 1 } },
      'GET /api/drafts/d1': { status: 200, body: { id: 'd1', values: { name: 'A' } } },
      'DELETE /api/drafts/d1': { status: 204 },
    });

    expect(await listDrafts()).toHaveLength(1);
    expect((await countDrafts()).newMandates).toBe(1);
    expect((await getDraft('d1')).values).toEqual({ name: 'A' });
    await deleteDraft('d1');

    expect(requests.map((r) => r.call)).toContain('DELETE /api/drafts/d1');
  });

  it('meldet das Speichern, beim neuen Objekt mit Bindung', async () => {
    const requests = stubServer({ 'POST /api/drafts/d1/saved': { status: 204 } });

    await markDraftSaved('d1');
    await markDraftSaved('d1', { mandateId: 'm1', objectId: 'p1' });

    expect(requests[0]?.body).toEqual({});
    expect(requests[1]?.body).toEqual({ mandateId: 'm1', objectId: 'p1' });
  });

  it('ordnet Entwürfe Zielen zu und kennt fortsetzbare Zustände', () => {
    const draft = {
      id: 'd1',
      form: 'POSITION' as const,
      mandateId: 'm1',
      objectId: null,
      state: 'OPEN' as const,
      savedAt: '2026-12-23T10:00:00Z',
    };
    expect(isDraftOf(draft, { form: 'POSITION', mandateId: 'm1' })).toBe(true);
    expect(isDraftOf(draft, { form: 'POSITION', mandateId: 'm1', objectId: 'p1' })).toBe(false);
    expect(isContinuable('SAVED')).toBe(true);
    expect(isContinuable('MANDATE_ARCHIVED')).toBe(false);
  });
});
