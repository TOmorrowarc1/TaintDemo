package taint.example.report;

import taint.example.api.AnalysisResult;

public interface ResultPrinter {
    void print(AnalysisResult result);
}
