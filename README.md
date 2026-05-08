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

The intended API is builder-based and chainable:

```java
TaintAnalysis engine = TaintAnalysis.builder()
    .addSource(Source.methodParameter("com.example.App", "processData", 0))
    .addSource(Source.methodReturn("com.example.User", "getName"))
    .addSink(Sink.methodParameter("java.io.FileWriter", "write", 0))
    .addSink(Sink.methodReturn("com.example.API", "publishToWeb"))
    .build();
```

### API meaning

#### `TaintAnalysis.builder()`
Creates a new analysis configuration builder.

#### `.addSource(Source.methodParameter(className, methodName, index))`
Marks a parameter of a method as a taint source.

- `className`: fully qualified class name
- `methodName`: the method name
- `index = 0`: the first parameter
- useful for user inputs, network data, external reads, etc.

Example:
- `Source.methodParameter("com.example.App", "processData", 0)`

#### `.addSource(Source.methodReturn(className, methodName))`
Marks the return value of a method as a taint source.

- Useful for methods that read sensitive data (e.g., password readers, file readers).

Example:
- `Source.methodReturn("com.example.Security", "readPassword")`

#### `.addSource(Source.type(typeName))`
Marks all values of a specific type as tainted.

Example:
- `Source.type("java.lang.String")`

This means every `String` encountered by the analysis can be treated as a source.

#### `.addSink(Sink.methodParameter(className, methodName, index))`
Marks a parameter of a method as a sink.

- Detects whether tainted data flows into this parameter.

Example:
- `Sink.methodParameter("java.io.FileWriter", "write", 0)`

#### `.addSink(Sink.methodReturn(className, methodName))`
Marks the return value of a method as a sink.

- Detects whether tainted data escapes through this return value.

Example:
- `Sink.methodReturn("com.example.API", "publishToWeb")`

#### `.build()`
Creates the configured `TaintAnalysis` instance.

---

## Typical usage flow

The intended workflow is:

1. Build the project binaries.
2. Place the compiled application under the configured binary folder.
3. Identify and register all taint sources (entry points of sensitive data).
4. Identify and register all taint sinks (observation or leakage points).
5. Run the analysis to detect source-to-sink flows.
6. Inspect the reported taint paths and statistics.

### Example

```java
TaintAnalysis analysis = TaintAnalysis.builder()
    .addSource(Source.methodParameter("com.example.App", "processInput", 0))
    .addSource(Source.methodReturn("com.example.User", "getPassword"))
    .addSink(Sink.methodParameter("java.io.FileWriter", "write", 0))
    .addSink(Sink.methodReturn("com.example.API", "sendToRemote"))
    .build();

AnalysisResult result = analysis.run();
```

The result object exposes:
- whether any source-to-sink flow was detected,
- which sources reached which sinks (pair-only; the current public API records source/sink ids and mappings but does not reconstruct statement-level paths),
- summary statistics (number of flows, methods involved, etc.).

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

This demo focuses on **scalar taint analysis** — tracking taint through:

- locals, parameters, and return values,
- direct assignments and simple expressions,
- method calls (propagation through call boundaries).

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

