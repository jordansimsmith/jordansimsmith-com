package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsResponse;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;
import java.util.LinkedHashSet;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FindCardsService {
  private static final int MAX_EXTERNAL_IDS = 100;

  private final GamesService gamesService;
  private final CatalogSnapshotPrintingLookup lookup;

  public FindCardsService(GamesService gamesService, CatalogSnapshotPrintingLookup lookup) {
    this.gamesService = gamesService;
    this.lookup = lookup;
  }

  public FindCardsResponse findCards(RequestContext ctx, FindCardsRequest request)
      throws ServiceException {
    if (request.externalIds().size() > MAX_EXTERNAL_IDS) {
      throw new BadRequestException("external_ids must contain between 0 and 100 values");
    }
    if (request.externalIds().stream().anyMatch(String::isBlank)) {
      throw new BadRequestException("external_ids must not contain blank values");
    }

    var game = gamesService.getGame(ctx, new GetGameRequest(request.game())).game();
    if (request.externalIds().isEmpty()) {
      return new FindCardsResponse(List.of());
    }

    var ids = List.copyOf(new LinkedHashSet<>(request.externalIds()));
    var cards = lookup.findCards(game, ids);
    return new FindCardsResponse(cards);
  }
}
