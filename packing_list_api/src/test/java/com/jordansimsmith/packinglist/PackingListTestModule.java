package com.jordansimsmith.packinglist;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.http.HttpResponseFactory;
import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Module
@NullMarked
public class PackingListTestModule {
  @Provides
  @Singleton
  HttpResponseFactory httpResponseFactory(ObjectMapper objectMapper) {
    return new HttpResponseFactory.Builder(objectMapper)
        .withAllowedOrigin("https://packing-list.jordansimsmith.com")
        .build();
  }

  @Provides
  @Singleton
  FakeTemplatesFactory fakeTemplatesFactory() {
    return new FakeTemplatesFactory();
  }

  @Provides
  @Singleton
  TemplatesFactory templatesFactory(FakeTemplatesFactory fakeTemplatesFactory) {
    return fakeTemplatesFactory;
  }

  @Provides
  @Singleton
  DynamoDbTable<PackingListItem> packingListTable(DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(PackingListItem.class);
    return dynamoDbEnhancedClient.table(PackingListItem.TABLE_NAME, schema);
  }
}
