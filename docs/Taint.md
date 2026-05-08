## Taint Analysis

### 1. Concept

**Taint Analysis** originated as a security technique to prevent private input data from reaching public execution points and causing a leak. In modern reliability engineering, it has evolved into a generalized **Information Flow Tracking** method used to trace how specific data (the **Source**) propagates through a system to reach an observation point (the **Sink**).

A taint analysis is defined by a core triad:

1. **Sources**: Entry points where data is "labeled" or "colored."
2. **Propagation Rules**: The logic defining how labels move from one memory location to another during execution.
3. **Sinks**: Sensitive operations (e.g., `assert(...)`, logging, external output, or persistence) where the analysis checks for the presence of a label.

**Optional extension (not part of the core triad):**
- **Sanitizers**: Operations that remove a label, assuming the data has been validated or cleaned.

### 2. Methodology: The Propagation Logic (Naive Algorithm)

The analysis maintains a **Taint Set** $\Sigma$ containing all locations (variables/references) currently considered tainted.

1. Initialize $\Sigma$ with the designated Source.
2. Iterate through the program instructions.
3. If an instruction uses a variable in $\Sigma$ to define/compute another variable, add the influenced variable to $\Sigma$.

> In static analysis, this requires a **Fixed-Point Iteration** over the Control Flow Graph to ensure that loops are processed until the Taint Set stabilizes.

### 3. Static vs. Dynamic Analysis

The distinction is rooted in the **Soundness vs. Precision** dilemma.

| Feature | **Static Taint Analysis (STA)** | **Dynamic Taint Analysis (DTA)** |
| --- | --- | --- |
| **Execution** | Analyzes code without running it (CFG/data-flow traversal). | Tracks taint during program execution. |
| **Soundness** | **Goal: sound under assumptions** (depends on modeling of reflection, native calls, libraries, etc.). | **Path-limited**: only executed paths are observed, so not sound for whole-program coverage. |
| **Completeness/Precision** | Typically higher coverage but may have lower precision (more false positives). | Typically higher precision on observed paths, but lower coverage (can miss unexecuted paths). |
| **Weakness** | **Over-tainting** and conservative approximations can report infeasible flows. | **Under-tainting** due to limited workload/input coverage. |

### 4. Tainting Rules for Jimple

To implement taint analysis on a specific IR, it is necessary to formalize the **Transfer Functions** $\mathcal{F}$ on the Jimple statement types previously defined. Set $\Gamma$ as the set of tainted variables.

### A. Mathematical Notation (Inference Rules)

We use the notation $\Gamma \vdash e : \text{T}$ to mean "Expression $e$ is Tainted under environment $\Gamma$."

**Rule 1: Identity (Source Entry)**
When a parameter is bound to a local, it enters our environment:
$$\frac{x := @\text{parameter}_n}{\Gamma' = \Gamma \cup \{x\}}$$

**Rule 2: Assignment (Propagation)**
If any variable in expression $e$ is tainted, the destination $x$ becomes tainted:
$$\frac{x = e \quad \exists v \in \text{vars}(e) \text{ s.t. } v \in \Gamma}{\Gamma' = \Gamma \cup \{x\}} \quad \text{otherwise} \quad \Gamma' = \Gamma \setminus \{x\}$$
