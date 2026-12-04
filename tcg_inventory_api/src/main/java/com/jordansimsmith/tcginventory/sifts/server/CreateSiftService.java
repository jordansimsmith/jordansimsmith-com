package com.jordansimsmith.tcginventory.sifts.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.games.client.Game;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;
import com.jordansimsmith.tcginventory.sifts.client.CreateSiftRequest;
import com.jordansimsmith.tcginventory.sifts.client.CreateSiftResponse;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.ulid.UlidGenerator;
import java.util.ArrayList;
import java.util.List;

public class CreateSiftService {
  private static final String PRICE_CURRENCY = "USD";

  private final SiftReadRepository siftReadRepository;
  private final SiftMutationRepository siftMutationRepository;
  private final GamesService gamesService;
  private final SiftCsvParser siftCsvParser;
  private final Clock clock;
  private final UlidGenerator ulidGenerator;

  public CreateSiftService(
      SiftReadRepository siftReadRepository,
      SiftMutationRepository siftMutationRepository,
      GamesService gamesService,
      SiftCsvParser siftCsvParser,
      Clock clock,
      UlidGenerator ulidGenerator) {
    this.siftReadRepository = siftReadRepository;
    this.siftMutationRepository = siftMutationRepository;
    this.gamesService = gamesService;
    this.siftCsvParser = siftCsvParser;
    this.clock = clock;
    this.ulidGenerator = ulidGenerator;
  }

  public CreateSiftResponse createSift(RequestContext ctx, CreateSiftRequest request)
      throws ServiceException {
    checkOperationId(request);
    var previous = siftReadRepository.getCreateSiftOperation(ctx.user(), request.operationId());
    if (previous != null) {
      return new CreateSiftResponse(previous.getSiftId());
    }
    if (request.game() == null || request.game().isBlank()) {
      throw new BadRequestException("game is required");
    }
    if (request.csv() == null || request.csv().isBlank()) {
      throw new BadRequestException("CSV is empty");
    }
    if (request.priceThreshold() == null || request.priceThreshold().signum() < 0) {
      throw new BadRequestException("price_threshold must be non-negative");
    }

    var game = gamesService.getGame(ctx, new GetGameRequest(request.game())).game();
    if (!game.siftingEnabled()) {
      throw new BadRequestException("Sifting is unavailable for game: " + game.id());
    }

    var parsedRows = parse(request.csv(), game);
    var siftId = ulidGenerator.generate();
    var rows = new ArrayList<SiftRowItem>(parsedRows.size());
    for (var row : parsedRows) {
      rows.add(
          SiftRowItem.create(
              ctx.user(),
              siftId,
              row.position(),
              row.name(),
              row.setCode(),
              row.setName(),
              row.collectorNumber(),
              row.finish(),
              row.externalId(),
              row.purchasePrice()));
    }

    var priceThreshold = request.priceThreshold().toPlainString();
    var now = clock.now();
    siftMutationRepository.createRows(rows);
    siftMutationRepository.createSift(
        SiftItem.create(
            ctx.user(),
            game.id(),
            siftId,
            request.filename(),
            rows.size(),
            priceThreshold,
            PRICE_CURRENCY,
            now),
        CreateSiftOperationItem.create(ctx.user(), request.operationId(), siftId));
    return new CreateSiftResponse(siftId);
  }

  private static void checkOperationId(CreateSiftRequest request) throws BadRequestException {
    if (request == null || request.operationId() == null || request.operationId().isBlank()) {
      throw new BadRequestException("operation_id is required");
    }
  }

  private List<ParsedSiftRow> parse(String csv, Game game) throws BadRequestException {
    try {
      return siftCsvParser.parse(csv, game);
    } catch (IllegalArgumentException e) {
      throw new BadRequestException(e.getMessage(), e);
    }
  }
}
