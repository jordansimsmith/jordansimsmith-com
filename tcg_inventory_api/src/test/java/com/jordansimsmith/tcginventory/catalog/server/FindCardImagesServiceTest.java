package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class FindCardImagesServiceTest {
  private final CatalogSnapshotPrintingLookup lookup = mock(CatalogSnapshotPrintingLookup.class);
  private final FindCardImagesService service =
      new FindCardImagesService(new FakeGamesService(), lookup);

  @Test
  void findCardImagesShouldConstructScryfallUrlsWithoutCatalogLookup() throws Exception {
    // arrange
    var request =
        new FindCardImagesRequest("mtg", List.of("lightning bolt", "other", "lightning bolt"));

    // act
    var response = service.findCardImages(new RequestContext("jordan"), request);

    // assert
    assertThat(response.images().stream().map(image -> image.externalId()).toList())
        .containsExactly("lightning bolt", "other");
    assertThat(response.images().getFirst().imageUrls().small())
        .isEqualTo("https://api.scryfall.com/cards/lightning%20bolt?format=image&version=small");
    verifyNoInteractions(lookup);
  }

  @Test
  void findCardImagesShouldConstructTcgplayerUrlsWithoutCatalogLookup() throws Exception {
    // arrange
    var request = new FindCardImagesRequest("pokemon", List.of("product/alpha"));

    // act
    var response = service.findCardImages(new RequestContext("jordan"), request);

    // assert
    assertThat(response.images().getFirst().imageUrls().small())
        .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/product%2Falpha_200w.jpg");
    assertThat(response.images().getFirst().imageUrls().normal())
        .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/product%2Falpha_in_1000x1000.jpg");
    verifyNoInteractions(lookup);
  }

  @Test
  void findCardImagesShouldResolveChineseIdsFromSnapshotInRequestOrder() throws Exception {
    // arrange
    var imageUrls = new ImageUrls("snapshot-small.jpg", "snapshot-large.jpg");
    when(lookup.getCard(any(), anyString()))
        .thenAnswer(
            invocation -> {
              Game game = invocation.getArgument(0);
              String externalId = invocation.getArgument(1);
              return new GetCardResponse(
                  new Card(
                      game.id(),
                      externalId,
                      "Pikachu",
                      null,
                      "Set",
                      "1",
                      imageUrls,
                      List.of("normal")),
                  Map.of("normal", List.of(new FetchTcgCard(externalId, "set-id"))));
            });
    var request = new FindCardImagesRequest("pokemon_cn", List.of("card-b", "card-a", "card-b"));

    // act
    var response = service.findCardImages(new RequestContext("jordan"), request);

    // assert
    assertThat(response.images().stream().map(image -> image.externalId()).toList())
        .containsExactly("card-b", "card-a");
    assertThat(
            response.images().stream()
                .map(image -> Objects.requireNonNull(image.imageUrls().normal()))
                .toList())
        .containsExactly("snapshot-large.jpg", "snapshot-large.jpg");
    var calls = inOrder(lookup);
    calls.verify(lookup).getCard(any(), eq("card-b"));
    calls.verify(lookup).getCard(any(), eq("card-a"));
  }

  @Test
  void findCardImagesShouldRejectInvalidRequestsBeforeLookingUpGame() {
    // arrange
    var request = new FindCardImagesRequest("mtg", List.of(" "));

    // act / assert
    assertThatThrownBy(() -> service.findCardImages(new RequestContext("jordan"), request))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("external_ids must not contain blank values");
  }

  @Test
  void findCardImagesShouldPropagateUnknownGame() {
    // arrange
    var request = new FindCardImagesRequest("unknown", List.of("card-id"));

    // act / assert
    assertThatThrownBy(() -> service.findCardImages(new RequestContext("jordan"), request))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("unsupported game: unknown");
  }
}
