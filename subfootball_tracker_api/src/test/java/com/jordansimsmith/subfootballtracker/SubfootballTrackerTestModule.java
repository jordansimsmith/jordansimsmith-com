package com.jordansimsmith.subfootballtracker;

import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Module
@NullMarked
public class SubfootballTrackerTestModule {
  @Provides
  @Singleton
  DynamoDbTable<SubfootballTrackerItem> subfootballTrackerTable(
      DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(SubfootballTrackerItem.class);
    return dynamoDbEnhancedClient.table("subfootball_tracker", schema);
  }

  @Provides
  @Singleton
  FakeSubfootballClient fakeSubfootballClient() {
    return new FakeSubfootballClient();
  }

  @Provides
  @Singleton
  SubfootballClient subfootballClient(FakeSubfootballClient fakeSubfootballClient) {
    return fakeSubfootballClient;
  }
}
