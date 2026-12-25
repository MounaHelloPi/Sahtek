import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useSlowLoading } from './hooks/useSlowLoading';

describe('useSlowLoading', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it("n'annonce rien tant que le chargement est court", () => {
    const { result } = renderHook(() => useSlowLoading(true, 3000));
    act(() => vi.advanceTimersByTime(2999));
    expect(result.current).toBe(false);
  });

  it('annonce le réveil du serveur après le délai, puis se tait une fois chargé', () => {
    const { result, rerender } = renderHook(({ loading }) => useSlowLoading(loading, 3000), { initialProps: { loading: true } });
    act(() => vi.advanceTimersByTime(3000));
    expect(result.current).toBe(true);
    rerender({ loading: false });
    expect(result.current).toBe(false);
  });
});
