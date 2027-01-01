# Immersion tracker API

The immersion tracker API provides an authenticated backend for recording watched language-immersion content and returning consolidated progress analytics across shows, movies, YouTube, and Spotify.

## Overview

- **Service type**: backend API (`immersion_tracker_api`)
- **Interface**: REST over HTTPS (API Gateway -> Lambda proxy integration)
- **Runtime**: AWS Lambda (Java 21)
- **Primary storage**: DynamoDB single-table design (`immersion_tracker`)
- **Primary client**: local sync script (`immersion_tracker_api/script/sync_episodes.py`)
- **External metadata providers**: TVDB, TMDB, YouTube Data API v3, Spotify Web API

## User stories

- As a language learner, I want to sync watched episodes, videos, podcasts, and movies, so that my immersion history is centralized.
- As a sync-script user, I want idempotent ingestion behavior, so that reruns do not create duplicate records.
- As a learner reviewing progress, I want consolidated totals and trends, so that I can track consistency over time.

## Features and scope boundaries

### In scope

- Authenticate every API route with HTTP Basic credentials validated by the shared `auth_api` authorizer.
- Sync watched local episodes, movies, YouTube videos, and Spotify episodes into per-user DynamoDB partitions.
- Enrich content metadata from TVDB (shows), TMDB (movies), YouTube (videos and channels), and Spotify (episodes and shows).
- Return aggregate progress metrics, daily activity, weekly trend, and grouped progress summaries from persisted data.
- Support idempotent sync semantics by skipping existing items keyed by deterministic `pk`/`sk` values.
- Maintain a script-oriented workflow that can prompt for TVDB show IDs and TMDB movie IDs, call API endpoints, and clean up local watched files.

### Out of scope

- Building or documenting a separate web UI contract in this service README.
- Background or scheduled ingestion pipelines; sync is client-initiated through explicit API calls.
- Additional product-scope commitments beyond the implemented endpoint and data contracts below.

## Architecture

```mermaid
flowchart TD
  syncClient[Sync script and API clients] -->|"HTTPS Basic auth"| apiGateway[API Gateway REST API]
  apiGateway -->|"CUSTOM authorizer"| authLambda["auth_api_auth Lambda (shared)"]
  apiGateway --> handler[ImmersionTrackerApiHandler Lambda]
  handler --> ddb[DynamoDB immersion_tracker]
  handler --> secrets[Secrets Manager immersion_tracker_api]
  handler --> tvdb[TVDB API]
  handler --> tmdb[TMDB API]
  handler --> youtube[YouTube Data API]
  handler --> spotify[Spotify Web API]
```

The shared HTTP handler calls `ImmersionTrackerService` through its client interface. The server package owns persistence, progress calculations, and provider adapters.

### Primary workflow

```mermaid
sequenceDiagram
  participant script as sync_script
  participant gateway as api_gateway
  participant sync as tracker_service
  participant ddb as dynamodb
  participant tvdb as tvdb_api

  script->>gateway: POST /sync (episodes)
  gateway->>sync: sync episodes
  sync->>ddb: create SHOW item if missing
  sync->>ddb: create EPISODE items when new
  script->>gateway: GET /shows
  script->>gateway: PUT /show (folder_name,tvdb_id)
  gateway->>sync: update show
  sync->>tvdb: fetch show metadata
  sync->>ddb: update SHOW tvdb fields
  script->>gateway: GET /progress
  gateway->>sync: get progress
  sync->>ddb: query all user items and aggregate
  sync-->>script: consolidated progress response
```

## Main technical decisions

- Use API Gateway + Lambda for a low-ops serverless API that matches other services in this repository.
- Use one DynamoDB table with key prefixes (`EPISODE#`, `SHOW#`, `MOVIE#`, `YOUTUBEVIDEO#`, `YOUTUBECHANNEL#`, `SPOTIFYEPISODE#`, `SPOTIFYSHOW#`) to keep read and write paths simple for per-user workloads.
- Use HTTP Basic authentication via the shared `auth_api` custom authorizer for straightforward script and CLI usage; the service keeps its own secret for third-party provider keys only.
- Enrich and persist provider metadata during sync operations so progress queries avoid extra outbound calls.
- Keep TVDB for show metadata and use TMDB for movie metadata so each media type can use the provider with the required catalogue coverage.
- Compute progress and trend metrics at read time from canonical items; this keeps writes simple but makes read cost proportional to user data volume.

## Domain glossary

- **Episode item**: one watched local show episode keyed by `EPISODE#<folder_name>#<file_name>`.
- **Show item**: metadata record keyed by `SHOW#<folder_name>`, enriched from TVDB.
- **Movie item**: watched movie keyed by `MOVIE#<file_name>`, enriched from TMDB.
- **YouTube video item**: one watched video keyed by `YOUTUBEVIDEO#<video_id>`.
- **YouTube channel item**: channel metadata keyed by `YOUTUBECHANNEL#<channel_id>`.
- **Spotify episode item**: one watched podcast episode keyed by `SPOTIFYEPISODE#<episode_id>`.
- **Spotify show item**: show metadata keyed by `SPOTIFYSHOW#<show_id>`.

## Integration contracts

### External systems

- **TVDB API (default origin `https://api4.thetvdb.com`)**: `HttpTvdbClient` logs in with secret key `tvdb_api_key` (`POST /v4/login`) then calls `GET /v4/series/{id}` during `PUT /show`. Base origin is configurable with `IMMERSION_TRACKER_TVDB_BASE_URL`; when unset it uses the default production origin. Required response data for writes is `name`, `image`, and `averageRuntime`. Non-200 or non-`success` responses fail the request.
- **TMDB API (default origin `https://api.themoviedb.org`)**: `HttpTmdbClient` authenticates with secret key `tmdb_api_read_access_token` as a Bearer token and calls `GET /3/movie/{id}` during `POST /syncmovies`. Base origin is configurable with `IMMERSION_TRACKER_TMDB_BASE_URL`; when unset it uses the default production origin. Required response data is matching `id`, non-blank `original_title`, and a positive runtime in minutes. `original_title` is persisted as `tmdb_name` so progress displays the title in the movie's original language and script. When `poster_path` is present, artwork uses `https://image.tmdb.org/t/p/w500<poster_path>`; missing artwork is persisted as null. Non-200 or invalid responses fail the request.
- **YouTube Data API v3 (default origin `https://www.googleapis.com`)**: `HttpYoutubeClient` uses `youtube_api_key` as query parameter and calls `GET /youtube/v3/videos` and `GET /youtube/v3/channels` for each new video ID in `POST /syncyoutube`. Base origin is configurable with `IMMERSION_TRACKER_YOUTUBE_BASE_URL`; when unset it uses the default production origin. Required video data is `id`, `snippet.title`, `snippet.channelId`, and `contentDetails.duration`; channel metadata includes title and thumbnail URL preference (high, then medium, then default). Non-200 or invalid payload shape fails the request.
- **Spotify Web API (default origins `https://accounts.spotify.com` and `https://api.spotify.com`)**: `HttpSpotifyClient` exchanges `spotify_client_id` and `spotify_client_secret` for an access token using client credentials (`POST /api/token` on accounts origin), then calls `GET /v1/episodes/{episode_id}` on API origin for each target episode ID in `POST /syncspotify`. When `backfill` is true, additionally calls `GET /v1/shows/{show_id}/episodes?limit=50` (following `next` for pagination) to enumerate every episode in the target's show. Origins are configurable with `IMMERSION_TRACKER_SPOTIFY_ACCOUNTS_BASE_URL` and `IMMERSION_TRACKER_SPOTIFY_API_BASE_URL`; when unset they use production defaults. Required episode data includes `id`, `name`, `duration_ms`, `release_date`, `release_date_precision`, `show.id`, and `show.name`; first show image URL is used when present. `release_date_precision` accepts any of `"day"`, `"month"`, `"year"`; less precise values are parsed to a lower-bound `LocalDate` (year → Jan 1, month → 1st of month, day → exact). Non-200 or invalid payload shape fails the request.

## API contracts

### Conventions

- Base URL: `https://api.immersion-tracker.jordansimsmith.com`
- Auth: `Authorization: Basic <base64 user:password>`
- JSON field naming: snake_case for request and response fields
- Versioning: no version segment in route paths
- CORS: allows origin `https://immersion-tracker.jordansimsmith.com`, methods `GET,POST,PUT,OPTIONS`, headers `Authorization,Content-Type`
- Success shape: routes return `200` with JSON body
- Unauthorized shape: API Gateway returns `401` with `WWW-Authenticate: Basic` and payload:

```json
{
  "message": "<gateway auth error message>"
}
```

- Error behavior: malformed JSON and invalid request binding return `400`; unexpected validation and integration failures surface as upstream API Gateway/Lambda errors.

### Endpoint summary

| Method | Path           | Purpose                                                           |
| ------ | -------------- | ----------------------------------------------------------------- |
| `GET`  | `/progress`    | return consolidated progress and analytics across all media types |
| `GET`  | `/shows`       | list tracked show folders and current TVDB metadata               |
| `POST` | `/sync`        | sync watched local show episodes and create missing show records  |
| `PUT`  | `/show`        | enrich an existing show with TVDB metadata                        |
| `POST` | `/syncyoutube` | sync watched YouTube video IDs and channel metadata               |
| `POST` | `/syncspotify` | sync watched Spotify episode IDs and show metadata                |
| `POST` | `/syncmovies`  | sync watched local movies using provided TMDB IDs                 |

### Endpoint request and response contracts

- `GET /progress`
  - Request body: none
  - Response `200`: progress payload with totals, today counters, `days_since_first_episode`, nullable `weekly_trend_percentage`, `daily_activity`, `all_time_progress`, and grouped `shows`, `youtube_channels`, `spotify_shows`, `movies`
  - Identifier note: `shows[].show_id` is the TVDB ID when known; `movies[].movie_id` is the local file identifier (`file_name`)
- `GET /shows`
  - Request body: none
  - Response `200`: `{ "shows": [{ "folder_name": string, "tvdb_id": number|null, "tvdb_name": string|null, "tvdb_image": string|null }] }`
- `POST /sync`
  - Request body: `{ "episodes": [{ "folder_name": string, "file_name": string }] }`
  - Response `200`: `{ "episodes_added": number }`
- `PUT /show`
  - Request body: `{ "folder_name": string, "tvdb_id": number }`
  - Response `200`: `{}`
  - Behavior note: show must already exist for that user partition
- `POST /syncyoutube`
  - Request body: `{ "video_ids": [string] }`
  - Response `200`: `{ "videos_added": number }`
- `POST /syncspotify`
  - Request body: `{ "episode_ids": [string], "backfill": boolean (optional, default false) }`
  - Response `200`: `{ "episodes_added": number }`
  - Behavior note: when `backfill` is true, each `episode_id` is treated as the most recent watched marker for its show; the handler additionally inserts every other episode in that show whose `release_date` is on or before the target's `release_date`, reusing the target's show metadata for those siblings.
- `POST /syncmovies`
  - Request body: `{ "movies": [{ "file_name": string, "tmdb_id": number }] }`
  - Response `200`: `{ "movies_added": number }`

### Example request and response

`POST /sync`

Request:

```json
{
  "episodes": [
    {
      "folder_name": "show_name",
      "file_name": "episode_name"
    }
  ]
}
```

Response `200`:

```json
{
  "episodes_added": 1
}
```

`GET /progress` response shape (selected fields):

```json
{
  "total_episodes_watched": 10,
  "total_movies_watched": 2,
  "total_hours_watched": 14,
  "episodes_watched_today": 1,
  "movies_watched_today": 0,
  "youtube_videos_watched": 3,
  "youtube_videos_watched_today": 0,
  "spotify_episodes_watched": 5,
  "spotify_episodes_watched_today": 1,
  "days_since_first_episode": 120,
  "weekly_trend_percentage": 12.5,
  "daily_activity": [
    {
      "days_ago": 0,
      "minutes_watched": 60
    }
  ],
  "all_time_progress": [
    {
      "label": "Jan 2026",
      "cumulative_hours": 14
    }
  ],
  "shows": [
    {
      "show_id": "12345",
      "name": "Example Show",
      "artwork_url": "https://example.com/poster.jpg",
      "episodes_watched": 10
    }
  ],
  "youtube_channels": [],
  "spotify_shows": [],
  "movies": []
}
```

## Data and storage contracts

### DynamoDB model

- **Table name**: `immersion_tracker`
- **Primary key**:
  - `pk`: `USER#<user>`
  - `sk`: item-type prefix with deterministic identifiers
- **Secondary indexes**: none defined
- **Type converters**:
  - `timestamp` uses `EpochSecondConverter` (epoch seconds)
  - duration fields use `DurationSecondsConverter` (seconds)

Item types and required attributes:

- **Episode (`EPISODE#<folder_name>#<file_name>`)**: `pk`, `sk`, `user`, `folder_name`, `file_name`, `timestamp`
- **Show (`SHOW#<folder_name>`)**: `pk`, `sk`, `user`, `folder_name`; optional `tvdb_id`, `tvdb_name`, `tvdb_image`, `tvdb_average_runtime`; includes optimistic-lock `version`
- **Movie (`MOVIE#<file_name>`)**: `pk`, `sk`, `user`, `file_name`, `tmdb_id`, `tmdb_name` (TMDB `original_title`), optional `tmdb_image`, `movie_duration`, `timestamp`
- **YouTube video (`YOUTUBEVIDEO#<video_id>`)**: `pk`, `sk`, `user`, `youtube_video_id`, `youtube_video_title`, `youtube_channel_id`, `youtube_video_duration`, `timestamp`
- **YouTube channel (`YOUTUBECHANNEL#<channel_id>`)**: `pk`, `sk`, `user`, `youtube_channel_id`, `youtube_channel_title`, optional `youtube_channel_artwork_url`
- **Spotify episode (`SPOTIFYEPISODE#<episode_id>`)**: `pk`, `sk`, `user`, `spotify_episode_id`, `spotify_episode_title`, `spotify_show_id`, `spotify_episode_duration`, `timestamp`
- **Spotify show (`SPOTIFYSHOW#<show_id>`)**: `pk`, `sk`, `user`, `spotify_show_id`, `spotify_show_name`, optional `spotify_show_artwork_url`

### Data ownership expectations

- User watch events and identifiers are authored by client sync payloads and persisted as canonical records in DynamoDB.
- Provider metadata fields are owned by TVDB, TMDB, YouTube, and Spotify and copied into service records at sync/update time.
- Progress totals and trends are derived values computed from persisted records and are not separately authored.

Representative records:

Episode item:

```json
{
  "pk": "USER#alice",
  "sk": "EPISODE#show_name#episode_name",
  "user": "alice",
  "folder_name": "show_name",
  "file_name": "episode_name",
  "timestamp": 1730000000
}
```

Show item:

```json
{
  "pk": "USER#alice",
  "sk": "SHOW#show_name",
  "user": "alice",
  "folder_name": "show_name",
  "tvdb_id": 12345,
  "tvdb_name": "Example Show",
  "tvdb_image": "https://example.com/poster.jpg",
  "tvdb_average_runtime": 2700,
  "version": 2
}
```

Movie item:

```json
{
  "pk": "USER#alice",
  "sk": "MOVIE#movie_name",
  "user": "alice",
  "file_name": "movie_name",
  "tmdb_id": 372058,
  "tmdb_name": "君の名は。",
  "tmdb_image": "https://image.tmdb.org/t/p/w500/q719jXXEzOoYaps6babgKnONONX.jpg",
  "movie_duration": 7200,
  "timestamp": 1730000000
}
```

## Behavioral invariants and time semantics

- User identity for reads and writes comes from API Gateway's verified `requestContext.authorizer.principalId`.
- A sync request only inserts new items; existing `pk`/`sk` records are skipped and not overwritten.
- Movie progress reads name and image exclusively from TMDB fields, so legacy movie records must be migrated before deploying this version.
- `POST /sync` creates a `SHOW` item when missing before creating `EPISODE` items.
- `POST /syncspotify` performs one DynamoDB query (`sk begins_with "SPOTIFY"`) per request to determine which episode and show items already exist for the user, then inserts only missing items.
- `POST /syncspotify` backfilled siblings are stamped with the request-time `clock.now()` (not the Spotify `release_date`), so a backfill burst counts toward the request day's totals.
- `POST /syncspotify` release-date filtering is inclusive (`<=`) and uses the lower-bound `LocalDate` parsed from `release_date_precision` (year/month values are treated as Jan 1 / 1st of month).
- `PUT /show` requires an existing show record; otherwise the request fails.
- Progress calculations use `Pacific/Auckland` for day boundaries (`today`, daily activity windows, weekly trend periods).
- Episode duration in progress analytics uses show `tvdb_average_runtime` when present; otherwise fallback is 20 minutes.
- `weekly_trend_percentage` is `null` until at least 14 days of history exist.
- `youtube_channels` and `spotify_shows` are sorted by watch count descending, then by name when counts match.
- `shows` are sorted by episodes watched descending.
- `total_hours_watched` is truncated to whole hours via `Duration.toHours()`.

## Source of truth

| Entity                            | Authoritative source                                       | Notes                                                                                  |
| --------------------------------- | ---------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| User identity                     | Basic auth username                                        | Validated by the authorizer and passed through `requestContext.authorizer.principalId` |
| Watched local episodes and movies | Client sync payloads accepted by `/sync` and `/syncmovies` | Persisted as canonical item records per user                                           |
| YouTube watch records             | Client-provided video IDs plus YouTube API metadata        | Video and channel metadata persisted at sync time                                      |
| Spotify watch records             | Client-provided episode IDs plus Spotify API metadata      | Episode and show metadata persisted at sync time                                       |
| TV show metadata                  | TVDB API lookups                                           | Persisted into `SHOW` records                                                          |
| Movie metadata                    | TMDB API lookups                                           | Persisted into `MOVIE` records                                                         |
| Progress metrics                  | Derived at read time from DynamoDB user partition          | No separate aggregate cache table                                                      |
| Credential set                    | Secrets Manager secret `auth_api`                          | Owned by the shared `auth_api` authorizer service                                      |
| Provider credentials              | Secrets Manager secret `immersion_tracker_api`             | Read by TVDB, TMDB, YouTube, and Spotify clients                                       |

## Security and privacy

- All non-OPTIONS API methods use custom API Gateway authorization (`CUSTOM`) routed to the shared `auth_api` authorizer Lambda.
- Unauthorized requests return `401` and `WWW-Authenticate: Basic`.
- Per-user partitioning (`pk = USER#<user>`) scopes records by authenticated identity.
- Basic auth credentials live in the shared `auth_api` secret; provider credentials are loaded from this service's own Secrets Manager secret, not hardcoded in source.
- Transport is HTTPS through the custom API domain `api.immersion-tracker.jordansimsmith.com`.
- CORS is restricted to `https://immersion-tracker.jordansimsmith.com`.
- API Gateway writes structured access logs and INFO-level execution logs to CloudWatch log groups retained for 30 days; request and response data tracing is disabled.

## Configuration and secrets reference

### Environment variables

Provider base URL overrides (optional, production defaults are preserved when unset or blank):

| Name                                          | Scope             | Required | Purpose                                    | Default behavior                           |
| --------------------------------------------- | ----------------- | -------- | ------------------------------------------ | ------------------------------------------ |
| `IMMERSION_TRACKER_TVDB_BASE_URL`             | shared API Lambda | no       | TVDB origin for `HttpTvdbClient`           | defaults to `https://api4.thetvdb.com`     |
| `IMMERSION_TRACKER_TMDB_BASE_URL`             | shared API Lambda | no       | TMDB origin for `HttpTmdbClient`           | defaults to `https://api.themoviedb.org`   |
| `IMMERSION_TRACKER_YOUTUBE_BASE_URL`          | shared API Lambda | no       | YouTube origin for `HttpYoutubeClient`     | defaults to `https://www.googleapis.com`   |
| `IMMERSION_TRACKER_SPOTIFY_API_BASE_URL`      | shared API Lambda | no       | Spotify API origin for episode fetch calls | defaults to `https://api.spotify.com`      |
| `IMMERSION_TRACKER_SPOTIFY_ACCOUNTS_BASE_URL` | shared API Lambda | no       | Spotify accounts origin for token exchange | defaults to `https://accounts.spotify.com` |

Local script and test variables:

| Name                         | Scope       | Required | Purpose                                  | Default behavior              |
| ---------------------------- | ----------- | -------- | ---------------------------------------- | ----------------------------- |
| `IMMERSION_TRACKER_USER`     | sync script | yes      | HTTP Basic username for API calls        | script raises if missing      |
| `IMMERSION_TRACKER_PASSWORD` | sync script | yes      | HTTP Basic password for API calls        | script raises if missing      |
| `IMMERSION_TRACKER_API_URL`  | sync script | no       | API base URL override for local/E2E runs | defaults to production domain |

### Secret shape

Expected JSON for the `immersion_tracker_api` secret (third-party provider credentials only; Basic auth credentials live in the shared `auth_api` secret — see `auth_api/README.md`):

```json
{
  "tvdb_api_key": "string",
  "tmdb_api_read_access_token": "string",
  "youtube_api_key": "string",
  "spotify_client_id": "string",
  "spotify_client_secret": "string"
}
```

## Performance envelope

- The service is optimized for personal, interactive sync workloads rather than high-throughput multi-tenant traffic.
- Sync operations process each submitted item sequentially and perform external lookups inline, so request latency is sensitive to provider API latency and batch size.
- Progress reads query the full user partition and compute aggregates in memory, so response time grows with total tracked history for that user.
- No explicit numeric SLO or throughput target is currently defined in repository contracts.

## Testing and quality gates

- Unit tests cover provider HTTP clients and response/validation behavior.
- Integration tests cover service operations against DynamoDB test containers with fake provider clients.
- E2E tests execute the sync script against a LocalStack-backed API with internal TVDB/TMDB/YouTube/Spotify stub containers and verify user-facing flows.
- E2E tests are deterministic and do not require outbound internet or real provider credentials.
- Required service checks:
  - `bazel build //immersion_tracker_api/...`
  - `bazel test //immersion_tracker_api/...`

## Local development and smoke checks

- Run the full service test suite: `bazel test //immersion_tracker_api/...`
- Run E2E script coverage only: `bazel test //immersion_tracker_api:e2e-tests`
- E2E uses internal mock provider hosts by default; no external API keys are required unless you intentionally override the test secret values.
- Run script directly from workspace root:
  - `bazel run //immersion_tracker_api:sync-episodes-script.py`
  - Set `IMMERSION_TRACKER_USER` and `IMMERSION_TRACKER_PASSWORD`
  - Optionally set `IMMERSION_TRACKER_API_URL` to a local test stack URL
  - `watched.txt` is read from the current working directory where the script runs
  - On Windows the script forces its working directory to the directory containing `sync_episodes.py` so double-clicking the file resolves `shows/`, `movies/`, and `watched.txt` next to the script
- Fast smoke check pattern:
  - sync at least one item (`/sync`, `/syncmovies`, `/syncyoutube`, or `/syncspotify`)
  - request `/progress`
  - verify corresponding counts and grouped sections changed in response

### Movie migrations

All movie migrations require `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, and `TMDB_API_READ_ACCESS_TOKEN`.

#### Migrate metadata from TVDB

`migrations/005-migrate-movies-to-tmdb.py` converts existing TVDB-backed movie records in place. The script scans all `MOVIE#` items, shows each stored title, asks for the equivalent TMDB ID, fetches the TMDB details for confirmation, and accepts a blank response to leave an item unchanged. Already migrated items are skipped, so interrupted runs can be resumed.

- Add `tmdb_api_read_access_token` to the `immersion_tracker_api` AWS secret, then deploy the API before using the updated sync script or migration.
- Preview without writes: `python3 immersion_tracker_api/migrations/005-migrate-movies-to-tmdb.py`.
- Execute confirmed updates: `python3 immersion_tracker_api/migrations/005-migrate-movies-to-tmdb.py --execute`.
- Each successful update preserves the item's keys, user, filename, timestamp, and version; replaces movie metadata and runtime with TMDB values; and removes the legacy movie `tvdb_id`, `tvdb_name`, and `tvdb_image` attributes.

#### Add movies without local files

`migrations/006-add-movies.py` adds manually watched movies directly from TMDB IDs. It accepts multiple `--tmdb-id` arguments, requires the target `--user`, and defaults `--watched-on` to the current date in `Pacific/Auckland`. Supplying `--watched-on YYYY-MM-DD` backdates all movies in that invocation to local noon on the selected date.

- Preview without writes: `python3 immersion_tracker_api/migrations/006-add-movies.py --user <user> --tmdb-id 1463232 --tmdb-id 1356890`.
- Execute: add `--execute` to the preview command.
- Manual items use the deterministic filename `manual_tmdb_<tmdb_id>` and are skipped when that user already has any movie with the same `tmdb_id`.

#### Backfill original movie titles

`migrations/007-backfill-original-movie-titles.py` is a one-time backfill for movie records created before `tmdb_name` changed from localized `title` to `original_title`.

- Preview without writes: `python3 immersion_tracker_api/migrations/007-backfill-original-movie-titles.py`.
- Execute: `python3 immersion_tracker_api/migrations/007-backfill-original-movie-titles.py --execute`.
- The script skips records already using the original title and records without a TMDB ID.

## End-to-end scenarios

### Scenario 1: sync local episodes and enrich shows

1. User places watched episode files under `shows/<folder>/watched`.
2. Script sends `POST /sync` with `{episodes:[{folder_name,file_name}]}`.
3. API inserts missing `SHOW` items and inserts only new `EPISODE` items.
4. Script requests `GET /shows`, prompts for missing TVDB IDs, and calls `PUT /show`.
5. User requests `GET /progress` and sees updated show counts, daily activity, and total hours.
6. Script deletes synced local watched files and removes completed show folders when no video files remain.

### Scenario 2: sync watched links from watched.txt

1. User adds YouTube and Spotify links to `watched.txt` (typically the latest episode of each Spotify podcast they listened sequentially).
2. Script extracts video and episode IDs, then calls `POST /syncyoutube` and `POST /syncspotify` with `backfill: true` for Spotify.
3. API fetches metadata from YouTube and Spotify; for each Spotify episode it lists the show's full episode catalogue and inserts every episode released on or before the supplied marker, reusing the target's show metadata for siblings.
4. User requests `GET /progress` and sees updated `youtube_channels` and `spotify_shows` including the backfilled sibling episodes.
5. Script clears `watched.txt` after successful sync.

### Scenario 3: sync local movies

1. User places watched movie files under `movies/watched`.
2. Script prompts for each movie's TMDB ID and sends `POST /syncmovies`.
3. API fetches TMDB details and inserts only new `MOVIE#<file_name>` items with TMDB metadata.
4. User requests `GET /progress` and sees updated movie counts, artwork, daily activity, and total hours.
5. Script deletes successfully synced local movie files.
