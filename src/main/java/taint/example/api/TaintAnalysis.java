package taint.example.api;

public interface TaintAnalysis {
    TaintAnalysis addSource(DataValue source);

    TaintAnalysis addSink(DataValue sink);

    AnalysisResult run();
}
