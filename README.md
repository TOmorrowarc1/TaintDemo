# Taint Demo: SootUp-Based Scalar Taint Analysis

A small Java demo project for experimenting with **scalar taint analysis** on Java **program binaries** using **SootUp**.

This project is intended as a lightweight starting point for building a taint analysis engine that:

- loads compiled Java binaries from a user-specified folder
- inspects Java methods through SootUp's analysis model,
- tracks tainted scalar values through method bodies,
- detects whether tainted data can reach configured sink points,
- supports a simple user API with chainable `source()` and `sink()` style configuration.

The project is deliberately minimal and does **not** require source code rewriting. The user only needs to place compiled program binaries in the designated input folder and run the analysis from the Java project.

---

## Core idea

The analysis engine is built around two fundamental concepts:

1. **Sources**
   - Entry points where sensitive data originates.
   - Identified by:
     - class name,
     - method name,
     - parameter index (or `return` for return value).
   - Examples:
     - User input parameter in `com.example.App.processInput(String data)`
     - Return value of `com.example.Service.readPassword()`
     - All `java.lang.String` type values anywhere in the program.

2. **Sinks**
   - Observation or operation points where sensitive data should not leak.
   - Identified by:
     - class name,
     - method name,
     - parameter index (incoming flow) or `return` (outgoing flow).
   - Examples:
     - A parameter to `java.io.FileWriter.write(String)`
     - Return value of `com.example.API.publishToWeb()`
     - An argument passed to a logging framework.

The engine tracks whether tainted data originating from any source can reach any sink through the program's data-flow paths.

---

## User-facing API

The current API is id-based and minimal:

```java
TaintAnalysis engine = ...;
engine.addSource(new Ids.ValueId(1));
engine.addSink(new Ids.ValueId(2));
AnalysisResult result = engine.run();
```

### API meaning

#### `TaintAnalysis.addSource(Ids.ValueId source)`
Marks a value id as a source for the current analysis run.

#### `TaintAnalysis.addSink(Ids.ValueId sink)`
Marks a value id as a sink for the current analysis run.

#### `TaintAnalysis.run()`
Runs the analysis and returns an `AnalysisResult`.

### Meaning of ids

The demo currently assumes source and sink ids are already known within a single method.
Cross-method resolution is intentionally out of scope.

---

## Typical usage flow

The intended workflow is:

1. Build the project binaries.
2. Resolve the relevant ids for the current method.
3. Register source ids.
4. Register sink ids.
5. Run the analysis.
6. Inspect which sinks are tainted.

### Example

```java
TaintAnalysis analysis = ...;
AnalysisResult result = analysis.run();
```

The result object exposes:
- whether any configured sink was tainted,
- which configured sinks are tainted,
- the tainted sink ids and the preserved id-to-value mapping.

---

## Project layout

This repository currently follows a small Maven layout with design notes grouped under `docs/`:

- `src/main/java/taint/example/Main.java` — demo entry point
- `pom.xml` — Maven build definition
- `docs/Jimple.md` — notes about SootUp and Jimple IR
- `docs/Taint.md` — notes about taint analysis concepts
- `docs/Module.md` — notes about module layout and type system

The project is intentionally small so that the taint engine can be added incrementally.

---

## SootUp integration

SootUp provides the foundation for analyzing compiled Java:

- resolving classes and methods,
- extracting method bodies in Jimple IR,
- exposing statement graphs for taint propagation analysis.
  
For more APIs and details on SootUp, see the `docs/Jimple.md` notes.

---

## Analysis model

This demo focuses on **scalar taint analysis** within a single method — tracking taint through:

- locals, parameters, and return values,
- direct assignments and simple expressions,
- method calls treated conservatively as tainted when their arguments are tainted.

It supports:

- taint introduction from sources,
- propagation through assignments and returns,
- sink detection when tainted values arrive at configured sinks.

To keep the project lightweight, it does **not** currently support:

- field-sensitive object tracking,
- alias and heap analysis,
- complex interprocedural summaries,
- reflection modeling,
- framework-specific callbacks.

For a fuller description of the intended layout and type split, see `docs/Module.md`.

