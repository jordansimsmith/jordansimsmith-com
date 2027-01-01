package com.jordansimsmith.tcginventory.fetchtcg.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsRequest;
import com.jordansimsmith.tcginventory.fetchtcg.server.HttpFetchTcgClient.CatalogCardsPage;
import com.jordansimsmith.tcginventory.fetchtcg.server.HttpFetchTcgClient.ProviderCatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.server.HttpFetchTcgClient.ProviderCatalogFinish;
import com.jordansimsmith.tcginventory.fetchtcg.server.HttpFetchTcgClient.ProviderCatalogGame;
import com.jordansimsmith.tcginventory.fetchtcg.server.HttpFetchTcgClient.ProviderCatalogSet;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class FindCatalogCardsServiceTest {
  @Test
  void findCatalogCardsShouldAllowMissingPrintVersionFromProvider() throws ServiceException {
    // arrange
    var page =
        new CatalogCardsPage(
            0,
            1,
            1,
            1,
            true,
            List.of(
                new ProviderCatalogCard(
                    "fetch-card-id",
                    "Bulbasaur",
                    new ProviderCatalogGame("poke"),
                    new ProviderCatalogSet("set-id", "set-code", "Set"),
                    "1",
                    new ProviderCatalogFinish("normal"),
                    null,
                    null,
                    null,
                    null,
                    null,
                    Map.of(),
                    null)));
    var client = mock(HttpFetchTcgClient.class);
    when(client.findCatalogCards("poke", 100, 0)).thenReturn(page);
    var service = new FindCatalogCardsService(client);

    // act
    var response =
        service.findCatalogCards(
            new RequestContext("test"), new FindCatalogCardsRequest("pokemon", 100, null));

    // assert
    assertThat(response.cards().getFirst().printVersion()).isNull();
  }
}
