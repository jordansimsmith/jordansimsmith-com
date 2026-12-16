package com.jordansimsmith.tcginventory.scans.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.scans.client.GetScanRequest;
import com.jordansimsmith.tcginventory.scans.client.GetScanResponse;
import com.jordansimsmith.tcginventory.scans.client.ScanRow;
import com.jordansimsmith.tcginventory.scans.client.ScanRowStatus;
import com.jordansimsmith.tcginventory.scans.client.ScanSuggestion;
import java.util.ArrayList;
import javax.annotation.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

public class GetScanService {
  private static final Logger LOGGER = LoggerFactory.getLogger(GetScanService.class);

  private final ScanReadRepository scanRepository;
  private final ScanUploadVerifier scanUploadVerifier;
  private final CatalogService catalogService;
  private final S3Presigner s3Presigner;
  private final String bucket;

  public GetScanService(
      ScanReadRepository scanRepository,
      ScanUploadVerifier scanUploadVerifier,
      CatalogService catalogService,
      S3Presigner s3Presigner,
      String bucket) {
    this.scanRepository = scanRepository;
    this.scanUploadVerifier = scanUploadVerifier;
    this.catalogService = catalogService;
    this.s3Presigner = s3Presigner;
    this.bucket = bucket;
  }

  public GetScanResponse getScan(RequestContext ctx, GetScanRequest request)
      throws ServiceException {
    if (request.scanId() == null || request.scanId().isBlank()) {
      throw new BadRequestException("scan_id is required");
    }
    var scan = scanRepository.getScan(ctx.user(), request.scanId());
    if (scan == null) {
      throw new NotFoundException("Not Found");
    }
    var rows = new ArrayList<ScanRow>();
    for (var row : scanRepository.findScanRows(ctx.user(), request.scanId())) {
      rows.add(toRow(ctx, scan, row));
    }
    var summary = FindScansService.toSummary(scan);
    return new GetScanResponse(
        summary.scanId(),
        summary.game(),
        summary.status(),
        summary.condition(),
        summary.finish(),
        summary.rowCount(),
        summary.importId(),
        summary.createdAt(),
        rows);
  }

  private ScanRow toRow(RequestContext ctx, ScanItem scan, ScanRowItem row)
      throws ServiceException {
    var sizeBytes = row.getSizeBytes() == null ? 0 : row.getSizeBytes();
    var uploaded = true;
    if ("uploading".equals(scan.getStatus())) {
      uploaded = scanUploadVerifier.isUploaded(row);
    }
    var sourceUrl = uploaded ? sourceUrl(row.getS3Key()) : null;
    var status = publicStatus(row.getStatus());
    var suggestions = new ArrayList<ScanSuggestion>();
    if (row.getSuggestions() != null) {
      for (var suggestion : row.getSuggestions()) {
        var externalId = suggestion.getExternalId();
        try {
          var card =
              catalogService.getCard(ctx, new GetCardRequest(scan.getGame(), externalId)).card();
          suggestions.add(new ScanSuggestion(suggestion.getScore(), card));
        } catch (NotFoundException e) {
          LOGGER.warn(
              "scan suggestion missing from catalog: scan_id={} scan_position={} game={}"
                  + " external_id={}",
              scan.getScanId(),
              row.getScanPosition(),
              scan.getGame(),
              externalId);
        }
      }
    }
    if (status == ScanRowStatus.SUGGESTED && suggestions.isEmpty()) {
      status = ScanRowStatus.NEEDS_REVIEW;
    }
    return new ScanRow(
        row.getScanPosition() == null ? 0 : row.getScanPosition(),
        row.getFilename(),
        sizeBytes,
        uploaded,
        status,
        Boolean.TRUE.equals(row.getNeedsReview()) || status == ScanRowStatus.NEEDS_REVIEW,
        suggestions,
        sourceUrl);
  }

  private String sourceUrl(String key) {
    return s3Presigner
        .presignGetObject(
            GetObjectPresignRequest.builder()
                .signatureDuration(ScanImages.PRESIGN_TTL)
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                .build())
        .url()
        .toString();
  }

  @Nullable
  private static ScanRowStatus publicStatus(@Nullable String status) {
    if ("suggested".equals(status)) {
      return ScanRowStatus.SUGGESTED;
    }
    if ("needs_review".equals(status)) {
      return ScanRowStatus.NEEDS_REVIEW;
    }
    return null;
  }
}
