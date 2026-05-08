package taint.example.analysis;

import java.util.List;

import taint.example.api.AnalysisResult;
import taint.example.api.DataValue;
import taint.example.sootup.IdRepository;

public interface FlowAnalyzer {
    AnalysisResult analyze(List<DataValue> sources, List<DataValue> sinks, IdRepository repo);
}
