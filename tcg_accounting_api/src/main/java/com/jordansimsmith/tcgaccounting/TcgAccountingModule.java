package com.jordansimsmith.tcgaccounting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbModule;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextModule;
import com.jordansimsmith.json.ObjectMapperModule;
import com.jordansimsmith.s3.S3Module;
import com.jordansimsmith.tcgaccounting.accounts.server.AccountsModule;
import com.jordansimsmith.tcgaccounting.imports.server.ImportsModule;
import com.jordansimsmith.time.ClockModule;
import com.jordansimsmith.ulid.UlidModule;
import dagger.Module;
import dagger.Provides;
import javax.inject.Named;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.http.crt.AwsCrtHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

@Module(
    includes = {
      ObjectMapperModule.class,
      ClockModule.class,
      DynamoDbModule.class,
      RequestContextModule.class,
      AccountsModule.class,
      ImportsModule.class,
      S3Module.class,
      UlidModule.class
    })
@SuppressWarnings("UnnecessarilyVisible")
@NullMarked
public class TcgAccountingModule {
  @Provides
  @Singleton
  public SqsClient sqsClient() {
    return SqsClient.builder()
        .region(Region.of(System.getenv("AWS_REGION")))
        .httpClientBuilder(AwsCrtHttpClient.builder())
        .build();
  }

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
