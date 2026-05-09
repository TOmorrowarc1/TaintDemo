package taint.example.analysis;

import org.junit.jupiter.api.Test;
import taint.example.sootup.Ids;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CFGAnalyzerTest {

    @Test
    void linearFlow_usesNextStatementAsIpdom() {
    FakeAnalysisGraph graph = new FakeAnalysisGraph(method(1));
    graph.setStatements(List.of(stmt(1), stmt(2), stmt(3)));
    graph.setSuccessors(stmt(1), List.of(stmt(2)));
    graph.setSuccessors(stmt(2), List.of(stmt(3)));
    graph.setSuccessors(stmt(3), List.of());

        CFGAnalyzer analyzer = new CFGAnalyzer(graph, method(1));

        assertEquals(Optional.of(stmt(2)), analyzer.immediatePostDominator(stmt(1)));
        assertEquals(Optional.of(stmt(3)), analyzer.immediatePostDominator(stmt(2)));
        assertFalse(analyzer.immediatePostDominator(stmt(3)).isPresent());
    }

    @Test
    void diamondFlow_findsRealMergePointAsIpdom() {
        FakeAnalysisGraph graph = new FakeAnalysisGraph(method(1));
        graph.setStatements(List.of(stmt(1), stmt(2), stmt(3), stmt(4)));
        graph.setSuccessors(stmt(1), List.of(stmt(2), stmt(3)));
        graph.setSuccessors(stmt(2), List.of(stmt(4)));
        graph.setSuccessors(stmt(3), List.of(stmt(4)));
        graph.setSuccessors(stmt(4), List.of());

        CFGAnalyzer analyzer = new CFGAnalyzer(graph, method(1));

        assertEquals(Optional.of(stmt(4)), analyzer.immediatePostDominator(stmt(1)));
        assertEquals(Optional.of(stmt(4)), analyzer.immediatePostDominator(stmt(2)));
        assertEquals(Optional.of(stmt(4)), analyzer.immediatePostDominator(stmt(3)));
        assertFalse(analyzer.immediatePostDominator(stmt(4)).isPresent());
    }

    private static Ids.MethodId method(long value) {
        return new Ids.MethodId(value);
    }

    private static Ids.StmtId stmt(long value) {
        return new Ids.StmtId(value);
    }
}