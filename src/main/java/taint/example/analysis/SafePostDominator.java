package taint.example.analysis;

import java.util.Objects;

import taint.example.sootup.Ids;

/**
 * Represents an effective postdominating point in the CFG.
 * Can be either a real statement or a method exit (virtual exit abstraction).
 * 
 * This type hides the internal CFG implementation detail of virtual exit nodes
 * and provides a clean abstraction for the analysis layer to reason about
 * control-flow scope boundaries.
 */
public sealed interface SafePostDominator {
    /**
     * Create a postdominator representing a statement.
     */
    static SafePostDominator statement(Ids.StmtId id) {
        return new StmtPostDom(Objects.requireNonNull(id));
    }

    /**
     * Create a postdominator representing method exit.
     */
    static SafePostDominator methodExit() {
        return MethodExitPostDom.INSTANCE;
    }

    /**
     * Check if this represents method exit.
     */
    boolean isMethodExit();

    /**
     * Get the statement id if this is a statement postdom.
     * Throws if isMethodExit() is true.
     */
    Ids.StmtId asStmtId();

    /**
     * Implementation for statement postdominator.
     */
    final class StmtPostDom implements SafePostDominator {
        private final Ids.StmtId id;

        StmtPostDom(Ids.StmtId id) {
            this.id = id;
        }

        @Override
        public boolean isMethodExit() {
            return false;
        }

        @Override
        public Ids.StmtId asStmtId() {
            return id;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StmtPostDom)) return false;
            StmtPostDom other = (StmtPostDom) o;
            return id.equals(other.id);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id);
        }

        @Override
        public String toString() {
            return "SafePostDominator.stmt(" + id + ")";
        }
    }

    /**
     * Implementation for method exit postdominator.
     */
    final class MethodExitPostDom implements SafePostDominator {
        static final MethodExitPostDom INSTANCE = new MethodExitPostDom();

        private MethodExitPostDom() {
        }

        @Override
        public boolean isMethodExit() {
            return true;
        }

        @Override
        public Ids.StmtId asStmtId() {
            throw new IllegalStateException(
                "Cannot get StmtId from method exit postdominator"
            );
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof MethodExitPostDom;
        }

        @Override
        public int hashCode() {
            return 42;
        }

        @Override
        public String toString() {
            return "SafePostDominator.methodExit()";
        }
    }
}
