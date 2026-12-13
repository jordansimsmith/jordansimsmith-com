package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.catalog.client.CatalogPrinting;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsRequest;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

public class FindCardsServiceTest {
  private final RecordingLookup lookup = new RecordingLookup();
  private final FindCardsService service = new FindCardsService(new FakeGamesService(), lookup);

  @Test
  void findCardsShouldUseSnapshotLookupAndPreserveDistinctRequestOrder() throws Exception {
    // arrange
    var ids = List.of("123", "456", "123");
    lookup.cards = List.of(printing("123"), printing("456"));

    // act
    var response =
        service.findCards(new RequestContext("alice"), new FindCardsRequest("pokemon", ids));

    // assert
    assertThat(response.cards()).containsExactlyElementsOf(lookup.cards);
    assertThat(lookup.game.id()).isEqualTo("pokemon");
    assertThat(lookup.externalIds).containsExactly("123", "456");
  }

  @Test
  void findCardsShouldReturnEmptyWithoutLoadingSnapshotForEmptyRequest() throws Exception {
    // arrange

    // act
    var response =
        service.findCards(new RequestContext("alice"), new FindCardsRequest("mtg", List.of()));

    // assert
    assertThat(response.cards()).isEmpty();
    assertThat(lookup.game).isNull();
  }

  @Test
  void findCardsShouldRejectInvalidIdsBeforeSnapshotLookup() {
    // arrange
    var context = new RequestContext("alice");

    // act / assert
    for (var invalid :
        List.of(
            new FindCardsRequest("mtg", Collections.nCopies(101, "id")),
            new FindCardsRequest("mtg", Collections.singletonList(null)),
            new FindCardsRequest("mtg", List.of(" ")),
            new FindCardsRequest("mtg", null))) {
      assertThatThrownBy(() -> service.findCards(context, invalid))
          .isInstanceOf(BadRequestException.class);
    }
    assertThat(lookup.game).isNull();
  }

  @Test
  void findCardsShouldPropagateCatalogAvailabilityErrors() {
    // arrange
    lookup.unavailable = true;

    // act / assert
    assertThatThrownBy(
            () ->
                service.findCards(
                    new RequestContext("alice"), new FindCardsRequest("pokemon_cn", List.of("id"))))
        .isInstanceOf(ServiceUnavailableException.class);
    assertThat(lookup.game.id()).isEqualTo("pokemon_cn");
  }

  @Test
  void findCardsShouldPreserveUnknownGameError() {
    // arrange

    // act / assert
    assertThatThrownBy(
            () ->
                service.findCards(
                    new RequestContext("alice"), new FindCardsRequest("unknown", List.of("id"))))
        .isInstanceOf(NotFoundException.class);
    assertThat(lookup.game).isNull();
  }

  private static CatalogPrinting printing(String externalId) {
    return new CatalogPrinting(
        "pokemon", externalId, "Pikachu", null, "Set", "1", List.of("normal"));
  }

  private static class RecordingLookup extends CatalogSnapshotPrintingLookup {
    private Game game;
    private List<String> externalIds;
    private List<CatalogPrinting> cards = List.of();
    private boolean unavailable;

    private RecordingLookup() {
      super(null);
    }

    @Override
    public List<CatalogPrinting> findCards(Game game, List<String> externalIds)
        throws ServiceUnavailableException {
      this.game = game;
      this.externalIds = externalIds;
      if (unavailable) {
        throw new ServiceUnavailableException("catalog is temporarily unavailable");
      }
      return cards;
    }
  }
}
