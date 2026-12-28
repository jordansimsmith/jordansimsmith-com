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
  createImport(request: CreateImportRequest): Promise<{ import_id: string }>;
  findImports(continuation?: string): Promise<FindImportsResponse>;
  getImport(importId: string): Promise<AccountingImport>;
  findImportRows(
    importId: string,
    continuation?: string,
  ): Promise<FindImportRowsResponse>;
  findFinancialYears(): Promise<FindFinancialYearsResponse>;
  getFinancialYear(financialYear: number): Promise<FinancialYear>;
}
export const apiClient: ApiClient = import.meta.env.PROD
  ? createHttpClient()
  : createFakeClient();
export type ImportStatus = 'uploading' | 'queued' | 'processing' | 'review';
export interface ImportSummary {
  import_id: string;
  filename: string;
  status: ImportStatus;
  created_at: number;
  updated_at: number;
}
export interface AccountingImport extends ImportSummary {
  source_byte_count: number;
  bank_account: string | null;
  source_row_count: number | null;
  duplicate_row_count: number | null;
  excluded_row_count: number | null;
  new_row_count: number | null;
  written_row_count: number;
}
export interface ImportRow {
  row_id: string;
  source_row_number: number;
  bank_transaction_id: string;
  date: string;
  financial_year: number;
  transaction_type: string;
  cheque_number: string;
  payee: string;
  memo: string;
  amount: string;
  category: string;
  version: number;
}
export interface CreateImportRequest {
  filename: string;
  csv: string;
}
export interface FindImportsResponse {
  imports: ImportSummary[];
  active_import_id: string | null;
  next_continuation: string | null;
}
export interface FindImportRowsResponse {
  rows: ImportRow[];
  next_continuation: string | null;
}
