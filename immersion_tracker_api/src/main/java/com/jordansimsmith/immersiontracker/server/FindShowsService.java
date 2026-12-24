package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.FindShowsRequest;
import com.jordansimsmith.immersiontracker.client.FindShowsResponse;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.Show;
import com.jordansimsmith.service.RequestContext;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

public class FindShowsService implements ImmersionTrackerService {
  private final DynamoDbTable<ImmersionTrackerItem> table;

  public FindShowsService(DynamoDbTable<ImmersionTrackerItem> table) {
    this.table = table;
  }

  @Override
  public FindShowsResponse findShows(RequestContext ctx, FindShowsRequest request) {
    var query =
        table.query(
            QueryEnhancedRequest.builder()
                .queryConditional(
                    QueryConditional.sortBeginsWith(
                        Key.builder()
                            .partitionValue(ImmersionTrackerItem.formatPk(ctx.user()))
                            .sortValue(ImmersionTrackerItem.SHOW_PREFIX)
                            .build()))
                .build());
    var shows =
        query.items().stream()
            .map(
                item ->
                    new Show(
                        item.getFolderName(),
                        item.getTvdbId(),
                        item.getTvdbName(),
                        item.getTvdbImage()))
            .toList();
    return new FindShowsResponse(shows);
  }
}
