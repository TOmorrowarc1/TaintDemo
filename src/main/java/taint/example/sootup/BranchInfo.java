package taint.example.sootup;

import java.util.List;

/**
 * Minimal branch information: condition uses and branch targets.
 */
public interface BranchInfo {
    List<Ids.ValueId> conditionUses();

    List<Ids.StmtId> branchTargets();

    /**
     * True for switch-like multi-target branches.
     */
    default boolean isSwitchLike() {
        return branchTargets().size() > 2;
    }
}
