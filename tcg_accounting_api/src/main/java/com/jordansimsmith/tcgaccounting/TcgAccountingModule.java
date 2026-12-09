package com.jordansimsmith.tcgaccounting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbModule;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextModule;
import com.jordansimsmith.json.ObjectMapperModule;
import com.jordansimsmith.tcgaccounting.accounts.server.AccountsModule;
import com.jordansimsmith.time.ClockModule;
import dagger.Module;
import dagger.Provides;
import javax.inject.Named;
import javax.inject.Singleton;

@Module(
    includes = {
      ObjectMapperModule.class,
      ClockModule.class,
      DynamoDbModule.class,
      RequestContextModule.class,
      AccountsModule.class
    })
@SuppressWarnings("UnnecessarilyVisible")
public class TcgAccountingModule {
  @Provides
  @Singleton
  @Named("tcgAccountingTableName")
  public String tcgAccountingTableName() {
    return "tcg_accounting";
  }

  @Provides
  @Singleton
  public HttpResponseFactory httpResponseFactory(ObjectMapper mapper) {
    return new HttpResponseFactory.Builder(mapper)
        .withAllowedOrigin("https://tcg-accounting.jordansimsmith.com")
        .build();
  }
}
