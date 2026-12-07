import { describe, expect, it } from 'vitest';
import { requiredApprovals } from './approvals';

describe('requiredApprovals', () => {
  it.each([
    [0.01, 1],
    [1000, 1],
    [1000.01, 2], // floating-point: 1000.01 / 1000 must not round down
    [2000, 2],
    [2500, 3],
    [3000, 3],
  ])('%d needs %d approval(s)', (amount, expected) => {
    expect(requiredApprovals(amount)).toBe(expected);
  });

  it('returns null for amounts that cannot be submitted', () => {
    expect(requiredApprovals(0)).toBeNull();
    expect(requiredApprovals(-5)).toBeNull();
    expect(requiredApprovals(Number.NaN)).toBeNull();
  });
});
