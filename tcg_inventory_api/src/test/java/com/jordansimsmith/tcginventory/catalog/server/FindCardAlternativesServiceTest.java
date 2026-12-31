package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class FindCardAlternativesServiceTest {
  private final CatalogSnapshotPrintingLookup lookup = mock(CatalogSnapshotPrintingLookup.class);
  private final FindCardAlternativesService service =
      new FindCardAlternativesService(new FakeGamesService(), lookup);

  @Test
  void findCardAlternativesShouldPassGameAndRequestToSnapshotLookup() throws Exception {
    // arrange
    var expected =
        new FindCardAlternativesResponse(List.of(card("pokemon_cn", "fetch-id")), "next");
    when(lookup.findCardAlternatives(any(), anyString(), anyString(), anyInt(), anyString()))
        .thenReturn(expected);

    // act
    var response =
        service.findCardAlternatives(
            new RequestContext("alice"),
            new FindCardAlternativesRequest("pokemon_cn", "fetch-id", "normal", 7, "next/page"));

    // assert
    assertThat(response).isEqualTo(expected);
    verify(lookup)
        .findCardAlternatives(
            argThat(game -> game.id().equals("pokemon_cn")),
            eq("fetch-id"),
            eq("normal"),
            eq(7),
            eq("next/page"));
  }

  @Test
  void findCardAlternativesShouldRejectInvalidInputsBeforeSnapshotLookup() {
    // arrange
    var context = new RequestContext("alice");
    var invalidRequests =
        List.of(
            new FindCardAlternativesRequest("mtg", "id", "normal", 0, null),
            new FindCardAlternativesRequest("mtg", "id", "normal", 101, null),
            new FindCardAlternativesRequest("mtg", "id", "reverse_holofoil", null, null));

    // act / assert
    invalidRequests.forEach(
        request ->
            assertThatThrownBy(() -> service.findCardAlternatives(context, request))
                .isInstanceOf(BadRequestException.class));
    verifyNoInteractions(lookup);
  }

  @Test
  void findCardAlternativesShouldPreserveUnknownGameError() {
    // arrange

    // act / assert
    assertThatThrownBy(
            () ->
                service.findCardAlternatives(
                    new RequestContext("alice"),
                    new FindCardAlternativesRequest("unknown", "id", "normal", null, null)))
        .isInstanceOf(NotFoundException.class);
    verifyNoInteractions(lookup);
  }

  private static Card card(String game, String externalId) {
    return new Card(
        game,
        externalId,
        "Pikachu",
        null,
        "Set",
        "1",
        new ImageUrls(null, null),
        List.of("normal"));
  }
}
