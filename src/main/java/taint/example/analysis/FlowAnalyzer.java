package taint.example.analysis;

import java.util.Set;

import taint.example.sootup.Ids;

public interface FlowAnalyzer {
    void init(Ids.MethodId methodId, Set<Ids.ValueId> sources, Set<Ids.ValueId> sinks);

    Set<Ids.ValueId> analyzeResult();
}
