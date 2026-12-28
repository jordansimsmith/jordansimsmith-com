package com.jordansimsmith.tcgaccounting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.tcgaccounting.accounts.client.AccountsService;
import com.jordansimsmith.tcgaccounting.imports.client.ImportsService;
import com.jordansimsmith.tcgaccounting.imports.server.ProcessImportMessageHandler;
import dagger.Component;
import javax.inject.Singleton;

@Singleton
@Component(modules = TcgAccountingModule.class)
public interface TcgAccountingFactory {
  ObjectMapper objectMapper();

  RequestContextFactory requestContextFactory();

  HttpResponseFactory httpResponseFactory();

  AccountsService accountsService();

  ImportsService importsService();

  ProcessImportMessageHandler processImportMessageHandler();

  static TcgAccountingFactory create() {
    return DaggerTcgAccountingFactory.create();
  }
}
