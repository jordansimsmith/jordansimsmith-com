package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.catalog.client.SearchCardsRequest;
import com.jordansimsmith.tcginventory.catalog.client.SearchCardsResponse;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class SearchCardsServiceTest {
  private final CatalogSnapshotPrintingLookup lookup = mock(CatalogSnapshotPrintingLookup.class);
  private final SearchCardsService service = new SearchCardsService(new FakeGamesService(), lookup);

  @Test
  void searchCardsShouldPassGameAndRequestToSnapshotLookup() throws Exception {
    // arrange
    var expected = new SearchCardsResponse(List.of(card("fetch-card-id")), "next");
    when(lookup.searchCards(FakeGamesService.POKEMON_CHINESE, "Pikachu", "normal", 7, "next/page"))
        .thenReturn(expected);

    // act
    var response =
        service.searchCards(
            new RequestContext("alice"),
            new SearchCardsRequest("pokemon_cn", "  Pikachu  ", "normal", 7, "next/page"));

    // assert
    assertThat(response).isEqualTo(expected);
    verify(lookup)
        .searchCards(FakeGamesService.POKEMON_CHINESE, "Pikachu", "normal", 7, "next/page");
  }

  @Test
  void searchCardsShouldUseDefaultLimit() throws Exception {
    // arrange

    // act
    service.searchCards(
        new RequestContext("alice"), new SearchCardsRequest("mtg", "Bolt", "normal", null, null));

    // assert
    verify(lookup).searchCards(FakeGamesService.MAGIC_THE_GATHERING, "Bolt", "normal", 20, null);
  }

  @Test
  void searchCardsShouldRejectInvalidInputsBeforeSnapshotLookup() {
    // arrange
    var context = new RequestContext("alice");
    var invalidRequests =
        List.of(
            new SearchCardsRequest("mtg", "Bolt", "normal", 0, null),
            new SearchCardsRequest("mtg", "Bolt", "normal", 101, null),
            new SearchCardsRequest("mtg", "x", "normal", null, null),
            new SearchCardsRequest("mtg", "Bolt", "reverse_holofoil", null, null));

    // act / assert
    invalidRequests.forEach(
        request ->
            assertThatThrownBy(() -> service.searchCards(context, request))
                .isInstanceOf(BadRequestException.class));
    verifyNoInteractions(lookup);
  }

  @Test
  void searchCardsShouldPreserveUnknownGameError() {
    // arrange

    // act / assert
    assertThatThrownBy(
            () ->
                service.searchCards(
                    new RequestContext("alice"),
                    new SearchCardsRequest("unknown", "Card", "normal", null, null)))
        .isInstanceOf(NotFoundException.class);
    verifyNoInteractions(lookup);
  }

  private static Card card(String externalId) {
    return new Card(
        "pokemon_cn",
        externalId,
        "Pikachu",
        null,
        "Set",
        "1",
        new ImageUrls(null, null),
        List.of("normal"));
  }
}
