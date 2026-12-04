import { getSession } from '../auth/session';
import type {
  ApiClient,
  Condition,
  ConfirmScanRequest,
  CreateImportResponse,
  CreateSiftResponse,
  CreateScanRequest,
  CreateScanResponse,
  GetCardRequest,
  GetCardResponse,
  FindCardAlternativesResponse,
  FindScansParams,
  FindScansResponse,
  FindCardAlternativesRequest,
  SearchCardsRequest,
  SearchCardsResponse,
  FindCardImagesRequest,
  FindCardImagesResponse,
  FindPhotosResponse,
  FindPhotosRequest,
  FindImportsParams,
  FindImportsResponse,
  FindSiftsParams,
  FindSiftsResponse,
  FindOrdersParams,
  FindOrdersResponse,
  FindSkusParams,
  FindSkusResponse,
  FindUnitsRequest,
  FindUnitsResponse,
  GameId,
  GamesResponse,
  GetFetchTcgAccountResponse,
  ImportDetail,
  SiftDetail,
  OrderDetail,
  PricingResponse,
  PublishResponse,
  RepricingResponse,
  ReportResponse,
  ScanDetail,
  OrderSettingsResponse,
  GetSkuResponse,
  UpdateOrderSettingsRequest,
  UpdateFetchTcgCredentialsRequest,
  UpdateFetchTcgCredentialsResponse,
  UpdatePricingRequest,
  UpdateUnitResponse,
} from './client';

const BASE_URL =
  import.meta.env.VITE_API_BASE_URL ||
  'https://api.tcg-inventory.jordansimsmith.com';

async function authenticatedFetch(
  path: string,
  init?: RequestInit,
  allowNotFound = false,
) {
  const session = getSession();
  if (!session) {
    throw new Error('Not authenticated');
  }

  const response = await fetch(`${BASE_URL}${path}`, {
    ...init,
    headers: {
      Authorization: `Basic ${session.token}`,
      ...init?.headers,
    },
  });

  if (!response.ok && !(allowNotFound && response.status === 404)) {
    let message = `Request failed: ${response.statusText}`;
    try {
      const error = await response.json();
      message = error.message || message;
    } catch {
      // use default message
    }
    throw new Error(message);
  }

  return response;
}

export function createHttpClient(): ApiClient {
  return {
    async getGames(): Promise<GamesResponse> {
      const response = await authenticatedFetch('/games');
      return response.json();
    },

    async getOrderSettings(): Promise<OrderSettingsResponse> {
      const response = await authenticatedFetch('/orders/settings');
      return response.json();
    },

    async updateOrderSettings(
      update: UpdateOrderSettingsRequest,
    ): Promise<void> {
      await authenticatedFetch('/orders/settings', {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(update),
      });
    },

    async getFetchTcgAccount(): Promise<GetFetchTcgAccountResponse | null> {
      const response = await authenticatedFetch(
        '/fetchtcg/account',
        undefined,
        true,
      );
      if (response.status === 404) {
        return null;
      }
      return response.json();
    },

    async updateFetchTcgCredentials(
      request: UpdateFetchTcgCredentialsRequest,
    ): Promise<UpdateFetchTcgCredentialsResponse> {
      const response = await authenticatedFetch('/fetchtcg/credentials', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(request),
      });
      return response.json();
    },

    async getPricing(): Promise<PricingResponse> {
      const response = await authenticatedFetch('/pricing');
      return response.json();
    },

    async updatePricing(
      update: UpdatePricingRequest,
    ): Promise<PricingResponse> {
      const response = await authenticatedFetch('/pricing', {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(update),
      });
      return response.json();
    },

    async createImport(
      operationId: string,
      game: GameId,
      filename: string | null,
      csv: string,
    ): Promise<CreateImportResponse> {
      const query = new URLSearchParams({ operation_id: operationId, game });
      if (filename !== null) {
        query.set('filename', filename);
      }
      const response = await authenticatedFetch(`/imports?${query}`, {
        method: 'POST',
        headers: { 'Content-Type': 'text/csv' },
        body: csv,
      });
      return response.json();
    },

    async findImports(
      params?: FindImportsParams,
    ): Promise<FindImportsResponse> {
      const query = new URLSearchParams();
      if (params?.continuation) {
        query.set('continuation', params.continuation);
      }
      const queryString = query.toString();
      const response = await authenticatedFetch(
        queryString ? `/imports?${queryString}` : '/imports',
      );
      return response.json();
    },

    async getImport(importId: string): Promise<ImportDetail> {
      const response = await authenticatedFetch(
        `/imports/${encodeURIComponent(importId)}`,
      );
      return response.json();
    },

    async createSift(
      operationId: string,
      game: GameId,
      filename: string | null,
      csv: string,
      priceThreshold: string,
    ): Promise<CreateSiftResponse> {
      const query = new URLSearchParams({
        operation_id: operationId,
        game,
        price_threshold: priceThreshold,
      });
      if (filename !== null) {
        query.set('filename', filename);
      }
      const response = await authenticatedFetch(`/sifts?${query}`, {
        method: 'POST',
        headers: { 'Content-Type': 'text/csv' },
        body: csv,
      });
      return response.json();
    },

    async findSifts(params?: FindSiftsParams): Promise<FindSiftsResponse> {
      const query = new URLSearchParams();
      if (params?.limit !== undefined) {
        query.set('limit', String(params.limit));
      }
      if (params?.continuation) {
        query.set('continuation', params.continuation);
      }
      const queryString = query.toString();
      const response = await authenticatedFetch(
        queryString ? `/sifts?${queryString}` : '/sifts',
      );
      return response.json();
    },

    async getSift(siftId: string): Promise<SiftDetail> {
      const response = await authenticatedFetch(
        `/sifts/${encodeURIComponent(siftId)}`,
      );
      return response.json();
    },

    async findPhotos(request: FindPhotosRequest): Promise<FindPhotosResponse> {
      const query = new URLSearchParams();
      for (const photoId of request.photo_ids) {
        query.append('photo_ids', photoId);
      }
      const response = await authenticatedFetch(`/photos?${query}`);
      return response.json();
    },

    async updateImportRow(
      importId: string,
      position: number,
      condition: Condition,
    ): Promise<void> {
      await authenticatedFetch(
        `/imports/${encodeURIComponent(importId)}/rows/${position}`,
        {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ condition }),
        },
      );
    },

    async deleteImportRow(importId: string, position: number): Promise<void> {
      await authenticatedFetch(
        `/imports/${encodeURIComponent(importId)}/rows/${position}`,
        { method: 'DELETE' },
      );
    },

    async addRowPhoto(
      importId: string,
      position: number,
      jpeg: Blob,
    ): Promise<void> {
      await authenticatedFetch(
        `/imports/${encodeURIComponent(importId)}/rows/${position}/photos`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'image/jpeg' },
          body: jpeg,
        },
      );
    },

    async deleteRowPhoto(
      importId: string,
      position: number,
      photoId: string,
    ): Promise<void> {
      await authenticatedFetch(
        `/imports/${encodeURIComponent(importId)}/rows/${position}/photos/${encodeURIComponent(photoId)}`,
        { method: 'DELETE' },
      );
    },

    async deleteImport(importId: string): Promise<void> {
      await authenticatedFetch(`/imports/${encodeURIComponent(importId)}`, {
        method: 'DELETE',
      });
    },

    async confirmImport(importId: string): Promise<void> {
      await authenticatedFetch(
        `/imports/${encodeURIComponent(importId)}/confirm`,
        { method: 'POST' },
      );
    },

    async createScan(request: CreateScanRequest): Promise<CreateScanResponse> {
      const response = await authenticatedFetch('/scans', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(request),
      });
      return response.json();
    },

    async findScans(params?: FindScansParams): Promise<FindScansResponse> {
      const query = new URLSearchParams();
      if (params?.continuation) {
        query.set('continuation', params.continuation);
      }
      const queryString = query.toString();
      const response = await authenticatedFetch(
        queryString ? `/scans?${queryString}` : '/scans',
      );
      return response.json();
    },

    async getScan(scanId: string): Promise<ScanDetail> {
      const response = await authenticatedFetch(
        `/scans/${encodeURIComponent(scanId)}`,
      );
      return response.json();
    },

    async getCard(request: GetCardRequest): Promise<GetCardResponse> {
      const query = new URLSearchParams({ game: request.game });
      const response = await authenticatedFetch(
        `/catalog/cards/${encodeURIComponent(request.external_id)}?${query}`,
      );
      return response.json();
    },

    async findCardImages(
      request: FindCardImagesRequest,
    ): Promise<FindCardImagesResponse> {
      const query = new URLSearchParams({ game: request.game });
      for (const externalId of request.external_ids) {
        query.append('external_ids', externalId);
      }
      const response = await authenticatedFetch(`/catalog/cardimages?${query}`);
      return response.json();
    },

    async findCardAlternatives(
      params: FindCardAlternativesRequest,
    ): Promise<FindCardAlternativesResponse> {
      const query = new URLSearchParams({
        game: params.game,
        finish: params.finish,
      });
      if (params.limit !== undefined) {
        query.set('limit', String(params.limit));
      }
      if (params.continuation) {
        query.set('continuation', params.continuation);
      }
      const response = await authenticatedFetch(
        `/catalog/cards/${encodeURIComponent(params.external_id)}/alternatives?${query}`,
      );
      return response.json();
    },

    async searchCards(
      request: SearchCardsRequest,
    ): Promise<SearchCardsResponse> {
      const query = new URLSearchParams({
        game: request.game,
        query: request.query,
        finish: request.finish,
      });
      if (request.limit !== undefined) {
        query.set('limit', String(request.limit));
      }
      if (request.continuation) {
        query.set('continuation', request.continuation);
      }
      const response = await authenticatedFetch(`/catalog/cards?${query}`);
      return response.json();
    },

    async identifyScan(scanId: string): Promise<void> {
      await authenticatedFetch(
        `/scans/${encodeURIComponent(scanId)}/identify`,
        { method: 'POST' },
      );
    },

    async deleteScanRow(scanId: string, scanPosition: number): Promise<void> {
      await authenticatedFetch(
        `/scans/${encodeURIComponent(scanId)}/rows/${scanPosition}`,
        { method: 'DELETE' },
      );
    },

    async confirmScan(
      scanId: string,
      request: ConfirmScanRequest,
    ): Promise<void> {
      await authenticatedFetch(`/scans/${encodeURIComponent(scanId)}/confirm`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(request),
      });
    },

    async deleteScan(scanId: string): Promise<void> {
      await authenticatedFetch(`/scans/${encodeURIComponent(scanId)}`, {
        method: 'DELETE',
      });
    },

    async findSkus(params: FindSkusParams): Promise<FindSkusResponse> {
      const query = new URLSearchParams({ game: params.game });
      if (params?.search) {
        query.set('search', params.search);
      }
      if (params.limit != null) {
        query.set('limit', String(params.limit));
      }
      if (params?.continuation) {
        query.set('continuation', params.continuation);
      }
      const queryString = query.toString();
      const response = await authenticatedFetch(
        queryString ? `/skus?${queryString}` : '/skus',
      );
      return response.json();
    },

    async getSku(skuId: string): Promise<GetSkuResponse> {
      const response = await authenticatedFetch(
        `/skus/${encodeURIComponent(skuId)}`,
      );
      return response.json();
    },

    async findUnits(request: FindUnitsRequest): Promise<FindUnitsResponse> {
      const query = new URLSearchParams();
      if (request.limit != null) {
        query.set('limit', String(request.limit));
      }
      if (request.continuation != null) {
        query.set('continuation', request.continuation);
      }
      const queryString = query.toString();
      const response = await authenticatedFetch(
        `/skus/${encodeURIComponent(request.sku_id)}/units${queryString ? `?${queryString}` : ''}`,
      );
      return response.json();
    },

    async deleteUnit(
      skuId: string,
      sequenceNumber: number,
      reason?: string,
    ): Promise<void> {
      const query = reason ? `?${new URLSearchParams({ reason })}` : '';
      await authenticatedFetch(
        `/skus/${encodeURIComponent(skuId)}/units/${sequenceNumber}${query}`,
        { method: 'DELETE' },
      );
    },

    async updateUnit(
      skuId: string,
      sequenceNumber: number,
      condition: Condition,
    ): Promise<UpdateUnitResponse> {
      const response = await authenticatedFetch(
        `/skus/${encodeURIComponent(skuId)}/units/${sequenceNumber}`,
        {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ condition }),
        },
      );
      return response.json();
    },

    async findOrders(params?: FindOrdersParams): Promise<FindOrdersResponse> {
      const query = new URLSearchParams();
      if (params?.continuation) {
        query.set('continuation', params.continuation);
      }
      const queryString = query.toString();
      const response = await authenticatedFetch(
        queryString ? `/orders?${queryString}` : '/orders',
      );
      return response.json();
    },

    async getOrder(orderId: string): Promise<OrderDetail> {
      const response = await authenticatedFetch(
        `/orders/${encodeURIComponent(orderId)}`,
      );
      return response.json();
    },

    async confirmOrder(orderId: string): Promise<void> {
      await authenticatedFetch(
        `/orders/${encodeURIComponent(orderId)}/confirm`,
        { method: 'POST' },
      );
    },

    async createPublish(): Promise<void> {
      await authenticatedFetch('/publish', { method: 'POST' });
    },

    async getPublish(): Promise<PublishResponse> {
      const response = await authenticatedFetch('/publish');
      return response.json();
    },

    async createRepricing(): Promise<void> {
      await authenticatedFetch('/pricing/reprice', { method: 'POST' });
    },

    async getRepricing(): Promise<RepricingResponse | null> {
      const response = await authenticatedFetch(
        '/pricing/reprice',
        undefined,
        true,
      );
      if (response.status === 404) {
        return null;
      }
      return response.json();
    },

    async getReport(): Promise<ReportResponse> {
      const response = await authenticatedFetch('/reports');
      return response.json();
    },

    async createReport(): Promise<void> {
      await authenticatedFetch('/reports', { method: 'POST' });
    },
  };
}
