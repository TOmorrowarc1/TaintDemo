# taint.example.api

Description: User-facing singleton API for intra-procedural taint analysis. The public surface is a fluent builder on the `Analyzer` singleton: initialize with a binary path, declare sources and sinks by class/method/parameter, then call `run()`.

## 1. Analyzer (Singleton)

The only entry point for end users.

```java
Set<DataValue> tainted = Analyzer.init("target/classes")
    .source("taint.example.Foo", "bar", 0)
    .sink("taint.example.Foo", "bar", 1)
    .run();
```

Methods:

| Method | Returns | Description |
|---|---|---|
| `init(String path)` | `Analyzer` | Create a fresh repository, scan binaries at the given path, reset source/sink lists. |
| `init(Path path)` | `Analyzer` | Same with `Path` input. |
| `source(className, methodName, parameterIndex)` | `Analyzer` | Register a taint source (a method parameter). Fluent. |
| `sink(className, methodName, parameterIndex)` | `Analyzer` | Register a taint sink (a method parameter). Fluent. |
| `run()` | `Set<DataValue>` | Run intra-procedural analysis. Returns tainted sinks. |

Behavior:

- `init()` creates a new `SootUpIdRepository`, calls `initialize()`, and clears all registered sources/sinks.
- `source()` and `sink()` delegate to `SootUpIdRepository.registerSource/registerSink`, which locate the SootUp local variable for the given parameter and map it to a `ValueId`. Returns `DataValue` with the allocated id.
- `run()` determines the target method from the first registered sink, collects source/sink `ValueId`s, creates an `IntraproceduralAnalyzer`, and runs the worklist solver. Maps tainted `ValueId`s back to `DataValue`s.

## 2. DataValue

Immutable descriptor for a source or sink value.

Fields:
- `id` — `Ids.ValueId` (allocated during registration).
- `className` — fully qualified class name.
- `methodName` — method name.
- `parameterIndex` — zero-based parameter index.

Methods:
- `Ids.ValueId id()`, `boolean hasId()`
- `String className()`, `String methodName()`, `int parameterIndex()`
- `DataValue withId(Ids.ValueId newId)` — returns a copy with the given id.

## 3. AnalysisResult

Legacy id-based result container (retained for backward compatibility). The `Analyzer` API does not expose this type to users; it returns `Set<DataValue>` directly.

## 4. Design Notes

- The `Analyzer` singleton hides all SootUp and analysis internals.
- Sources and sinks are identified by class name, method name, and parameter index — no direct id manipulation required.
- Single-method (intra-procedural) analysis is the only supported scope.
- Cross-method invoke handling is conservative: if any argument is tainted, the invoke result is treated as tainted.
