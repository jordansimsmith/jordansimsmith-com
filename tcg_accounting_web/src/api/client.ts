import { createHttpClient } from './http-client';
import { createFakeClient } from './fake-client';
export interface FinancialYear {
  financial_year: number;
  start_date: string;
  end_date: string;
  reporting_start_date: string;
  status: 'empty';
}
export interface FindFinancialYearsResponse {
  current_financial_year: number;
  financial_years: FinancialYear[];
}
export interface ApiClient {
  findFinancialYears(): Promise<FindFinancialYearsResponse>;
  getFinancialYear(financialYear: number): Promise<FinancialYear>;
}
export const apiClient: ApiClient = import.meta.env.PROD
  ? createHttpClient()
  : createFakeClient();
