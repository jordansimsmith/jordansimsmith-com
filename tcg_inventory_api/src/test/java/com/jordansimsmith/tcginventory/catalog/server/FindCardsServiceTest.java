package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.catalog.client.CatalogPrinting;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsRequest;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import java.util.Collections;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class FindCardsServiceTest {
  private final CatalogSnapshotPrintingLookup lookup = mock(CatalogSnapshotPrintingLookup.class);
  private final FindCardsService service = new FindCardsService(new FakeGamesService(), lookup);

  @Test
  void findCardsShouldUseSnapshotLookupAndPreserveDistinctRequestOrder() throws Exception {
    // arrange
    var ids = List.of("123", "456", "123");
    var cards = List.of(printing("123"), printing("456"));
    when(lookup.findCards(any(), any())).thenReturn(cards);

    // act
    var response =
        service.findCards(new RequestContext("alice"), new FindCardsRequest("pokemon", ids));

    // assert
    assertThat(response.cards()).containsExactlyElementsOf(cards);
    verify(lookup)
        .findCards(argThat(game -> game.id().equals("pokemon")), eq(List.of("123", "456")));
  }

  @Test
  void findCardsShouldReturnEmptyWithoutLoadingSnapshotForEmptyRequest() throws Exception {
    // arrange

    // act
    var response =
        service.findCards(new RequestContext("alice"), new FindCardsRequest("mtg", List.of()));

    // assert
    assertThat(response.cards()).isEmpty();
    verifyNoInteractions(lookup);
  }

  @Test
  void findCardsShouldRejectInvalidIdsBeforeSnapshotLookup() {
    // arrange
    var context = new RequestContext("alice");

    // act / assert
    for (var invalid :
        List.of(
            new FindCardsRequest("mtg", Collections.nCopies(101, "id")),
            new FindCardsRequest("mtg", List.of(" ")))) {
      assertThatThrownBy(() -> service.findCards(context, invalid))
          .isInstanceOf(BadRequestException.class);
    }
    verifyNoInteractions(lookup);
  }

  @Test
  void findCardsShouldPropagateCatalogAvailabilityErrors() throws Exception {
    // arrange
    when(lookup.findCards(any(), any()))
        .thenThrow(new ServiceUnavailableException("catalog is temporarily unavailable"));

    // act / assert
    assertThatThrownBy(
            () ->
                service.findCards(
                    new RequestContext("alice"), new FindCardsRequest("pokemon_cn", List.of("id"))))
        .isInstanceOf(ServiceUnavailableException.class);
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
    verifyNoInteractions(lookup);
  }

  private static CatalogPrinting printing(String externalId) {
    return new CatalogPrinting(
        "pokemon", externalId, "Pikachu", null, "Set", "1", List.of("normal"));
  }
}
