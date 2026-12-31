package com.jordansimsmith.tcginventory.catalog.client;

import com.jordansimsmith.service.RequestContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FakeCatalogService implements CatalogService {
  private final Map<CardKey, Card> cards = new HashMap<>();
  private final Map<CardKey, Map<String, List<FetchTcgCard>>> fetchTcgCards = new HashMap<>();
  private final Map<CardKey, ImageUrls> cardImages = new HashMap<>();
  private final Map<FindCardAlternativesRequest, FindCardAlternativesResponse> alternatives =
      new HashMap<>();
  private final Map<SearchCardsRequest, SearchCardsResponse> searchResults = new HashMap<>();
  private final List<String> requestedImageIds = new ArrayList<>();

  @Override
  public GetCardResponse getCard(RequestContext ctx, GetCardRequest request) {
    var key = new CardKey(request.game(), request.externalId());
    var card = cards.get(key);
    if (card == null) {
      throw new IllegalStateException("catalog card was not seeded");
    }
    return new GetCardResponse(card, Objects.requireNonNull(fetchTcgCards.get(key)));
  }

  @Override
  public FindCardImagesResponse findCardImages(RequestContext ctx, FindCardImagesRequest request) {
    requestedImageIds.addAll(request.externalIds());
    return new FindCardImagesResponse(
        request.externalIds().stream()
            .map(
                externalId ->
                    new CardImages(
                        externalId,
                        cardImages.getOrDefault(
                            new CardKey(request.game(), externalId),
                            new ImageUrls("small/" + externalId, "normal/" + externalId))))
            .toList());
  }

  @Override
  public FindCardsResponse findCards(RequestContext ctx, FindCardsRequest request) {
    var printings = new ArrayList<CatalogPrinting>();
    for (var externalId : request.externalIds()) {
      var card = cards.get(new CardKey(request.game(), externalId));
      if (card != null) {
        printings.add(
            new CatalogPrinting(
                card.game(),
                card.externalId(),
                card.name(),
                card.setCode(),
                card.setName(),
                card.collectorNumber(),
                card.availableFinishes()));
      }
    }
    return new FindCardsResponse(printings);
  }

  @Override
  public FindCardAlternativesResponse findCardAlternatives(
      RequestContext ctx, FindCardAlternativesRequest request) {
    return alternatives.getOrDefault(request, new FindCardAlternativesResponse(List.of(), null));
  }

  @Override
  public SearchCardsResponse searchCards(RequestContext ctx, SearchCardsRequest request) {
    return searchResults.getOrDefault(request, new SearchCardsResponse(List.of(), null));
  }

  public void seedCard(Card card, Map<String, List<FetchTcgCard>> mappings) {
    var key = new CardKey(card.game(), card.externalId());
    cards.put(key, card);
    fetchTcgCards.put(key, Map.copyOf(mappings));
  }

  public void seedCardImages(String game, String externalId, ImageUrls images) {
    cardImages.put(new CardKey(game, externalId), images);
  }

  public void seedCardAlternatives(
      FindCardAlternativesRequest request, FindCardAlternativesResponse response) {
    alternatives.put(request, response);
  }

  public void seedSearchResults(SearchCardsRequest request, SearchCardsResponse response) {
    searchResults.put(request, response);
  }

  public List<String> requestedImageIds() {
    return List.copyOf(requestedImageIds);
  }

  private record CardKey(String game, String externalId) {}
}
