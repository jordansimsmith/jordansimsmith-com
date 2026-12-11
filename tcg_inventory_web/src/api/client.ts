import { createFakeClient } from './fake-client';
import { createHttpClient } from './http-client';

export type GameId = string;
export type GameLanguage = 'en' | 'ja' | 'zh-Hans';
export type Finish = string;

export interface GameFinish {
  id: Finish;
  display_name: string;
}

export interface ScanReviewImageRegion {
  id: string;
  display_name: string;
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface Game {
  id: GameId;
  display_name: string;
  language: GameLanguage;
  scanning_enabled: boolean;
  csv_import_enabled: boolean;
  sifting_enabled: boolean;
  default_finish_id: Finish;
  finishes: GameFinish[];
  scan_review_image_regions: ScanReviewImageRegion[];
}

export interface GamesResponse {
  games: Game[];
}

export interface OrderSettingsResponse {
  track_orders_after: number | null;
}

export interface GetFetchTcgAccountResponse {
  seller_username: string;
  credentials_updated_at: number;
}

export interface UpdateFetchTcgCredentialsRequest {
  refresh_token: string;
}

export interface UpdateFetchTcgCredentialsResponse {
  seller_username: string;
  credentials_updated_at: number;
}

export interface UpdateOrderSettingsRequest {
  track_orders_after?: number | null;
}

export interface PricingResponse {
  price_floor: string;
}

export interface UpdatePricingRequest {
  price_floor: string;
}

export type Condition = 'NM' | 'LP' | 'MP' | 'HP' | 'DMG';

export const CONDITIONS: Condition[] = ['NM', 'LP', 'MP', 'HP', 'DMG'];

export type UnitStatus = 'in_stock' | 'reserved' | 'sold' | 'removed';

export interface Sku {
  sku_id: string;
  game: GameId;
  external_id: string;
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  finish: Finish;
  condition: Condition;
  price: number | null;
}

export interface FindSkusResponse {
  skus: Sku[];
  next_continuation: string | null;
}

export interface FindSkusParams {
  game: GameId;
  search?: string;
  limit?: number;
  continuation?: string;
}

export interface SkuUnit {
  sequence_number: number;
  location: string;
  status: UnitStatus;
  photos: string[];
  created_at: number;
  updated_at: number | null;
}

export interface GetSkuResponse {
  sku: Sku;
}

export interface FindUnitsRequest {
  sku_id: string;
  limit?: number;
  continuation?: string;
}

export interface FindUnitsResponse {
  units: SkuUnit[];
  next_continuation: string | null;
}

export interface UpdateUnitResponse {
  sku_id: string;
}

export type ImportStatus = 'appraising' | 'review' | 'confirming' | 'confirmed';

export type RowDecision = 'keep' | 'discard' | 'review';

export interface ImportSummary {
  import_id: string;
  game: GameId;
  filename: string | null;
  status: ImportStatus;
  row_count: number;
  created_at: number;
}

export interface CreateImportResponse {
  import_id: string;
}

export interface FindImportsResponse {
  imports: ImportSummary[];
  next_continuation: string | null;
}

export interface FindImportsParams {
  continuation?: string;
}

export interface SiftSummary {
  sift_id: string;
  game: GameId;
  filename: string | null;
  row_count: number;
  price_threshold: string;
  price_currency: string;
  created_at: number;
}

export interface CreateSiftResponse {
  sift_id: string;
}

export interface FindSiftsParams {
  limit?: number;
  continuation?: string;
}

export interface FindSiftsResponse {
  sifts: SiftSummary[];
  next_continuation: string | null;
}

export interface SiftRow {
  position: number;
  name: string;
  set_code: string;
  set_name: string;
  collector_number: string;
  finish: Finish;
  external_id: string;
  purchase_price: string | null;
  image_urls: ImageUrls;
}

export interface SiftDetail extends SiftSummary {
  rows: SiftRow[];
}

export interface Photo {
  photo_id: string;
  url: string;
}

export interface FindPhotosRequest {
  photo_ids: string[];
}

export interface FindPhotosResponse {
  photos: Photo[];
}

export interface ImportRow {
  position: number;
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  finish: Finish;
  condition: Condition;
  external_id: string;
  decision: RowDecision | null;
  decision_reason: string | null;
  market_price: string | null;
  suggested_price: string | null;
  photos: string[];
  needs_photos: boolean;
}

export interface PlacementInstruction {
  block: string;
  from_location: string;
  to_location: string;
  from_name: string;
  to_name: string;
  unit_count: number;
}

export interface ImportDetail extends ImportSummary {
  total_suggested_price: string;
  unit_count: number | null;
  placement_instructions: PlacementInstruction[] | null;
  rows: ImportRow[];
}

export type ScanStatus =
  | 'uploading'
  | 'identifying'
  | 'reviewing'
  | 'confirming'
  | 'confirmed';

export type ScanRowStatus = 'suggested' | 'needs_review';

export interface ScanSuggestion {
  external_id: string;
  name: string;
  score: number;
}

export interface ScanFile {
  filename: string;
  size_bytes: number;
}

export interface ScanRowUpload extends ScanFile {
  scan_position: number;
  uploaded: boolean;
  upload_url: string | null;
  upload_headers: Record<string, string> | null;
}

export interface ScanConfirmationRow {
  scan_position: number;
  external_id: string;
}

export interface ScanRow extends ScanFile {
  scan_position: number;
  uploaded: boolean;
  status: ScanRowStatus | null;
  needs_review: boolean;
  suggestions: ScanSuggestion[];
  source_url: string | null;
}

export interface ScanSummary {
  scan_id: string;
  game: GameId;
  status: ScanStatus;
  condition: Condition;
  finish: Finish;
  row_count: number;
  import_id: string | null;
  created_at: number;
}

export interface ScanDetail extends ScanSummary {
  rows: ScanRow[];
}

export interface CatalogCard {
  game: GameId;
  external_id: string;
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  image_urls: ImageUrls;
  available_finishes: Finish[];
}

export interface GetCardRequest {
  game: GameId;
  external_id: string;
}

export interface GetCardResponse {
  card: CatalogCard;
  fetchtcg_cards: Record<string, FetchTcgCard[]>;
}

export interface FetchTcgCard {
  card_id: string;
  set_id: string;
}

export interface ImageUrls {
  small: string | null;
  normal: string | null;
}

export interface FindCardImagesRequest {
  game: GameId;
  external_ids: string[];
}

export interface FindCardImagesResponse {
  images: Array<{
    external_id: string;
    image_urls: ImageUrls;
  }>;
}

export interface FindCardAlternativesResponse {
  cards: CatalogCard[];
  next_continuation: string | null;
}

export interface SearchCardsRequest {
  game: GameId;
  query: string;
  finish: Finish;
  limit?: number;
  continuation?: string;
}

export interface SearchCardsResponse {
  cards: CatalogCard[];
  next_continuation: string | null;
}

export interface FindCardAlternativesRequest {
  game: GameId;
  external_id: string;
  finish: Finish;
  limit?: number;
  continuation?: string;
}

export interface CreateScanRequest {
  game: GameId;
  condition: Condition;
  finish: Finish;
  files: ScanFile[];
}

export interface CreateScanResponse {
  scan_id: string;
  rows: ScanRowUpload[];
}

export interface FindScansParams {
  continuation?: string;
}

export interface FindScansResponse {
  scans: ScanSummary[];
  next_continuation: string | null;
}

export interface ConfirmScanRequest {
  rows: ScanConfirmationRow[];
}

export type OrderState =
  | 'awaiting_payment'
  | 'reserving'
  | 'voiding'
  | 'to_pick'
  | 'fulfilling'
  | 'fulfilled'
  | 'voided';

export interface OrderSummary {
  order_id: string;
  state: OrderState;
  accepted_at: number;
  delivery_mode: string;
  total_price: string;
  items_total_price: string | null;
  listed_total_price: string | null;
  unit_count: number;
}

export interface FindOrdersResponse {
  orders: OrderSummary[];
  next_continuation: string | null;
}

export interface FindOrdersParams {
  continuation?: string;
}

export interface OrderNeighborCard {
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  finish: Finish;
  condition: Condition;
}

export interface OrderUnit {
  game: GameId;
  sequence_number: number;
  location: string | null;
  current_location: string | null;
  external_id: string;
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  finish: Finish;
  condition: Condition;
  price: string | null;
  previous_card: OrderNeighborCard | null;
  next_card: OrderNeighborCard | null;
}

export interface OrderLine {
  game: GameId;
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  finish: Finish;
  condition: Condition;
  quantity: number;
  price: string | null;
  listed_price: string | null;
}

export interface BuyerAddress {
  line1: string | null;
  line2: string | null;
  suburb: string | null;
  city: string | null;
  post_code: string | null;
  country: string | null;
}

export interface OrderDetail extends OrderSummary {
  buyer_name: string | null;
  buyer_address: BuyerAddress | null;
  postage_option: string | null;
  lines: OrderLine[];
  units: OrderUnit[];
}

export type PublishRunStatus = 'queued' | 'running' | 'succeeded';

export interface PublishResponse {
  status: PublishRunStatus | null;
  published_sku_count: number;
  started_at: number | null;
  finished_at: number | null;
  pending_sku_count: number;
}

export type RepricingStatus = 'queued' | 'running' | 'succeeded';

export interface RepricingResponse {
  status: RepricingStatus;
  processed_sku_count: number;
  started_at: number;
  finished_at: number | null;
}

export interface GenerationStatus {
  status: 'queued' | 'running' | 'succeeded' | 'failed';
  error: string | null;
  started_at: number;
  finished_at: number | null;
}

export interface ReportTotals {
  inventory_value: string;
  in_stock_units: number;
  sku_count: number;
  reserved_units: number;
  sold_units: number;
  revenue_to_date: string;
  unpriced_units: number;
}

export interface ReportTopSet {
  set_code: string | null;
  set_name: string;
  in_stock_units: number;
}

export interface ReportPriceBucket {
  label: string;
  in_stock_units: number;
}

export interface ReportAgingBand {
  label: string;
  in_stock_units: number;
}

export interface ReportRevenueByMonth {
  month: string;
  revenue: string;
  order_count: number;
}

export interface ReportIntakeVsSales {
  week_start: string;
  added_units: number;
  sold_units: number;
}

export interface ReportTopHit {
  sku_id: string;
  name: string;
  set_code: string | null;
  set_name?: string | null;
  collector_number: string;
  finish: string;
  condition: string;
  price: string;
  in_stock_units: number;
}

export interface ReportGame {
  game: GameId;
  unique_card_names: number;
  totals: ReportTotals;
  top_hits: ReportTopHit[];
  top_sets: ReportTopSet[];
  aging_bands: ReportAgingBand[];
  price_buckets: ReportPriceBucket[];
}

export interface Report {
  totals: ReportTotals;
  revenue_by_month: ReportRevenueByMonth[];
  intake_vs_sales_by_week: ReportIntakeVsSales[];
  games: ReportGame[];
}

export interface ReportResponse {
  generated_at: number;
  stale: boolean;
  generation: GenerationStatus | null;
  report: Report;
}

export interface ApiClient {
  getGames(): Promise<GamesResponse>;
  getOrderSettings(): Promise<OrderSettingsResponse>;
  updateOrderSettings(update: UpdateOrderSettingsRequest): Promise<void>;
  getFetchTcgAccount(): Promise<GetFetchTcgAccountResponse | null>;
  updateFetchTcgCredentials(
    request: UpdateFetchTcgCredentialsRequest,
  ): Promise<UpdateFetchTcgCredentialsResponse>;
  getPricing(): Promise<PricingResponse>;
  updatePricing(update: UpdatePricingRequest): Promise<PricingResponse>;
  createImport(
    operationId: string,
    game: GameId,
    filename: string | null,
    csv: string,
  ): Promise<CreateImportResponse>;
  findImports(params?: FindImportsParams): Promise<FindImportsResponse>;
  getImport(importId: string): Promise<ImportDetail>;
  createSift(
    operationId: string,
    game: GameId,
    filename: string | null,
    csv: string,
    priceThreshold: string,
  ): Promise<CreateSiftResponse>;
  findSifts(params?: FindSiftsParams): Promise<FindSiftsResponse>;
  getSift(siftId: string): Promise<SiftDetail>;
  updateImportRow(
    importId: string,
    position: number,
    condition: Condition,
  ): Promise<void>;
  deleteImportRow(importId: string, position: number): Promise<void>;
  findPhotos(request: FindPhotosRequest): Promise<FindPhotosResponse>;
  addRowPhoto(importId: string, position: number, jpeg: Blob): Promise<void>;
  deleteRowPhoto(
    importId: string,
    position: number,
    photoId: string,
  ): Promise<void>;
  deleteImport(importId: string): Promise<void>;
  confirmImport(importId: string): Promise<void>;
  createScan(request: CreateScanRequest): Promise<CreateScanResponse>;
  findScans(params?: FindScansParams): Promise<FindScansResponse>;
  getScan(scanId: string): Promise<ScanDetail>;
  getCard(request: GetCardRequest): Promise<GetCardResponse>;
  findCardImages(
    request: FindCardImagesRequest,
  ): Promise<FindCardImagesResponse>;
  findCardAlternatives(
    params: FindCardAlternativesRequest,
  ): Promise<FindCardAlternativesResponse>;
  searchCards(request: SearchCardsRequest): Promise<SearchCardsResponse>;
  identifyScan(scanId: string): Promise<void>;
  deleteScanRow(scanId: string, scanPosition: number): Promise<void>;
  confirmScan(scanId: string, request: ConfirmScanRequest): Promise<void>;
  deleteScan(scanId: string): Promise<void>;
  findSkus(params: FindSkusParams): Promise<FindSkusResponse>;
  getSku(skuId: string): Promise<GetSkuResponse>;
  findUnits(request: FindUnitsRequest): Promise<FindUnitsResponse>;
  deleteUnit(
    skuId: string,
    sequenceNumber: number,
    reason?: string,
  ): Promise<void>;
  updateUnit(
    skuId: string,
    sequenceNumber: number,
    condition: Condition,
  ): Promise<UpdateUnitResponse>;
  findOrders(params?: FindOrdersParams): Promise<FindOrdersResponse>;
  getOrder(orderId: string): Promise<OrderDetail>;
  confirmOrder(orderId: string): Promise<void>;
  createPublish(): Promise<void>;
  getPublish(): Promise<PublishResponse>;
  createRepricing(): Promise<void>;
  getRepricing(): Promise<RepricingResponse | null>;
  getReport(): Promise<ReportResponse>;
  createReport(): Promise<void>;
}

export const apiClient: ApiClient = import.meta.env.PROD
  ? createHttpClient()
  : createFakeClient();
