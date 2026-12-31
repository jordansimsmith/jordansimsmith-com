package com.jordansimsmith.tcgaccounting.accounts.server;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.accounts.client.AccountsService;
import com.jordansimsmith.tcgaccounting.accounts.client.FinancialYear;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsResponse;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsResponse;
import com.jordansimsmith.tcgaccounting.accounts.client.GetFinancialYearRequest;
import com.jordansimsmith.time.Clock;
import dagger.Module;
import dagger.Provides;
import javax.inject.Named;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Module
@SuppressWarnings("UnnecessarilyVisible")
@NullMarked
public class AccountsModule {
  @Provides
  @Singleton
  public AccountsRepository accountsRepository(
      DynamoDbEnhancedClient client, @Named("tcgAccountingTableName") String tableName) {
    return new AccountsRepository(
        client.table(tableName, TableSchema.fromBean(FinancialYearItem.class)));
  }

  @Provides
  @Singleton
  public TransactionsRepository transactionsRepository(
      DynamoDbClient client,
      DynamoDbEnhancedClient enhanced,
      @Named("tcgAccountingTableName") String tableName) {
    return new TransactionsRepository(
        client, enhanced.table(tableName, TableSchema.fromBean(TransactionItem.class)));
  }

  @Provides
  @Singleton
  public AccountsService accountsService(
      AccountsRepository repository, Clock clock, TransactionsRepository transactionsRepository) {
    var findTransactionsService = new FindTransactionsService(transactionsRepository);
    var years = new FinancialYears(clock);
    var findService = new FindFinancialYearsService(repository, years);
    var getService = new GetFinancialYearService(repository, years);
    return new AccountsService() {
      @Override
      public FindTransactionsResponse findTransactions(
          RequestContext ctx, FindTransactionsRequest request) throws ServiceException {
        return findTransactionsService.findTransactions(ctx, request);
      }

      @Override
      public FindFinancialYearsResponse findFinancialYears(
          RequestContext ctx, FindFinancialYearsRequest request) throws ServiceException {
        return findService.findFinancialYears(ctx, request);
      }

      @Override
      public FinancialYear getFinancialYear(RequestContext ctx, GetFinancialYearRequest request)
          throws ServiceException {
        return getService.getFinancialYear(ctx, request);
      }
    };
  }
}
