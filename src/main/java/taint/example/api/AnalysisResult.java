package taint.example.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import taint.example.sootup.Ids;

public final class AnalysisResult {
    private final Map<Ids.ValueId, DataValue> valuesById;
    private final Map<Ids.ValueId, Set<Ids.ValueId>> sourceToSinkIds;
    private final Map<Ids.ValueId, Set<Ids.ValueId>> sinkToSourceIds;

    public AnalysisResult(
            Map<Ids.ValueId, DataValue> valuesById,
            Map<Ids.ValueId, Set<Ids.ValueId>> sourceToSinkIds,
            Map<Ids.ValueId, Set<Ids.ValueId>> sinkToSourceIds) {
        this.valuesById = freezeValues(valuesById);
        this.sourceToSinkIds = freezeIdMap(sourceToSinkIds);
        this.sinkToSourceIds = freezeIdMap(sinkToSourceIds);
    }

    public boolean hasFlow() {
        return !sourceToSinkIds.isEmpty();
    }

    public Map<Ids.ValueId, DataValue> valuesById() {
        return valuesById;
    }

    public Map<Ids.ValueId, Set<Ids.ValueId>> sourceToSinkIds() {
        return sourceToSinkIds;
    }

    public Map<Ids.ValueId, Set<Ids.ValueId>> sinkToSourceIds() {
        return sinkToSourceIds;
    }

    public Set<Ids.ValueId> sourceIds() {
        return Collections.unmodifiableSet(sourceToSinkIds.keySet());
    }

    public Set<Ids.ValueId> sinkIds() {
        return Collections.unmodifiableSet(sinkToSourceIds.keySet());
    }

    public Optional<DataValue> value(Ids.ValueId id) {
        return Optional.ofNullable(valuesById.get(id));
    }

    public Set<Ids.ValueId> sinkIdsOf(Ids.ValueId sourceId) {
        return sourceToSinkIds.getOrDefault(sourceId, Set.of());
    }

    public Set<Ids.ValueId> sourceIdsOf(Ids.ValueId sinkId) {
        return sinkToSourceIds.getOrDefault(sinkId, Set.of());
    }

    private static Map<Ids.ValueId, DataValue> freezeValues(Map<Ids.ValueId, DataValue> valuesById) {
        Objects.requireNonNull(valuesById, "valuesById");
        return Collections.unmodifiableMap(new LinkedHashMap<>(valuesById));
    }

    private static Map<Ids.ValueId, Set<Ids.ValueId>> freezeIdMap(Map<Ids.ValueId, Set<Ids.ValueId>> input) {
        Objects.requireNonNull(input, "input");
        Map<Ids.ValueId, Set<Ids.ValueId>> copy = new LinkedHashMap<>();
        for (Map.Entry<Ids.ValueId, Set<Ids.ValueId>> entry : input.entrySet()) {
            copy.put(entry.getKey(), Collections.unmodifiableSet(new LinkedHashSet<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(copy);
    }
}
