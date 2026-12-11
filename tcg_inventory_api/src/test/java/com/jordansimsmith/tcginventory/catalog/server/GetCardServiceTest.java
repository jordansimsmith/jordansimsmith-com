package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class GetCardServiceTest {
  private static final String EXTERNAL_ID = "fetch-card-id";
  private static final GetCardResponse RESPONSE =
      new GetCardResponse(
          new Card(
              "pokemon_cn",
              EXTERNAL_ID,
              "Bulbasaur",
              null,
              "Chinese Base Set",
              "1",
              new ImageUrls("small.jpg", "large.jpg"),
              List.of("normal")),
          Map.of("normal", List.of(new FetchTcgCard(EXTERNAL_ID, "fetch-set-id"))));

  private final FakeGamesService games = new FakeGamesService();
  private final RecordingLookup lookup = new RecordingLookup();
  private final GetCardService service = new GetCardService(games, lookup);

  @Test
  void getCardShouldReturnSnapshotDetailsAndMappingsForRegisteredGame() throws Exception {
    // arrange
    var request = new GetCardRequest("pokemon_cn", EXTERNAL_ID);

    // act
    var response = service.getCard(new RequestContext("alice"), request);

    // assert
    assertThat(response).isEqualTo(RESPONSE);
    assertThat(lookup.game.id()).isEqualTo("pokemon_cn");
    assertThat(lookup.externalId).isEqualTo(EXTERNAL_ID);
  }

  @Test
  void getCardShouldRejectBlankInputsBeforeSnapshotLookup() {
    // arrange
    var blankGame = new GetCardRequest(" ", EXTERNAL_ID);
    var blankId = new GetCardRequest("pokemon_cn", " ");
    var missing = new GetCardRequest(null, null);

    // act / assert
    assertThatThrownBy(() -> service.getCard(new RequestContext("alice"), blankGame))
        .isInstanceOf(BadRequestException.class);
    assertThatThrownBy(() -> service.getCard(new RequestContext("alice"), blankId))
        .isInstanceOf(BadRequestException.class);
    assertThatThrownBy(() -> service.getCard(new RequestContext("alice"), missing))
        .isInstanceOf(BadRequestException.class);
    assertThat(lookup.externalId).isNull();
  }

  @Test
  void getCardShouldPreserveGamesNotFoundBehavior() {
    // arrange
    var request = new GetCardRequest("unknown", EXTERNAL_ID);

    // act / assert
    assertThatThrownBy(() -> service.getCard(new RequestContext("alice"), request))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("unsupported game: unknown");
    assertThat(lookup.externalId).isNull();
  }

  private static class RecordingLookup extends CatalogSnapshotPrintingLookup {
    private Game game;
    private String externalId;

    private RecordingLookup() {
      super(null);
    }

    @Override
    public GetCardResponse getCard(Game game, String externalId) throws ServiceException {
      this.game = game;
      this.externalId = externalId;
      return RESPONSE;
    }
  }
}
