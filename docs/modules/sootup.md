# taint.example.sootup

Description: Adapter contracts for the SootUp backend. This package exposes a read-only, id-anchored view of Jimple structure while keeping third-party SootUp types out of the analysis API.

## Interface Overview

- `BinaryProgramView`
  - `String inputLocation()`
  - `List<BinaryClassModel> classes()`
  - `Optional<BinaryClassModel> findClass(String className)`
  - `Optional<BinaryMethodModel> findMethod(MethodId methodId)`

- `BinaryClassModel`
  - `ClassId classId()`
  - `String className()`
  - `List<BinaryMethodModel> methods()`
  - `Optional<BinaryMethodModel> findMethod(String subSignature)`
  - `Optional<BinaryMethodModel> findMethod(MethodId methodId)`

- `BinaryMethodModel`
  - `MethodId methodId()`
  - `ClassId ownerClassId()`
  - `String ownerClassName()`
  - `String methodName()`
  - `String subSignature()`
  - `boolean hasBody()`
  - `Optional<BinaryBodyModel> body()`

- `BinaryBodyModel`
  - `MethodId methodId()`
  - `List<StmtId> statements()`
  - `List<StmtId> entryStatements()`
  - `Optional<StmtView> statement(StmtId stmtId)`
  - `List<StmtId> predecessors(StmtId stmtId)`
  - `List<StmtId> successors(StmtId stmtId)`
  - `Optional<ValueView> value(ValueId valueId)`

- `StmtView`
  - `StmtId stmtId()`
  - `StmtKind kind()`
  - `String displayText()`
  - `List<ValueId> uses()`
  - `Optional<ValueId> def()`
  - `List<ValueId> conditionUses()`
  - `Optional<InvokeView> invoke()`

- `InvokeView`
  - `String calleeClassName()`
  - `String calleeMethodName()`
  - `String calleeSubSignature()`
  - `List<ValueId> arguments()`
  - `Optional<ValueId> receiver()`

- `ValueView`
  - `ValueId valueId()`
  - `String displayText()`
  - `Optional<String> typeName()`
  - `boolean isLocal()`
  - `boolean isConstant()`

- ID Types
  - `Ids.ClassId`, `Ids.MethodId`, `Ids.StmtId`, `Ids.ValueId`
  - Allocators: `Ids.ClassIdAllocator`, `Ids.MethodIdAllocator`, `Ids.StmtIdAllocator`, `Ids.ValueIdAllocator`

- `StmtKind`
  - `IDENTITY`, `ASSIGN`, `INVOKE`, `RETURN`, `RETURN_VOID`, `IF`, `GOTO`, `SWITCH`, `THROW`, `OTHER`

## Why This Contract

- Keeps SootUp implementation details sealed in the adapter implementation.
- Provides exactly the structure needed by the core solver:
  - use-def (`uses`, `def`)
  - CFG edges (`predecessors`, `successors`)
  - branch condition data (`conditionUses`)
  - invoke metadata (`invoke`)
- Supports fixed-point solving and implicit-flow (`pcTaint`) without relying on statement text parsing.

## Implementation Notes

- IDs must be stable within an analysis run.
- Adapter implementations may internally map SootUp objects to ids and views.
- Analysis logic should depend only on these interfaces, not on raw SootUp classes.