package com.jordansimsmith.tcgaccounting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.tcgaccounting.accounts.client.AccountsService;
import dagger.Component;
import javax.inject.Singleton;

@Singleton
@Component(modules = TcgAccountingModule.class)
public interface TcgAccountingFactory {
  ObjectMapper objectMapper();

  RequestContextFactory requestContextFactory();

  HttpResponseFactory httpResponseFactory();

  AccountsService accountsService();

  static TcgAccountingFactory create() {
    return DaggerTcgAccountingFactory.create();
  }
}
