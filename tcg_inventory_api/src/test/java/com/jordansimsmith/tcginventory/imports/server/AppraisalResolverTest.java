package com.jordansimsmith.tcginventory.imports.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.client.FakeCatalogService;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AppraisalResolverTest {
  private static final RequestContext CTX = new RequestContext("resolver-user");

  @Test
  void resolverShouldUseCatalogMappingForEachGameAndFinishWithoutSetCode() throws Exception {
    // arrange
    record Printing(String game, String externalId, String finish, String cardId, String setId) {}
    var printings =
        List.of(
            new Printing("mtg", "scryfall-id", "etched", "fetch-mtg", "42"),
            new Printing("pokemon", "tcgplayer-id", "reverse_holofoil", "fetch-en", "90"),
            new Printing("pokemon_jp", "jp-tcgplayer-id", "holofoil", "fetch-jp", "3413"),
            new Printing("pokemon_cn", "fetch-cn", "holofoil", "fetch-cn", "7001"));
    var catalogService = new FakeCatalogService();
    for (var printing : printings) {
      catalogService.seedCard(
          new Card(
              printing.game(),
              printing.externalId(),
              "Different display name",
              null,
              "Different set",
              "1",
              new ImageUrls(null, null),
              List.of()),
          Map.of(
              printing.finish(), List.of(new FetchTcgCard(printing.cardId(), printing.setId()))));
    }
    var resolver = new CatalogAppraisalResolver(catalogService);

    // act
    var results = new ArrayList<AppraisalResult>();
    for (var printing : printings) {
      results.add(
          resolver.resolve(
              CTX, printing.game(), row(printing.externalId(), printing.finish(), null)));
    }

    // assert
    for (var index = 0; index < printings.size(); index++) {
      var printing = printings.get(index);
      assertThat(results.get(index))
          .isEqualTo(
              new AppraisalResult(
                  AppraisalResult.Decision.RESOLVED,
                  null,
                  printing.cardId(),
                  Integer.valueOf(printing.setId())));
    }
  }

  @Test
  void resolverShouldReturnUnresolvableWhenRequestedFinishHasNoCandidates() throws Exception {
    // arrange
    var catalogService = new FakeCatalogService();
    catalogService.seedCard(
        card("pokemon", "product-id"), Map.of("normal", List.of(new FetchTcgCard("fetch", "90"))));
    var resolver = new CatalogAppraisalResolver(catalogService);

    // act
    var result = resolver.resolve(CTX, "pokemon", row("product-id", "holofoil", "some-set"));

    // assert
    assertThat(result)
        .isEqualTo(
            new AppraisalResult(AppraisalResult.Decision.REVIEW, "unresolvable", null, null));
  }

  @Test
  void resolverShouldReturnAmbiguousForMultipleCandidates() throws Exception {
    // arrange
    var catalogService = new FakeCatalogService();
    catalogService.seedCard(
        card("mtg", "scryfall-id"),
        Map.of(
            "normal", List.of(new FetchTcgCard("first", "42"), new FetchTcgCard("second", "43"))));
    var resolver = new CatalogAppraisalResolver(catalogService);

    // act
    var result = resolver.resolve(CTX, "mtg", row("scryfall-id", "normal", "dom"));

    // assert
    assertThat(result)
        .isEqualTo(
            new AppraisalResult(AppraisalResult.Decision.REVIEW, "ambiguous match", null, null));
  }

  @Test
  void resolverShouldTreatCatalogNotFoundAsUnresolvable() throws Exception {
    // arrange
    var catalogService = mock(CatalogService.class);
    when(catalogService.getCard(CTX, new GetCardRequest("pokemon_cn", "missing-fetch-id")))
        .thenThrow(new NotFoundException("card not found"));
    var resolver = new CatalogAppraisalResolver(catalogService);

    // act
    var result = resolver.resolve(CTX, "pokemon_cn", row("missing-fetch-id", "normal", null));

    // assert
    assertThat(result)
        .isEqualTo(
            new AppraisalResult(AppraisalResult.Decision.REVIEW, "unresolvable", null, null));
  }

  @Test
  void resolverShouldPropagateCatalogAvailabilityFailure() throws Exception {
    // arrange
    var catalogService = mock(CatalogService.class);
    when(catalogService.getCard(CTX, new GetCardRequest("mtg", "scryfall-id")))
        .thenThrow(new ServiceUnavailableException("catalog is temporarily unavailable"));
    var resolver = new CatalogAppraisalResolver(catalogService);

    // act / assert
    assertThatThrownBy(() -> resolver.resolve(CTX, "mtg", row("scryfall-id", "normal", null)))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable");
  }

  private static Card card(String game, String externalId) {
    return new Card(
        game, externalId, "Card", null, "Set", "1", new ImageUrls(null, null), List.of());
  }

  private static ImportRowItem row(String externalId, String finish, String setCode) {
    var row = new ImportRowItem();
    row.setExternalId(externalId);
    row.setFinish(finish);
    row.setSetCode(setCode);
    row.setName("A name that is ignored");
    return row;
  }
}
