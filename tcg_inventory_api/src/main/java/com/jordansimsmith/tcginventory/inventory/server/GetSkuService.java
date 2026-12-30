package com.jordansimsmith.tcginventory.inventory.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.inventory.client.Condition;
import com.jordansimsmith.tcginventory.inventory.client.GetSkuRequest;
import com.jordansimsmith.tcginventory.inventory.client.GetSkuResponse;
import com.jordansimsmith.tcginventory.inventory.client.Sku;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

public class GetSkuService {
  private final InventoryReadRepository inventoryRepository;
  private final CatalogService catalogService;

  public GetSkuService(InventoryReadRepository inventoryRepository, CatalogService catalogService) {
    this.inventoryRepository = inventoryRepository;
    this.catalogService = catalogService;
  }

  public GetSkuResponse getSku(RequestContext ctx, GetSkuRequest request) throws ServiceException {
    if (request.skuId() == null || request.skuId().isBlank()) {
      throw new BadRequestException("sku_id is required");
    }
    var item = inventoryRepository.getSku(ctx.user(), request.skuId());
    if (item == null) {
      throw new NotFoundException("Not Found");
    }
    var images =
        catalogService
            .findCardImages(
                ctx, new FindCardImagesRequest(item.getGame(), List.of(item.getExternalId())))
            .images()
            .getFirst()
            .imageUrls();
    return new GetSkuResponse(toSku(item), images);
  }

  private static Sku toSku(InventorySkuItem item) {
    return new Sku(
        item.getSkuId(),
        item.getGame(),
        item.getExternalId(),
        item.getName(),
        item.getSetCode(),
        item.getSetName(),
        item.getCollectorNumber(),
        item.getFinish(),
        Condition.valueOf(item.getCondition()),
        parsePrice(item.getSuggestedPrice()),
        item.getFetchtcgCardId(),
        item.getFetchtcgSetId(),
        item.getVersion() == null ? 0 : item.getVersion());
  }

  @Nullable
  private static BigDecimal parsePrice(@Nullable String value) {
    return value == null ? null : new BigDecimal(value);
  }
}
