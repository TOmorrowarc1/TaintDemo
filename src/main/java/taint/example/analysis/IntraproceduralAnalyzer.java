package taint.example.analysis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;

import taint.example.sootup.Ids;

/**
 * Intra-procedural taint analysis using worklist fixed-point algorithm.
 * Computes taint state at each statement within a single method.
 */
public final class IntraproceduralAnalyzer implements FlowAnalyzer {
    private final AnalysisGraph repo;
    private Map<Ids.ValueId, ValueTaintState> initialTaint;
    private Set<Ids.ValueId> sinks;
    private CFGAnalyzer cfgAnalyzer;
    private TransferFunction transfer;
    private Ids.MethodId methodId;
    private Map<Ids.StmtId, WorklistState> stmtState;
    private Set<Ids.ValueId> taintedSinks;
    private boolean initialized;
    private boolean analyzed;

    public IntraproceduralAnalyzer(AnalysisGraph repo) {
        this.repo = Objects.requireNonNull(repo, "repo");
        this.initialTaint = new HashMap<>();
        this.sinks = new HashSet<>();
        this.methodId = null;
        this.cfgAnalyzer = null;
        this.transfer = null;
        this.stmtState = new HashMap<>();
        this.taintedSinks = Set.of();
        this.initialized = false;
        this.analyzed = false;
    }

    @Override
    public void init(Ids.MethodId methodId, Set<Ids.ValueId> sources, Set<Ids.ValueId> sinks) {
        this.methodId = Objects.requireNonNull(methodId, "methodId");
        this.cfgAnalyzer = new CFGAnalyzer(repo, this.methodId);
        this.transfer = new TransferFunction(repo, cfgAnalyzer);
        this.initialTaint = new HashMap<>();
        for (Ids.ValueId source : Objects.requireNonNull(sources, "sources")) {
            this.initialTaint.put(Objects.requireNonNull(source, "source"), ValueTaintState.taint());
        }
        this.sinks = new HashSet<>(Objects.requireNonNull(sinks, "sinks"));

        List<Ids.StmtId> stmts = cfgAnalyzer.allStatements();
        stmtState = new HashMap<>();

        for (Ids.StmtId stmt : stmts) {
            stmtState.put(stmt, new WorklistState(stmt));
        }

        taintedSinks = Set.of();
        initialized = true;
        analyzed = false;
    }

    private void analyzeInternal() {
        if (!initialized) {
            if (methodId == null) {
                throw new IllegalStateException("Method id must be initialized before analyze()");
            }
            init(methodId, initialTaint.keySet(), sinks);
        }

        Queue<Ids.StmtId> worklist = new LinkedList<>();
        Ids.StmtId entry = cfgAnalyzer.entry();
        worklist.offer(entry);
        Set<Ids.StmtId> inWorklist = new HashSet<>();
        inWorklist.add(entry);

        while (!worklist.isEmpty()) {
            Ids.StmtId stmt = worklist.poll();
            inWorklist.remove(stmt);

            WorklistState currentState = stmtState.get(stmt);

            Map<Ids.ValueId, ValueTaintState> inputMap = new HashMap<>(currentState.valueTainted());
            if (stmt.equals(entry)) {
                for (Map.Entry<Ids.ValueId, ValueTaintState> e : initialTaint.entrySet()) {
                    inputMap.put(e.getKey(),
                        inputMap.getOrDefault(e.getKey(), ValueTaintState.untaint()).merge(e.getValue()));
                }
            }
            WorklistState inputState = new WorklistState(stmt, inputMap);

            WorklistState newState = transfer.transfer(stmt, inputState);

            if (!newState.equals(currentState)) {
                stmtState.put(stmt, newState);

                List<Ids.StmtId> successors = repo.successors(stmt);
                for (Ids.StmtId succ : successors) {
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

        taintedSinks = collectTaintedSinks();
        analyzed = true;
    }

    @Override
    public Set<Ids.ValueId> analyzeResult() {
        if (!analyzed) {
            analyzeInternal();
        }
        return taintedSinks;
    }

    private Set<Ids.ValueId> collectTaintedSinks() {
        Set<Ids.ValueId> result = new LinkedHashSet<>();
        for (Ids.ValueId sinkId : sinks) {
            if (isTaintedInAnyState(sinkId)) {
                result.add(sinkId);
            }
        }
        return result;
    }

    private boolean isTaintedInAnyState(Ids.ValueId valueId) {
        for (WorklistState state : stmtState.values()) {
            if (state.stateOf(valueId).isTaint()) {
                return true;
            }
        }
        return false;
    }
}
