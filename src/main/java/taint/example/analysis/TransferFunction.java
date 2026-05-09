package taint.example.analysis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import taint.example.sootup.BranchInfo;
import taint.example.sootup.Ids;

/**
 * Transfer function: computes the output taint state given input state and a statement.
 * Handles data flow (uses/defs), implicit flow (pc-taint), and basic invoke semantics.
 */
public final class TransferFunction {
    private final AnalysisGraph repo;
    private final CFGAnalyzer cfgAnalyzer;

    public TransferFunction(AnalysisGraph repo, CFGAnalyzer cfgAnalyzer) {
        this.repo = Objects.requireNonNull(repo, "repo");
        this.cfgAnalyzer = Objects.requireNonNull(cfgAnalyzer, "cfgAnalyzer");
    }

    /**
     * Apply transfer function to stmt with given input state.
     * @param stmtId the statement
     * @param inState input taint state
     * @return output taint state after processing stmt
     */
    public WorklistState transfer(Ids.StmtId stmtId, WorklistState inState) {
        Map<Ids.ValueId, ValueTaintState> outMap = new HashMap<>(inState.valueTainted());
        
        List<Ids.ValueId> uses = repo.usesOf(stmtId);
        List<Ids.ValueId> defs = repo.defsOf(stmtId);

        // Check if any use is tainted; if so, propagate to defs
        boolean anyUseTainted = false;
        Set<PcToken> incomingPcTokens = new HashSet<>();
        
        for (Ids.ValueId use : uses) {
            ValueTaintState useState = inState.stateOf(use);
            if (useState.isTaint()) {
                anyUseTainted = true;
                incomingPcTokens.addAll(useState.pcTokens());
            }
        }

        // Handle special cases (invoke, branch, return) if available
        if (anyUseTainted) {
            // Propagate taint to defs
            ValueTaintState taintedDef = new ValueTaintState(TaintLabel.TAINT, incomingPcTokens);
            for (Ids.ValueId def : defs) {
                outMap.put(def, taintedDef);
            }
        }

        // Handle branch statements: if condition is tainted, create pc-token
        Optional<BranchInfo> branchOpt = repo.branchInfo(stmtId);
        if (branchOpt.isPresent()) {
            BranchInfo branch = branchOpt.get();
            boolean conditionTainted = false;
            Set<Ids.ValueId> taintedConditionUses = new HashSet<>();

            for (Ids.ValueId condUse : branch.conditionUses()) {
                ValueTaintState condState = inState.stateOf(condUse);
                if (condState.dataLabel().isTaint()) {
                    conditionTainted = true;
                    taintedConditionUses.add(condUse);
                }
            }

            // If condition is tainted, create pc-token with effective postdom
            if (conditionTainted) {
                SafePostDominator scopeEnd = cfgAnalyzer.effectivePostDominator(stmtId);
                PcToken pcToken = new PcToken(stmtId, taintedConditionUses, scopeEnd);
                // Propagate pc-token to all successor statements
                for (Ids.ValueId def : defs) {
                    ValueTaintState defState = outMap.getOrDefault(def, ValueTaintState.untaint());
                    Set<PcToken> newTokens = defState.pcTokens();
                    newTokens.add(pcToken);
                    outMap.put(def, new ValueTaintState(defState.dataLabel(), newTokens));
                }
            }
        }

        // Handle pc-taint termination at scope end (statement or method exit)
        SafePostDominator currentLocation = cfgAnalyzer.effectivePostDominator(stmtId);
        for (Map.Entry<Ids.ValueId, ValueTaintState> entry : outMap.entrySet()) {
            ValueTaintState state = entry.getValue();
            Set<PcToken> activeTokens = new HashSet<>(state.pcTokens());
            Set<PcToken> expiredTokens = new HashSet<>();
            
            for (PcToken token : activeTokens) {
                if (token.scopeEnded(currentLocation)) {
                    expiredTokens.add(token);
                }
            }

            if (!expiredTokens.isEmpty()) {
                // Merge expired tokens: convert pc-taint to data-taint
                TaintLabel newLabel = state.dataLabel();
                if (!expiredTokens.isEmpty()) {
                    newLabel = TaintLabel.TAINT; // pc-taint expires as data-taint
                }
                Set<PcToken> remainingTokens = new HashSet<>(activeTokens);
                remainingTokens.removeAll(expiredTokens);
                outMap.put(entry.getKey(), new ValueTaintState(newLabel, remainingTokens));
            }
        }

        return new WorklistState(stmtId, outMap);
    }
}
