import { describe, it, expect } from 'vitest';
import { createFakeClient } from './fake-client';
describe('fake client', () => {
  it('returns only the current empty year with commencement dates', async () => {
    // arrange
    const client = createFakeClient(new Date('2026-12-09T00:00:00Z'));
    // act
    const result = await client.findFinancialYears();
    // assert
    expect(result.current_financial_year).toBe(2027);
    expect(result.financial_years).toEqual([
      await client.getFinancialYear(2027),
    ]);
    expect(result.financial_years[0]).toEqual({
      financial_year: 2027,
      start_date: '2026-04-01',
      end_date: '2027-03-31',
      reporting_start_date: '2026-08-03',
      status: 'empty',
    });
  });
  it('changes year at midnight on 1 April in Auckland', async () => {
    // arrange
    const before = createFakeClient(new Date('2027-03-31T10:59:59Z'));
    const after = createFakeClient(new Date('2027-03-31T11:00:00Z'));
    // act
    const beforeYears = await before.findFinancialYears();
    const afterYears = await after.findFinancialYears();
    const detail = await after.getFinancialYear(2028);
    // assert
    expect(beforeYears.current_financial_year).toBe(2027);
    expect(afterYears.current_financial_year).toBe(2028);
    expect(detail.reporting_start_date).toBe('2027-04-01');
  });
  it('advances a synthetic import into read-only review', async () => {
    // arrange
    const client = createFakeClient(new Date('2026-12-09T00:00:00Z'));
    const request = {
      filename: 'bank.csv',
      csv: 'demo',
    };
    // act
    const created = await client.createImport(request);
    const processing = await client.getImport(created.import_id);
    const review = await client.getImport(created.import_id);
    const directory = await client.findImports();
    const rows = await client.findImportRows(created.import_id);
    // assert
    expect(processing.status).toBe('processing');
    expect(processing.source_row_count).toBeNull();
    expect(review.status).toBe('review');
    expect(review.new_row_count).toBe(rows.rows.length);
    expect(directory.active_import_id).toBe(created.import_id);
    expect(directory.imports).toHaveLength(1);
    expect(rows.rows[0].category).toBe('unclassified');
    expect(rows.rows[0].version).toBe(1);
  });
});
