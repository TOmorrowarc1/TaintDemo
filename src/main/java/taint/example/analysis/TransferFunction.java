package taint.example.analysis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import taint.example.sootup.BranchInfo;
import taint.example.sootup.SootUpIdRepository;
import taint.example.sootup.Ids;
import taint.example.sootup.InvokeInfo;
import taint.example.sootup.ReturnInfo;

/**
 * Transfer function: computes the output taint state given input state and a statement.
 * Handles data flow (uses/defs), implicit flow (pc-taint), and basic invoke semantics.
 */
public final class TransferFunction {
    private final SootUpIdRepository repo;
    private final CfgAnalyzer cfgAnalyzer;

    public TransferFunction(SootUpIdRepository repo, CfgAnalyzer cfgAnalyzer) {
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

            // If condition is tainted and we have ipdom, create pc-token
            if (conditionTainted) {
                Optional<Ids.StmtId> ipdom = cfgAnalyzer.immediatePostDominator(stmtId);
                if (ipdom.isPresent()) {
                    PcToken pcToken = new PcToken(stmtId, taintedConditionUses, ipdom.get());
                    // Propagate pc-token to all successor statements
                    for (Ids.ValueId def : defs) {
                        ValueTaintState defState = outMap.getOrDefault(def, ValueTaintState.untaint());
                        Set<PcToken> newTokens = defState.pcTokens();
                        newTokens.add(pcToken);
                        outMap.put(def, new ValueTaintState(defState.dataLabel(), newTokens));
                    }
                }
            }
        }

        // Handle pc-taint termination at ipdom
        Optional<Ids.StmtId> ipdomOpt = cfgAnalyzer.immediatePostDominator(stmtId);
        if (ipdomOpt.isPresent()) {
            Ids.StmtId ipdom = ipdomOpt.get();
            // If current stmt is at ipdom of a previous condition, merge pc-taint to data
            for (Map.Entry<Ids.ValueId, ValueTaintState> entry : outMap.entrySet()) {
                ValueTaintState state = entry.getValue();
                Set<PcToken> activeTokens = new HashSet<>(state.pcTokens());
                Set<PcToken> expiredTokens = new HashSet<>();
                
                for (PcToken token : activeTokens) {
                    if (token.scopeEnded(stmtId)) {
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
        }

        return new WorklistState(stmtId, outMap);
    }
}
