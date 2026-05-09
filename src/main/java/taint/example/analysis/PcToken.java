package taint.example.analysis;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import taint.example.sootup.Ids;

/**
 * Program counter taint token representing a conditional branch that tainted
 * data depends on. Tracks: which condition stmt, which values it uses, and
 * its scope (until the immediate post-dominator or method exit).
 */
public final class PcToken {
    private final Ids.StmtId conditionStmtId;
    private final Set<Ids.ValueId> conditionUses;
    private final SafePostDominator scopeEnd;

    public PcToken(Ids.StmtId conditionStmtId, Set<Ids.ValueId> conditionUses, SafePostDominator scopeEnd) {
        this.conditionStmtId = Objects.requireNonNull(conditionStmtId, "conditionStmtId");
        this.conditionUses = new HashSet<>(
            Objects.requireNonNull(conditionUses, "conditionUses")
        );
        this.scopeEnd = Objects.requireNonNull(scopeEnd, "scopeEnd");
    }

    public Ids.StmtId conditionStmtId() {
        return conditionStmtId;
    }

    public Set<Ids.ValueId> conditionUses() {
        return new HashSet<>(conditionUses);
    }

    public SafePostDominator scopeEnd() {
        return scopeEnd;
    }

    /**
     * Check if this pc-token's scope has ended at the given postdominator.
     * Token scope ends exactly when we reach the postdominatingly recorded in scopeEnd.
     */
    public boolean scopeEnded(SafePostDominator currentLocation) {
        return scopeEnd.equals(currentLocation);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
         if (!(o instanceof PcToken)) return false;
         PcToken other = (PcToken) o;
         return conditionStmtId.equals(other.conditionStmtId) &&
             conditionUses.equals(other.conditionUses) &&
             scopeEnd.equals(other.scopeEnd);
    }

    @Override
    public int hashCode() {
        return Objects.hash(conditionStmtId, conditionUses, scopeEnd);
    }

    @Override
    public String toString() {
        return "PcToken{cond=" + conditionStmtId + ", scopeEnd=" + scopeEnd + ", uses=" + conditionUses.size() + "}";
    }
}
