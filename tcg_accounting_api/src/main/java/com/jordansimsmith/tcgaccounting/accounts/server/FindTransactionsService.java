package com.jordansimsmith.tcgaccounting.accounts.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsResponse;
import com.jordansimsmith.tcgaccounting.accounts.client.Transaction;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FindTransactionsService {
  private final TransactionsRepository repository;

  public FindTransactionsService(TransactionsRepository repository) {
    this.repository = repository;
  }

  public FindTransactionsResponse findTransactions(
      RequestContext ctx, FindTransactionsRequest request) throws ServiceException {
    if (request.bankTransactionIds().size() > 100) {
      throw new BadRequestException("At most 100 transaction IDs may be requested");
    }
    var transactionIds =
        request.bankTransactionIds().stream()
            .map(id -> TransactionIds.format(request.bankAccount(), id))
            .toList();
    var transactions = repository.findTransactions(ctx.user(), transactionIds);
    var response =
        transactions.stream()
            .map(
                item ->
                    new Transaction(
                        item.getBankAccount(),
                        item.getBankTransactionId(),
                        item.getDate(),
                        item.getTransactionType(),
                        item.getChequeNumber(),
                        item.getPayee(),
                        item.getMemo(),
                        item.getAmount()))
            .toList();
    return new FindTransactionsResponse(response);
  }
}
