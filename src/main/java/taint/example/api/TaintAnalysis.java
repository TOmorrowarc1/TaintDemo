package taint.example.api;

public interface TaintAnalysis extends TaintConfiguration {
    AnalysisResult run();
}
