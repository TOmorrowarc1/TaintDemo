package taint.example.analysis;

/**
 * Simple taint label: whether a value is tainted or not.
 */
public enum TaintLabel {
    UNTAINT,
    TAINT;

    public boolean isTaint() {
        return this == TAINT;
    }

    public TaintLabel merge(TaintLabel other) {
        return (this == TAINT || other == TAINT) ? TAINT : UNTAINT;
    }
}
