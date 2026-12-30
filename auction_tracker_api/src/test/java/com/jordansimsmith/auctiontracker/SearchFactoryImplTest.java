package com.jordansimsmith.auctiontracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class SearchFactoryImplTest {
  @Test
  void findSearchesShouldResolveSearchPathsAgainstConfiguredBaseUrl() {
    // arrange
    var factory = new SearchFactoryImpl(URI.create("http://trademe-stub:8080"));

    // act
    var searches = factory.findSearches();

    // assert
    assertThat(searches).isNotEmpty();
    assertThat(searches.getFirst().baseUrl().toString())
        .isEqualTo(
            "http://trademe-stub:8080/a/marketplace/computers/components/memory-ram/16gb-or-more/search");
    assertThat(searches)
        .allSatisfy(search -> assertThat(search.baseUrl().getHost()).isEqualTo("trademe-stub"));
  }

  @Test
  void findSearchesShouldAttachSharedJudgeConfigToMtgSearches() {
    // arrange
    var factory = new SearchFactoryImpl(URI.create("https://www.trademe.co.nz"));

    // act
    var searches = factory.findSearches();

    // assert
    var judged =
        searches.stream()
            .filter(
                search ->
                    search.judge() != null
                        && search.judge().prompt().equals("prompts/mtg-bulk-judge.md"))
            .toList();
    assertThat(judged)
        .extracting(SearchFactory.Search::searchTerm)
        .containsExactly(
            "bulk", "collection", "assorted", "clear out", "clearout", "lot", "$1 reserve");
    assertThat(judged)
        .allSatisfy(
            search -> {
              var judge = Objects.requireNonNull(search.judge());
              assertThat(judge.model()).isEqualTo("gpt-5.4-mini");
              assertThat(judge.reasoningEffort()).isEqualTo("none");
              assertThat(judge.criteria())
                  .containsExactly(
                      "mtg_cards", "bulk_scale", "not_basic_lands", "fixed_collection");
              assertThat(search.maxPrice()).isEqualTo(200.0);
              assertThat(search.condition()).isEqualTo(SearchFactory.Condition.USED);
              assertThat(search.baseUrl().getPath())
                  .isEqualTo("/a/marketplace/gaming/trading-cards/magic/search");
            });
  }

  @Test
  void findSearchesShouldAttachSharedJudgeConfigToRamSearches() {
    // arrange
    var factory = new SearchFactoryImpl(URI.create("https://www.trademe.co.nz"));

    // act
    var searches = factory.findSearches();

    // assert
    var judged =
        searches.stream()
            .filter(
                search ->
                    search.judge() != null
                        && search.judge().prompt().equals("prompts/ram-judge.md"))
            .toList();
    assertThat(judged)
        .extracting(SearchFactory.Search::searchTerm)
        .containsExactly("g.skill", "gskill", "trident z");
    assertThat(judged)
        .allSatisfy(
            search -> {
              var judge = Objects.requireNonNull(search.judge());
              assertThat(judge.model()).isEqualTo("gpt-6-luna");
              assertThat(judge.reasoningEffort()).isEqualTo("low");
              assertThat(judge.criteria())
                  .containsExactly(
                      "trident_z_family",
                      "ddr4",
                      "kit_2x16gb",
                      "speed_3200",
                      "timings_cl16",
                      "desktop_udimm");
              assertThat(search.minPrice()).isNull();
              assertThat(search.maxPrice()).isEqualTo(200.0);
              assertThat(search.condition()).isEqualTo(SearchFactory.Condition.USED);
              assertThat(search.baseUrl().getPath())
                  .isEqualTo("/a/marketplace/computers/components/memory-ram/16gb-or-more/search");
            });
  }

  @Test
  void findSearchesShouldAttachSharedJudgeConfigToPokemonSearches() {
    // arrange
    var factory = new SearchFactoryImpl(URI.create("https://www.trademe.co.nz"));

    // act
    var searches = factory.findSearches();

    // assert
    var judged =
        searches.stream()
            .filter(
                search ->
                    search.judge() != null
                        && search.judge().prompt().equals("prompts/pokemon-bulk-judge.md"))
            .toList();
    assertThat(judged)
        .extracting(SearchFactory.Search::searchTerm)
        .containsExactly(
            "bulk", "collection", "assorted", "clear out", "clearout", "lot", "$1 reserve");
    assertThat(judged)
        .allSatisfy(
            search -> {
              var judge = Objects.requireNonNull(search.judge());
              assertThat(judge.model()).isEqualTo("gpt-6-luna");
              assertThat(judge.reasoningEffort()).isEqualTo("none");
              assertThat(judge.criteria())
                  .containsExactly(
                      "pokemon_cards",
                      "bulk_scale",
                      "accepted_language",
                      "not_basic_energy",
                      "not_mega_evolution_era",
                      "acceptable_condition",
                      "fixed_collection");
              assertThat(search.minPrice()).isNull();
              assertThat(search.maxPrice()).isEqualTo(200.0);
              assertThat(search.condition()).isEqualTo(SearchFactory.Condition.USED);
              assertThat(search.baseUrl().getPath())
                  .isEqualTo("/a/marketplace/gaming/trading-cards/pokemon/search");
            });
  }

  @Test
  void findSearchesShouldJudgeEverySearch() {
    // arrange
    var factory = new SearchFactoryImpl(URI.create("https://www.trademe.co.nz"));

    // act
    var searches = factory.findSearches();

    // assert
    assertThat(searches).hasSize(17);
    assertThat(searches)
        .extracting(SearchFactory.Search::id)
        .containsExactly(
            "ram-g-skill",
            "ram-gskill",
            "ram-trident-z",
            "mtg-bulk",
            "mtg-collection",
            "mtg-assorted",
            "mtg-clear-out",
            "mtg-clearout",
            "mtg-lot",
            "mtg-one-dollar-reserve",
            "pokemon-bulk",
            "pokemon-collection",
            "pokemon-assorted",
            "pokemon-clear-out",
            "pokemon-clearout",
            "pokemon-lot",
            "pokemon-one-dollar-reserve");
    assertThat(searches).allSatisfy(search -> assertThat(search.judge()).isNotNull());
  }

  @Test
  void getSearchShouldResolveStableIds() {
    // arrange
    var factory = new SearchFactoryImpl(URI.create("https://www.trademe.co.nz"));

    // act & assert
    assertThat(factory.getSearch("ram-g-skill").searchTerm()).isEqualTo("g.skill");
    assertThat(factory.getSearch("mtg-bulk").searchTerm()).isEqualTo("bulk");
    assertThat(factory.getSearch("mtg-one-dollar-reserve").searchTerm()).isEqualTo("$1 reserve");
    assertThat(factory.getSearch("pokemon-bulk").searchTerm()).isEqualTo("bulk");
    assertThat(factory.getSearch("pokemon-one-dollar-reserve").searchTerm())
        .isEqualTo("$1 reserve");
    assertThatThrownBy(() -> factory.getSearch("unknown-search"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
