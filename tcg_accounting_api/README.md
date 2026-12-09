# TCG accounting

A minimal accounting application for a New Zealand sole trader buying bulk
trading cards and selling cards through Trade Me and FetchTCG. The application
classifies bank transactions and produces an annual business profit summary.
Support the current business circumstances and fail loudly when they change;
add further tax handling when it becomes necessary.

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
4. Review provisional annual totals, the closing-stock threshold estimate, and
   GST indicators. Partial imports do not establish complete year coverage.
5. Complete the year-end checklist before finalising the annual summary. Retain
   imported data and explain any condition that prevents finalisation.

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
unsorted cards. A physical stocktake can support this estimate without tracking
individual sales or card movements. Discarded stock must not produce a second
deduction for an already deducted purchase.

Block finalisation if closing stock reaches $10,000, the turnover condition
fails, or eligibility cannot be established. Ordinary stock valuation and the
transition out of the concession require further implementation.

#### Closing-stock estimate

For comparable bulk cards, an annual weighted average can support the estimate.
Record each purchase's card count and cost, including inbound freight, and count
the cards remaining at 31 March. For each comparable group:

```text
Available cost = opening underlying stock cost + year's purchase costs
Available cards = opening card count + year's purchased card count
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

For FetchTCG, assume a 4% platform fee on the entire sales amount, including
shipping, and a $2 fee for each withdrawal. Each bank deposit must represent one
withdrawal of sales proceeds with only those deductions.

```text
Fetch gross sales = (bank deposit + $2) / 0.96
Fetch platform fee = gross sales * 4%
Fetch withdrawal fee = $2
```

A $94 deposit represents $100 of sales, $4 of platform fees and a $2 withdrawal
fee. Record the reconstructed sales and fees once. Confirm the fee arrangement
remained consistent throughout the year and compare annual totals with retained
Fetch records, allowing for fees rounded on individual sales. The bank CSV alone
cannot establish that the assumptions hold.

For Trade Me, use bank receipts and payments in MVP; defer reconstruction of
gross sales and withheld fees. This leaves tax reporting and GST turnover
indicators provisional until the sales and fees are checked. Confirm whether
payments labelled as account top-ups leave unused credit at year-end.

### GST monitoring

Monitor turnover during the year using sales before seller fees, excluding
owner funding. Show actual preceding-12-month turnover where records are
complete, and an annual projection from a complete observed trading period:

```text
Projected annual turnover = sales in observed period / days in period * 365
```

In the first year, observe from actual business commencement, rather than
including months before trading began. Never treat a partial import as complete
coverage or present the projection as proof that registration is unnecessary.

Flag actual or projected turnover at $60,000 for review. Also require confirmation
about expected sales in the next 12 months and other taxable activities of the
same sole trader. If registration is required, the business registers voluntarily,
or its position cannot be confirmed, block finalisation until GST is supported.
[IRD GST registration guidance][gst].

## Year-end checklist and records

Require confirmation that:

- Imports cover all business activity for the reporting period and every
  transaction is classified correctly.
- The business remains outside GST registration requirements and is unregistered.
- The closing-stock estimate supports the concession and equipment deductions
  meet the low-value asset rules.
- Fetch's fee assumptions hold, all relevant proceeds reached the bank in the
  correct financial year, and there are no wallet purchases, other deductions or
  outstanding proceeds requiring adjustment.
- Marketplace totals have been checked against supporting records; unresolved
  Trade Me sales and fees keep reporting provisional.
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
