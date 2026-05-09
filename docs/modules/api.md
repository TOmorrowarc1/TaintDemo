# taint.example.api

Description: User-facing configuration and execution contracts. The public surface is intentionally minimal: declare source and sink values, then call `run()` to get a sink-taint result.

## 1. Interface Overview

### TaintAnalysis
- Interface for configuring and running taint analysis.
- Methods:
  - `TaintAnalysis addSource(Ids.ValueId source)` — register a taint source.
  - `TaintAnalysis addSink(Ids.ValueId sink)` — register a taint sink.
  - `AnalysisResult run()` — execute analysis and return results.

### AnalysisResult
- Immutable, id-based, sink-oriented result.
- Constructor takes: `valuesById`, `sourceIds`, `sinkIds`, `taintedSinkIds`.
- All collections are frozen (unmodifiable).
- Methods:
  - `boolean hasFlow()` — true if any sink is tainted.
  - `Map<Ids.ValueId, DataValue> valuesById()` — registered values keyed by id.
  - `Set<Ids.ValueId> sourceIds()` — configured source ids.
  - `Set<Ids.ValueId> sinkIds()` — configured sink ids.
  - `Set<Ids.ValueId> taintedSinkIds()` — subset of sinks determined to be tainted.
  - `Optional<DataValue> value(Ids.ValueId id)` — lookup a single value.
  - `boolean sinkIsTainted(Ids.ValueId sinkId)` — check one sink.

### DataValue
- Immutable descriptor for a source or sink value.
- Fields:
  - `id` — nullable `Ids.ValueId` (absent before allocation).
  - `className` — fully qualified class name.
  - `methodName` — method name.
  - `parameterIndex` — zero-based parameter index.
- Constructors:
  - `DataValue(className, methodName, parameterIndex)` — no id.
  - `DataValue(id, className, methodName, parameterIndex)` — with id.
- Methods:
  - `Ids.ValueId id()`, `boolean hasId()`, `String className()`, `String methodName()`, `int parameterIndex()`.
  - `DataValue withId(Ids.ValueId newId)` — returns a copy with the given id.

## 2. Result Semantics

- `taintedSinkIds()` answers which configured sinks were determined to be tainted.
- `sinkIsTainted(sinkId)` checks one sink at a time.
- `sourceIds()` and `sinkIds()` preserve the configured ids for display and lookup.
- `valuesById()` preserves the original `DataValue` descriptions for configured ids.
- `hasFlow()` is a convenience shortcut for `!taintedSinkIds().isEmpty()`.

## 3. Design Notes

- The analysis engine produces a sink-oriented result rather than source-sink pair tracking.
- Single-method (intra-procedural) analysis is the only supported scope in the current implementation.
- Cross-method invoke handling is conservative: if any argument is tainted, the invoke result is treated as tainted.
- The report layer (`taint.example.report`) reconstructs human-readable answers from `AnalysisResult`.
