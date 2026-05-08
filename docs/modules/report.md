# taint.example.report

Description: The report layer turns an `AnalysisResult` into answers that the user can query directly.

## Interface Overview

- `TaintReport`
  - construct from `AnalysisResult`
  - `boolean hasFlow()`
  - `Set<DataValue> sources()`
  - `Set<DataValue> sinks()`
  - `Set<DataValue> sinksOf(DataValue source)`
  - `Set<DataValue> sourcesOf(DataValue sink)`
  - `boolean reaches(DataValue source, DataValue sink)`
  - `int pairCount()`

## Purpose

The report layer answers the practical taint-analysis questions:

- Does any flow exist?
- Which sources reach which sinks?
- How many source-sink pairs were found?

It reconstructs readable answers from the id-based `AnalysisResult` without depending on IR details.