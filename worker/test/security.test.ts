import { describe, expect, it } from 'vitest';
import { sha256 } from '../src/security';

describe('security helpers', () => {
  it('hashes values deterministically without returning the source', async () => {
    const hash = await sha256('pairing-code');
    expect(hash).toHaveLength(64);
    expect(hash).toBe(await sha256('pairing-code'));
    expect(hash).not.toContain('pairing-code');
  });
});

