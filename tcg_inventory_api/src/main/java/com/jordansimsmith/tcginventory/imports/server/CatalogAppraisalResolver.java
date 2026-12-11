package com.jordansimsmith.tcginventory.imports.server;

import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import java.util.List;

public class CatalogAppraisalResolver implements AppraisalResolver {
  private final CatalogService catalogService;

  public CatalogAppraisalResolver(CatalogService catalogService) {
    this.catalogService = catalogService;
  }

  @Override
  public AppraisalResult resolve(RequestContext ctx, String game, ImportRowItem row)
      throws ServiceException {
    try {
      return resolveCard(ctx, game, row);
    } catch (NotFoundException e) {
      return review("unresolvable");
    }
  }

  private AppraisalResult resolveCard(RequestContext ctx, String game, ImportRowItem row)
      throws ServiceException {
    var response = catalogService.getCard(ctx, new GetCardRequest(game, row.getExternalId()));
    var candidates = response.fetchTcgCards().getOrDefault(row.getFinish(), List.of());
    if (candidates.isEmpty()) {
      return review("unresolvable");
    }
    if (candidates.size() > 1) {
      return review("ambiguous match");
    }
    return resolved(candidates.getFirst());
  }

  private AppraisalResult resolved(FetchTcgCard candidate) {
    return new AppraisalResult(
        AppraisalResult.Decision.RESOLVED,
        null,
        candidate.cardId(),
        Integer.valueOf(candidate.setId()));
  }

  private AppraisalResult review(String reason) {
    return new AppraisalResult(AppraisalResult.Decision.REVIEW, reason, null, null);
  }
}
