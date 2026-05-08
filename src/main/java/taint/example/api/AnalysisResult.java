package taint.example.api;

import java.util.List;

public interface AnalysisResult {
    boolean hasFlows();

    List<TaintFlow> flows();

    default int flowCount() {
        return flows().size();
    }
}
