## Framework of SootUp

**SootUp** is a modular static-analysis framework for Java consisting of a suite of Java libraries. It uses a **View**-based architecture so code is analyzed through a scoped, reusable snapshot instead of a global singleton state.

### 1. Core Architectural Components

1. **AnalysisInputLocation**: defines where the code comes from, such as a directory or JAR.
2. **View**: defines the analysis scope and provides class lookup.
3. **SootClass / SootMethod / SootField**: the structural models of the program.
4. **Body**: the method implementation model, usually represented in Jimple.
5. **StmtGraph**: the control-flow graph for the statements inside a `Body`.

### 2. Basic Usage Demo

The following code demonstrates how to initialize the SootUp environment, retrieve a method, and prepare it for Jimple analysis.

```java
import sootup.core.inputlocation.AnalysisInputLocation;
import sootup.core.model.SootClass;
import sootup.core.model.SootMethod;
import sootup.core.model.Body;
import sootup.core.types.ClassType;
import sootup.core.views.View;
import sootup.java.core.views.JavaView;
import sootup.java.bytecode.inputlocation.JavaClassPathAnalysisInputLocation;

public class SootUpDemo {
    public static void main(String[] args) {
        // 1. Define where the code is (the method is for binary files)
        AnalysisInputLocation inputLocation = new JavaClassPathAnalysisInputLocation("target/classes");

        // 2. Create a View for analysis
        View view = new JavaView(inputLocation);

        // 3. Retrieve a SootClass via ClassType
        ClassType classType = view.getIdentifierFactory().getClassType("com.example.TargetClass");
        SootClass sootClass = view.getClass(classType);

        // 4. Retrieve a SootMethod via its sub-signature
        SootMethod method = sootClass.getMethod("int myMethod(int)");

        // 5. Extract the Body (Jimple IR)
        Body body = method.getBody();

        // Output the Jimple code
        body.getStmts().forEach(System.out::println);
    }
}
```

## Jimple IR

In SootUp, Jimple is the intermediate representation bridging the gap between high-level Java source and low-level Bytecode. Though Jimple is represented by a suite of Java objects and contains Java-specific wrappers to provide the API for SootUp, its core is the **Control Flow** and **Data Flow** in `Body` of `SootMethod`.

By being **non-stack-based**, Jimple transforms implicit operand movements into explicit register-to-register transfers, making data dependencies transparent. Because of the usage of the **3-Address Code**, it decomposes complex, high-level expressions into atomic operations calls `statements`. 

### 1. The Statement Level: **Successor-Centric Control Flow**

In a pure execution environment (ignoring exceptions), a Jimple `Body` is a sequence of statements. These are categorized by their **Successor Count**, which defines how the Control Flow Graph (CFG) is navigated.

We formalize this structure using an inductive approach in Coq:

```coq
(* Formalized Parameters for Syntax Leafs *)
Parameter label : Type.
Parameter var   : Type.
Parameter value : Type.
Parameter expr  : Type.

(* Category 1: FallsThrough Statements (Exactly 1 successor: PC++)
   These statements represent linear, sequential execution flow. *)
Inductive fallsthrough_stmt : Type :=
  | JAssign       : var -> expr -> fallsthrough_stmt               (* x = expr *)
  | JIdentity     : var -> expr -> fallsthrough_stmt               (* x := @parameter / @this *)
  | JInvoke       : expr -> fallsthrough_stmt                      (* invoke f(x) *)
  | JEnterMonitor : var -> fallsthrough_stmt                       (* entermonitor x *)
  | JExitMonitor  : var -> fallsthrough_stmt                       (* exitmonitor x *)
  | JBreakpoint   : fallsthrough_stmt.                             (* breakpoint *)

(* Category 2: Branching Statements (2 or More successors)
   These represent explicit redirections of the program counter. *)
Inductive branching_stmt : Type :=
  | JGoto         : label -> branching_stmt                        (* goto L *)
  | JIf           : expr -> label -> branching_stmt                (* if cond goto L *)
  | JSwitch       : expr -> list (value * label) -> label -> branching_stmt. (* switch/default *)

(* Category 3: Terminating Statements (Exactly 0 successors)
   These signify the end of a specific execution path. *)
Inductive terminating_stmt : Type :=
  | JReturn       : expr -> terminating_stmt                       (* return expr *)
  | JReturnVoid   : terminating_stmt.                              (* return *)

(* Unified Statement Representation *)
Inductive stmt : Type :=
  | S_FallThrough : fallsthrough_stmt -> stmt
  | S_Branching   : branching_stmt -> stmt
  | S_Terminating : terminating_stmt -> stmt.

(* A Labeled Statement: The atom of the Jimple Body *)
Record labeled_stmt : Type := mkLabeled {
  stmt_label : option label;
  stmt_body  : stmt
}.

(* A Jimple Body: A sequential representation of the program's logic *)
Definition jimple_body : Type := list labeled_stmt.
```

### 2. The Expression Level: Type-Decorated Data Flow

While the `StmtGraph` defines the topology of the program, the **Data Flow** is governed by the interaction between **Values** and **Expressions**. In Jimple, every expression is a node decorated with metadata that defines both its physical representation (**Value**) and its semantic boundary (**Type**).

**2.1 Value**
Values represent the operands of the 3-Address code, categorized into three logical tiers:

- **Immediate**: The simplest form of data, including **Constants** (literals) and **Variables** (Locals).
- **Expressions**: Compound logic that performs a computation (e.g., `BinopExpr`, `InvokeExpr`). Due to the 3-address constraint, these are never nested; they act on immediate and produce a result.
- **References**: Locations in memory, such as **Field References** (`obj.field`) or **Array References** (`arr[i]`).

**2.2 Type**
Types in Jimple act as a static label on the data, restricting the domain of values a variable can hold, divided into 3 categories:

- **Primary Type**: The fundamental primitives (e.g., `int`, `boolean`, `float`).
- **Reference Type**: Pointers to heap-allocated structures (Classes, Interfaces, Arrays).
- **Void Type**: A special singleton type used exclusively to denote the absence of a return value in method signatures and return statements.

In summary, the **Jimple Body** is a list of `labeled_stmt` where the control flow is determined by the statement's successor category, and the data flow is determined by the types and values bound within its expressions. This clean separation is exactly what makes your parameter tracing and constraint extraction mathematically tractable.

### 3. Practical Interface: Fetch `Stmt` from `Body` and Query Neighbors

In the current project, the most direct way to work with a method body is:

1. get the `Body` from a `SootMethod`
2. fetch all `Stmt` objects from the body
3. use `StmtGraph` to get the predecessor and successor statements

**3.1 Interfaces**

```java
import java.util.List;

import sootup.core.model.Body;
import sootup.core.graph.StmtGraph;
import sootup.core.jimple.common.stmt.Stmt;

public class BodyStmtDemo {
  public static void printBody(Body body) {
    List<Stmt> stmts = body.getStmts();
    StmtGraph<?> stmtGraph = body.getStmtGraph();

    for (Stmt stmt : stmts) {
      System.out.println("Stmt: " + stmt);
      System.out.println("  Predecessors: " + stmtGraph.predecessors(stmt));
      System.out.println("  Successors:   " + stmtGraph.successors(stmt));
    }
  }
}
```

**3.2 Simple Demo Using `BasicHelloWorld`**

The following example matches the current project style and prints every statement in `BasicHelloWorld.contains(...)` together with its predecessor and successor statements.

```java
import sootup.core.inputlocation.AnalysisInputLocation;
import sootup.core.graph.StmtGraph;
import sootup.core.jimple.common.stmt.Stmt;
import sootup.core.model.Body;
import sootup.core.model.SootClass;
import sootup.core.model.SootMethod;
import sootup.core.types.ClassType;
import sootup.core.views.View;
import sootup.java.bytecode.inputlocation.JavaClassPathAnalysisInputLocation;
import sootup.java.core.views.JavaView;

public class SimpleBodyStmtDemo {
  public static void main(String[] args) {
    AnalysisInputLocation inputLocation = new JavaClassPathAnalysisInputLocation("target/classes");
    View view = new JavaView(inputLocation);

    ClassType classType = view.getIdentifierFactory().getClassType("com.example.basic.BasicHelloWorld");
    SootClass sootClass = view.getClass(classType).orElseThrow();

    SootMethod method = sootClass.getMethod("boolean contains(int[],int)").orElseThrow();
    Body body = method.getBody();
    StmtGraph<?> stmtGraph = body.getStmtGraph();

    for (Stmt stmt : body.getStmts()) {
      System.out.println("Stmt: " + stmt);
      System.out.println("  Predecessors: " + stmtGraph.predecessors(stmt));
      System.out.println("  Successors:   " + stmtGraph.successors(stmt));
    }
  }
}
```

This is the same idea used by `com.example.dataflow.DataFlowDemo` in the current project.

### 4. Common APIs for `Value` Analysis

The following APIs are commonly used for feteching and analyzing `Value` objects from a `Stmt`.

**4.1 Value extraction from a statement**

- `stmt.getUses()`: stream of used `Value`
- `stmt.getDef()`: optional defined `LValue`
- `stmt.getUsesAndDefs()`: stream of all relevant `Value`

The table below summarizes which APIs to use for each common `Stmt` type when extracting internal `Value` objects or expressions.

| Stmt Type | Runtime Class Example | Extraction / Check Methods | Further Decomposition |
|---|---:|---|---|
| Identity statement (parameter binding) | `JIdentityStmt` | `getDef()` (returns `LValue`), `getUses()` (typically `JParameterRef` or `ThisRef`) | Read the parameter index from `JParameterRef`; confirm instance reference with `ThisRef` |
| Assignment statement | `JAssignStmt` | `getDef()`, `getUses()`; `containsArrayRef()` / `getArrayRef()`; `containsFieldRef()` / `getFieldRef()`; `containsInvokeExpr()` / `getInvokeExpr()` | `ArrayRef` → `getBase()` / `getIndex()`; `FieldRef` → `getBase()` / `getField()`; `InvokeExpr` → `getArgs()` / `getBase()` / `getMethod()` |
| Conditional branch | `JIfStmt` | `getUses()` (the condition expression and its child values) | For binary/unary expressions, inspect operands; if calls/fields/arrays are embedded, decompose them as above |
| Unconditional branch | `JGotoStmt` | `getUses()` (usually empty) | None |
| Switch (`lookup` / `sparse`) | `JSwitchStmt` / `JTableSwitchStmt` | `getUses()` (the switch key) | Case constants are metadata; the key may be a `Value` and should be type-checked |
| Return statement | `JReturnStmt` / `JReturnVoidStmt` | `getUses()` (the return expression) | If the return value is composite, decompose it by expression type; `JReturnVoidStmt` has no value |
| Invoke statement / invoke expression | `JInvokeStmt` / `InvokeExpr` | `containsInvokeExpr()` / `getInvokeExpr()`; `getUses()` also includes values used by the call | `InvokeExpr` → `getArgs()` (argument `Value` list), `getBase()` (receiver, possibly null), `getMethod()` (target signature) |
| Monitor statement (enter/exit) | `JEnterMonitorStmt` / `JExitMonitorStmt` | `getUses()` (monitor object) | The monitor operand is typically a reference and can be decomposed as needed |
| Breakpoint | `JBreakpointStmt` | `getUses()` / `getDef()` (usually none) | None |
| Expression nodes (arithmetic / length / comparison, etc.) | `JAddExpr` / `JLengthExpr` / `JGeExpr`, etc. (usually appear as `Value`) | They appear in the containing `Stmt`'s `getUses()`; expression objects may also expose operand accessors such as `getOp1()` / `getOp2()` | Recursively decompose until reaching locals, constants, or references |

Typical pattern:

```java
List<Value> uses = stmt.getUses().collect(Collectors.toList());
Optional<LValue> def = stmt.getDef();
List<Value> allValues = stmt.getUsesAndDefs().collect(Collectors.toList());
```

**4.2 Special value forms on statements**

- `stmt.containsArrayRef()` / `stmt.getArrayRef()`
- `stmt.containsFieldRef()` / `stmt.getFieldRef()`
- `stmt.containsInvokeExpr()` / `stmt.getInvokeExpr()`

**4.3 Inspect properties of a `Value`**

- `value.getType()`: static type of the value
- `value.toString()`: textual form in Jimple
- `value.getClass().getSimpleName()`: runtime value node type
