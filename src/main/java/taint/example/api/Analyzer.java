package taint.example.api;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import taint.example.analysis.FlowAnalyzer;
import taint.example.analysis.IntraproceduralAnalyzer;
import taint.example.sootup.Ids;
import taint.example.sootup.SootUpIdRepository;

/**
 * Singleton entry point for intra-procedural taint analysis.
 *
 * <pre>
 * Set&lt;DataValue&gt; tainted = Analyzer.init("target/classes")
 *     .source("taint.example.Foo", "bar", 0)
 *     .sink("taint.example.Foo", "bar", 1)
 *     .run();
 * </pre>
 */
public final class Analyzer {
    private static final Analyzer INSTANCE = new Analyzer();

    private SootUpIdRepository repo;
    private final List<DataValue> sources = new ArrayList<>();
    private final List<DataValue> sinks = new ArrayList<>();

    private Analyzer() {
    }

    public static Analyzer init(String path) {
        return init(Path.of(Objects.requireNonNull(path, "path")));
    }

    public static Analyzer init(Path path) {
        INSTANCE.repo = new SootUpIdRepository();
        INSTANCE.repo.initialize(Objects.requireNonNull(path, "path"));
        INSTANCE.sources.clear();
        INSTANCE.sinks.clear();
        return INSTANCE;
    }

    public Analyzer source(String className, String methodName, int parameterIndex) {
        DataValue dv = repo.registerSource(className, methodName, parameterIndex);
        sources.add(dv);
        return this;
    }

    public Analyzer sink(String className, String methodName, int parameterIndex) {
        DataValue dv = repo.registerSink(className, methodName, parameterIndex);
        sinks.add(dv);
        return this;
    }

    public Set<DataValue> run() {
        if (sinks.isEmpty()) return Set.of();

        String className = sinks.get(0).className();
        String methodName = sinks.get(0).methodName();

        Optional<Ids.MethodId> methodOpt = repo.findMethod(className, methodName, null);
        if (methodOpt.isEmpty()) return Set.of();

        Set<Ids.ValueId> sourceIds = new LinkedHashSet<>();
        for (DataValue src : sources) sourceIds.add(src.id());

        Set<Ids.ValueId> sinkIds = new LinkedHashSet<>();
        for (DataValue snk : sinks) sinkIds.add(snk.id());

        FlowAnalyzer analyzer = new IntraproceduralAnalyzer(repo);
        analyzer.init(methodOpt.get(), sourceIds, sinkIds);
        Set<Ids.ValueId> taintedIds = analyzer.analyzeResult();

        Set<DataValue> result = new LinkedHashSet<>();
        for (DataValue snk : sinks) {
            if (taintedIds.contains(snk.id())) {
                result.add(snk);
            }
        }
        return Collections.unmodifiableSet(result);
    }
}
