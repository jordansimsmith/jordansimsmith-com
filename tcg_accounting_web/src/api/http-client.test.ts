import { beforeEach, afterEach, describe, it, expect, vi } from 'vitest';
import { createHttpClient } from './http-client';
import { setSession } from '../auth/session';
describe('HTTP client', () => {
  beforeEach(() => {
    localStorage.clear();
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });
  it('sends Basic credentials to both financial-year operations', async () => {
    // arrange
    setSession('jordan', 'password');
    const fetch = vi
      .fn()
      .mockResolvedValue({ ok: true, json: async () => ({}) });
    vi.stubGlobal('fetch', fetch);
    // act
    await createHttpClient().findFinancialYears();
    await createHttpClient().getFinancialYear(2027);
    // assert
    expect(fetch).toHaveBeenNthCalledWith(
      1,
      'https://api.tcg-accounting.jordansimsmith.com/financial-years',
      { headers: { Authorization: `Basic ${btoa('jordan:password')}` } },
    );
    expect(fetch).toHaveBeenNthCalledWith(
      2,
      'https://api.tcg-accounting.jordansimsmith.com/financial-years/2027',
      expect.anything(),
    );
  });
  it('preserves authorization and server failure status codes', async () => {
    // arrange
    setSession('jordan', 'password');
    const fetch = vi.fn();
    vi.stubGlobal('fetch', fetch);
    for (const status of [401, 403, 500]) {
      fetch.mockResolvedValue({ ok: false, status });
      // act
      const request = createHttpClient().findFinancialYears();
      // assert
      await expect(request).rejects.toMatchObject({ status });
    }
  });
  it('does not send a request without a session', async () => {
    // arrange
    const fetch = vi.fn();
    vi.stubGlobal('fetch', fetch);
    // act
    const request = createHttpClient().findFinancialYears();
    // assert
    await expect(request).rejects.toMatchObject({ status: 401 });
    expect(fetch).not.toHaveBeenCalled();
  });
});
