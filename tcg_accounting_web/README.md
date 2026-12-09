# TCG accounting web

The accounting workspace for the [TCG accounting API](../tcg_accounting_api/README.md).
Sign in to see Accounts, the current New Zealand financial year and its reporting
dates. The empty state shows a disabled **Import bank CSV** entry point; upload
and the subsequent accounting journey are planned slices.

## Local development

Development uses a fake client containing only the current empty year. Any
credentials work in development. Production uses the HTTP client and the shared
Basic auth authorizer. Browser sessions use the accounting-specific
`tcg_accounting_auth` storage key and clear on logout or rejected credentials.

The production API defaults to `https://api.tcg-accounting.jordansimsmith.com`.
Set `VITE_API_BASE_URL` at build time to override it.

## Deployment

The static-site module deploys to S3 and CloudFront at
`tcg-accounting.jordansimsmith.com`. The deployment manifest maps the `build`
artifact to the Bazel Vite output.

## Structure and verification

The application uses React, TypeScript, Mantine and React Router, with shared
Login and Layout components. `ApiClient` defines matching HTTP and development
fake operations. The API owns year availability, reporting dates and status;
the browser renders those values without calculating financial figures.

Accounts is the authenticated landing page at `/accounts`. Refresh retains the
session, the year selector loads detail from the API, and rejected credentials
return to login. Other failures show an actionable error without an empty-state
success message.

Check the login and Accounts screens at 1440 px and 390 px, keyboard year
selection, phone navigation, refresh and logout. Imports, totals, year-end review
and finalisation are not exposed in this slice.
