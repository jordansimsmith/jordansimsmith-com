# Pokémon bulk judge dataset codebook

This dataset evaluates the Pokémon bulk listing judge used by `auction_tracker_api`. Fixtures contain exactly the listing `url`, `title`, and scraped `description` available to production. Legacy snapshots include HTML-derived Trade Me boilerplate. New snapshots use the normalized seller-authored API body from `HttpTradeMeClient`; both clients truncate descriptions after 1000 characters with `...`.

## Overall verdict

A listing passes only when all seven criteria pass. The judge is optimistic: a disqualifier fails only on positive evidence, and missing or ambiguous evidence passes. The dataset labels are based on the owner’s rulings from fixture text, not photos or outside research.

## Criteria

### pokemon_cards

The actual items are Pokémon Trading Card Game cards, not another game or accessories. Non-Pokémon examples fail; the remaining criteria are recorded as pass because they are inapplicable, matching the production prompt.

### bulk_scale

Singles, effectively itemized collections, and stated whole-lot totals below 500 fail, including exact counts, approximations, and lower bounds such as “200+,” “120+,” “over 340,” and “6x.” A “bulk” label does not override a stated total below 500. A stated total of 500 or more passes the count check, including “500+”; the other bulk-scale rules still apply. Counts for a subset of a larger uncounted pile or for shipping or packaging do not establish the lot total. Unstated quantities default to pass when framed as bulk, a large lot, or a collection clear-out. A bundle title with no count and no text establishing a large pile fails: the sparse bundle wording does not establish bulk scale.

The owner-provided listings `6162600268`, `6162497749`, and `6162761525` fail on their stated 200+, 120+, and 6x card totals. Existing listings `6143687098`, `6147566784`, and `6148917923` also fail on their stated 200, approximately 360, and over 340 card totals. The approximately 360-card binder retains its independent poor-condition failure.

The owner-labeled listings `6153519596` (“Pokemon Camorant bundle”), `6153488007` (“Pokemon Card Bundle $55”), and `6153501092` (“Scarlet & Violet Promo Bundle”) fail because their scraped titles and descriptions provide no card count or evidence of a large pile. Their `fixed_collection` labels pass because the text does not establish a repeatable or assembled product.

Production prompt v8 also fails uncounted lots presented as curated selections of a few particular Pokémon or evolution lines when neither the title nor description establishes a large mixed pile, bulk collection, or collection clear-out. “No duplicates” reinforces that framing but does not fail a listing on its own. Generic “lot” and “mixed sets” wording does not establish bulk scale. Named highlights in a large mixed collection still pass, as do large fixed collections with no duplicates.

The owner-provided listings `6286338947` (Dewpider/Araquanid/Spidops) and `6286531785` (Sprigatito/Floragato/Meowscarada) fail this rule: their shared description says “no duplicates in this lot” and gives no quantity or evidence of a large pile. They remain together in dev. Synthetic keeper guards `s079`–`s081` cover a 600-card mixed collection with named highlights, an uncounted large clear-out with no duplicates, and an otherwise ambiguous mixed lot where “no duplicates” is the only signal. Their labels are by construction and await owner review.

### accepted_language

English and Japanese pass. Other languages fail only when clearly the majority. Unclear Japanese/Chinese mixtures pass.

### not_basic_energy

Lots primarily made of Basic Energy fail, including full-art or premium versions. Ordinary mixed lots with some Energy pass.

### not_mega_evolution_era

The current excluded era is Mega Evolution, Phantasmal Flames, Ascended Heroes, Perfect Order, Chaos Rising, Pitch Black, and non-30th Mega Evolution promos. A majority from that era fails. Anything identified as 30th anniversary is exempt, including 30th Celebration, 30th Classic Collection, and related promos. Older XY-era Mega cards are not the current era.

### acceptable_condition

Mint, Near Mint, and Lightly Played pass. A majority explicitly Moderately Played, Heavily Played, Damaged, or worse fails. Unclear condition and generic Trade Me `Used` boilerplate pass.

### fixed_collection

One specific physical pile or seller-owned clear-out passes. Fail when the listing sells a consumer bundle format instead of identifying the actual pile in this auction. A generic count/mix promise such as “X500 mixed bulk bundle” with “in this bundle you will receive” language is a productized offer when no exact pile is identified. Per-bundle promises such as “no duplicates” or “guaranteed EX” are also evidence of a curated pack from stock when photos are representative or contents can vary. Random, repeatable, display-only, and per-order assembled bundles fail. The word “bundle” alone does not fail when the text anchors the auction to one exact physical pile. Store framing and combined shipping are not enough to fail.

The owner-labeled Trade Me listing `6150549502` is a fail: it offers an “X500 Mixed Bulk Bundle,” promises a 400 common/uncommon plus 100 holo/reverse holo mix, and says “In this bundle you will receive” without identifying one exact pile. The synthetic `s078` is a near-miss pass: “no duplicates” and an included EX card describe one exact photographed collection, not a repeatable pack.

## Dataset status

The corpus contains 34 owner-provided live listings and 81 targeted synthetic label-gap fixtures. The real cases include the three sparse bundle listings, three below-500 count examples, and two curated character lots; other cases cover a linked mixed bundle, per-bundle “no duplicates” and “guaranteed EX” promises, and an exact-pile near miss with the same terms. The owner’s rulings also cover hard cases for Mega-era mixtures, 30th-anniversary exceptions, language ambiguity, Energy bundles, quantity defaults, and damaged collections. Synthetic labels awaiting review remain marked `owner review pending`; the seed-42 split is 21 train, 51 dev, and 43 test, with relist identities kept together.

The owner review sheet is `labels.json`: each real listing retains its supplied verdict and reason, while synthetic entries include a note naming the targeted criterion. Keep prompt versions immutable once a measured run has been recorded.

## Files

- `criteria.json`: ordered criteria read by the shared harness.
- `labels.json`: hand-authored per-criterion and overall labels.
- `splits.json`: fixed seed-42 train/dev/test membership; versioned prompts contain their chosen train examples directly. Production prompt v8 retains v7's five condensed train examples and 500-card floor, adding the curated-character rule without adding examples. V5 preserves the previous Java prompt's 11 examples, while v1-v4 contain the full 21-example train split used by the earlier eval harness.
- `<listing_id>.json`: immutable snapshots of production-shaped listing input.

## Production v8 evaluation

On 2026-12-21, production model `gpt-6-luna` with reasoning effort `none` was compared using three trials per listing and a majority vote per criterion. Both dev runs used the expanded 51-case split with unchanged existing labels and memberships.

| Prompt          | Split | Junk caught | Keepers kept | Criterion disagreements                       |
| --------------- | ----- | ----------- | ------------ | --------------------------------------------- |
| v7 (previous)   | dev   | 42/44       | 7/7          | 2, both `bulk_scale` on the new real listings |
| v8 (production) | dev   | 44/44       | 7/7          | 0                                             |
| v8 (production) | test  | 36/36       | 7/7          | 0                                             |

Prompt v8 rejected both new real listings in all three trials and retained all three new synthetic keepers in all three trials. The existing 46 dev fixtures had no criterion regressions. Prompt v8 was then evaluated once on the unchanged 43-case test split, again with three trials per listing: all seven criteria matched every label, with zero API or parsing errors across all runs. The existing 500-card, no-duplicates exact-pile fixture `s078` passed every criterion in every trial. The additional keepers are construction-labeled synthetic checks, not independent owner-reviewed evidence; the two real failures share a description and represent one observed failure pattern.

The prompt SHA-256 prefixes are `4b4f1028584d` (v7) and `aed0f5e8a412` (v8). Full records, including model reasoning, labels/split hashes, token usage, and latency, are stored locally in `runs/20261221-081839-gpt-6-luna-none-dev/`, `runs/20261221-081845-gpt-6-luna-none-dev/`, and `runs/20261221-082007-gpt-6-luna-none-test/`. Following this comparison, v8 was adopted as the production prompt and eval default; the production resource is byte-for-byte identical to the evaluated version.
