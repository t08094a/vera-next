/**
 * Tests of the mark of a state (031 FR-010, contracts/ui.md „Mandatsliste“).
 */
import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { StatusBadge } from './StatusBadge';

describe('StatusBadge', () => {
  it.each([
    ['running', 'badge'],
    ['terminated', 'badge terminated'],
    ['archived', 'badge archived'],
  ] as const)('zeigt den Text, Zustand „%s“ mit eigenem Rand', (state, classes) => {
    render(<StatusBadge state={state}>gekündigt zum 31.12.2026</StatusBadge>);

    expect(screen.getByText('gekündigt zum 31.12.2026')).toHaveClass(classes, { exact: true });
  });
});
