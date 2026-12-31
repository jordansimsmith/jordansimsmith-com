package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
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
  private final CatalogSnapshotPrintingLookup lookup = mock(CatalogSnapshotPrintingLookup.class);
  private final GetCardService service = new GetCardService(games, lookup);

  @Test
  void getCardShouldReturnSnapshotDetailsAndMappingsForRegisteredGame() throws Exception {
    // arrange
    var request = new GetCardRequest("pokemon_cn", EXTERNAL_ID);

    when(lookup.getCard(any(), eq(EXTERNAL_ID))).thenReturn(RESPONSE);

    // act
    var response = service.getCard(new RequestContext("alice"), request);

    // assert
    assertThat(response).isEqualTo(RESPONSE);
    verify(lookup).getCard(argThat(game -> game.id().equals("pokemon_cn")), eq(EXTERNAL_ID));
  }

  @Test
  void getCardShouldRejectBlankInputsBeforeSnapshotLookup() {
    // arrange
    var blankGame = new GetCardRequest(" ", EXTERNAL_ID);
    var blankId = new GetCardRequest("pokemon_cn", " ");

    // act / assert
    assertThatThrownBy(() -> service.getCard(new RequestContext("alice"), blankGame))
        .isInstanceOf(BadRequestException.class);
    assertThatThrownBy(() -> service.getCard(new RequestContext("alice"), blankId))
        .isInstanceOf(BadRequestException.class);
    verifyNoInteractions(lookup);
  }

  @Test
  void getCardShouldPreserveGamesNotFoundBehavior() {
    // arrange
    var request = new GetCardRequest("unknown", EXTERNAL_ID);

    // act / assert
    assertThatThrownBy(() -> service.getCard(new RequestContext("alice"), request))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("unsupported game: unknown");
    verifyNoInteractions(lookup);
  }
}
