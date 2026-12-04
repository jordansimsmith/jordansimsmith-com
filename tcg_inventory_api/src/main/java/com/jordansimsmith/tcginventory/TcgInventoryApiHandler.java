package com.jordansimsmith.tcginventory;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.http.RequestBinding;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.catalog.client.SearchCardsRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetAccountRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateCredentialsRequest;
import com.jordansimsmith.tcginventory.games.client.FindGamesRequest;
import com.jordansimsmith.tcginventory.imports.client.ConfirmImportRequest;
import com.jordansimsmith.tcginventory.imports.client.CreateImportRequest;
import com.jordansimsmith.tcginventory.imports.client.CreateImportRowPhotoRequest;
import com.jordansimsmith.tcginventory.imports.client.DeleteImportRequest;
import com.jordansimsmith.tcginventory.imports.client.DeleteImportRowPhotoRequest;
import com.jordansimsmith.tcginventory.imports.client.DeleteImportRowRequest;
import com.jordansimsmith.tcginventory.imports.client.FindImportsRequest;
import com.jordansimsmith.tcginventory.imports.client.GetImportRequest;
import com.jordansimsmith.tcginventory.imports.client.UpdateImportRowRequest;
import com.jordansimsmith.tcginventory.inventory.client.DeleteUnitRequest;
import com.jordansimsmith.tcginventory.inventory.client.FindSkusRequest;
import com.jordansimsmith.tcginventory.inventory.client.FindUnitsRequest;
import com.jordansimsmith.tcginventory.inventory.client.GetSkuRequest;
import com.jordansimsmith.tcginventory.inventory.client.UpdateUnitRequest;
import com.jordansimsmith.tcginventory.orders.client.ConfirmOrderRequest;
import com.jordansimsmith.tcginventory.orders.client.FindOrdersRequest;
import com.jordansimsmith.tcginventory.orders.client.GetOrderRequest;
import com.jordansimsmith.tcginventory.orders.client.GetOrderSettingsRequest;
import com.jordansimsmith.tcginventory.orders.client.UpdateOrderSettingsRequest;
import com.jordansimsmith.tcginventory.photos.client.FindPhotosRequest;
import com.jordansimsmith.tcginventory.pricing.client.CreateRepricingRequest;
import com.jordansimsmith.tcginventory.pricing.client.GetPricingRequest;
import com.jordansimsmith.tcginventory.pricing.client.GetRepricingRequest;
import com.jordansimsmith.tcginventory.pricing.client.UpdatePricingRequest;
import com.jordansimsmith.tcginventory.publish.client.CreatePublishRequest;
import com.jordansimsmith.tcginventory.publish.client.GetPublishRequest;
import com.jordansimsmith.tcginventory.reports.client.CreateReportRequest;
import com.jordansimsmith.tcginventory.reports.client.GetReportRequest;
import com.jordansimsmith.tcginventory.scans.client.ConfirmScanRequest;
import com.jordansimsmith.tcginventory.scans.client.CreateScanRequest;
import com.jordansimsmith.tcginventory.scans.client.DeleteScanRequest;
import com.jordansimsmith.tcginventory.scans.client.DeleteScanRowRequest;
import com.jordansimsmith.tcginventory.scans.client.FindScansRequest;
import com.jordansimsmith.tcginventory.scans.client.GetScanRequest;
import com.jordansimsmith.tcginventory.scans.client.IdentifyScanRequest;
import com.jordansimsmith.tcginventory.sifts.client.CreateSiftRequest;
import com.jordansimsmith.tcginventory.sifts.client.FindSiftsRequest;
import com.jordansimsmith.tcginventory.sifts.client.GetSiftRequest;

public class TcgInventoryApiHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private final HttpHandler handler;

  public TcgInventoryApiHandler() {
    var factory = TcgInventoryFactory.create();
    handler =
        HttpHandler.builder(
                factory.objectMapper(),
                factory.requestContextFactory(),
                factory.httpResponseFactory())
            .get(
                "/catalog/cards/{external_id}/alternatives",
                FindCardAlternativesRequest.class,
                factory.catalogService()::findCardAlternatives,
                200)
            .get(
                "/catalog/cardimages",
                FindCardImagesRequest.class,
                factory.catalogService()::findCardImages,
                200)
            .get(
                "/catalog/cards/{external_id}",
                GetCardRequest.class,
                factory.catalogService()::getCard,
                200)
            .get(
                "/catalog/cards",
                SearchCardsRequest.class,
                factory.catalogService()::searchCards,
                200)
            .get(
                "/fetchtcg/account",
                GetAccountRequest.class,
                factory.fetchTcgService()::getAccount,
                200)
            .put(
                "/fetchtcg/credentials",
                UpdateCredentialsRequest.class,
                factory.fetchTcgService()::updateCredentials,
                200)
            .get("/games", FindGamesRequest.class, factory.gamesService()::findGames, 200)
            .post(
                "/imports/{import_id}/confirm",
                ConfirmImportRequest.class,
                factory.importService()::confirmImport,
                202)
            .post(
                "/imports",
                RequestBinding.forType(CreateImportRequest.class).textBody("csv"),
                factory.importService()::createImport,
                200)
            .post(
                "/imports/{import_id}/rows/{position}/photos",
                RequestBinding.forType(CreateImportRowPhotoRequest.class).binaryBody("photo_bytes"),
                factory.importService()::createImportRowPhoto,
                200)
            .delete(
                "/imports/{import_id}",
                DeleteImportRequest.class,
                factory.importService()::deleteImport,
                200)
            .delete(
                "/imports/{import_id}/rows/{position}",
                DeleteImportRowRequest.class,
                factory.importService()::deleteImportRow,
                200)
            .delete(
                "/imports/{import_id}/rows/{position}/photos/{photo_id}",
                DeleteImportRowPhotoRequest.class,
                factory.importService()::deleteImportRowPhoto,
                200)
            .get("/imports", FindImportsRequest.class, factory.importService()::findImports, 200)
            .get(
                "/imports/{import_id}",
                GetImportRequest.class,
                factory.importService()::getImport,
                200)
            .put(
                "/imports/{import_id}/rows/{position}",
                UpdateImportRowRequest.class,
                factory.importService()::updateImportRow,
                200)
            .delete(
                "/skus/{sku_id}/units/{sequence_number}",
                DeleteUnitRequest.class,
                factory.inventoryService()::deleteUnit,
                200)
            .get("/skus", FindSkusRequest.class, factory.inventoryService()::findSkus, 200)
            .get(
                "/skus/{sku_id}/units",
                FindUnitsRequest.class,
                factory.inventoryService()::findUnits,
                200)
            .get("/skus/{sku_id}", GetSkuRequest.class, factory.inventoryService()::getSku, 200)
            .put(
                "/skus/{sku_id}/units/{sequence_number}",
                UpdateUnitRequest.class,
                factory.inventoryService()::updateUnit,
                200)
            .post(
                "/orders/{order_id}/confirm",
                ConfirmOrderRequest.class,
                factory.orderService()::confirmOrder,
                202)
            .get("/orders", FindOrdersRequest.class, factory.orderService()::findOrders, 200)
            .get("/orders/{order_id}", GetOrderRequest.class, factory.orderService()::getOrder, 200)
            .get(
                "/orders/settings",
                GetOrderSettingsRequest.class,
                factory.orderService()::getOrderSettings,
                200)
            .patch(
                "/orders/settings",
                UpdateOrderSettingsRequest.class,
                factory.orderService()::updateOrderSettings,
                200)
            .get("/photos", FindPhotosRequest.class, factory.photosService()::findPhotos, 200)
            .post(
                "/pricing/reprice",
                CreateRepricingRequest.class,
                factory.pricingService()::createRepricing,
                202)
            .get("/pricing", GetPricingRequest.class, factory.pricingService()::getPricing, 200)
            .get(
                "/pricing/reprice",
                GetRepricingRequest.class,
                factory.pricingService()::getRepricing,
                200)
            .patch(
                "/pricing",
                UpdatePricingRequest.class,
                factory.pricingService()::updatePricing,
                200)
            .post(
                "/publish",
                CreatePublishRequest.class,
                factory.publishService()::createPublish,
                202)
            .get("/publish", GetPublishRequest.class, factory.publishService()::getPublish, 200)
            .post("/reports", CreateReportRequest.class, factory.reportService()::createReport, 202)
            .get("/reports", GetReportRequest.class, factory.reportService()::getReport, 200)
            .post(
                "/scans/{scan_id}/confirm",
                ConfirmScanRequest.class,
                factory.scanService()::confirmScan,
                202)
            .post("/scans", CreateScanRequest.class, factory.scanService()::createScan, 201)
            .delete(
                "/scans/{scan_id}", DeleteScanRequest.class, factory.scanService()::deleteScan, 200)
            .delete(
                "/scans/{scan_id}/rows/{scan_position}",
                DeleteScanRowRequest.class,
                factory.scanService()::deleteScanRow,
                200)
            .get("/scans", FindScansRequest.class, factory.scanService()::findScans, 200)
            .get("/scans/{scan_id}", GetScanRequest.class, factory.scanService()::getScan, 200)
            .post(
                "/scans/{scan_id}/identify",
                IdentifyScanRequest.class,
                factory.scanService()::identifyScan,
                202)
            .post(
                "/sifts",
                RequestBinding.forType(CreateSiftRequest.class).textBody("csv"),
                factory.siftService()::createSift,
                201)
            .get("/sifts", FindSiftsRequest.class, factory.siftService()::findSifts, 200)
            .get("/sifts/{sift_id}", GetSiftRequest.class, factory.siftService()::getSift, 200)
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    return handler.handleRequest(event, context);
  }
}
