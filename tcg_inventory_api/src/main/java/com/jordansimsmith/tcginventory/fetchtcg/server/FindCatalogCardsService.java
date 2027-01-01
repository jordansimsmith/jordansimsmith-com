package com.jordansimsmith.tcginventory.fetchtcg.server;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.CatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import com.jordansimsmith.tcginventory.fetchtcg.server.HttpFetchTcgClient.ProviderCatalogCard;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class FindCatalogCardsService {
  private record CatalogGame(String fetchTcgGameId, Map<String, String> finishIds) {}

  private static final Map<String, CatalogGame> CATALOG_GAMES =
      Map.of(
          "mtg",
          new CatalogGame("mtg", Map.of("normal", "normal", "foil", "foil")),
          "pokemon",
          new CatalogGame(
              "poke",
              Map.of(
                  "normal", "normal",
                  "holo", "holofoil",
                  "rev-holo", "reverse_holofoil",
                  "1st-ed-hf", "holofoil",
                  "unl-hf", "holofoil")),
          "pokemon_jp",
          new CatalogGame(
              "pkjp",
              Map.of(
                  "normal", "normal",
                  "foil", "holofoil",
                  "1st Edition", "normal",
                  "unl", "normal",
                  "1st Edition Holofoil", "holofoil",
                  "Unlimited Holofoil", "holofoil")),
          "pokemon_cn",
          new CatalogGame("pkcn", Map.of("normal", "normal", "foil", "holofoil")),
          "riftbound",
          new CatalogGame("rift", Map.of("normal", "normal", "foil", "foil")));

  private final HttpFetchTcgClient client;

  public FindCatalogCardsService(HttpFetchTcgClient client) {
    this.client = client;
  }

  public FindCatalogCardsResponse findCatalogCards(
      RequestContext ctx, FindCatalogCardsRequest request) throws ServiceException {
    return doFindCatalogCards(request);
  }

  private FindCatalogCardsResponse doFindCatalogCards(FindCatalogCardsRequest request)
      throws ServiceException {
    var pageOffset = request.continuation() == null ? 0 : Integer.parseInt(request.continuation());
    var game = getCatalogGame(request.gameId());
    var page = client.findCatalogCards(game.fetchTcgGameId(), request.limit(), pageOffset);
    if (page.number() != pageOffset) {
      throw new IllegalStateException("FetchTCG catalog search returned an unexpected page");
    }
    return new FindCatalogCardsResponse(
        page.content().stream().map(card -> toCatalogCard(game, card)).toList(),
        page.number(),
        page.size(),
        page.totalPages(),
        page.totalElements(),
        page.last() ? null : Integer.toString(page.number() + 1));
  }

  private CatalogGame getCatalogGame(String gameId) {
    var game = CATALOG_GAMES.get(gameId);
    if (game == null) {
      throw new IllegalArgumentException("unsupported catalog game: " + gameId);
    }
    return game;
  }

  private CatalogCard toCatalogCard(CatalogGame game, ProviderCatalogCard card) {
    var set = Objects.requireNonNull(card.set());
    var version = card.printVersion();
    return new CatalogCard(
        Objects.requireNonNull(card.id()),
        Objects.requireNonNull(card.name()),
        Objects.requireNonNull(Objects.requireNonNull(card.game()).id()),
        new CatalogCard.CatalogSet(
            Objects.requireNonNull(set.id()),
            set.setCode(),
            Objects.requireNonNull(set.displayName())),
        Objects.requireNonNull(card.cardCode()),
        normalizeFinish(game, card),
        version == null
            ? null
            : new CatalogCard.PrintVersion(Objects.requireNonNull(version.code()), version.name()),
        normalizeImageUrl(card.frontImageSmallUrl()),
        normalizeImageUrl(card.frontImageLargeUrl()),
        normalizeImageUrl(card.backImageSmallUrl()),
        normalizeImageUrl(card.backImageLargeUrl()),
        card.externalReferences() != null ? card.externalReferences() : Map.of(),
        card.cardGroupId());
  }

  private String normalizeFinish(CatalogGame game, ProviderCatalogCard card) {
    var sourceFinish = Objects.requireNonNull(Objects.requireNonNull(card.printFinish()).name());
    var finishId = game.finishIds().get(sourceFinish);
    if (finishId == null) {
      throw new IllegalArgumentException(
          "unsupported FetchTCG finish " + sourceFinish + " for game " + game.fetchTcgGameId());
    }
    return finishId;
  }

  @Nullable
  private String normalizeImageUrl(@Nullable String value) {
    return "https://storage.googleapis.com/fetch-cards/missing.png".equals(value) ? null : value;
  }
}
