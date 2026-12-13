package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.CardImages;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesResponse;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;
import java.util.ArrayList;
import java.util.LinkedHashSet;

public class FindCardImagesService {
  private static final int MAX_EXTERNAL_IDS = 100;

  private final GamesService gamesService;
  private final CatalogSnapshotPrintingLookup lookup;

  public FindCardImagesService(GamesService gamesService, CatalogSnapshotPrintingLookup lookup) {
    this.gamesService = gamesService;
    this.lookup = lookup;
  }

  public FindCardImagesResponse findCardImages(RequestContext ctx, FindCardImagesRequest request)
      throws ServiceException {
    if (request.game() == null || request.game().isBlank()) {
      throw new BadRequestException("game is required");
    }
    if (request.externalIds() == null
        || request.externalIds().isEmpty()
        || request.externalIds().size() > MAX_EXTERNAL_IDS) {
      throw new BadRequestException("external_ids must contain between 1 and 100 values");
    }
    if (request.externalIds().stream().anyMatch(id -> id == null || id.isBlank())) {
      throw new BadRequestException("external_ids must not contain blank values");
    }

    var game = gamesService.getGame(ctx, new GetGameRequest(request.game())).game();
    var images = new ArrayList<CardImages>();
    for (var externalId : new LinkedHashSet<>(request.externalIds())) {
      var imageUrls =
          switch (game.externalSource()) {
            case "scryfall" -> CatalogImageUrls.getScryfallImages(externalId);
            case "tcgplayer" -> CatalogImageUrls.getTcgPlayerImages(externalId);
            case "fetchtcg" -> lookup.getCard(game, externalId).card().imageUrls();
            default -> throw new IllegalStateException("no card image URLs for external source");
          };
      images.add(new CardImages(externalId, imageUrls));
    }
    return new FindCardImagesResponse(images);
  }
}
