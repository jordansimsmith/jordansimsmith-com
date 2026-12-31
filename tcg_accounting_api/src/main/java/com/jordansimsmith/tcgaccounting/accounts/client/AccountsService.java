package com.jordansimsmith.tcgaccounting.accounts.client;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface AccountsService {
  FindFinancialYearsResponse findFinancialYears(
      RequestContext ctx, FindFinancialYearsRequest request) throws ServiceException;

  FinancialYear getFinancialYear(RequestContext ctx, GetFinancialYearRequest request)
      throws ServiceException;

  FindTransactionsResponse findTransactions(RequestContext ctx, FindTransactionsRequest request)
      throws ServiceException;
}
