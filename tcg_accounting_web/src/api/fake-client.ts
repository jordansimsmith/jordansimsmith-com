import type {
  ApiClient,
  FinancialYear,
  AccountingImport,
  ImportRow,
} from './client';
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
  const imports = new Map<string, AccountingImport>();
  const reads = new Map<string, number>();
  const rows: ImportRow[] = [
    {
      row_id: '2026-12-01#2026120101',
      source_row_number: 9,
      bank_transaction_id: '2026120101',
      date: '2026-12-01',
      financial_year: 2027,
      transaction_type: 'Credit',
      cheque_number: '',
      payee: 'Example card sale',
      memo: 'Demo transaction',
      amount: '24.50',
      category: 'unclassified',
      version: 1,
    },
  ];
  return {
    async createImport(request) {
      const importId = `demo-${imports.size + 1}`;
      const timestamp = Math.floor(now.getTime() / 1000);
      imports.set(importId, {
        import_id: importId,
        filename: request.filename,
        source_byte_count: new TextEncoder().encode(request.csv).length,
        bank_account: null,
        status: 'queued',
        source_row_count: null,
        duplicate_row_count: null,
        excluded_row_count: null,
        new_row_count: null,
        written_row_count: 0,
        created_at: timestamp,
        updated_at: timestamp,
      });
      return { import_id: importId };
    },
    async findImports() {
      return {
        imports: [...imports.values()].reverse().map((value) => ({ ...value })),
        active_import_id: [...imports.keys()].slice(-1)[0] ?? null,
        next_continuation: null,
      };
    },
    async getImport(importId) {
      const value = imports.get(importId);
      if (!value) throw new ApiError(404, 'Import not found');
      const count = (reads.get(importId) ?? 0) + 1;
      reads.set(importId, count);
      if (count === 1) value.status = 'processing';
      else {
        value.status = 'review';
        value.bank_account = '12-0001-0000123-00';
        value.source_row_count = 1;
        value.duplicate_row_count = 0;
        value.excluded_row_count = 0;
        value.new_row_count = 1;
        value.written_row_count = 1;
      }
      return { ...value };
    },
    async findImportRows() {
      return {
        rows: rows.map((value) => ({ ...value })),
        next_continuation: null,
      };
    },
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
