# Module Layout and Type System

This document describes the intended structure of the demo after moving the background notes into the `docs/` directory.

## 1. Repository layout

The repository is intentionally small, but it now has a clearer separation between code and design notes:

- `src/main/java/taint/example/Main.java` — demo entry point
- `pom.xml` — Maven build definition
- `README.md` — user-facing overview and API summary
- `docs/Jimple.md` — SootUp and Jimple background notes
- `docs/Taint.md` — taint-analysis background notes
- `docs/Module.md` — module and architecture notes

This keeps the implementation path short while moving the larger design discussion into `docs/`.

## 2. Recommended logical modules

The current repository is still a single Maven module, but the code can be organized into logical packages so that a later split into real submodules remains easy.

### 2.1 API package

This package should expose the user-facing builder API:

- `TaintAnalysis`
- `Source`
- `Sink`
- `AnalysisResult`
- `TaintFlow`

Responsibilities:

- define the fluent configuration surface
- keep source and sink declarations stable
- hide SootUp implementation details from users

### 2.2 Model package

This package should hold analysis-domain concepts:

- source kinds
- sink kinds
- taint labels
- flow descriptions
- result summaries

Responsibilities:

- represent analysis intent
- store taint metadata independently of the IR
- support serialization or reporting later

### 2.3 SootUp adapter package

This package should adapt the SootUp binary-analysis model into the taint engine:

- `View`
- `SootClass`
- `SootMethod`
- `Body`
- `StmtGraph`
- `Stmt`
- `Value`

Responsibilities:

- load compiled binaries from the configured folder
- resolve classes and methods
- extract bodies and statements
- normalize IR details for the analysis core

### 2.4 Analysis package

This package should implement the actual propagation logic:

- source matching
- statement interpretation
- propagation through assignments
- return-value flow
- sink detection
- fixed-point iteration over control flow

Responsibilities:

- track taint state
- compute reachable flows
- produce a result object with paths and statistics

### 2.5 Reporting or demo package

This package can keep the sample entry point and simple output formatting:

- `Main`
- console reporting
- debug printing

Responsibilities:

- provide a runnable demo
- help validate the analysis logic quickly
- stay lightweight and replaceable

## 3. Type system split

The project uses two different type systems, and keeping them separate is important.

### 3.1 Program type system

This is the type information carried by Java bytecode and Jimple values:

- primitive types such as `int` and `boolean`
- reference types such as classes, interfaces, and arrays
- `void` for methods that return nothing

These types are visible through SootUp value and method metadata.

Use cases:

- determining whether a value can be returned
- inspecting parameter and local variable types
- distinguishing scalar values from reference values

### 3.2 Taint abstract type system

This is the analysis-side state used to track information flow:

- `untainted`
- `tainted`
- `unknown` if needed
- `sanitized` if sanitizers are added later

This type system is not the same as Java typing. It is an abstract domain used by the analysis engine.

Use cases:

- marking source values
- propagating labels through assignments and returns
- checking whether a sink receives tainted data

## 4. Suggested package split

A practical package split for the codebase is:

- `taint.example.api`
- `taint.example.model`
- `taint.example.sootup`
- `taint.example.analysis`
- `taint.example.report`

This keeps the current project as a single Maven module while creating clear boundaries for later refactoring.

## 4.1 Concrete source tree boundaries

The current `src/main/java` tree now reflects those boundaries with lightweight public contracts:

- `taint.example.api`
	- `TaintConfiguration`
	- `TaintAnalysis`
	- `Source`
	- `Sink`
	- `AnalysisResult`
	- `TaintFlow`
- `taint.example.model`
	- `SourceKind`
	- `SinkKind`
	- `ProgramTypeKind`
	- `TaintState`
- `taint.example.sootup`
	- `BinaryProgramView`
	- `BinaryClassModel`
	- `BinaryMethodModel`
	- `BinaryBodyModel`
- `taint.example.analysis`
	- `FlowAnalyzer`
- `taint.example.report`
	- `ResultPrinter`

These interfaces are intentionally small so that each layer can later gain an implementation without changing the overall shape of the project.

## 5. Why this layout works

This layout matches the goals stated in the README:

- the analysis works on compiled binaries, not source rewriting
- SootUp stays isolated as the binary IR backend
- the taint logic remains independent from the loading and reporting layers
- the demo can grow incrementally without a large early redesign

In short, the repository should remain simple at the root, but the internal responsibilities should already be separated by concern.