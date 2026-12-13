package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.util.List;
import org.junit.jupiter.api.Test;

public class FindCardAlternativesServiceTest {
  private final RecordingLookup lookup = new RecordingLookup();
  private final FindCardAlternativesService service =
      new FindCardAlternativesService(new FakeGamesService(), lookup);

  @Test
  void findCardAlternativesShouldPassGameAndRequestToSnapshotLookup() throws Exception {
    // arrange
    lookup.response =
        new FindCardAlternativesResponse(List.of(card("pokemon_cn", "fetch-id")), "next");

    // act
    var response =
        service.findCardAlternatives(
            new RequestContext("alice"),
            new FindCardAlternativesRequest("pokemon_cn", "fetch-id", "normal", 7, "next/page"));

    // assert
    assertThat(response).isEqualTo(lookup.response);
    assertThat(lookup.game.id()).isEqualTo("pokemon_cn");
    assertThat(lookup.externalId).isEqualTo("fetch-id");
    assertThat(lookup.finish).isEqualTo("normal");
    assertThat(lookup.limit).isEqualTo(7);
    assertThat(lookup.continuation).isEqualTo("next/page");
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
    assertThat(lookup.game).isNull();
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
    assertThat(lookup.game).isNull();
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

  private static class RecordingLookup extends CatalogSnapshotPrintingLookup {
    private Game game;
    private String externalId;
    private String finish;
    private int limit;
    private String continuation;
    private FindCardAlternativesResponse response =
        new FindCardAlternativesResponse(List.of(), null);

    private RecordingLookup() {
      super(null);
    }

    @Override
    public FindCardAlternativesResponse findCardAlternatives(
        Game game, String externalId, String finish, int limit, String continuation)
        throws ServiceException {
      this.game = game;
      this.externalId = externalId;
      this.finish = finish;
      this.limit = limit;
      this.continuation = continuation;
      return response;
    }
  }
}
