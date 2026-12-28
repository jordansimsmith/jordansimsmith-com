# TCG accounting

A minimal accounting application for a New Zealand sole trader buying bulk
trading cards and selling cards through Trade Me and FetchTCG. The application
classifies bank transactions and produces an annual business profit summary.
Support the current business circumstances and fail loudly when they change;
add further tax handling when it becomes necessary.

## Implementation status

The API supports financial-year reads and bank statement imports through a
read-only review screen. Imports owns retained sources, admission, processing
and draft rows. Accounts remains empty until a later confirmation slice publishes
transactions. Classification, cancellation and confirmation are not available yet.

The parser accepts the supported bank export's metadata and seven-column header,
with `yyyy/MM/dd` dates and ten-digit transaction IDs. Limits are 1 MiB of UTF-8
text and 5,000 source transactions, including duplicates and excluded rows.

### Import API

| Method and route                | Request                                                        | Response                                                     |
| ------------------------------- | -------------------------------------------------------------- | ------------------------------------------------------------ |
| `POST /imports`                 | `filename` query parameter; raw `text/csv; charset=utf-8` body | `202` with `import_id`                                       |
| `GET /imports`                  | Optional `limit` and `continuation`                            | `imports` summaries, `active_import_id`, `next_continuation` |
| `GET /imports/{import_id}`      | Import ID                                                      | Metadata, status and processing counts                       |
| `GET /imports/{import_id}/rows` | Import ID; optional `limit` and `continuation`                 | Review rows, `next_continuation`; `409` before review        |

Pages default to 20 items, with a maximum of 100. Continuations encode DynamoDB start keys. Metadata includes filename, source byte count, bank account,
status, source/duplicate/excluded/new counts, written row count and epoch-second
creation/update timestamps. Counts and bank account are null until preparation
has completed its first checkpoint. Rows retain original bank fields and source
line numbers, ISO dates, financial years, string decimal amounts, an unclassified
category and version 1. Source keys are private.

Before the first upload, provision the user's `SETTINGS` item under
`USER#{user}#IMPORTS`, with standalone `user` and `cutoff_transaction_id`
attributes. For the current business, use cutoff `2026080302` (inclusive).
Settings also retain the bound bank account and active import ID. Processing
excludes transaction IDs below the configured cutoff. There is no settings UI
or hardcoded cutoff fallback.

Admission atomically creates the import and one active reservation per user.
Any new upload while a reservation is held fails the DynamoDB transaction, including
an identical retry after a lost HTTP response. Repository exceptions propagate
without translation. Upload requests have no operation ID or replay mapping. HTTP validates only the envelope and byte bound. The worker
validates CSV contents, binds the single bank account, coalesces identical IDs,
and rejects conflicting
original fields, excludes transactions before the initial float ID `2026080302`
on 3 August 2026, and assigns April–March years. Partial statements need not
contain the float. Duplicate counts include repeated source rows and identical
existing Accounts transactions; excluded counts cover unique precommencement
transactions. These counts plus new rows reconcile to the source count.

The lifecycle is `uploading → queued → processing → review`. Private FIFO messages
contain `user`, `import_id` and `type: PROCESS`. The worker creates draft rows individually and saves a separate metadata
checkpoint after every 50 rows. Row writes are not atomic as a group. A retry
resumes from the last checkpoint and safely rewrites deterministic draft rows
that were saved before an interrupted checkpoint. The import reaches review
only after every row has been saved. Partial rows cannot be read through the
API, and replays do nothing once review is reached.

DynamoDB uses `USER#{user}#IMPORTS` with `IMPORT#{import_id}` and `SETTINGS`
sort keys; rows use `USER#{user}#IMPORT#{import_id}` and
`ROW#{date}#{bank_transaction_id}`. Domain identifiers are also stored as
standalone attributes. Accounts' internal read-only lookup accepts at most 100
transaction IDs per request and returns at most 100 matches, without continuations
or internal pagination. Imports partitions its lookups with Guava `Lists.partition`.
Accounts reads canonical
`TRANSACTION#{transaction_id}` records under `USER#{user}#ACCOUNTS` directly.
Transaction IDs hash the length-prefixed account plus bank transaction ID.
A later Accounts confirmation flow will own transaction writes and any
publication visibility mechanism.

Sources are immutable private S3 objects with encryption and versioning and no
expiry lifecycle. The FIFO queue retries worker exceptions up to five receives
before its DLQ; timeout is 900 seconds, visibility 960 seconds and batch size one.
Platform monitoring alerts on the DLQ. Logs contain import IDs, stages and counts.
There is no persisted error state, retry API, automatic repair or cancellation.
All worker exceptions propagate, leaving the import processing and admission held.
Investigate the Lambda logs and retained source, correct the cause and manually
redrive queued/DLQ work as appropriate. Invalid source data may require manual
operator intervention until cancellation is supported. The DB/S3/queue admission
gap is accepted: a storage or dispatch failure can leave uploading/queued state
without a message; repeating POST does not repair it. Review also keeps the active
reservation until later cancellation or confirmation support is implemented.

Run API checks with `bazel test //tcg_accounting_api/...`; integration tests use
local DynamoDB and S3 containers. Never commit original bank exports.

## Business and reporting period

- One business bank account, with amounts in NZ dollars.
- Trading started on 3 August 2026 with a $1,000 owner-funded float and no stock.
  Business cash was zero immediately before the float.
- Exclude transactions before the initial float on 3 August 2026, including
  earlier transactions on that date.
- Use New Zealand financial years, 1 April to 31 March, labelled by their ending
  year. The first report is the 2027 financial year, covering commencement to
  31 March 2027.

## Product workflow

1. Upload a bank CSV. Imports may be partial, span financial years, or overlap
   earlier imports.
2. Deduplicate using the bank account and transaction's Unique Id. Preserve
   existing classifications on reimport; fail if the same transaction ID has
   conflicting contents. The two supplied example exports contain 127 and 25
   transactions, with all 25 appearing identically in the larger export.
3. Assign transactions to financial years and review them using a year selector.
   Classify every business transaction before finalising a year.
4. Review running year-to-date business profit and GST indicators from confirmed
   transactions through a selected reporting date. Partial imports do not
   establish complete coverage.
5. Save dated stock-at-cost estimates whenever useful during the year. Show the
   latest estimate on or before the reporting date, with its actual date and
   basis, alongside the provisional profit calculation.
6. At year end, review a stock estimate for 31 March and complete the remaining
   checklist before finalising the annual summary. Reuse an existing estimate
   for that date. Retain data and explain anything preventing finalisation.

Previous years remain editable. Changes recalculate affected reports and GST
indicators, and mark previously exported reports as outdated.

## Transaction categories

| Category            | Treatment                                                                                        |
| ------------------- | ------------------------------------------------------------------------------------------------ |
| Inventory purchases | Bulk card purchases, including inbound freight, enter the stock deduction.                       |
| Operating expenses  | Business marketplace fees, outbound shipping, supplies and other deductible running costs.       |
| Equipment           | Qualifying low-value business assets, such as shelving and a label printer, deducted in full.    |
| Sales               | Customer payments and marketplace payouts, with the marketplace treatment below.                 |
| Owner funding       | Personal money introduced, including the initial float; excluded from profit and sales turnover. |
| Owner drawings      | Money taken for personal use, including withdrawing the float; excluded from profit.             |

Classify by what a transaction represents. A payment from the owner that forwards
customer proceeds is sales, rather than owner funding. With one business bank
account, a separate business-account transfer category is unnecessary.

Transaction splits and manually created transactions are outside MVP scope.
Missing cash transactions, costs paid personally, or payments requiring splits
block finalisation until support is added.

## Accounting and tax model

The business is not GST-registered. Include GST paid in purchase and expense
costs. The report calculates business profit for the owner's tax return; personal
income-tax calculation and filing are outside scope.

```text
COGS = opening tax stock + inventory purchases - closing tax stock
Business profit = sales - COGS - operating expenses - allowable equipment deductions
```

### Stock concession

Use the low-value trading-stock concession while annual turnover is at most
$1.3 million and a reasonable estimate of closing stock is below $10,000. Set
closing tax stock equal to opening tax stock. Starting from zero, both remain
zero while the concession continues, so the annual stock deduction equals
inventory purchases. [IRD stock concession][stock-concession].

At each 31 March, retain a reasonable estimate of all remaining stock at purchase
cost, including inbound freight, earlier purchases, listed singles, bulk and
unsorted cards. A physical stocktake can support this estimate, but the concession
requires a reasonable estimate rather than a mandatory full physical stocktake.
Discarded stock must not produce a second deduction for an already deducted
purchase.

Block finalisation if closing stock reaches $10,000, the turnover condition
fails, or eligibility cannot be established. Ordinary stock valuation and the
transition out of the concession require further implementation.

#### Running profit and dated stock estimates

Allow direct stock-at-cost estimates throughout the year. Each estimate records
an as-at date, cost, basis, entry time and version; retain its history. An estimate
can be entered later than the date it describes. Reject dates outside the selected
reporting period or after the current New Zealand date.

For a selected reporting date, calculate year-to-date profit from confirmed
transactions from the reporting start through that date. Show the latest stock
estimate on or before that date, its age and its basis. A later estimate must not
appear in an earlier view, and an older estimate must not be presented as current
or automatically rolled forward. Without an estimate, keep the running totals
available and show stock eligibility as unconfirmed.

While the concession is assumed to apply, opening and closing tax stock stay
at their opening tax value, initially zero. Running estimated taxable business
profit therefore equals sales less inventory purchases, operating expenses and
provisionally allowable equipment deductions. Updating underlying stock cost
does not itself change this profit. Keep equipment eligibility and annual stock,
turnover and coverage checks visibly provisional; this is not personal income
tax or a final tax-return figure.

An interim stock estimate at or above $10,000 flags that the concession may not
apply at year end; it does not prove that the eventual 31 March estimate will be
at or above the threshold. Retain the running calculation as conditional on the
concession rather than switching to unsupported ordinary stock valuation.

Finalisation requires an estimate explicitly describing stock held at 31 March,
with a reasonable recorded basis, after the reporting period has ended. An earlier
estimate can support its preparation, but the app must not substitute whichever
estimate happens to be latest. Reuse a saved 31 March estimate and its version in
the year-end review. A later year's estimate cannot replace it. The annual review
also establishes complete coverage, GST status, equipment eligibility and the
other supported-scope confirmations below; stock entry alone cannot replace it.

#### Stock-cost worksheet

For comparable bulk cards, a weighted average can support a dated estimate.
Record each purchase's card count and cost, including inbound freight, and count
the cards remaining at the estimate's as-at date. Include only purchases through
that date, using the year's opening underlying stock once. At 31 March this is
the annual weighted average. For each comparable group:

```text
Available cost = opening underlying stock cost + purchase costs through the as-at date
Available cards = opening card count + purchased card count through the as-at date
Weighted average cost per card = available cost / available cards
Estimated closing stock cost = closing card count * weighted average cost per card
```

For example, 4,000 opening cards costing $80 plus 2,000 purchased cards costing
$80 gives $160 across 6,000 cards. At the unrounded average of $160 / 6,000,
3,000 remaining cards have an estimated cost of $80. Use comparable groups and
account for materially different singles separately. [Weighted-average cost
formula, NZ IAS 2 paragraphs 25–27][weighted-average].

Carry the underlying closing quantity and cost into the following year's
calculation, even while closing stock for tax remains zero under the concession.
Recalculate the average with each year's purchases. A changing average reflects
purchase costs, rather than depreciation or appreciation. This worksheet supports
the threshold check; it does not replace the concession's tax stock values.

### Equipment

Support immediate deductions for qualifying assets costing $1,000 or less,
including GST, used entirely for the business. Check eligibility as well as
price: assets acquired together from the same supplier with the same
depreciation rate may need to be considered together, and components of a larger
asset may not qualify. Block unsupported equipment rather than deducting all
capital spending automatically. Depreciation and Investment Boost are outside
MVP scope. [IRD depreciation guidance][equipment].

### Marketplace sales

Use one Sales category for FetchTCG, Trade Me and direct customer payments.
Record bank receipts at face value. Do not reconstruct marketplace gross sales,
infer fee rates or withdrawal counts, or create synthetic fee expenses. Record
separately paid marketplace fees as operating expenses when they appear in the
bank transactions.

Known limitation: marketplace payouts may already have seller or withdrawal fees
deducted. Reported Sales and marketplace expenses may therefore understate their
gross amounts. If a $100 sale has $6 of deductible fees withheld and $94 reaches
the bank, recording $94 Sales and no additional fee expense gives the same profit
contribution as $100 Sales less $6 fees. This equivalence requires the proceeds
and deductible fees to belong to the same reporting period, with no duplicated
fee deduction or other missing adjustments. It does not establish that bank
receipts alone capture all taxable activity.

Show this limitation in running summaries, finalised reports and exports. Label
Sales as bank receipts and do not present that total as reconstructed gross
turnover or an IR10 gross-sales figure. Retain marketplace records separately;
no automated marketplace reconciliation is required in MVP. Withheld fees alone
do not block a bank-based profit report once the timing, completeness and scope
checks pass. Outstanding proceeds, wallet purchases, non-fee deductions, unused
account top-up credit and other required adjustments remain unsupported and block
finalisation.

### GST monitoring

GST turnover is sales before seller fees, excluding owner funding. The app's
bank-based Sales total may understate that figure, even with complete bank
imports. Show preceding-12-month bank sales and an annual projection from a
complete observed trading period, labelled as bank-based indicators:

```text
Projected annual bank sales = bank sales in observed period / days in period * 365
```

In the first year, observe from actual business commencement, rather than
including months before trading began. Never treat a partial import as complete
coverage or present the projection as proof that registration is unnecessary.

Flag actual or projected bank sales at $60,000 for review. Amounts below that
threshold cannot establish that registration is unnecessary: withheld fees,
payout timing and other taxable activity may make gross turnover higher. Require
confirmation from supporting records of actual gross turnover and expected sales
in the next 12 months, including the sole trader's other taxable activities. Use
supporting gross-turnover records to confirm the stock concession's annual
turnover condition too. No fee reconstruction or source-specific sales category
is needed. If registration is required, the business registers voluntarily, or
its position cannot be confirmed, block finalisation until GST is supported.
[IRD GST registration guidance][gst].

## Year-end checklist and records

Require confirmation that:

- Imports cover all business activity for the reporting period and every
  transaction is classified correctly.
- The business remains outside GST registration requirements and is unregistered.
- The stock estimate is for 31 March, has a reasonable basis and supports the
  concession; gross annual turnover meets its condition and equipment deductions
  meet the low-value asset rules.
- Marketplace records support complete receipts in the correct financial year,
  fees withheld are deductible in that period and are not deducted again, and
  there are no wallet purchases, non-fee deductions or outstanding proceeds
  requiring adjustment.
- Gross-turnover conditions have been checked against supporting records despite
  bank-based Sales potentially understating gross sales. The report retains the
  known limitation without requiring automated marketplace reconciliation.
- There are no missing transactions, required splits, unpaid income or expenses,
  or material prepayments and unused account credit requiring adjustments.
- No cards were taken for personal use and no business equipment was sold or
  converted to private use without the necessary tax treatment.

An unsupported situation or an uncertain answer blocks finalisation with a clear
reason. Thresholds and confirmations define the supported scope; they do not
remove existing record-keeping or tax obligations.

Keep original bank exports, marketplace sales and fee records, purchase evidence,
expense and equipment receipts, closing-stock estimates, checklist confirmations
and annual calculations for at least seven tax years. Supporting records may be
retained separately from the application. [IRD record-keeping guidance][records].

[stock-concession]: https://www.ird.govt.nz/-/media/project/ir/home/documents/forms-and-guides/ir1---ir99/ir10g/ir10g-2026.pdf?modified=20260316231216
[weighted-average]: https://standards.xrb.govt.nz/standards-navigator/nz-ias-2/
[equipment]: https://www.ird.govt.nz/-/media/project/ir/home/documents/forms-and-guides/ir200---ir299/ir260/ir260.pdf
[gst]: https://www.ird.govt.nz/registering-for-gst
[records]: https://www.ird.govt.nz/records
