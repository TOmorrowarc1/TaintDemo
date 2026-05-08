package taint.example.analysis;

import taint.example.api.AnalysisResult;
import taint.example.api.TaintConfiguration;
import taint.example.sootup.BinaryProgramView;

public interface FlowAnalyzer {
    AnalysisResult analyze(TaintConfiguration configuration, BinaryProgramView programView);
}
