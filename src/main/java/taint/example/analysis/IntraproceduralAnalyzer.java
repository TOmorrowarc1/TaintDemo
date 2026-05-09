package taint.example.analysis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;

import taint.example.sootup.SootUpIdRepository;
import taint.example.sootup.Ids;

/**
 * Intra-procedural taint analysis using worklist fixed-point algorithm.
 * Computes taint state at each statement within a single method.
 */
public final class IntraproceduralAnalyzer {
    private final SootUpIdRepository repo;
    private final Ids.MethodId methodId;
    private final Map<Ids.ValueId, ValueTaintState> initialTaint;
    private final CfgAnalyzer cfgAnalyzer;
    private final TransferFunction transfer;

    public IntraproceduralAnalyzer(SootUpIdRepository repo, Ids.MethodId methodId) {
        this.repo = Objects.requireNonNull(repo, "repo");
        this.methodId = Objects.requireNonNull(methodId, "methodId");
        this.initialTaint = new HashMap<>();
        this.cfgAnalyzer = new CfgAnalyzer(repo, methodId);
        this.transfer = new TransferFunction(repo, cfgAnalyzer);
    }

    /**
     * Add a tainted value to the initial state.
     */
    public void addTaintedValue(Ids.ValueId valueId) {
        initialTaint.put(Objects.requireNonNull(valueId), ValueTaintState.taint());
    }

    /**
     * Run worklist algorithm to compute fixpoint taint state.
     * @return map from stmt id to its final taint state
     */
    public Map<Ids.StmtId, WorklistState> analyze() {
        List<Ids.StmtId> stmts = cfgAnalyzer.allStatements();
        Map<Ids.StmtId, WorklistState> stmtState = new HashMap<>();
        
        // Initialize all stmts with empty state
        for (Ids.StmtId stmt : stmts) {
            stmtState.put(stmt, new WorklistState(stmt));
        }

        // Initialize entry statement with initial taint
        Ids.StmtId entry = cfgAnalyzer.entry();
        WorklistState entryState = new WorklistState(entry, new HashMap<>(initialTaint));
        stmtState.put(entry, entryState);

        // Worklist: queue of stmts whose predecessors have changed
        Queue<Ids.StmtId> worklist = new LinkedList<>();
        worklist.offer(entry);
        Set<Ids.StmtId> inWorklist = new HashSet<>();
        inWorklist.add(entry);

        // Fixed-point iteration
        while (!worklist.isEmpty()) {
            Ids.StmtId stmt = worklist.poll();
            inWorklist.remove(stmt);

            WorklistState currentState = stmtState.get(stmt);
            WorklistState newState = transfer.transfer(stmt, currentState);

            // If state changed, update successors
            if (!newState.equals(currentState)) {
                stmtState.put(stmt, newState);

                List<Ids.StmtId> successors = repo.successors(stmt);
                for (Ids.StmtId succ : successors) {
                    // Merge new state into successor's incoming state
                    WorklistState succCurrent = stmtState.get(succ);
                    WorklistState succMerged = succCurrent.merge(newState);

                    if (!succMerged.equals(succCurrent)) {
                        stmtState.put(succ, succMerged);
                        if (!inWorklist.contains(succ)) {
                            worklist.offer(succ);
                            inWorklist.add(succ);
                        }
                    }
                }
            }
        }

        return stmtState;
    }
}
