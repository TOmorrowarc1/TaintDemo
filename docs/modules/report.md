# taint.example.report

Description: The report layer turns an `AnalysisResult` into queryable answers using `DataValue` objects instead of raw ids.

## 1. Interface Overview

### TaintReport
- Constructed from an `AnalysisResult`.
- Immutable wrapper that translates id-based results into `DataValue`-based queries.

Methods:

| Method | Return Type | Description |
|---|---|---|
| `analysisResult()` | `AnalysisResult` | Returns the underlying result. |
| `hasFlow()` | `boolean` | True if any sink is tainted. |
| `sources()` | `Set<DataValue>` | All configured sources (resolved via `valuesById`). |
| `sinks()` | `Set<DataValue>` | All configured sinks (resolved via `valuesById`). |
| `taintedSinks()` | `Set<DataValue>` | Subset of sinks that are tainted. |
| `sinkIsTainted(DataValue)` | `boolean` | Check if a specific sink is tainted (returns false for null or missing id). |

## 2. Resolution Mechanism

Each `DataValue`-returning method iterates the corresponding id set from `AnalysisResult` and resolves each `Ids.ValueId` via `AnalysisResult.value(id)`. If a `DataValue` is present in `valuesById()`, it is included in the result set. This means:

- Only source/sink ids that were registered with a `DataValue` in `valuesById()` appear in `sources()`/`sinks()`/`taintedSinks()`.
- Unresolvable ids are silently skipped.

## 3. Purpose

The report layer answers practical taint-analysis questions without exposing id-level details:

- Does any flow exist?
- Which configured sinks were tainted?
- Is a particular sink tainted?

It reconstructs readable answers from the id-based `AnalysisResult` without depending on IR internals.
