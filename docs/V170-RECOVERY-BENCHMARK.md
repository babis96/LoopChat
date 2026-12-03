# V1.7 — Advanced recovery and benchmark baseline
Baseline: V1.6 build 47008190457 and Android QA 47008190378, 96/96 PASS.

## Implementation
- MissionRecovery validates the saved local plan's task identities, criterion coverage, budgets, start history, dependency graph and active batch identity. Unknown outcomes take priority over review. Validation does not authenticate external results or establish that a remote message was sent.
- Store new prepared prompts together with revision, action and SHA-256 digests of the prompt and serialized plan. Check on reopening. Preserve the exact prompt until the pending attempt resolves. Old active attempts without a checkpoint remain readable, with an explicit reconstruction warning.
- MissionStore rejects invalid reads and writes. The workspace provides read-only raw snapshot copying for quarantined records. No automatic replay or deletion. Restored/imported missions still require archive review.
- Eight new Android tests authored; expected total 104. Reference recovery inspector rerun: 19 targeted tests and 216 state combinations, zero failures.
- Existing storage cap remains 256000 characters, including the new prompt. Oversized projects fail before persistence rather than silently dropping history. Hashes detect accidental changes; they are not signatures or proof of authenticity.

## Benchmark
`node research/v2/work-benchmark.js` computes twelve fixture results from six synthetic grocery rows and compares each to a predefined expected result. The same deterministic solver is used for all methods. It is not a live LLM or Work benchmark.
| Method | Prompt handoffs | Result imports | Individual reviews | Logical interactions | Correct |
| --- | ---: | ---: | ---: | ---: | ---: |
| Plain one-shot | 1 | 0 | 12 | 13 | 12/12 |
| Sequential | 12 | 12 | 12 | 36 | 12/12 |
| Batch (wide) | 3 | 3 | 12 | 18 | 12/12 |
| Batch (chain) | 12 | 12 | 12 | 36 | 12/12 |
| Batch (waves) | 3 | 3 | 12 | 18 | 12/12 |

Logical interactions are accounting units, not actual screen taps. The plain one-shot baseline assumes the entire independent fixture can be solved in a single answer. Three malformed result variants were rejected by the reference batch validator. No measured latency, cost savings or comparative LLM quality claim.

## Remaining
No new paid API, subscription, provider automation, or independent execution environment. Actual phone restart/endurance and real chat delivery remain unverified. For V1.8, evaluate a compact one-shot work mode for low-complexity content tasks and compare it with the managed workspace on real tasks under identical conditions. Distinguish explicit user review, external evidence, and measured task completion. Full unattended operation is not established.
