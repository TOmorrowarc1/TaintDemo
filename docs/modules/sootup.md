# taint.example.sootup

Description: SootUp-backed adapter that implements `AnalysisGraph`. Provides a compact, id-anchored view of the program focused on what the analysis engine needs: stable ids, CFG edges, use/def queries, and optional semantic info views for invokes, branches, and returns.

## 1. Core Types

### Ids
- Record-based stable identifiers with thread-safe allocators.
- Records: `ClassId(long)`, `MethodId(long)`, `StmtId(long)`, `ValueId(long)`.
- Allocators: `ClassIdAllocator`, `MethodIdAllocator`, `StmtIdAllocator`, `ValueIdAllocator` — each backed by `AtomicLong`.

### ValueInfo
- Interface for lightweight value metadata.
- Methods: `valueId()`, `typeName()` (`Optional<String>`), `isConstant()`, `isParameter()`.

### InvokeInfo
- Interface for invoke-site metadata.
- Methods: `resolvedCallee()` (`Optional<MethodId>`), `arguments()` (`List<ValueId>`), `receiver()` (`Optional<ValueId>`).

### BranchInfo
- Interface for branch-site metadata.
- Methods: `conditionUses()` (`List<ValueId>`), `branchTargets()` (`List<StmtId>`).
- Default: `isSwitchLike()` returns true when `branchTargets().size() > 2`.

### ReturnInfo
- Interface for return-site metadata.
- Method: `returnedValue()` (`Optional<ValueId>`).

### SootUpIdRepository
- Implements `taint.example.analysis.AnalysisGraph`.
- Backed by SootUp's `JavaView` and `JavaClassPathAnalysisInputLocation`.
- Manages lazy, deterministic bidirectional mappings: `SootMethod ↔ MethodId`, `Stmt ↔ StmtId`, `Object ↔ ValueId`.
- The `valueToId` map stores actual SootUp `Value` objects (not `DataValue`), ensuring registered source/sink ids align with those returned by `usesOf()`/`defsOf()`.

## 2. AnalysisGraph Implementation

All `AnalysisGraph` methods are implemented:

| Method | Implementation Notes |
|---|---|
| `inputLocation()` | Returns the configured classpath string. |
| `allMethods()` | Returns all discovered `MethodId`s. |
| `findMethod(MethodId)` | Round-trip lookup by id. |
| `findMethod(className, methodName, subSignature)` | Linear scan matching class name, method name substring, and optional sub-signature. |
| `classOf(MethodId)` | Returns `Optional<ClassId>` derived from class name hash. |
| `statementsOf(MethodId)` | Lazily maps `Stmt` objects from `Body.getStmts()` to stable `StmtId`s. Preserves body order. |
| `entryOf(MethodId)` | Returns first statement id, or allocates a fresh id if method is empty. |
| `successors(StmtId)` / `predecessors(StmtId)` | Proxies to `StmtGraph.successors/predecessors`, mapping `Stmt → StmtId`. |
| `usesOf(StmtId)` / `defsOf(StmtId)` | Extracts `Stmt.getUses()` and `Stmt.getDef()`, mapping each value to a `ValueId`. |
| `valueInfo(ValueId)` | Best-effort metadata: type name via reflection, constant/parameter detection via class-name and textual heuristics. |
| `invokeInfo(StmtId)` | Extracts `AbstractInvokeExpr` when present; resolves callee via signature matching against registered methods. |
| `branchInfo(StmtId)` | Exposed only when `successors > 1`; condition uses = `usesOf(stmtId)`, targets = `successors(stmtId)`. |
| `returnInfo(StmtId)` | Exposed for statements whose text starts with `"return"`; returned value is first use if present. |

## 3. Initialization and Registration

### `initialize(Path binaryPath)`
- Creates `JavaClassPathAnalysisInputLocation` and `JavaView`.
- Walks `.class` files under `binaryPath`, registers all methods from discovered classes.
- Must be called before any query.

### `registerSource(String className, String methodName, int parameterIndex)`
1. Finds the method by class and method name via `findMethod()`.
2. Scans the method body for identity statements (where `JParameterRef` with the given index is used).
3. Gets the def (local variable) of that identity statement — this is the SootUp `Value` representing the parameter.
4. Maps it to a `ValueId` using `mapValue()` (same function used by `usesOf()`/`defsOf()`).
5. Returns a `DataValue` with the allocated id, className, methodName, and parameterIndex.

### `registerSink(String className, String methodName, int parameterIndex)`
- Delegates to `registerSource()` (identical logic).

Key property: the `ValueId` returned by registration is the **same** `ValueId` that the analysis engine will see when querying `usesOf()`/`defsOf()`, because both go through `mapValue()` on the same SootUp `Value` object.

## 4. Lazy Mapping Strategy

All mappings are created on first access and remain stable:

- **Method mapping**: populated during `initialize()` via `registerClass()`.
- **Statement mapping**: populated lazily when `statementsOf()` or CFG queries are first called for a method. Uses `computeIfAbsent` for idempotent allocation.
- **Value mapping**: populated lazily by `usesOf()` / `defsOf()` / `invokeInfo()` / `registerSource()` / `registerSink()`. Uses `computeIfAbsent`.

Bidirectional invariants:
- `stmtToId` and `idToStmt` always have equal size (bijection).
- `valueToId` and `idToValue` always have equal size (bijection).
- `methodToId` and `idToMethod` always have equal size (bijection).

## 5. Test Infrastructure

Package-private accessors (prefixed `_test_`) allow tests to verify projections against the internal SootUp `View`:

- `_test_stmtToId()`, `_test_idToStmt()` — statement mappings.
- `_test_valueToId()`, `_test_idToValue()` — value mappings.
- `_test_methodToId()`, `_test_idToMethod()` — method mappings.
- `_test_stmtBody()` — stmt-to-body association.
- `_test_view()` — the underlying SootUp `View`.

`SootupGoldenTest` validates:
- Initialization sets input location and creates view.
- Method discovery and lookup are consistent with the internal view.
- Statement mapping is lazy, order-preserving, and bijective.
- CFG neighbors are exact projections of the internal `StmtGraph`.
- Uses/defs and `valueInfo` are projections of the internal view.
- Invoke/branch/return info are correctly surfaced.
- Mappings remain bijective after repeated queries.

## 6. Design Rationale

- `SootUpIdRepository` implements `AnalysisGraph` directly — no separate `IdRepository` interface.
- Analysis gets exactly what it needs: use/def, CFG edges, value metadata, and optional semantic views.
- Control-flow analysis (postdominance) is the analysis layer's responsibility, not sootup's.
- SootUp-specific reflection is isolated within this adapter; the analysis layer never touches SootUp types.
- `registerSource`/`registerSink` resolve actual SootUp `Value` objects, ensuring id alignment with the analysis engine.
