import { describe, expect, it } from 'vitest';
import app from '../src/index';

describe('Home Assistant OAuth client metadata', () => {
  it('publishes the Android redirect URI in the first page', async () => {
    const response = await app.request('/');
    const html = await response.text();

    expect(response.status).toBe(200);
    expect(html).toContain('<link rel="redirect_uri" href="danieta-widgets://auth/callback">');
  });
});
