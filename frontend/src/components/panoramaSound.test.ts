import { describe, expect, it } from 'vitest';
import { soundMix } from './panoramaSound';

describe('soundMix', () => {
  it('mouettes le matin seulement, cigales le soir seulement', () => {
    expect(soundMix(0)).toEqual({ gulls: 1, cicadas: 0 });
    expect(soundMix(0.5)).toEqual({ gulls: 0, cicadas: 0 });
    expect(soundMix(1)).toEqual({ gulls: 0, cicadas: 1 });
  });
  it('fondu continu entre le matin et le jour', () => {
    const m = soundMix(0.26);
    expect(m.gulls).toBeGreaterThan(0);
    expect(m.gulls).toBeLessThan(1);
  });
});
