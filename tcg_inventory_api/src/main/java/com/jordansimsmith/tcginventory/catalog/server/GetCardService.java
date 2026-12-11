package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;

public class GetCardService {
  private final GamesService gamesService;
  private final CatalogSnapshotPrintingLookup lookup;

  public GetCardService(GamesService gamesService, CatalogSnapshotPrintingLookup lookup) {
    this.gamesService = gamesService;
    this.lookup = lookup;
  }

  public GetCardResponse getCard(RequestContext ctx, GetCardRequest request)
      throws ServiceException {
    if (request.game() == null || request.game().isBlank()) {
      throw new BadRequestException("game is required");
    }
    if (request.externalId() == null || request.externalId().isBlank()) {
      throw new BadRequestException("external_id is required");
    }

    var game = gamesService.getGame(ctx, new GetGameRequest(request.game())).game();
    return lookup.getCard(game, request.externalId());
  }
}
