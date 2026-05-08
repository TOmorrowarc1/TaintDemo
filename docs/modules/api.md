# taint.example.api

Description: User-facing configuration and execution contracts. The public surface is intentionally minimal: declare source and sink data values, then call `run()` to get an id-based result.

## Interface Overview

- `TaintAnalysis extends TaintConfiguration`
  - `TaintAnalysis addSource(DataValue source)`
  - `TaintAnalysis addSink(DataValue sink)`
  - `AnalysisResult run()`

- `DataValue`
  - `Ids.ValueId id()` (may be absent for user-declared values before allocation)
  - `boolean hasId()`
  - `String className()`
  - `String methodName()`
  - `int parameterIndex()`
  - `DataValue withId(Ids.ValueId id)`

- `AnalysisResult`
  - `boolean hasFlow()`
  - `Map<Ids.ValueId, DataValue> valuesById()`
  - `Map<Ids.ValueId, Set<Ids.ValueId>> sourceToSinkIds()`
  - `Map<Ids.ValueId, Set<Ids.ValueId>> sinkToSourceIds()`
  - `Set<Ids.ValueId> sourceIds()`
  - `Set<Ids.ValueId> sinkIds()`
  - `Optional<DataValue> value(Ids.ValueId id)`

## Result Semantics

The analysis result is id-based and bidirectional.

- `sourceToSinkIds()` answers which sinks are reachable from a source id.
- `sinkToSourceIds()` answers which sources can reach a sink id.
- `valuesById()` preserves the original data descriptions for both sources and sinks.

## Design Notes

- `DataValue` is the only public data carrier.
- The analysis engine allocates ids and keeps them in the result.
- The report layer can reconstruct human-readable answers from `AnalysisResult`.
