# Module Layout and Type System

This document describes the structure of the demo project.

## 1. Repository layout

- `src/main/java/taint/example/Main.java` — demo entry point
- `pom.xml` — Maven build definition
- `README.md` — user-facing overview and API summary
- `docs/Jimple.md` — SootUp and Jimple background notes
- `docs/Taint.md` — taint-analysis background notes
- `docs/Module.md` — module and architecture notes
- `docs/modules/` — per-package documentation

## 2. Package overview

The project is a single Maven module with four logical packages:

| Package | Role |
|---|---|
| `taint.example.api` | User-facing singleton (`Analyzer`) and data carriers (`DataValue`, `AnalysisResult`) |
| `taint.example.sootup` | SootUp adapter (`SootUpIdRepository`) implementing `AnalysisGraph` |
| `taint.example.analysis` | Taint engine: transfer function, worklist solver, postdominance |
| `taint.example` | Demo entry point (`Main`) |

### 2.1 `taint.example.api`

User-facing API surface. The `Analyzer` singleton is the only entry point:

```java
Set<DataValue> tainted = Analyzer.init("target/classes")
    .source("taint.example.Foo", "bar", 0)
    .sink("taint.example.Foo", "bar", 1)
    .run();
```

Types:

| Type | Description |
|---|---|
| `Analyzer` | Singleton: `init(path)`, `source(class, method, param)`, `sink(class, method, param)`, `run()` |
| `DataValue` | Immutable carrier: id, className, methodName, parameterIndex |
| `AnalysisResult` | Legacy id-based result (retained for backward compatibility) |

### 2.2 `taint.example.sootup`

Adapts SootUp to the `AnalysisGraph` interface. Owns all IR interaction:

| Type | Description |
|---|---|
| `SootUpIdRepository` | Implements `AnalysisGraph`; maps SootUp objects to stable ids |
| `Ids` | Record ids (`ClassId`, `MethodId`, `StmtId`, `ValueId`) with allocators |
| `ValueInfo` | Lightweight value metadata interface |
| `InvokeInfo` | Invoke-site metadata interface |
| `BranchInfo` | Branch-site metadata interface |
| `ReturnInfo` | Return-site metadata interface |

### 2.3 `taint.example.analysis`

Pure id-based taint engine with no SootUp dependency:

| Type | Description |
|---|---|
| `AnalysisGraph` | Interface the engine reads from |
| `FlowAnalyzer` | Interface: `init(methodId, sources, sinks)` → `analyzeResult()` |
| `IntraproceduralAnalyzer` | Worklist fixed-point solver implementing `FlowAnalyzer` |
| `CFGAnalyzer` | Postdominance tree (Cooper-Harvey-Kennedy) |
| `TransferFunction` | Per-statement taint propagation rules |
| `TaintLabel`, `ValueTaintState`, `WorklistState`, `PcToken`, `SafePostDominator` | Internal data types |

## 3. Type system split

The project uses two independent type systems that must not be conflated.

### 3.1 Program type system

Carried by Java bytecode and Jimple values:

- Primitive types (`int`, `boolean`, etc.)
- Reference types (classes, interfaces, arrays)
- `void`

Visible through SootUp's `Value.getType()` and method metadata. Used for parameter matching and value classification.

### 3.2 Taint abstract type system

Analysis-side state for tracking information flow:

- `TaintLabel`: `UNTAINT` | `TAINT`
- `PcToken`: implicit-flow marker scoped to a branch's postdominator
- `ValueTaintState`: combines data label + active pc-tokens

This is an abstract domain orthogonal to Java typing.

## 4. Data flow across layers

```
User
  │  Analyzer.init(path) / .source() / .sink() / .run()
  ▼
api.Analyzer
  │  calls SootUpIdRepository.registerSource/Sink
  │  creates IntraproceduralAnalyzer
  ▼
analysis.IntraproceduralAnalyzer (via FlowAnalyzer)
  │  reads AnalysisGraph (id-based, no SootUp types)
  │  runs worklist fixed-point
  ▼
analysis.TransferFunction / CFGAnalyzer
  │  reads AnalysisGraph for uses/defs/successors/branchInfo
  ▼
sootup.SootUpIdRepository (implements AnalysisGraph)
  │  maps SootUp Stmt/Value → stable ids
  │  returns id-based results
  ▼
SootUp (JavaView, Body, StmtGraph)
```

Key invariant: the analysis layer never imports or touches SootUp types. All communication goes through the `AnalysisGraph` interface using stable ids.

## 5. Source and sink registration

When the user calls `Analyzer.source(className, methodName, parameterIndex)`:

1. `SootUpIdRepository` finds the method by class and method name.
2. Scans the method body for identity statements binding `@parameterN` to a local variable.
3. Maps that local variable to a stable `ValueId` via `mapValue()`.
4. Returns a `DataValue` carrying the allocated id.

This ensures the registered `ValueId` is the **same** id that `usesOf()`/`defsOf()` will return during analysis, so taint propagation connects correctly.

## 6. Why this layout works

- The `Analyzer` singleton hides all internal machinery behind a fluent builder API.
- SootUp stays isolated as the binary IR backend behind `AnalysisGraph`.
- The taint engine is independent, testable with fake graphs, and operates purely on ids.
- The demo can grow incrementally (inter-procedural analysis, path reconstruction) without changing the `Analyzer` surface.
