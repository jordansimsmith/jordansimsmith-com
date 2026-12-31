package com.jordansimsmith.tcgaccounting.accounts.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.accounts.client.FinancialYear;
import com.jordansimsmith.tcgaccounting.accounts.client.GetFinancialYearRequest;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class GetFinancialYearService {
  private final AccountsRepository repository;
  private final FinancialYears years;

  public GetFinancialYearService(AccountsRepository repository, FinancialYears years) {
    this.repository = repository;
    this.years = years;
  }

  public FinancialYear getFinancialYear(RequestContext ctx, GetFinancialYearRequest request)
      throws ServiceException {
    if (!request.financialYear().matches("[0-9]{4}")) {
      throw new BadRequestException("Financial year must contain four digits");
    }
    var year = Integer.parseInt(request.financialYear());
    if (year != years.getCurrentFinancialYear()
        && repository.getFinancialYear(ctx.user(), year) == null) {
      throw new NotFoundException("Financial year not found");
    }
    return years.get(year);
  }
}
