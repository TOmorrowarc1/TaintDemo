package taint.example.report;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import taint.example.api.AnalysisResult;
import taint.example.api.DataValue;
import taint.example.sootup.Ids;

public final class TaintReport {
    private final AnalysisResult analysisResult;

    public TaintReport(AnalysisResult analysisResult) {
        this.analysisResult = analysisResult;
    }

    public AnalysisResult analysisResult() {
        return analysisResult;
    }

    public boolean hasFlow() {
        return analysisResult.hasFlow();
    }

    public Set<DataValue> sources() {
        Set<DataValue> result = new LinkedHashSet<>();
        for (Ids.ValueId sourceId : analysisResult.sourceIds()) {
            analysisResult.value(sourceId).ifPresent(result::add);
        }
        return Collections.unmodifiableSet(result);
    }

    public Set<DataValue> sinks() {
        Set<DataValue> result = new LinkedHashSet<>();
        for (Ids.ValueId sinkId : analysisResult.sinkIds()) {
            analysisResult.value(sinkId).ifPresent(result::add);
        }
        return Collections.unmodifiableSet(result);
    }

    public Set<DataValue> sinksOf(DataValue source) {
        Ids.ValueId sourceId = (source == null) ? null : source.id();
        if (sourceId == null) {
            return Collections.emptySet();
        }
        Set<DataValue> result = new LinkedHashSet<>();
        for (Ids.ValueId sinkId : analysisResult.sinkIdsOf(sourceId)) {
            analysisResult.value(sinkId).ifPresent(result::add);
        }
        return Collections.unmodifiableSet(result);
    }

    public Set<DataValue> sourcesOf(DataValue sink) {
        Ids.ValueId sinkId = (sink == null) ? null : sink.id();
        if (sinkId == null) {
            return Collections.emptySet();
        }
        Set<DataValue> result = new LinkedHashSet<>();
        for (Ids.ValueId sourceId : analysisResult.sourceIdsOf(sinkId)) {
            analysisResult.value(sourceId).ifPresent(result::add);
        }
        return Collections.unmodifiableSet(result);
    }

    public boolean reaches(DataValue source, DataValue sink) {
        Ids.ValueId sourceId = (source == null) ? null : source.id();
        Ids.ValueId sinkId = (sink == null) ? null : sink.id();
        if (sourceId == null || sinkId == null) {
            return false;
        }
        return analysisResult.sinkIdsOf(sourceId).contains(sinkId);
    }

    public int pairCount() {
        int count = 0;
        for (Ids.ValueId sourceId : analysisResult.sourceIds()) {
            count += analysisResult.sinkIdsOf(sourceId).size();
        }
        return count;
    }
}
