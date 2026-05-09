package taint.example.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import taint.example.sootup.BranchInfo;
import taint.example.sootup.Ids;

/**
 * Strict tests for the {@link FlowAnalyzer} contract via {@link IntraproceduralAnalyzer}.
 * Every test exercises the analyzer exclusively through the interface:
 *   init(methodId, sources, sinks) → analyzeResult() returns tainted sink set.
 */
class IntraproceduralAnalyzerTest {

    // -- helpers -------------------------------------------------------

    private static Ids.MethodId m(long v) { return new Ids.MethodId(v); }
    private static Ids.StmtId s(long v) { return new Ids.StmtId(v); }
    private static Ids.ValueId v(long v) { return new Ids.ValueId(v); }

    private static BranchInfo branchInfo(List<Ids.ValueId> condUses, List<Ids.StmtId> targets) {
        return new BranchInfo() {
            @Override public List<Ids.ValueId> conditionUses() { return condUses; }
            @Override public List<Ids.StmtId> branchTargets() { return targets; }
        };
    }

    // -- contract: no init ⇒ exception --------------------------------

    @Test
    void noInit_analyzeResult_throwsBecauseMethodIdNull() {
        FakeAnalysisGraph g = new FakeAnalysisGraph(m(1));
        g.setStatements(List.of(s(1)));
        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        assertThrows(IllegalStateException.class, analyzer::analyzeResult);
    }

    // -- contract: empty sources → no taint ---------------------------

    @Test
    void emptySources_noTaintedSinks() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2);
        Ids.ValueId vSink = v(1);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of());
        g.setDefs(s0, List.of(vSink));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(), Set.of(vSink));

        assertEquals(Set.of(), analyzer.analyzeResult());
    }

    // -- contract: empty sinks → empty result -------------------------

    @Test
    void emptySinks_emptyResult() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2);
        Ids.ValueId vSrc = v(1);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of());
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s0, List.of(vSrc));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of());

        assertEquals(Set.of(), analyzer.analyzeResult());
    }

    // -- one-hop: source def → use → sink def -------------------------

    @Test
    void oneHop_sourceUsedBySinkDef_sinkTainted() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2);
        Ids.ValueId vSrc = v(1), vSink = v(2);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of());
        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s1, List.of(vSink));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vSink));

        assertEquals(Set.of(vSink), analyzer.analyzeResult());
    }

    // -- two-hop chain -------------------------------------------------

    @Test
    void twoHopChain_sinkTainted() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2), s2 = s(3);
        Ids.ValueId vSrc = v(1), vMid = v(2), vSink = v(3);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1, s2));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of(s2));
        g.setSuccessors(s2, List.of());

        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s1, List.of(vMid));
        g.setUses(s2, List.of(vMid));
        g.setDefs(s2, List.of(vSink));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vSink));

        assertEquals(Set.of(vSink), analyzer.analyzeResult());
    }

    // -- unrelated source and sink: no flow ---------------------------

    @Test
    void unrelatedSourceAndSink_noFlow() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2);
        Ids.ValueId vSrc = v(1), vClean = v(2), vSink = v(3);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of());

        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vClean));
        g.setDefs(s1, List.of(vSink));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vSink));

        assertEquals(Set.of(), analyzer.analyzeResult());
    }

    // -- multiple sinks: partial taint --------------------------------

    @Test
    void multipleSinks_partialTaint() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2), s2 = s(3);
        Ids.ValueId vSrc = v(1), vSinkA = v(2), vClean = v(3), vSinkB = v(4);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1, s2));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of(s2));
        g.setSuccessors(s2, List.of());

        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s1, List.of(vSinkA));
        g.setUses(s2, List.of(vClean));
        g.setDefs(s2, List.of(vSinkB));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vSinkA, vSinkB));

        assertEquals(Set.of(vSinkA), analyzer.analyzeResult());
    }

    // -- source is also a sink ----------------------------------------

    @Test
    void sourceIsAlsoSink_tainted() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2);
        Ids.ValueId vSrc = v(1);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of());
        g.setDefs(s0, List.of(vSrc));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vSrc));

        assertEquals(Set.of(vSrc), analyzer.analyzeResult());
    }

    // -- diamond merge: one tainted arm, one clean --------------------

    @Test
    void diamondMerge_taintWinsAtMerge() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2), s2 = s(3), s3 = s(4);
        Ids.ValueId vSrc = v(1), vSink = v(2), vClean = v(3);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1, s2, s3));
        g.setSuccessors(s0, List.of(s1, s2));
        g.setSuccessors(s1, List.of(s3));
        g.setSuccessors(s2, List.of(s3));
        g.setSuccessors(s3, List.of());

        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s1, List.of(vSink));
        g.setUses(s2, List.of(vClean));
        g.setDefs(s2, List.of(vSink));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vSink));

        assertEquals(Set.of(vSink), analyzer.analyzeResult());
    }

    // -- multiple sources converge on one sink ------------------------

    @Test
    void multipleSources_eachReachesOwnSink() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2), s2 = s(3);
        Ids.ValueId vSrc1 = v(1), vSink1 = v(2), vSrc2 = v(3), vSink2 = v(4);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1, s2));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of(s2));
        g.setSuccessors(s2, List.of());

        g.setUses(s1, List.of(vSrc1));
        g.setDefs(s1, List.of(vSink1));
        g.setUses(s2, List.of(vSrc2));
        g.setDefs(s2, List.of(vSink2));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc1, vSrc2), Set.of(vSink1, vSink2));

        assertEquals(Set.of(vSink1, vSink2), analyzer.analyzeResult());
    }

    // -- branch with tainted condition: pc-token on branch def --------

    @Test
    void branchWithTaintedCondition_pcTokenPropagatedToBranchDefs() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2), s2 = s(3), s3 = s(4), s4 = s(5);
        Ids.ValueId vSrc = v(1), vBranchResult = v(2);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1, s2, s3, s4));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of(s2, s3));
        g.setSuccessors(s2, List.of(s4));
        g.setSuccessors(s3, List.of(s4));
        g.setSuccessors(s4, List.of());

        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s1, List.of(vBranchResult));
        g.setBranchInfo(s1, branchInfo(List.of(vSrc), List.of(s2, s3)));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vBranchResult));

        Set<Ids.ValueId> result = analyzer.analyzeResult();
        assertTrue(result.contains(vBranchResult),
                "branch def should be tainted via data flow and/or pc-token from tainted condition");
    }

    // -- analyzeResult is idempotent ----------------------------------

    @Test
    void analyzeResult_idempotent() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2);
        Ids.ValueId vSrc = v(1), vSink = v(2);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of());
        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s1, List.of(vSink));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);
        analyzer.init(mid, Set.of(vSrc), Set.of(vSink));

        Set<Ids.ValueId> first = analyzer.analyzeResult();
        Set<Ids.ValueId> second = analyzer.analyzeResult();

        assertEquals(first, second, "repeated analyzeResult() calls must return equal sets");
        assertEquals(Set.of(vSink), first);
    }

    // -- re-init resets analysis --------------------------------------

    @Test
    void reInit_resetsAnalysis() {
        Ids.MethodId mid = m(1);
        Ids.StmtId s0 = s(1), s1 = s(2);
        Ids.ValueId vSrc = v(1), vSink = v(2);

        FakeAnalysisGraph g = new FakeAnalysisGraph(mid);
        g.setStatements(List.of(s0, s1));
        g.setSuccessors(s0, List.of(s1));
        g.setSuccessors(s1, List.of());
        g.setDefs(s0, List.of(vSrc));
        g.setUses(s1, List.of(vSrc));
        g.setDefs(s1, List.of(vSink));

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(g);

        analyzer.init(mid, Set.of(vSrc), Set.of(vSink));
        assertEquals(Set.of(vSink), analyzer.analyzeResult());

        analyzer.init(mid, Set.of(), Set.of(vSink));
        assertEquals(Set.of(), analyzer.analyzeResult(), "re-init with empty sources must clear taint");
    }
}
