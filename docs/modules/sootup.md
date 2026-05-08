# taint.example.sootup

Description: Compact adapter contracts for the SootUp backend. The package now exposes a minimal id-anchored view focused on the data the analysis actually needs: ids, CFG edges, and use/def queries. Semantic details (invokes, branches, returns) are provided via optional lightweight info views and a control-dependence extension for precise implicit-flow handling.

## Interface Overview (minimal core)

- `IdRepository` — id-centric manager exposing flat, efficient id-based queries:
  - `String inputLocation()`
  - `List<Ids.MethodId> allMethods()`
  - `Optional<Ids.MethodId> findMethod(Ids.MethodId)`
  - `Optional<Ids.MethodId> findMethod(String className, String methodName, String subSignature)`
  - `Optional<Ids.ClassId> classOf(Ids.MethodId)`
  - `List<Ids.StmtId> statementsOf(Ids.MethodId)`
  - `Ids.StmtId entryOf(Ids.MethodId)`
  - `List<Ids.StmtId> predecessors(Ids.StmtId)`
  - `List<Ids.StmtId> successors(Ids.StmtId)`
  - `List<Ids.ValueId> usesOf(Ids.StmtId)`
  - `List<Ids.ValueId> defsOf(Ids.StmtId)`
  - `Optional<ValueInfo> valueInfo(Ids.ValueId)`
  - `Optional<InvokeInfo> invokeInfo(Ids.StmtId)`
  - `Optional<BranchInfo> branchInfo(Ids.StmtId)`
  - `Optional<ReturnInfo> returnInfo(Ids.StmtId)

## Semantic extension interfaces (optional)

- `ValueInfo` — minimal value metadata: id, optional typeName, isConstant, isParameter.
- `InvokeInfo` — resolved callee id (optional), argument ids, optional receiver id.
- `BranchInfo` — conditionUses(), branchTargets(), helper `isSwitchLike()`.
- `ReturnInfo` — optional returned value id.

## Registration & ID Allocation

 `SourceSinkInitializer` (optional) — allows the analysis layer to coordinate id allocation for sources and sinks and initialize the adapter view. Adapter may implement this to ensure stable id mapping across the entire analysis session.

## Why this contract

 Adapter may optionally implement `SourceSinkInitializer` to coordinate id assignment with the analysis layer at startup.
- Analysis gets exactly what it needs: use/def, CFG edges, value types, and optional semantic views when available.
- Control-flow analysis (ipdom, postdominance) is responsibility of the analysis layer, not sootup. This keeps sootup focused on raw IR representation.

## Design rationale

- sootup exposes only the raw CFG edges (predecessors/successors) and metadata (uses/defs, value info, optional invoke/branch/return info).
- The analysis layer computes higher-level properties (like immediate postdominators) using the CFG as needed.
- Adapter may optionally implement `SourceSinkRegistrar` to coordinate id assignment with the analysis layer at startup.

## Migration notes

- Old fine-grained `StmtView`, `ValueView`, `InvokeView`, and `StmtKind` were removed in favor of id-based queries and optional info views.
- `ControlDependenceProvider` was removed; control-flow analysis (ipdom, etc.) is now part of the analysis layer's `CfgAnalyzer`.
- Adapters must map SootUp objects to stable ids and implement `IdRepository` methods.
