package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class FindCardImagesServiceTest {
  private final RecordingLookup lookup = new RecordingLookup();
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
    assertThat(lookup.externalIds).isEmpty();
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
    assertThat(lookup.externalIds).isEmpty();
  }

  @Test
  void findCardImagesShouldResolveChineseIdsFromSnapshotInRequestOrder() throws Exception {
    // arrange
    lookup.imageUrls = new ImageUrls("snapshot-small.jpg", "snapshot-large.jpg");
    var request = new FindCardImagesRequest("pokemon_cn", List.of("card-b", "card-a", "card-b"));

    // act
    var response = service.findCardImages(new RequestContext("jordan"), request);

    // assert
    assertThat(response.images().stream().map(image -> image.externalId()).toList())
        .containsExactly("card-b", "card-a");
    assertThat(response.images().stream().map(image -> image.imageUrls().normal()).toList())
        .containsExactly("snapshot-large.jpg", "snapshot-large.jpg");
    assertThat(lookup.externalIds).containsExactly("card-b", "card-a");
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

  private static class RecordingLookup extends CatalogSnapshotPrintingLookup {
    private final List<String> externalIds = new ArrayList<>();
    private ImageUrls imageUrls = new ImageUrls("small.jpg", "large.jpg");

    private RecordingLookup() {
      super(null);
    }

    @Override
    public GetCardResponse getCard(Game game, String externalId) throws ServiceException {
      externalIds.add(externalId);
      return new GetCardResponse(
          new Card(
              game.id(), externalId, "Pikachu", null, "Set", "1", imageUrls, List.of("normal")),
          Map.of("normal", List.of(new FetchTcgCard(externalId, "set-id"))));
    }
  }
}
