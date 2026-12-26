import { describe, expect, it } from 'vitest';
import { soundMix } from './panoramaSound';

describe('soundMix', () => {
  it('mouettes le matin et le jour, cigales le soir', () => {
    expect(soundMix(0)).toEqual({ gulls: 1, cicadas: 0 });
    expect(soundMix(0.5)).toEqual({ gulls: 1, cicadas: 0 });
    expect(soundMix(1)).toEqual({ gulls: 0, cicadas: 1 });
  });
  it('fondu continu entre les deux, la somme reste 1', () => {
    const m = soundMix(0.72);
    expect(m.gulls).toBeGreaterThan(0);
    expect(m.cicadas).toBeGreaterThan(0);
    expect(m.gulls + m.cicadas).toBeCloseTo(1);
  });
});
