package taint.example.analysis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import taint.example.sootup.Ids;

/**
 * CFG analysis utilities for computing postdominance and immediate postdominators.
 * The postdominator tree is built once per method using a virtual exit node and
 * the Cooper-Harvey-Kennedy algorithm on the reversed CFG.
 */
public final class CFGAnalyzer {
    private final AnalysisGraph repo;
    private final Ids.MethodId methodId;
    private volatile PostdomTree postdomTree;

    public CFGAnalyzer(AnalysisGraph repo, Ids.MethodId methodId) {
        this.repo = Objects.requireNonNull(repo, "repo");
        this.methodId = Objects.requireNonNull(methodId, "methodId");
    }

    /**
     * Compute and cache immediate postdominator (ipdom) for a given stmt.
     * Returns empty if stmt has no postdominator (e.g., return/throw stmts or unreachable stmts).
     */
    public Optional<Ids.StmtId> immediatePostDominator(Ids.StmtId stmtId) {
        return ensurePostdomTree().immediatePostDominator(stmtId);
    }

    /**
     * Get the effective postdominator for a statement.
     * Returns a SafePostDominator that is either:
     * - A real statement (if ipdom exists in the CFG), or
     * - A method exit marker (if ipdom only exists via virtual exit)
     * 
     * This abstraction hides the CFG implementation detail of virtual exit nodes
     * and provides a clean way for the analysis layer to reason about scope boundaries.
     */
    public SafePostDominator effectivePostDominator(Ids.StmtId stmtId) {
        Optional<Ids.StmtId> ipdom = immediatePostDominator(stmtId);
        if (ipdom.isPresent()) {
            return SafePostDominator.statement(ipdom.get());
        } else {
            // ipdom is virtual exit; return method exit marker
            return SafePostDominator.methodExit();
        }
    }

    /**
     * Build the postdominator tree once, lazily.
     */
    private PostdomTree ensurePostdomTree() {
        PostdomTree cached = postdomTree;
        if (cached != null) {
            return cached;
        }

        synchronized (this) {
            if (postdomTree == null) {
                postdomTree = computePostdomTree();
            }
            return postdomTree;
        }
    }

    /**
     * Compute the postdominator tree by running the Cooper-Harvey-Kennedy algorithm
     * on the reversed CFG with a virtual exit node.
     */
    private PostdomTree computePostdomTree() {
        List<Ids.StmtId> statements = repo.statementsOf(methodId);
        if (statements.isEmpty()) {
            return PostdomTree.empty();
        }

        Set<Ids.StmtId> statementSet = new HashSet<>(statements);
        Set<Ids.StmtId> exits = new HashSet<>();
        for (Ids.StmtId stmt : statements) {
            if (repo.successors(stmt).isEmpty()) {
                exits.add(stmt);
            }
        }

        // If the method has no explicit exit (for example, due to incomplete CFG data),
        // fall back to the last statement so we can still derive a useful tree.
        if (exits.isEmpty()) {
            exits.add(statements.get(statements.size() - 1));
        }

        GraphNode virtualExit = GraphNode.virtualExit();
        List<GraphNode> reversePostOrder = buildReversePostOrder(virtualExit, statementSet, exits);
        Map<GraphNode, Integer> rpoIndex = new HashMap<>();
        for (int i = 0; i < reversePostOrder.size(); i++) {
            rpoIndex.put(reversePostOrder.get(i), i);
        }

        Map<GraphNode, GraphNode> idom = new HashMap<>();
        idom.put(virtualExit, virtualExit);

        boolean changed;
        do {
            changed = false;
            for (int i = 1; i < reversePostOrder.size(); i++) {
                GraphNode node = reversePostOrder.get(i);
                List<GraphNode> preds = reversePredecessors(node, statementSet, exits, virtualExit);
                GraphNode newIdom = null;

                for (GraphNode pred : preds) {
                    if (idom.containsKey(pred)) {
                        newIdom = pred;
                        break;
                    }
                }

                if (newIdom == null) {
                    continue;
                }

                for (GraphNode pred : preds) {
                    if (pred.equals(newIdom) || !idom.containsKey(pred)) {
                        continue;
                    }
                    newIdom = intersect(pred, newIdom, idom, rpoIndex);
                }

                GraphNode old = idom.put(node, newIdom);
                if (!Objects.equals(old, newIdom)) {
                    changed = true;
                }
            }
        } while (changed);

        Map<Ids.StmtId, Ids.StmtId> realIdoms = new HashMap<>();
        for (Ids.StmtId stmt : statementSet) {
            GraphNode node = GraphNode.statement(stmt);
            GraphNode parent = idom.get(node);
            if (parent != null && !parent.isVirtualExit()) {
                realIdoms.put(stmt, parent.stmtId());
            }
        }

        return new PostdomTree(realIdoms);
    }

    private List<GraphNode> buildReversePostOrder(GraphNode start, Set<Ids.StmtId> statements, Set<Ids.StmtId> exits) {
        Set<GraphNode> visited = new HashSet<>();
        List<GraphNode> postOrder = new ArrayList<>();
        dfsReverse(start, statements, exits, visited, postOrder);
        java.util.Collections.reverse(postOrder);
        return postOrder;
    }

    private void dfsReverse(GraphNode node,
                            Set<Ids.StmtId> statements,
                            Set<Ids.StmtId> exits,
                            Set<GraphNode> visited,
                            List<GraphNode> postOrder) {
        if (!visited.add(node)) {
            return;
        }

        for (GraphNode succ : reverseSuccessors(node, statements, exits)) {
            dfsReverse(succ, statements, exits, visited, postOrder);
        }

        postOrder.add(node);
    }

    private List<GraphNode> reverseSuccessors(GraphNode node, Set<Ids.StmtId> statements, Set<Ids.StmtId> exits) {
        if (node.isVirtualExit()) {
            List<GraphNode> out = new ArrayList<>();
            for (Ids.StmtId exit : exits) {
                if (statements.contains(exit)) {
                    out.add(GraphNode.statement(exit));
                }
            }
            return out;
        }

        List<GraphNode> out = new ArrayList<>();
        for (Ids.StmtId pred : repo.predecessors(node.stmtId())) {
            if (statements.contains(pred)) {
                out.add(GraphNode.statement(pred));
            }
        }
        return out;
    }

    /**
     * Predecessors in the reversed CFG are the original successors, plus the virtual exit
     * for nodes that are real exits in the original CFG.
     */
    private List<GraphNode> reversePredecessors(GraphNode node,
                                               Set<Ids.StmtId> statements,
                                               Set<Ids.StmtId> exits,
                                               GraphNode virtualExit) {
        if (node.isVirtualExit()) {
            return List.of();
        }

        List<GraphNode> out = new ArrayList<>();
        for (Ids.StmtId succ : repo.successors(node.stmtId())) {
            if (statements.contains(succ)) {
                out.add(GraphNode.statement(succ));
            }
        }
        if (exits.contains(node.stmtId())) {
            out.add(virtualExit);
        }
        return out;
    }

    private GraphNode intersect(GraphNode first,
                                GraphNode second,
                                Map<GraphNode, GraphNode> idom,
                                Map<GraphNode, Integer> rpoIndex) {
        GraphNode finger1 = first;
        GraphNode finger2 = second;

        while (!finger1.equals(finger2)) {
            while (rpoIndex.get(finger1) > rpoIndex.get(finger2)) {
                finger1 = idom.get(finger1);
            }
            while (rpoIndex.get(finger2) > rpoIndex.get(finger1)) {
                finger2 = idom.get(finger2);
            }
        }

        return finger1;
    }

    /**
     * Get all statements in the method for analysis.
     */
    public List<Ids.StmtId> allStatements() {
        return repo.statementsOf(methodId);
    }

    /**
     * Get entry point of the method.
     */
    public Ids.StmtId entry() {
        return repo.entryOf(methodId);
    }

    private static final class PostdomTree {
        private static final PostdomTree EMPTY = new PostdomTree(Map.of());
        private final Map<Ids.StmtId, Ids.StmtId> idomByStmt;

        PostdomTree(Map<Ids.StmtId, Ids.StmtId> idomByStmt) {
            this.idomByStmt = Map.copyOf(idomByStmt);
        }

        static PostdomTree empty() {
            return EMPTY;
        }

        Optional<Ids.StmtId> immediatePostDominator(Ids.StmtId stmtId) {
            return Optional.ofNullable(idomByStmt.get(stmtId));
        }
    }

    private static final class GraphNode {
        private final Ids.StmtId stmtId;
        private final boolean virtualExit;

        private GraphNode(Ids.StmtId stmtId, boolean virtualExit) {
            this.stmtId = stmtId;
            this.virtualExit = virtualExit;
        }

        static GraphNode statement(Ids.StmtId stmtId) {
            return new GraphNode(stmtId, false);
        }

        static GraphNode virtualExit() {
            return new GraphNode(null, true);
        }

        boolean isVirtualExit() {
            return virtualExit;
        }

        Ids.StmtId stmtId() {
            return stmtId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof GraphNode)) {
                return false;
            }
            GraphNode other = (GraphNode) o;
            return virtualExit == other.virtualExit && Objects.equals(stmtId, other.stmtId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(stmtId, virtualExit);
        }
    }
}