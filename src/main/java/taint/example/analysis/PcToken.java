package taint.example.analysis;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import taint.example.sootup.Ids;

/**
 * Program counter taint token representing a conditional branch that tainted
 * data depends on. Tracks: which condition stmt, which values it uses, and
 * its scope (until the immediate post-dominator).
 */
public final class PcToken {
    private final Ids.StmtId conditionStmtId;
    private final Set<Ids.ValueId> conditionUses;
    private final Ids.StmtId ipdom;

    public PcToken(Ids.StmtId conditionStmtId, Set<Ids.ValueId> conditionUses, Ids.StmtId ipdom) {
        this.conditionStmtId = Objects.requireNonNull(conditionStmtId, "conditionStmtId");
        this.conditionUses = new HashSet<>(
            Objects.requireNonNull(conditionUses, "conditionUses")
        );
        this.ipdom = Objects.requireNonNull(ipdom, "ipdom");
    }

    public Ids.StmtId conditionStmtId() {
        return conditionStmtId;
    }

    public Set<Ids.ValueId> conditionUses() {
        return new HashSet<>(conditionUses);
    }

    public Ids.StmtId ipdom() {
        return ipdom;
    }

    /**
     * Check if this pc-token's scope has ended at the given stmt.
     */
    public boolean scopeEnded(Ids.StmtId atStmt) {
        return atStmt.value() >= ipdom.value();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
         if (!(o instanceof PcToken)) return false;
         PcToken other = (PcToken) o;
         return conditionStmtId.equals(other.conditionStmtId) &&
             conditionUses.equals(other.conditionUses) &&
             ipdom.equals(other.ipdom);
    }

    @Override
    public int hashCode() {
        return Objects.hash(conditionStmtId, conditionUses, ipdom);
    }

    @Override
    public String toString() {
        return "PcToken{cond=" + conditionStmtId + ", ipdom=" + ipdom + ", uses=" + conditionUses.size() + "}";
    }
}
