package taint.example.analysis;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Taint state for a single value: combines data taint label and implicit flow
 * (pc-taint) tokens that represent control dependencies.
 */
public final class ValueTaintState {
    private final TaintLabel dataLabel;
    private final Set<PcToken> pcTokens;

    public ValueTaintState() {
        this(TaintLabel.UNTAINT, new HashSet<>());
    }

    public ValueTaintState(TaintLabel dataLabel) {
        this(dataLabel, new HashSet<>());
    }

    public ValueTaintState(TaintLabel dataLabel, Set<PcToken> pcTokens) {
        this.dataLabel = Objects.requireNonNull(dataLabel, "dataLabel");
        this.pcTokens = new HashSet<>(Objects.requireNonNull(pcTokens, "pcTokens"));
    }

    public TaintLabel dataLabel() {
        return dataLabel;
    }

    public Set<PcToken> pcTokens() {
        return new HashSet<>(pcTokens);
    }

    /**
     * Whether this value is tainted (either data-taint or pc-taint).
     */
    public boolean isTaint() {
        return dataLabel.isTaint() || !pcTokens.isEmpty();
    }

    /**
     * Merge with another state (union for pc-tokens, check for data-taint).
     */
    public ValueTaintState merge(ValueTaintState other) {
        Objects.requireNonNull(other, "other");
        TaintLabel merged = dataLabel.merge(other.dataLabel);
        Set<PcToken> mergedTokens = new HashSet<>(pcTokens);
        mergedTokens.addAll(other.pcTokens);
        return new ValueTaintState(merged, mergedTokens);
    }

    /**
     * Create a new state with only data taint.
     */
    public static ValueTaintState ofData(TaintLabel label) {
        return new ValueTaintState(label, new HashSet<>());
    }

    /**
     * Create a tainted data state.
     */
    public static ValueTaintState taint() {
        return ofData(TaintLabel.TAINT);
    }

    /**
     * Create an untainted state.
     */
    public static ValueTaintState untaint() {
        return ofData(TaintLabel.UNTAINT);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ValueTaintState)) return false;
        ValueTaintState other = (ValueTaintState) o;
        return dataLabel == other.dataLabel && pcTokens.equals(other.pcTokens);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dataLabel, pcTokens);
    }

    @Override
    public String toString() {
        return "ValueTaintState{data=" + dataLabel + ", pcTokens=" + pcTokens.size() + "}";
    }
}
