# TCG optimizer API

The TCG optimizer API will find a low-cost way to buy a requested list of trading
cards across sellers, including shipping. The selected starting point is a
**Python worker using unseeded HiGHS, one solver thread, a ten-second search
budget, and an AWS Lambda allocation of 1,769 MB**.

This directory records the direction selected after the December 2026
exploration. It contains documentation only. The worker, API transport, build
targets, infrastructure, and Fetch integration have not been implemented.

## Worker direction

| Decision                        | Starting point                                             |
| ------------------------------- | ---------------------------------------------------------- |
| Runtime                         | Python on AWS Lambda                                       |
| Solver                          | HiGHS through the direct `highspy` API                     |
| Initial solution                | Unseeded; do not supply an application-generated incumbent |
| Search limit                    | `time_limit = 10.0` seconds                                |
| Solver threads                  | `threads = 1`                                              |
| Relative gap stopping threshold | `mip_rel_gap = 0.0`; stop on proof or the time limit       |
| Lambda memory                   | 1,769 MB                                                   |
| Initial architecture            | Linux x86_64, matching the experiment                      |

The search limit applies to HiGHS execution. Input normalization, model
construction, result verification, serialization, cold starts, and any future
network calls add to the full request duration. A ten-second search budget is
not a ten-second API latency guarantee. The Lambda timeout must leave time to
return the result after the solver stops.

The worker takes a prepared inventory snapshot, builds one integer model, runs
HiGHS, verifies any returned allocation, and returns the result. It does not
retrieve live listings or perform checkout. Import native dependencies outside
the handler and construct a fresh model for each request.

Unseeded means the application does not call `setSolution()` with a greedy cart;
HiGHS still finds its own feasible solutions. This keeps one solver path and
avoids a separate application heuristic. The ten-second experiments found no
aggregate quality benefit from supplying a greedy incumbent. That result is
exploratory and does not guarantee unseeded HiGHS wins on every inventory.

## Problem and data model

The initial model follows Fetch's card, listing, seller, stock, and shipping
concepts. The normalized worker contract is separate from Fetch's wire format:

- **Requests:** exact eligible card/printing identifiers and requested quantities.
- **Listings:** listing identifier, card identifier, seller identifier, available
  quantity, and unit price in integer cents.
- **Sellers:** an opaque identifier and shipping options, each with an inclusive
  minimum card count, maximum card count, and price in integer cents.
- **Context:** one country and currency, initially NZ and NZD. Listings have
  already been filtered for the requested condition, finish, and other eligibility
  preferences.

Use a stable seller identifier once the provider contract is confirmed. The
experiment grouped listings by `sellerProfileName`, which is not yet established
as a suitable permanent identifier. Different listings from the same seller
must share one shipping calculation.

The existing [Fetch client](../tcg_inventory_api/src/main/java/com/jordansimsmith/tcginventory/fetchtcg/server/HttpFetchTcgClient.java)
provides evidence for the card and listing fields. Fetch's
[shipping guide](https://www.fetchtcg.com/help/guides/shipping-rates) confirms
card-count ranges for flat shipping rates. The public Swagger could not be
retrieved during the investigation; the shipping field names and complete
buyer-side schema remain unverified. Confirm them with accessible documentation
or a relevant HAR before implementing a connector.

## Optimization model

Minimize the total price of the requested cards plus the applicable shipping
charge from each used seller. Quantities can be split across listings and
sellers, subject to finite stock. Buy exactly the requested quantities.

For each listing `l`, introduce an integer quantity `x_l` between zero and its
available stock. For each seller `s` and shipping option `r`, introduce a binary
selection variable `z_sr`. The model is:

```text
minimize:
  sum(unit_price_l * x_l) + sum(shipping_price_sr * z_sr)

for each requested card i:
  sum(x_l for listings of i) = requested_quantity_i

for each seller s:
  sum(z_sr) <= 1
  sum(minimum_cards_sr * z_sr) <= sum(x_l for listings from s)
  sum(x_l for listings from s) <= sum(maximum_cards_sr * z_sr)
```

Shipping ranges describe positive quantities. Selecting no option forces zero
cards from that seller. A used seller must select an option covering its total
number of physical copies across all card types. If options overlap, the solver
can select the cheapest applicable one.

Shipping prices may increase or decrease with quantity, including becoming free.
For example, a seller can charge $3 for 1–5 cards, $5 for 6–20, and $2 for 21 or
more. The model chooses the option from the final quantity; it does not assume
shipping is monotonic. The initial normalized snapshots must provide at least
one option for every positive quantity up to the requested cart size, matching
the experiment's scope.

Order-value shipping thresholds, buying extra cards to reach discounts, carrier
quotes, rural surcharges, multiple currencies, seller-count constraints, and
matching alternative printings are outside this initial model.

## Result behavior

A successful result includes listing quantities, selected shipping options,
card and shipping subtotals, the total price, solver status, and timing data.
Include the objective lower bound and relative optimality gap when available.

Distinguish these outcomes:

- **Optimal:** a feasible allocation with a proof of optimality.
- **Feasible at the time limit:** return the best complete allocation found,
  without claiming it is optimal.
- **Infeasible:** the solver proved the requested purchase cannot be fulfilled
  under the snapshot's stock and shipping constraints.
- **No solution found before the limit:** report that outcome explicitly; it is
  not proof of infeasibility and must not become an empty successful cart.

Independently verify returned integer quantities, requested demand, stock limits,
shipping eligibility, and recomputed totals. Unexpected model, solver, or result
errors should fail visibly. The selected baseline does not silently substitute
a greedy cart when HiGHS produces no feasible solution.

These results describe a snapshot. They do not reserve inventory or guarantee
that prices and stock will still be available at checkout.

## Exploration evidence

The local experiments ran on 8 December 2026 using Python 3.13.5, HiGHS 1.16.1
through `highspy`, and NumPy 2.5.5 on Linux x86_64. Workers were pinned to one CPU
core of an AMD Ryzen 9 5900X, with one solver thread and solver random seed 42.
Those versions describe the experiment; deployment dependencies are not yet
pinned in this directory.

There were 21 synthetic inventories, generated with seeds 11, 23, and 47 for
each scenario. The main scale groups were:

| Distinct cards | Requested copies | Candidate sellers | Listings | Unseeded HiGHS 10s median elapsed |
| -------------- | ---------------- | ----------------- | -------- | --------------------------------- |
| 8              | 16–20            | 8                 | 32       | 21 ms                             |
| 30             | 52–67            | 30                | 240      | 480 ms                            |
| 60             | 110–121          | 50                | 720      | 6,395 ms                          |
| 100            | 181–205          | 100               | 2,000    | 10,070 ms                         |
| 250            | 445–500          | 200               | 6,250    | 10,513 ms                         |

Two additional scenarios each used 60 distinct cards, 50 candidate sellers, and
600 listings: flat shipping, and cheap cards where seller consolidation dominates
the cost. Candidate sellers are the pool considered, not the number selected
in the resulting cart. Each card had 4–25 candidate listings in the main groups.

The direct seeded/unseeded comparison produced:

| Variant             | Median elapsed | Mean cost above best known | Worst cost above best known | Inventories with an optimality proof |
| ------------------- | -------------- | -------------------------- | --------------------------- | ------------------------------------ |
| Unseeded HiGHS, 1s  | 1.014s         | 4.718%                     | 24.134%                     | 9/21                                 |
| Seeded HiGHS, 1s    | 1.018s         | 2.550%                     | 14.286%                     | 9/21                                 |
| Unseeded HiGHS, 10s | 4.820s         | 0.019%                     | 0.126%                      | 15/21                                |
| Seeded HiGHS, 10s   | 4.878s         | 0.040%                     | 0.386%                      | 15/21                                |

The one-second comparison used three repetitions per inventory; the ten-second
comparison used one. Elapsed time includes input normalization, model building,
and seeding where applicable. It excludes imports, process startup, JSON
reading, independent result verification, serialization, and network access.
Cost percentages use a common best-known result across the experiments and
separate 15-second reference solves. The global optimum remained unproven for
the three largest inventories, so best-known cost is not always optimal cost.

Seeding materially improved one-second results on the largest group: average
extra cost fell from 22.9% to 7.5%. At ten seconds, both variants returned the
same cost on 16/21 inventories; unseeded was cheaper on four and seeded on one.
Both proved optimality on 15/21. This supports the selected unseeded ten-second
baseline while retaining seeding as an option if the search budget or measured
workload changes. The small ten-second differences are exploratory, not evidence
of universal superiority for either variant.

The unseeded one-second runs peaked at about 83 MiB process RSS; ten-second
unseeded runs reached about 162 MiB. The Python dependency closure contained two
packages (`highspy` and NumPy), about 18 MiB compressed and 69 MiB installed.
Installed package size is separate from runtime memory consumption. Prebuilt
wheels avoided a source compiler or an additional modeling framework.

The prototype's seven correctness tests covered exhaustive enumeration of 40
small random instances, stock splits, multiple listings sharing seller shipping,
overlapping shipping options, infeasibility, downward shipping prices, and
interrupted-search bounds. The larger timing suite used flat or increasing
shipping; downward-tier performance has not been benchmarked at those sizes.

The harness and raw results lived in ignored local scratch storage and are not
included in this branch. The tables above preserve the findings without
depending on that storage. Version representative fixtures and an executable
benchmark before implementing or tuning the worker.

## Lambda baseline and implementation follow-up

Use 1,769 MB rather than 1,024 MB for the first deployment benchmark. AWS
[allocates CPU in proportion to memory](https://docs.aws.amazon.com/lambda/latest/dg/configuration-memory.html),
with 1,769 MB equivalent to one vCPU. That is a closer comparison to the local
single-core runs, but processor differences, cold starts, and application
overhead still require measurement. None of the reported cart timings were
measured on Lambda.

The existing [Python scan worker build](../tcg_inventory_api/src/main/python/tcg_inventory_scan_worker/BUILD.bazel)
is a repository example for a Python Lambda with native dependencies. Follow
the established Bazel and deployment patterns when packaging this worker, and
use wheels compatible with the chosen Lambda Python runtime and architecture.

Before this becomes an implemented service:

1. Version synthetic fixtures and the bounded HiGHS model, with independent
   allocation validation and exhaustive-oracle tests for small cases.
2. Pin compatible dependencies and add the Python worker, Bazel targets, and
   deployment artifacts using the repository's existing patterns.
3. Benchmark the same inventories on a 1,769 MB Lambda. Record warm and cold
   latency, preparation and search time, peak memory, feasible-solution rate,
   and optimality gaps. Confirm the ten-second search budget meets the intended
   latency and cart-quality requirements.
4. Confirm the Fetch schema and shipping behavior, then design the caller/API
   transport and connector around an actual user workflow.

There are no build or deployment commands for this service yet. Fetch access,
public endpoints, authentication, persistence, and checkout integration remain
separate implementation decisions.
