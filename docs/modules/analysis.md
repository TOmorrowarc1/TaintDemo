# taint.example.analysis

Description: The analysis engine owns taint semantics. It reads a read-only statement graph from the backend and runs data-flow solving over `id -> taint` state.

## 1. Responsibility Boundaries

- `sootup` adapter responsibilities:
  - Provide read-only structural information (statement kind, use-def, successor edges, call-argument relations).
  - Anchor objects with stable ids (`ValueId`, `StmtId`) and do not implement taint semantics in this layer.
- `analysis` engine responsibilities:
  - Define and implement transfer functions.
  - Manage taint state, implicit flow, and fixed-point iteration.
  - Produce source-to-sink results.

## 2. Core State Model

- `valueTaint: Map<ValueId, LabelSet>`
  - `LabelSet` stores source-label sets (not a single boolean).
- `pcTokens: Set<PcToken>`
  - Represents active control-dependence context (for implicit flow).

Suggested `PcToken` fields:
- `originStmtId`: which branch statement created the token.
- `labels`: taint source-labels from the branch condition.
- `endStmtId`: where control influence ends, typically `ipdom(originStmtId)`.

At a program point, `pcTaint` is the union of `labels` from all active tokens.

## 3. Statement Types and Minimum Handling Set

Recommended first-phase coverage:
- `IDENTITY`
- `ASSIGN`
- `INVOKE`
- `RETURN` / `RETURN_VOID`
- `IF`
- `GOTO`
- `SWITCH`
- `OTHER` (fallback)

`IDENTITY/ASSIGN/INVOKE/RETURN` drive data propagation, while `IF/GOTO/SWITCH` drive CFG state propagation.

## 4. Transfer Function Rules Summary

- `IDENTITY`
  - If the parameter position matches a source, assign taint labels to `def`.
- `ASSIGN`
  - `out[def] = taint(uses) U pcTaint`.
- `INVOKE`
  - First perform sink-hit detection (argument taint + policy).
  - Then propagate taint to return/alias positions via summary or conservative rules.
  - Optionally include `pcTaint` in return propagation (conservative mode).
- `RETURN`
  - Emit return-taint summary for call-site merging.
- `IF/SWITCH`
  - Compute `condTaint`.
  - If non-empty, create `PcToken(origin, condTaint, ipdom(origin))` and propagate to successors.

## 5. Implicit Flow and Token Management

- Do not use a global boolean switch.
- Use composable token sets that can expire independently.
- Before each statement transfer, remove tokens where `endStmtId == currentStmtId`.
- Include current `pcTaint` during assignment/call/return propagation.

This correctly handles:
- nested branches
- multi-branch joins
- deactivation after control-dependence scope ends (avoids over-tainting)

## 6. Fixed-Point Solving (Loops and Back Edges)

- Run worklist iteration on `StmtGraph`:
  1. Initialize `IN/OUT` state for each statement.
  2. Repeatedly apply transfer.
  3. Merge `OUT` into successors' `IN`.
  4. Re-enqueue successors when state changes.
- Convergence criterion: all `IN/OUT` states stop changing.

This naturally covers `for/while` back edges.

## 7. `ipdom` Notes

- `ipdom` is a post-dominator analysis result, not taint logic itself.
- It is valid on statement-level CFGs.
- If the backend does not expose it directly, compute immediate post-dominators in the adapter layer from `StmtGraph`.

## 8. Implementation Path (V1)

1. Start with intraprocedural handling: `IDENTITY/ASSIGN/IF/GOTO/SWITCH/RETURN`.
2. Add conservative `INVOKE` summaries (`arg -> ret`).
3. Add interprocedural summary iteration and finer call semantics.

This path secures core correctness first, then incrementally improves precision.