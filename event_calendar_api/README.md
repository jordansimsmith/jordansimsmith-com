# Event calendar API

The event calendar API ingests public event data from Go Media Stadium, stores normalized records in DynamoDB, and serves a subscription-ready iCal feed.

## Overview

- **Service type**: backend API (`event_calendar_api`)
- **Interface**: scheduled ingestion + REST over HTTPS (`GET /calendar`)
- **Runtime**: AWS Lambda (Java 21) behind API Gateway and EventBridge
- **Primary storage**: DynamoDB table `event_calendar`
- **Primary consumers**: public calendar clients (for example Apple Calendar and Google Calendar)

## User stories

- As a calendar subscriber, I want an iCal feed for Go Media Stadium events, so that I can follow them in my calendar app.
- As a maintainer, I want source events normalized and stale records removed each run, so that subscribers receive current event data.
- As a calendar client, I want unauthenticated access to `/calendar`, so that standard subscription clients can poll reliably.

## Features and scope boundaries

### In scope

- Poll Go Media Stadium pages every 15 minutes.
- Normalize source data into a single DynamoDB schema with deterministic `pk` and `sk` prefixes.
- Persist current events and delete stale events no longer returned by a source.
- Serve a single iCal subscription endpoint at `GET /calendar`.
- Include event summaries from the stadium website.

### Out of scope

- Per-user, authenticated, or private calendar feeds.
- Manual event curation workflows in this service.
- Dynamic runtime configuration for table naming.
- Push/webhook delivery of event updates.

## Architecture

```mermaid
flowchart TD
  eventBridge[EventBridgeSchedule] --> updateLambda[UpdateEventsHandlerLambda]
  updateLambda --> goMedia[GoMediaStadiumWebsite]
  updateLambda --> dynamoTable[DynamoDB event_calendar]
  calendarClients[CalendarClients] --> apiGateway[APIGatewayCalendarEndpoint]
  apiGateway --> getLambda[GetCalendarSubscriptionHandlerLambda]
  getLambda --> dynamoTable
```

### Primary workflow

```mermaid
sequenceDiagram
  participant eb as EventBridge
  participant update as UpdateEventsHandler
  participant gm as GoMediaWebsite
  participant db as DynamoDB

  eb->>update: trigger rate(15 minutes)
  update->>gm: fetch stadium and season event pages
  gm-->>update: event details
  update->>db: query existing items by pk
  update->>db: delete missing sk values
  update->>db: put current normalized items
```

## Main technical decisions

- Poll the stadium website for events on a schedule.
- Store stadium events in a `STADIUM#...` DynamoDB partition that both handlers can query directly.
- Generate iCal on demand from DynamoDB instead of storing pre-rendered calendars, so subscribers always receive the latest persisted snapshot.
- Keep `GET /calendar` intentionally unauthenticated to maximize compatibility with calendar subscription clients.

## Domain glossary

- **Source partition**: the stadium's event records, which share one `pk` value.
- **Event item**: one DynamoDB record with normalized stadium event fields.
- **Calendar subscription**: a client polling `GET /calendar` for iCal updates.
- **Stale event**: an existing DynamoDB record whose `sk` is absent from the most recent upstream fetch for its `pk`.

## Integration contracts

### External systems

- **Go Media Stadium website**: outbound HTML fetches against `EVENT_CALENDAR_GOMEDIA_BASE_URL` (default `https://www.aucklandstadiums.co.nz`), then `/our-venues/go-media-stadium`, event pages, and season pages. Required extracted fields are title, event URL, parsed date/time, and event summary details. Authentication is none. Cadence is every scheduled update run (`rate(15 minutes)`). Failures throw and fail the Lambda invocation.

## API contracts

### Conventions

- Base URL: `https://api.event-calendar.jordansimsmith.com`
- Auth: none (`/calendar` is intentionally public for subscription compatibility)
- Response media type: `text/calendar; charset=utf-8`
- Path convention: no API version segment
- Error behavior: the handler does not return a custom error body on exceptions; unhandled errors bubble and result in API Gateway 5xx responses

### Endpoint summary

| Method | Path        | Purpose                                  |
| ------ | ----------- | ---------------------------------------- |
| `GET`  | `/calendar` | return iCal feed generated from DynamoDB |

### Example request and response

Request:

```http
GET /calendar HTTP/1.1
Host: api.event-calendar.jordansimsmith.com
Accept: text/calendar
```

Response `200` (truncated):

```text
BEGIN:VCALENDAR
PRODID:-//jordansimsmith.com//Event Calendar//EN
BEGIN:VEVENT
SUMMARY:Warriors vs Storm
DTSTART:20240325T193000Z
DESCRIPTION:Box office opens at 5:30PM, Gates open at 6:30PM
URL:https://www.aucklandstadiums.co.nz/event/warriors-storm
END:VEVENT
END:VCALENDAR
```

## Data and storage contracts

### DynamoDB model

- **Table name**: `event_calendar`
- **Primary key**:
  - `pk` (partition key, string)
  - `sk` (sort key, string)
- **Item key patterns**:
  - Stadium partition: `pk = STADIUM#<stadium_url>`
  - Event item: `sk = EVENT#<event_url>`
- **Attributes**: `title`, `event_url`, `timestamp`, `event_info`, `stadium_url`
- **Indexes**: none in current scope

### Representative records

Stadium event item:

```json
{
  "pk": "STADIUM#https://www.aucklandstadiums.co.nz/our-venues/go-media-stadium",
  "sk": "EVENT#https://www.aucklandstadiums.co.nz/event/warriors-storm",
  "title": "Warriors vs Storm",
  "event_url": "https://www.aucklandstadiums.co.nz/event/warriors-storm",
  "event_info": "Box office opens at 5:30PM, Gates open at 6:30PM",
  "timestamp": 1711395000,
  "stadium_url": "https://www.aucklandstadiums.co.nz/our-venues/go-media-stadium"
}
```

## Behavioral invariants and time semantics

- `timestamp` is persisted as epoch seconds in UTC.
- Go Media event date/time parsing uses `Pacific/Auckland`; if no valid time is extracted from event info, start time defaults to `00:00`.
- During each update run, records are grouped by `pk`; any persisted `sk` not present in current source results for that `pk` is deleted.
- `sk` is derived from `event_url`, so repeated discovery of the same event URL performs deterministic upsert behavior.
- Calendar event ordering is not a stable contract and should not be relied on by clients.

## Source of truth

| Entity                    | Authoritative source                                          | Notes                                  |
| ------------------------- | ------------------------------------------------------------- | -------------------------------------- |
| Stadium event metadata    | Go Media Stadium pages at ingestion time                      | Scraped into normalized DynamoDB items |
| Normalized event snapshot | DynamoDB `event_calendar` items                               | Used as canonical store for API output |
| Calendar feed payload     | On-demand iCal generation in `GetCalendarSubscriptionHandler` | Derived from current DynamoDB state    |

## Security and privacy

- `GET /calendar` is intentionally unauthenticated to support broad calendar subscription compatibility.
- Transport to clients is HTTPS via API Gateway custom domain and ACM certificate.
- API Gateway writes structured access logs and INFO-level execution logs to CloudWatch log groups retained for 30 days; request and response data tracing is disabled.
- Lambda execution uses an IAM role scoped to DynamoDB table access plus basic execution logging permissions.
- The service does not read runtime secrets in current scope.
- Source data is public event metadata; logs should still avoid dumping large upstream payloads or noisy raw responses.

## Configuration and secrets reference

### Environment variables

| Name                              | Required | Purpose                                            | Default behavior                                   |
| --------------------------------- | -------- | -------------------------------------------------- | -------------------------------------------------- |
| `EVENT_CALENDAR_GOMEDIA_BASE_URL` | no       | override Go Media website base URL for event crawl | falls back to `https://www.aucklandstadiums.co.nz` |

### Secret shape

None in current scope.

## Performance envelope

- Ingestion cadence is fixed at `rate(15 minutes)` via EventBridge.
- Lambda runtime settings are `1024 MB` memory, with `30s` timeout for `get_calendar_subscription` and `120s` timeout for `update_events`.
- `GET /calendar` queries the stadium partition in DynamoDB.
- `update_events` performs upstream network fetches, then per-partition query/delete/upsert operations in DynamoDB.
- No explicit high-throughput SLO is defined; the service is optimized for low-cardinality public event feeds.

## Testing and quality gates

- Unit tests cover parsing in `JsoupGoMediaEventClient`.
- Integration tests cover Lambda handler behavior with DynamoDB test infrastructure.
- E2E tests validate the local containerized flow from update ingestion to calendar response generation using a stub Go Media Stadium website.
- Pre-merge checks:
  - `bazel build //event_calendar_api:all`
  - `bazel test //event_calendar_api:all`

## Local development and smoke checks

- Run unit and integration tests quickly: `bazel test //event_calendar_api:unit-tests //event_calendar_api:integration-tests`
- Run full service checks (includes e2e): `bazel test //event_calendar_api:all`
- Local smoke expectation:
  - invoke update handler successfully
  - invoke subscription handler successfully
  - verify returned iCal includes `PRODID:-//jordansimsmith.com//Event Calendar//EN` and at least one `VEVENT`

## End-to-end scenarios

### Scenario 1: scheduled ingestion refreshes source events

1. EventBridge triggers `UpdateEventsHandler`.
2. Handler fetches Go Media Stadium event pages.
3. Handler normalizes the events and queries the existing stadium records.
4. Handler deletes stale records and upserts current records.

### Scenario 2: calendar client consumes current event feed

1. A calendar app subscribes to `GET /calendar`.
2. API Gateway invokes `GetCalendarSubscriptionHandler`.
3. Handler reads the stadium partition from DynamoDB and builds iCal `VEVENT` entries.
4. Client receives `text/calendar` output and updates local calendar entries.
