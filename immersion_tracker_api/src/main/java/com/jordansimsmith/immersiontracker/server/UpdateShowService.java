package com.jordansimsmith.immersiontracker.server;

import com.google.common.base.Preconditions;
import com.jordansimsmith.immersiontracker.client.UpdateShowRequest;
import com.jordansimsmith.immersiontracker.client.UpdateShowResponse;
import com.jordansimsmith.service.RequestContext;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@NullMarked
public class UpdateShowService {
  private final DynamoDbTable<ImmersionTrackerItem> table;
  private final TvdbClient tvdbClient;

  public UpdateShowService(DynamoDbTable<ImmersionTrackerItem> table, TvdbClient tvdbClient) {
    this.table = table;
    this.tvdbClient = tvdbClient;
  }

  public UpdateShowResponse updateShow(RequestContext ctx, UpdateShowRequest request) {
    var key =
        Key.builder()
            .partitionValue(ImmersionTrackerItem.formatPk(ctx.user()))
            .sortValue(ImmersionTrackerItem.formatShowSk(request.folderName()))
            .build();
    var show = Preconditions.checkNotNull(table.getItem(key));
    var tvdbShow = tvdbClient.getShow(request.tvdbId());
    show.setTvdbId(tvdbShow.id());
    show.setTvdbName(tvdbShow.name());
    show.setTvdbImage(tvdbShow.image());
    show.setTvdbAverageRuntime(tvdbShow.averageRuntime());
    table.updateItem(show);
    return new UpdateShowResponse();
  }
}
