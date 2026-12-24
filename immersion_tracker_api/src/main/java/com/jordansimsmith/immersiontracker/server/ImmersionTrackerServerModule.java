package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Module
@SuppressWarnings("UnnecessarilyVisible")
public class ImmersionTrackerServerModule {
  @Provides
  @Singleton
  public ImmersionTrackerService immersionTrackerService(
      DynamoDbTable<ImmersionTrackerItem> table) {
    return new FindShowsService(table);
  }
}
