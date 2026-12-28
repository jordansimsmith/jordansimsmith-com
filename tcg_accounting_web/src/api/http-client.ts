import { getSession } from '../auth/session';
import type { ApiClient } from './client';
import { ApiError } from './error';
const BASE_URL =
  import.meta.env.VITE_API_BASE_URL ||
  'https://api.tcg-accounting.jordansimsmith.com';
async function authenticatedFetch(path: string, options: RequestInit = {}) {
  const session = getSession();
  if (!session) {
    throw new ApiError(401, 'Not authenticated');
  }
  const response = await fetch(`${BASE_URL}${path}`, {
    ...options,
    headers: { ...options.headers, Authorization: `Basic ${session.token}` },
  });
  if (!response.ok) {
    const error = await response.json();
    throw new ApiError(response.status, error.message);
  }
  return response.json();
}
export function createHttpClient(): ApiClient {
  return {
    async createImport(request) {
      const query = new URLSearchParams({
        filename: request.filename,
      });
      return authenticatedFetch(`/imports?${query}`, {
        method: 'POST',
        headers: { 'Content-Type': 'text/csv; charset=utf-8' },
        body: request.csv,
      });
    },
    async findImports(continuation) {
      const query = new URLSearchParams();
      if (continuation) query.set('continuation', continuation);
      return authenticatedFetch(`/imports?${query}`);
    },
    async getImport(importId) {
      return authenticatedFetch(`/imports/${encodeURIComponent(importId)}`);
    },
    async findImportRows(importId, continuation) {
      const query = new URLSearchParams();
      if (continuation) query.set('continuation', continuation);
      return authenticatedFetch(
        `/imports/${encodeURIComponent(importId)}/rows?${query}`,
      );
    },
    async findFinancialYears() {
      return authenticatedFetch('/financial-years');
    },
    async getFinancialYear(financialYear) {
      return authenticatedFetch(`/financial-years/${financialYear}`);
    },
  };
}
