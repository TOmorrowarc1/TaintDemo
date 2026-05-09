# Taint Demo: SootUp-Based Scalar Taint Analysis

A small Java demo project for experimenting with **scalar taint analysis** on Java **program binaries** using **SootUp**.

This project is intended as a lightweight starting point for building a taint analysis engine that:

- loads compiled Java binaries from a user-specified folder
- inspects Java methods through SootUp's analysis model
- tracks tainted scalar values through method bodies
- detects whether tainted data can reach configured sink points
- supports a fluent builder API with chainable `source()` and `sink()` calls

The project is deliberately minimal and does **not** require source code rewriting. The user only needs to place compiled program binaries in the designated input folder and run the analysis.

---

## User-facing API

The `Analyzer` singleton is the only entry point:

```java
Set<DataValue> tainted = Analyzer.init("target/classes")
    .source("taint.example.samples.Sum", "add", 0)  // parameter 0 is a source
    .sink("taint.example.samples.Sum", "add", 1)    // parameter 1 is a sink
    .run();

for (DataValue sink : tainted) {
    System.out.println("Tainted sink: " + sink.methodName()
        + " parameter " + sink.parameterIndex());
}
```

### API methods

| Method | Description |
|---|---|
| `Analyzer.init(String path)` | Load compiled binaries from the given path. Resets state. |
| `Analyzer.init(Path path)` | Same with `Path` input. |
| `.source(className, methodName, parameterIndex)` | Register a method parameter as a taint source. Fluent. |
| `.sink(className, methodName, parameterIndex)` | Register a method parameter as a taint sink. Fluent. |
| `.run()` | Run intra-procedural analysis. Returns `Set<DataValue>` of tainted sinks. |

Sources and sinks are identified by class name, method name, and zero-based parameter index. The engine resolves these to actual Jimple local variables via SootUp, so taint propagation connects correctly.

---

## Project layout

```
src/main/java/taint/example/
  api/          Analyzer, DataValue, AnalysisResult
  sootup/       SootUpIdRepository (implements AnalysisGraph)
  analysis/     FlowAnalyzer, IntraproceduralAnalyzer, TransferFunction, CFGAnalyzer
  Main.java     Demo entry point

src/test/java/taint/example/
  sootup/       SootupGoldenTest
  analysis/     IntraproceduralAnalyzerTest, CFGAnalyzerTest, FakeAnalysisGraph
  samples/      Test target classes (Sum)

docs/
  Jimple.md     SootUp and Jimple background
  Taint.md      Taint analysis concepts
  Module.md     Module and architecture notes
  modules/      Per-package documentation
```

---

## SootUp integration

SootUp provides the foundation for analyzing compiled Java:

- resolving classes and methods
- extracting method bodies in Jimple IR
- exposing statement graphs for taint propagation analysis

The `SootUpIdRepository` adapter maps SootUp objects (methods, statements, values) to stable numeric ids. The analysis engine operates exclusively on these ids and never touches SootUp types directly.

For more details, see `docs/Jimple.md`.

---

## Analysis model

This demo focuses on **scalar taint analysis** within a single method — tracking taint through:

- locals, parameters, and return values
- direct assignments and simple expressions
- method calls treated conservatively (tainted if any argument is tainted)
- implicit flow through conditional branches (pc-taint tokens)

It supports:

- taint introduction from sources
- propagation through assignments and branches
- sink detection when tainted values reach configured sinks

It does **not** currently support:

- field-sensitive object tracking
- alias and heap analysis
- complex interprocedural summaries
- reflection modeling
- framework-specific callbacks

For architecture details, see `docs/Module.md`.
