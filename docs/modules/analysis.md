# taint.example.analysis

Description: The analysis engine owns taint semantics and control-flow propagation. It reads a read-only id-based program view through the `AnalysisGraph` interface and runs fixed-point data-flow solving.

## 1. Responsibility Boundaries

- **sootup adapter** (implements `AnalysisGraph`):
  - Provide raw CFG edges (predecessors, successors).
  - Expose use/def queries, value metadata, optional invoke/branch/return info.
  - Maintain stable id mapping for all values and statements.
- **analysis engine**:
  - Define taint labels and implicit-flow tokens.
  - Implement transfer functions per statement type.
  - Compute control-flow analysis (postdominance, ipdom) from the CFG.
  - Run worklist fixed-point iteration.
  - Maintain sink-oriented results for a single method.

## 2. Core Types

### AnalysisGraph
- Interface decoupling the analysis layer from any specific IR backend.
- Methods:
  - `allMethods()`, `findMethod(className, methodName, subSignature)`
  - `statementsOf(methodId)`, `entryOf(methodId)`
  - `successors(stmtId)`, `predecessors(stmtId)`
  - `usesOf(stmtId)`, `defsOf(stmtId)`
  - `invokeInfo(stmtId)`, `branchInfo(stmtId)`, `returnInfo(stmtId)`
  - `inputLocation()`

### TaintLabel
- Simple enum: `UNTAINT` | `TAINT`.
- `isTaint()` returns true for `TAINT`.
- `merge(other)` returns `TAINT` if either operand is `TAINT`.

### SafePostDominator
- Sealed interface representing an effective postdominating point in the CFG.
- Two implementations:
  - `StmtPostDom` — wraps a real `Ids.StmtId`.
  - `MethodExitPostDom` — singleton representing virtual method exit.
- Factory methods: `SafePostDominator.statement(StmtId)`, `SafePostDominator.methodExit()`.
- Used by `PcToken` to define scope boundaries without exposing CFG-internal virtual exit nodes.

### PcToken
- Represents a control-dependent taint context created by a conditional branch.
- Fields:
  - `conditionStmtId`: the branch statement that created the token.
  - `conditionUses`: which values in the condition are tainted.
  - `scopeEnd`: `SafePostDominator` marking where this token expires.
- `scopeEnded(currentLocation)` returns true when `currentLocation` equals `scopeEnd`.

### ValueTaintState
- Per-value taint state combining explicit and implicit flows.
- Fields:
  - `dataLabel`: `TaintLabel` (`TAINT` or `UNTAINT`) for explicit data flow.
  - `pcTokens`: `Set<PcToken>` for active implicit-flow tokens.
- `isTaint()` returns true if `dataLabel` is `TAINT` **or** `pcTokens` is non-empty.
- `merge(other)` unions pc-tokens and merges data labels.
- Static factories: `taint()`, `untaint()`, `ofData(label)`.

### WorklistState
- State at a given statement: wraps a `StmtId` and a `Map<ValueId, ValueTaintState>`.
- `stateOf(valueId)` returns the taint state, defaulting to `untaint()`.
- `setState(valueId, state)` updates a single value's state.
- `merge(other)` unions all value states (join semilattice).
- `equals`/`hashCode` used for fixpoint convergence detection.

### CFGAnalyzer
- Computes postdominance and immediate postdominators (ipdom) for a single method.
- Constructed with `AnalysisGraph` + `Ids.MethodId`.
- Key methods:
  - `immediatePostDominator(stmtId)` → `Optional<StmtId>` (empty for return/throw/unreachable).
  - `effectivePostDominator(stmtId)` → `SafePostDominator` (statement or method-exit marker).
  - `allStatements()`, `entry()`.
- Internally builds a `PostdomTree` once (lazy, thread-safe via double-checked locking).
- Algorithm: Cooper-Harvey-Kennedy on the reversed CFG with a virtual exit node.

### TransferFunction
- Applies taint propagation rules for a single statement.
- Constructed with `AnalysisGraph` + `CFGAnalyzer`.
- `transfer(stmtId, inState)` → `WorklistState`.
- Rules applied in order:
  1. **Use-def propagation**: If any use is tainted, propagate taint (including accumulated pc-tokens) to all defs.
  2. **Branch pc-token creation**: If the statement is a branch (`branchInfo` present) and its condition uses tainted values, create a `PcToken` scoped to `effectivePostDominator(stmt)` and attach it to all defs.
  3. **Pc-token expiration**: For each value, check if any active pc-token's scope ends at the current statement's effective postdominator. Expired tokens are removed and converted to data-taint (`TAINT`).

### IntraproceduralAnalyzer
- Implements `FlowAnalyzer`.
- Runs worklist fixed-point algorithm over a single method's CFG.
- Lifecycle:
  - `init(methodId, sources, sinks)` — sets up `CFGAnalyzer`, `TransferFunction`, initial taint state, and worklist.
  - `analyzeResult()` — triggers analysis on first call (lazy), returns `AnalysisResult`.
- Worklist algorithm:
  1. Initialize all statements with empty taint state; mark entry with initial tainted values.
  2. Seed worklist with entry statement.
  3. While worklist not empty: pop stmt, apply transfer, if state changed update and enqueue successors.
  4. After convergence, collect tainted sinks from final statement states.

### FlowAnalyzer
- Interface contract for the analysis layer.
- Methods:
  - `init(Ids.MethodId methodId, Set<Ids.ValueId> sources, Set<Ids.ValueId> sinks)`
  - `Set<Ids.ValueId> analyzeResult()` — returns the set of tainted sink ids.

## 3. Algorithm: Worklist Fixed-Point

1. Initialize all statements with empty taint state.
2. Seed entry with initial taint as boundary input (sources).
3. Worklist := {entry}.
4. While worklist not empty:
   - Pop stmt `s`.
   - For entry: merge initial taint into input state before transfer.
   - Compute `newState = transfer(s, inputState)`.
   - If `newState != currentState`, update `s` and for each successor `t`:
     - Merge `newState` into `t`'s current state.
     - If `t`'s state changed, enqueue `t`.
5. Return set of tainted sinks.

Convergence: loop terminates when all states stabilize (monotone framework over finite lattice).

## 4. Implicit Flow (pc-Taint) Semantics

- When entering a conditional branch with a tainted condition:
  - Create `PcToken(conditionStmt, taintedConditionUses, effectivePostDom(conditionStmt))`.
  - Attach token to all definitions produced at the branch statement.
- When processing a statement that IS the scope end (postdominator):
  - Any value carrying an expired token has that token removed.
  - The expired pc-taint is converted to data-taint (`TAINT`).
- Nested conditionals: inner tokens expire at inner postdominators; outer tokens continue propagating until their own scope ends.

## 5. Source and Sink Detection

- **Sources**: configured via `init()` as a set of `ValueId`s that start tainted at method entry.
- **Sink detection**: after analysis, a configured sink is tainted if any `WorklistState` in the method marks that `ValueId` as tainted.
- **Result**: `analyzeResult()` returns `Set<Ids.ValueId>` — the subset of configured sinks that are tainted.

## 6. Implementation Status

- **Implemented**:
  - `AnalysisGraph` interface.
  - `TaintLabel`, `PcToken`, `SafePostDominator`, `ValueTaintState`, `WorklistState`.
  - `CFGAnalyzer` (postdominance tree with Cooper-Harvey-Kennedy algorithm).
  - `TransferFunction` (use-def propagation, branch pc-token creation, pc-token expiration).
  - `IntraproceduralAnalyzer` (worklist fixed-point with lazy analysis trigger).
  - `FlowAnalyzer` interface.
- **Next steps**:
  - Inter-procedural analysis with method summaries.
  - Precise call resolution using `InvokeInfo.resolvedCallee()`.
  - Path reconstruction for taint flows.
