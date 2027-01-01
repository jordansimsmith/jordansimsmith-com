package com.jordansimsmith.tcginventory.inventory.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.inventory.client.UpdateSkuRequest;
import com.jordansimsmith.tcginventory.inventory.client.UpdateSkuResponse;
import java.math.RoundingMode;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class UpdateSkuService {
  private final InventoryReadRepository inventoryReadRepository;
  private final InventoryMutationRepository inventoryMutationRepository;

  public UpdateSkuService(
      InventoryReadRepository inventoryReadRepository,
      InventoryMutationRepository inventoryMutationRepository) {
    this.inventoryReadRepository = inventoryReadRepository;
    this.inventoryMutationRepository = inventoryMutationRepository;
  }

  public UpdateSkuResponse updateSku(RequestContext ctx, UpdateSkuRequest request)
      throws ServiceException {
    if (request.skuId().isBlank()) {
      throw new BadRequestException("sku_id is required");
    }
    var dirty = request.dirty();
    var version = request.version();
    if (request.price() != null && dirty != null) {
      throw new BadRequestException("price and dirty cannot be updated together");
    }
    if (dirty != null && version == null) {
      throw new BadRequestException("version is required when updating dirty state");
    }
    if (dirty == null && version != null) {
      throw new BadRequestException("version requires a dirty update");
    }
    var price = request.price();
    if (price != null && price.signum() < 0) {
      throw new BadRequestException("price must be nonnegative");
    }
    if (price != null) {
      try {
        price = price.setScale(2, RoundingMode.UNNECESSARY);
      } catch (ArithmeticException e) {
        throw new BadRequestException("price must have at most two decimal places");
      }
    }

    var sku = inventoryReadRepository.getSku(ctx.user(), request.skuId());
    if (sku == null) {
      throw new NotFoundException("Not Found");
    }
    if (price != null) {
      inventoryMutationRepository.updateSkuPrice(
          ctx.user(), request.skuId(), sku.getSuggestedPrice(), price.toPlainString());
    } else if (dirty != null && version != null) {
      if (dirty) {
        inventoryMutationRepository.markSkuDirty(ctx.user(), request.skuId(), version);
      } else {
        inventoryMutationRepository.clearSkuDirty(ctx.user(), request.skuId(), version);
      }
    }
    return new UpdateSkuResponse();
  }
}
