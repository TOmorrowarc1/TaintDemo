package taint.example.analysis;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import taint.example.sootup.Ids;

/**
 * Captures the taint state at a given statement: maps each value to its taint state.
 * Used in the worklist algorithm to detect convergence.
 */
public final class WorklistState {
    private final Ids.StmtId stmtId;
    private final Map<Ids.ValueId, ValueTaintState> valueTainted;

    public WorklistState(Ids.StmtId stmtId) {
        this(stmtId, new HashMap<>());
    }

    public WorklistState(Ids.StmtId stmtId, Map<Ids.ValueId, ValueTaintState> valueTainted) {
        this.stmtId = Objects.requireNonNull(stmtId, "stmtId");
        this.valueTainted = new HashMap<>(Objects.requireNonNull(valueTainted, "valueTainted"));
    }

    public Ids.StmtId stmtId() {
        return stmtId;
    }

    public Map<Ids.ValueId, ValueTaintState> valueTainted() {
        return new HashMap<>(valueTainted);
    }

    /**
     * Get taint state for a value, defaulting to untainted if not present.
     */
    public ValueTaintState stateOf(Ids.ValueId valueId) {
        return valueTainted.getOrDefault(valueId, ValueTaintState.untaint());
    }

    /**
     * Update taint state for a value.
     */
    public void setState(Ids.ValueId valueId, ValueTaintState state) {
        valueTainted.put(Objects.requireNonNull(valueId), Objects.requireNonNull(state));
    }

    /**
     * Merge with another state (union of all value states).
     */
    public WorklistState merge(WorklistState other) {
        Map<Ids.ValueId, ValueTaintState> merged = new HashMap<>(valueTainted);
        for (Map.Entry<Ids.ValueId, ValueTaintState> entry : other.valueTainted.entrySet()) {
            merged.put(entry.getKey(),
                merged.getOrDefault(entry.getKey(), ValueTaintState.untaint())
                      .merge(entry.getValue()));
        }
        return new WorklistState(stmtId, merged);
    }

    /**
     * Check if two states are equal (for fixpoint detection).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WorklistState)) return false;
        WorklistState other = (WorklistState) o;
        return stmtId.equals(other.stmtId) && valueTainted.equals(other.valueTainted);
    }

    @Override
    public int hashCode() {
        return Objects.hash(stmtId, valueTainted);
    }

    @Override
    public String toString() {
        return "WorklistState{stmt=" + stmtId + ", values=" + valueTainted.size() + "}";
    }
}
