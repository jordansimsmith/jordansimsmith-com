package com.jordansimsmith.tcgaccounting.accounts.server;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsResponse;
import java.util.Comparator;
import java.util.TreeSet;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FindFinancialYearsService {
  private final AccountsRepository repository;
  private final FinancialYears years;

  public FindFinancialYearsService(AccountsRepository repository, FinancialYears years) {
    this.repository = repository;
    this.years = years;
  }

  public FindFinancialYearsResponse findFinancialYears(
      RequestContext ctx, FindFinancialYearsRequest request) throws ServiceException {
    var current = years.getCurrentFinancialYear();
    var available = new TreeSet<Integer>(Comparator.reverseOrder());
    repository
        .findFinancialYears(ctx.user())
        .forEach(item -> available.add(item.getFinancialYear()));
    available.add(current);
    return new FindFinancialYearsResponse(current, available.stream().map(years::get).toList());
  }
}
