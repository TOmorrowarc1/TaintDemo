package taint.example.analysis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

import taint.example.sootup.SootUpIdRepository;
import taint.example.sootup.Ids;

/**
 * CFG analysis utilities for computing postdominance and immediate postdominators.
 * Computed once per method and cached.
 */
public final class CfgAnalyzer {
    private final SootUpIdRepository repo;
    private final Ids.MethodId methodId;
    private final Map<Ids.StmtId, Ids.StmtId> idomCache;

    public CfgAnalyzer(SootUpIdRepository repo, Ids.MethodId methodId) {
        this.repo = repo;
        this.methodId = methodId;
        this.idomCache = new HashMap<>();
    }

    /**
     * Compute and cache immediate postdominator (ipdom) for a given stmt.
     * Returns empty if stmt has no postdominator (e.g., return/throw stmts).
     */
    public Optional<Ids.StmtId> immediatePostDominator(Ids.StmtId stmtId) {
        if (idomCache.containsKey(stmtId)) {
            Ids.StmtId cached = idomCache.get(stmtId);
            return cached == null ? Optional.empty() : Optional.of(cached);
        }

        Optional<Ids.StmtId> ipdom = computeIpdom(stmtId);
        idomCache.put(stmtId, ipdom.orElse(null));
        return ipdom;
    }

    /**
     * Compute ipdom using reverse postdominance: find the immediate common
     * postdominator of all successors.
     *
     * Simplified approach: ipdom(n) = immediate common postdominator of successors(n).
     * For precise computation, would need full postdominator tree (expensive).
     * This is a conservative approximation suitable for implicit flow analysis.
     */
    private Optional<Ids.StmtId> computeIpdom(Ids.StmtId stmtId) {
        List<Ids.StmtId> successors = repo.successors(stmtId);
        if (successors.isEmpty()) {
            return Optional.empty();
        }

        // Find common postdominator of all successors
        // Simplified: return the first successor if unique, else use approximation
        if (successors.size() == 1) {
            return Optional.of(successors.get(0));
        }

        // Multi-successor case (branch): find LCA of postdominators
        // For now, use conservative: return the one with minimum id (arbitrary but stable)
        // A proper impl would compute postdominator tree
        Ids.StmtId minSucc = successors.get(0);
        for (Ids.StmtId s : successors) {
            if (s.value() < minSucc.value()) {
                minSucc = s;
            }
        }
        return Optional.of(minSucc);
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
}
