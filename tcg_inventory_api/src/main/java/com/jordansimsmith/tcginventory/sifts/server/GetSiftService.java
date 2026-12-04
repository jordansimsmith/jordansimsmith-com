package com.jordansimsmith.tcginventory.sifts.server;

import com.google.common.collect.Lists;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.CardImages;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.sifts.client.GetSiftRequest;
import com.jordansimsmith.tcginventory.sifts.client.GetSiftResponse;
import com.jordansimsmith.tcginventory.sifts.client.SiftRow;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class GetSiftService {
  private static final int MAX_IMAGE_IDS = 100;

  private final SiftReadRepository siftReadRepository;
  private final CatalogService catalogService;

  public GetSiftService(SiftReadRepository siftReadRepository, CatalogService catalogService) {
    this.siftReadRepository = siftReadRepository;
    this.catalogService = catalogService;
  }

  public GetSiftResponse getSift(RequestContext ctx, GetSiftRequest request)
      throws ServiceException {
    if (request.siftId() == null || request.siftId().isBlank()) {
      throw new BadRequestException("sift_id is required");
    }
    var item = siftReadRepository.getSift(ctx.user(), request.siftId());
    if (item == null) {
      throw new NotFoundException("Not Found");
    }

    var rows = siftReadRepository.findRows(ctx.user(), request.siftId());
    var imageIds = new LinkedHashSet<>(rows.stream().map(SiftRowItem::getExternalId).toList());
    var imagesById = findImages(ctx, item.getGame(), new ArrayList<>(imageIds));
    var siftRows =
        rows.stream()
            .map(
                row ->
                    new SiftRow(
                        row.getPosition(),
                        row.getName(),
                        row.getSetCode(),
                        row.getSetName(),
                        row.getCollectorNumber(),
                        row.getFinish(),
                        row.getExternalId(),
                        row.getPurchasePrice(),
                        imagesById.get(row.getExternalId())))
            .toList();
    return new GetSiftResponse(
        item.getSiftId(),
        item.getGame(),
        item.getFilename(),
        item.getRowCount(),
        item.getPriceThreshold(),
        item.getPriceCurrency(),
        item.getCreatedAt().getEpochSecond(),
        siftRows);
  }

  private Map<String, ImageUrls> findImages(
      RequestContext ctx, String game, List<String> externalIds) throws ServiceException {
    var images = new ArrayList<CardImages>();
    for (var batch : Lists.partition(externalIds, MAX_IMAGE_IDS)) {
      images.addAll(
          catalogService.findCardImages(ctx, new FindCardImagesRequest(game, batch)).images());
    }
    return images.stream().collect(Collectors.toMap(CardImages::externalId, CardImages::imageUrls));
  }
}
