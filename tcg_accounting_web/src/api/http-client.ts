import { getSession } from '../auth/session';
import type { ApiClient } from './client';
import { ApiError } from './error';
const BASE_URL =
  import.meta.env.VITE_API_BASE_URL ||
  'https://api.tcg-accounting.jordansimsmith.com';
async function authenticatedFetch(path: string) {
  const session = getSession();
  if (!session) {
    throw new ApiError(401, 'Not authenticated');
  }
  const response = await fetch(`${BASE_URL}${path}`, {
    headers: { Authorization: `Basic ${session.token}` },
  });
  if (!response.ok) {
    throw new ApiError(response.status, `Request failed (${response.status})`);
  }
  return response.json();
}
export function createHttpClient(): ApiClient {
  return {
    async findFinancialYears() {
      return authenticatedFetch('/financial-years');
    },
    async getFinancialYear(financialYear) {
      return authenticatedFetch(`/financial-years/${financialYear}`);
    },
  };
}
