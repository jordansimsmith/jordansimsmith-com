package com.jordansimsmith.tcginventory.games.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.games.client.FindGamesRequest;
import com.jordansimsmith.tcginventory.games.client.Finish;
import com.jordansimsmith.tcginventory.games.client.Game;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;
import com.jordansimsmith.tcginventory.games.client.Language;
import com.jordansimsmith.tcginventory.games.client.ScanReviewImageRegion;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class RegisteredGamesTest {
  @Test
  void findGamesShouldReturnOrderedRegisteredMetadata() throws Exception {
    var response =
        new FindGamesService().findGames(new RequestContext("user"), new FindGamesRequest());

    assertThat(response.games())
        .containsExactly(
            RegisteredGames.MAGIC_THE_GATHERING,
            RegisteredGames.POKEMON_ENGLISH,
            RegisteredGames.POKEMON_JAPANESE,
            RegisteredGames.POKEMON_CHINESE,
            RegisteredGames.RIFTBOUND);
    assertThat(response.games().get(0).externalSource()).isEqualTo("scryfall");
    assertThat(RegisteredGames.MAGIC_THE_GATHERING.siftingEnabled()).isTrue();
    assertThat(RegisteredGames.POKEMON_ENGLISH.siftingEnabled()).isFalse();
    assertThat(RegisteredGames.POKEMON_JAPANESE.siftingEnabled()).isFalse();
    assertThat(response.games())
        .extracting(Game::language)
        .contains(Language.ENGLISH, Language.JAPANESE, Language.SIMPLIFIED_CHINESE);
    assertThat(RegisteredGames.POKEMON_ENGLISH.scanningEnabled()).isTrue();
    assertThat(RegisteredGames.POKEMON_ENGLISH.csvImportEnabled()).isFalse();
    assertThat(RegisteredGames.POKEMON_CHINESE.scanningEnabled()).isTrue();
    assertThat(RegisteredGames.POKEMON_CHINESE.csvImportEnabled()).isFalse();
    assertThat(RegisteredGames.POKEMON_CHINESE.siftingEnabled()).isFalse();
    assertThat(RegisteredGames.POKEMON_CHINESE.externalSource()).isEqualTo("fetchtcg");
    assertThat(RegisteredGames.POKEMON_CHINESE.finishes())
        .containsExactly(new Finish("normal", "Normal"), new Finish("holofoil", "Holofoil"));
    assertThat(RegisteredGames.POKEMON_CHINESE.scanReviewImageRegions())
        .containsExactly(
            new ScanReviewImageRegion("set_and_number", "Set and number", 0, 0.85, 0.5, 0.15),
            new ScanReviewImageRegion(
                "artwork_stamps_left", "Left artwork stamps", 0, 0.3, 0.48, 0.28),
            new ScanReviewImageRegion(
                "artwork_stamps_right", "Right artwork stamps", 0.52, 0.3, 0.48, 0.28),
            new ScanReviewImageRegion(
                "lower_right_stamp_and_foil",
                "Lower-right stamp and foil",
                0.42,
                0.54,
                0.58,
                0.35));
    assertThat(RegisteredGames.POKEMON_JAPANESE.scanningEnabled()).isTrue();
    assertThat(RegisteredGames.POKEMON_JAPANESE.csvImportEnabled()).isFalse();
    assertThat(RegisteredGames.POKEMON_JAPANESE.finishes())
        .containsExactly(new Finish("normal", "Normal"), new Finish("holofoil", "Holofoil"));
    assertThat(RegisteredGames.POKEMON_JAPANESE.scanReviewImageRegions())
        .containsExactly(
            new ScanReviewImageRegion("set_and_number", "Set and number", 0, 0.85, 0.5, 0.15),
            new ScanReviewImageRegion(
                "artwork_stamps_left", "Left artwork stamps", 0, 0.3, 0.48, 0.28),
            new ScanReviewImageRegion(
                "artwork_stamps_right", "Right artwork stamps", 0.52, 0.3, 0.48, 0.28),
            new ScanReviewImageRegion(
                "lower_right_stamp_and_foil",
                "Lower-right stamp and foil",
                0.42,
                0.54,
                0.58,
                0.35));
    assertThat(RegisteredGames.RIFTBOUND.id()).isEqualTo("riftbound");
    assertThat(RegisteredGames.RIFTBOUND.displayName()).isEqualTo("Riftbound");
    assertThat(RegisteredGames.RIFTBOUND.externalSource()).isEqualTo("tcgplayer");
    assertThat(RegisteredGames.RIFTBOUND.language()).isEqualTo(Language.ENGLISH);
    assertThat(RegisteredGames.RIFTBOUND.scanningEnabled()).isTrue();
    assertThat(RegisteredGames.RIFTBOUND.csvImportEnabled()).isFalse();
    assertThat(RegisteredGames.RIFTBOUND.siftingEnabled()).isFalse();
    assertThat(RegisteredGames.RIFTBOUND.defaultSiftPriceThreshold()).isNull();
    assertThat(RegisteredGames.RIFTBOUND.defaultFinishId()).isEqualTo("normal");
    assertThat(RegisteredGames.RIFTBOUND.finishes())
        .containsExactly(new Finish("normal", "Normal"), new Finish("foil", "Foil"));
    assertThat(RegisteredGames.RIFTBOUND.scanReviewImageRegions())
        .containsExactly(
            new ScanReviewImageRegion("lower_left", "Lower-left corner", 0, 0.85, 0.5, 0.15));
  }

  @Test
  void gameShouldExposeScanConfirmationRules() {
    // arrange
    var objectMapper = new ObjectMapper();

    // act
    var english = objectMapper.valueToTree(RegisteredGames.POKEMON_ENGLISH);
    var japanese = objectMapper.valueToTree(RegisteredGames.POKEMON_JAPANESE);
    var chinese = objectMapper.valueToTree(RegisteredGames.POKEMON_CHINESE);
    var riftbound = objectMapper.valueToTree(RegisteredGames.RIFTBOUND);

    // assert
    assertThat(english.get("scan_confirmation_name_keywords"))
        .anySatisfy(keyword -> assertThat(keyword.asText()).isEqualTo("cosmos holo"));
    assertThat(english.get("scan_confirmation_set_keywords"))
        .anySatisfy(keyword -> assertThat(keyword.asText()).isEqualTo("trainer kit"));
    assertThat(japanese.get("scan_confirmation_name_keywords"))
        .anySatisfy(keyword -> assertThat(keyword.asText()).isEqualTo("quick ball"));
    assertThat(japanese.get("scan_confirmation_set_keywords"))
        .anySatisfy(keyword -> assertThat(keyword.asText()).isEqualTo("deck"));
    assertThat(chinese.get("scan_confirmation_name_keywords"))
        .extracting(keyword -> keyword.asText())
        .containsExactly(
            "poke ball",
            "master ball",
            "slim pack",
            "jumbo pack",
            "reverse holo",
            "mirror holo",
            "promo");
    assertThat(chinese.get("scan_confirmation_set_keywords"))
        .extracting(keyword -> keyword.asText())
        .containsExactly("promo");
    assertThat(riftbound.get("scan_confirmation_name_keywords"))
        .extracting(keyword -> keyword.asText())
        .containsExactly(
            "alternate art",
            "showcase",
            "signature",
            "prize",
            "metal",
            "overnumbered",
            "full art",
            "launch exclusive",
            "ultimate",
            "oversized",
            "starter",
            "(sp)");
    assertThat(riftbound.get("scan_confirmation_set_keywords"))
        .extracting(keyword -> keyword.asText())
        .containsExactly("tournament", "promo", "bundle", "secret garden");
    assertThat(RegisteredGames.MAGIC_THE_GATHERING.scanConfirmationNameKeywords()).isEmpty();
    assertThat(RegisteredGames.MAGIC_THE_GATHERING.scanConfirmationSetKeywords()).isEmpty();
  }

  @Test
  void gameShouldSerializeSiftingConfigurationInTheApiContract() {
    // arrange
    var objectMapper = new ObjectMapper();

    // act
    var magic = objectMapper.valueToTree(RegisteredGames.MAGIC_THE_GATHERING);
    var pokemon = objectMapper.valueToTree(RegisteredGames.POKEMON_ENGLISH);

    // assert
    assertThat(magic.get("sifting_enabled").booleanValue()).isTrue();
    assertThat(magic.get("default_sift_price_threshold").asText()).isEqualTo("0.30");
    assertThat(pokemon.get("sifting_enabled").booleanValue()).isFalse();
    assertThat(pokemon.get("default_sift_price_threshold").isNull()).isTrue();
    assertThat(RegisteredGames.POKEMON_JAPANESE.defaultSiftPriceThreshold()).isNull();
    assertThat(RegisteredGames.POKEMON_CHINESE.defaultSiftPriceThreshold()).isNull();
  }

  @Test
  void getGameShouldReturnSameMetadataRegardlessOfRequestUser() throws Exception {
    var service = new GetGameService();

    assertThat(service.getGame(new RequestContext("alice"), new GetGameRequest("mtg")))
        .isEqualTo(service.getGame(new RequestContext("bob"), new GetGameRequest("mtg")));
  }

  @Test
  void getGameShouldRejectBlankAndUnknownIds() {
    var service = new GetGameService();

    assertThatThrownBy(() -> service.getGame(new RequestContext("user"), new GetGameRequest(" ")))
        .hasMessage("game_id is required");
    assertThatThrownBy(
            () -> service.getGame(new RequestContext("user"), new GetGameRequest("digimon")))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("unsupported game: digimon");
  }

  @Test
  void gameMetadataCollectionsShouldBeImmutable() {
    assertThatThrownBy(() -> RegisteredGames.all().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> RegisteredGames.MAGIC_THE_GATHERING.finishes().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
