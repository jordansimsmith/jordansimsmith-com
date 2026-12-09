import type { ApiClient, FinancialYear } from './client';
import { ApiError } from './error';
export function createFakeClient(now = new Date()): ApiClient {
  const parts = new Intl.DateTimeFormat('en-NZ', {
    timeZone: 'Pacific/Auckland',
    year: 'numeric',
    month: 'numeric',
  }).formatToParts(now);
  const year = Number(parts.find((part) => part.type === 'year')!.value);
  const month = Number(parts.find((part) => part.type === 'month')!.value);
  const current = month >= 4 ? year + 1 : year;
  const financialYear: FinancialYear = {
    financial_year: current,
    start_date: `${current - 1}-04-01`,
    end_date: `${current}-03-31`,
    reporting_start_date:
      current === 2027 ? '2026-08-03' : `${current - 1}-04-01`,
    status: 'empty',
  };
  return {
    async findFinancialYears() {
      return {
        current_financial_year: current,
        financial_years: [{ ...financialYear }],
      };
    },
    async getFinancialYear(year) {
      if (year !== current) {
        throw new ApiError(404, 'Financial year not found');
      }
      return { ...financialYear };
    },
  };
}
