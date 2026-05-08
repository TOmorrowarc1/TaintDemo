# taint.example.analysis

Description: The analysis engine owns taint semantics and control-flow propagation. It reads a read-only id-based program view from the sootup adapter and runs fixed-point data-flow solving.

## 1. Responsibility Boundaries

- `sootup` adapter:
  - Provide raw CFG edges (predecessors, successors).
  - Expose use/def queries, value metadata, optional invoke/branch/return info.
  - Maintain stable id mapping for all values and statements.
- `analysis` engine:
  - Define taint labels and implicit-flow tokens.
  - Implement transfer functions per statement type.
  - Compute control-flow analysis (ipdom) from the CFG.
  - Run worklist fixed-point iteration.
  - Detect sources and sinks, produce AnalysisResult.

## 2. Core Data Structures

### TaintLabel
- Simple enum: `UNTAINT` | `TAINT`.
- Used to track explicit data taint.

### PcToken
- Represents a control-dependent taint context.
- Fields:
  - `conditionStmtId`: which if/switch statement created it.
  - `conditionUses`: which values in the condition are tainted.
  - `ipdom`: immediate post-dominator (scope endpoint).
- Expires when reaching ipdom.

### ValueTaintState
- Per-value taint state combining explicit and implicit flows.
- Holds:
  - `dataLabel`: TaintLabel (TAINT or UNTAINT) for explicit data flow.
  - `pcTokens`: Set of active PcToken tokens for implicit flows.
- `isTaint()` returns true if either label is TAINT or pcTokens is non-empty.

### WorklistState
- State at a given statement: maps each value to its ValueTaintState.
- Used during worklist iteration to detect convergence.
- Supports merge for combining incoming states from multiple predecessors.

### CfgAnalyzer
- Control-flow utilities for computing ipdom (immediate post-dominators).
- Caches idom results per method.
- Used by transfer function to define pc-token scopes.

### TransferFunction
- Applies taint propagation rules for a single statement.
- Rules:
  - **Use-def**: Propagate dataLabel from uses to defs.
  - **Branch (if/switch)**: If condition is tainted, create PcToken and propagate until ipdom.
  - **Implicit flow**: Merge expired pc-tokens into data taint at ipdom.
  - **Invoke (stub-based)**: Simple conservative handling (placeholder for future inter-proc).

### IntraproceduralAnalyzer
- Runs worklist fixed-point algorithm over a single method's CFG.
- Initializes sources as tainted values.
- Iteratively applies transfer function until convergence.
- Returns map from each statement to its final taint state.

## 3. Algorithm: Worklist Fixed-Point

1. Initialize all statements with empty taint state.
2. Mark entry statement with initial tainted values (sources).
3. Worklist := {entry}.
4. While worklist not empty:
   - Pop stmt s.
   - Compute newState = transfer(s, currentState).
   - If newState != currentState, update and enqueue successors.
5. Return final statement states.

Convergence: Loop terminates when all states stabilize (no more changes).

## 4. Implicit Flow (pc-Taint) Semantics

- When entering a conditional branch with tainted condition:
  - Create PcToken(conditionStmt, conditionUses, ipdom(conditionStmt)).
  - Propagate token to all definitions within the branch scope.
- When reaching ipdom:
  - Any value carrying expired tokens merges those tokens as data-taint.
  - Remaining tokens continue to propagate to subsequent branches.
- Benefit: Handles nested conditionals and multi-way branches correctly.

## 5. Source and Sink Detection

- **Sources**: User declares via API (see api.md), adapter assigns ids via SourceSinkInitializer.
- **Sink Detection**: During transfer, check `arguments()` of invoke stmts; if tainted, record source-sink pair.
- **Result**: AnalysisResult maps source ids to sink ids.

## 6. Implementation Status

- **Implemented**:
  - TaintLabel, PcToken, ValueTaintState, WorklistState.
  - CfgAnalyzer (ipdom computation).
  - TransferFunction (basic use-def, pc-token, branch handling).
  - IntraproceduralAnalyzer (worklist fixed-point).
- **Next steps**:
  - Finalize FlowAnalyzer to orchestrate registration, intra-proc analysis, and sink detection.
  - Add stub-based or inter-procedural invoke handling.
  - Test with a simple example program.

## 7. Future Extensions

- Inter-procedural: Method summaries and bottom-up analysis.
- Precise call resolution: Use resolved callee info from adapter.
- Path reconstruction: Track stmt sequences leading to sinks.