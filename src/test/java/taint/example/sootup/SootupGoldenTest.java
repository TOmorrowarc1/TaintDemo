package taint.example.sootup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sootup.core.graph.StmtGraph;
import sootup.core.inputlocation.AnalysisInputLocation;
import sootup.core.jimple.common.stmt.Stmt;
import sootup.core.model.Body;
import sootup.core.model.SootClass;
import sootup.core.model.SootMethod;
import sootup.core.views.View;
import sootup.java.bytecode.inputlocation.JavaClassPathAnalysisInputLocation;
import sootup.java.core.views.JavaView;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests that the repository is a faithful projection of the repository's own internal SootUp View.
 * The tests use package-private test-only accessors so that ids can be checked against the underlying
 * View, not against a separate independently loaded copy.
 */
public class SootupGoldenTest {
    private static final Path CLASSES = Path.of("target/classes");
    private static final String TEST_CLASS = "taint.example.Main";

    private SootUpIdRepository repo;
    private View view;
    private SootMethod method;
    private Body body;
    private List<Stmt> stmts;
    private StmtGraph<?> graph;
    private Ids.MethodId methodId;

    @BeforeEach
    void setUp() {
        repo = new SootUpIdRepository();
        repo.initialize(CLASSES);
        view = repo._test_view();
        assertNotNull(view, "repository must expose its internal View for testing");

        SootClass sc = view.getClass(view.getIdentifierFactory().getClassType(TEST_CLASS)).orElseThrow();
        List<SootMethod> methods = new ArrayList<>(sc.getMethods());
        method = methods.stream()
                .filter(mm -> mm.toString().contains("main("))
                .findFirst()
                .orElseThrow();
        body = method.getBody();
        stmts = body.getStmts();
        graph = body.getStmtGraph();

        methodId = repo.findMethod(TEST_CLASS, method.getName(), method.getSignature().toString())
                .orElseThrow(() -> new AssertionError("target method not found in repository"));
    }

    @Test
    void initialize_sets_input_location_and_view() {
        /*
         * Target: verify repository initialization stores the input path and creates the internal SootUp View.
         * Design: call `initialize` then check `inputLocation()` text and that the path exists on disk. This
         * ensures the repository points at the expected classpath and exposes its test-only View.
         */
        assertEquals(CLASSES.toString(), repo.inputLocation());
        assertTrue(Path.of(repo.inputLocation()).toFile().exists());
    }

    @Test
    void allMethods_and_findMethod_are_consistent_with_internal_view() {
        /*
         * Target: repository method discovery and lookup behave consistently with the internal View.
         * Design: obtain `allMethods()` (should include the target), check round-trip find-by-id, and
         * verify `findMethod(class,name,subsig)` resolves to the same id. Also confirm the mapping back to
         * the `SootMethod` instance from the internal View matches by textual representation.
         */
        List<Ids.MethodId> methods = repo.allMethods();
        assertFalse(methods.isEmpty(), "repository should discover at least one method");
        assertTrue(methods.contains(methodId), "target method id must appear in allMethods");

        assertEquals(methodId, repo.findMethod(methodId).orElseThrow(), "findMethod(id) should round-trip");
        assertEquals(methodId, repo.findMethod(TEST_CLASS, method.getName(), method.getSignature().toString()).orElseThrow(),
                "findMethod(class, name, subSignature) should resolve the target method");

        SootMethod mapped = repo._test_idToMethod().get(methodId);
        assertNotNull(mapped, "method id must resolve to a SootMethod");
        assertEquals(method.toString(), mapped.toString(), "mapped method text must match the View method");
    }

    @Test
    void statementsOf_preserves_order_and_lazy_stmt_mapping() {
        /*
         * Target: statements mapping is lazy and preserves the order from the internal Body.
         * Design: before calling `statementsOf` the internal stmt maps must be empty (lazy), after
         * calling the method we assert count equality, mapping population, order preservation, and
         * bijection between `stmt->id` and `id->stmt`. Also validate `entryOf` returns the first stmt.
         */
        assertTrue(repo._test_stmtToId().isEmpty(), "stmt map should be lazy before first query");
        assertTrue(repo._test_idToStmt().isEmpty(), "inverse stmt map should be lazy before first query");

        List<Ids.StmtId> ids = repo.statementsOf(methodId);
        assertEquals(stmts.size(), ids.size(), "stmt count should match the View body");
        assertFalse(repo._test_stmtToId().isEmpty(), "stmt map should be populated after query");
        assertFalse(repo._test_idToStmt().isEmpty(), "inverse stmt map should be populated after query");

        Map<Stmt, Ids.StmtId> stmtToId = repo._test_stmtToId();
        Map<Ids.StmtId, Stmt> idToStmt = repo._test_idToStmt();

        for (int i = 0; i < stmts.size(); i++) {
            Stmt expected = stmts.get(i);
            Ids.StmtId stmtId = ids.get(i);
            Stmt actual = idToStmt.get(stmtId);

            assertNotNull(actual, "id->stmt mapping must resolve a statement");
            assertSame(expected, actual, "stmt ids should point to the exact statement from the internal View");
            assertEquals(stmtId, stmtToId.get(expected), "stmt->id mapping must be bidirectional");
        }

        assertEquals(repo.entryOf(methodId), ids.get(0), "entry stmt should be the first mapped stmt");
    }

    @Test
    void predecessors_and_successors_are_projections_of_the_internal_view() {
        /*
         * Target: CFG neighbor queries (`predecessors`/`successors`) are consistent with the View.
         * Design: for each statement, compare the repo-projected neighbor lists (mapped back to Stmt)
         * against the Body's `StmtGraph` successors/predecessors. Equality here validates projection
         * correctness and stable mapping between ids and the View's statements.
         */
        List<Ids.StmtId> ids = repo.statementsOf(methodId);
        Map<Ids.StmtId, Stmt> idToStmt = repo._test_idToStmt();

        for (int i = 0; i < stmts.size(); i++) {
            Stmt expected = stmts.get(i);
            Ids.StmtId stmtId = ids.get(i);

            List<Stmt> expectedSucc = graph.successors(expected);
            List<Stmt> expectedPred = graph.predecessors(expected);

            List<Stmt> actualSucc = repo.successors(stmtId).stream()
                    .map(idToStmt::get)
                    .collect(Collectors.toList());
            List<Stmt> actualPred = repo.predecessors(stmtId).stream()
                    .map(idToStmt::get)
                    .collect(Collectors.toList());

            assertEquals(expectedSucc, actualSucc, "successors should match the internal View projection at stmt index " + i);
            assertEquals(expectedPred, actualPred, "predecessors should match the internal View projection at stmt index " + i);
        }
    }

    @Test
    void uses_defs_and_valueInfo_are_projections_of_the_internal_view() {
        /*
         * Target: uses/defs queries and `valueInfo` reflect the internal View semantics.
         * Design: for each stmt, collect `uses` and optional `def` from the View, and assert the
         * repository returns matching `ValueId`s that map back to the same value objects. Also
         * validate `valueInfo` fields such as `typeName`, `isConstant`, and `isParameter` using
         * best-effort heuristics mirrored from the View representation.
         */
        List<Ids.StmtId> ids = repo.statementsOf(methodId);
        Map<Ids.ValueId, Object> idToValue = repo._test_idToValue();
        Map<Object, Ids.ValueId> valueToId = repo._test_valueToId();
        Set<Object> touchedValues = new HashSet<>();

        for (int i = 0; i < stmts.size(); i++) {
            Stmt expectedStmt = stmts.get(i);
            Ids.StmtId stmtId = ids.get(i);

            List<Object> expectedUses = expectedStmt.getUses().collect(Collectors.toList());
            Optional<Object> expectedDef = Optional.ofNullable(expectedStmt.getDef().orElse(null));

            List<Ids.ValueId> actualUses = repo.usesOf(stmtId);
            List<Ids.ValueId> actualDefs = repo.defsOf(stmtId);

            assertEquals(expectedUses.size(), actualUses.size(), "use count should match at stmt index " + i);
            assertEquals(expectedDef.isPresent() ? 1 : 0, actualDefs.size(), "def count should match at stmt index " + i);

            for (int j = 0; j < expectedUses.size(); j++) {
                Object expectedUse = expectedUses.get(j);
                Ids.ValueId valueId = actualUses.get(j);
                Object actualValue = idToValue.get(valueId);

                assertNotNull(actualValue, "value id must resolve to a value");
                assertSame(expectedUse, actualValue, "use must be projected from the internal View at stmt index " + i + ", use " + j);
                assertEquals(valueId, valueToId.get(expectedUse), "value->id mapping must be bidirectional at stmt index " + i + ", use " + j);
                assertEquals(typeName(expectedUse), repo.valueInfo(valueId).flatMap(ValueInfo::typeName).orElse(""),
                        "typeName must match at stmt index " + i + ", use " + j);
                assertEquals(expectedIsConstant(expectedUse), repo.valueInfo(valueId).map(ValueInfo::isConstant).orElse(false),
                        "isConstant must match at stmt index " + i + ", use " + j);
                assertEquals(expectedIsParameter(expectedUse), repo.valueInfo(valueId).map(ValueInfo::isParameter).orElse(false),
                        "isParameter must match at stmt index " + i + ", use " + j);
                touchedValues.add(expectedUse);
            }

            if (expectedDef.isPresent()) {
                Object expectedValue = expectedDef.orElseThrow();
                Ids.ValueId valueId = actualDefs.get(0);
                Object actualValue = idToValue.get(valueId);

                assertNotNull(actualValue, "def value id must resolve to a value");
                assertSame(expectedValue, actualValue, "def must be projected from the internal View at stmt index " + i);
                assertEquals(valueId, valueToId.get(expectedValue), "def value->id mapping must be bidirectional at stmt index " + i);
                assertEquals(typeName(expectedValue), repo.valueInfo(valueId).flatMap(ValueInfo::typeName).orElse(""),
                        "def typeName must match at stmt index " + i);
                assertEquals(expectedIsConstant(expectedValue), repo.valueInfo(valueId).map(ValueInfo::isConstant).orElse(false),
                        "def isConstant must match at stmt index " + i);
                assertEquals(expectedIsParameter(expectedValue), repo.valueInfo(valueId).map(ValueInfo::isParameter).orElse(false),
                        "def isParameter must match at stmt index " + i);
                touchedValues.add(expectedValue);
            }
        }

        assertEquals(touchedValues.size(), repo._test_valueToId().size(), "every touched value must be tracked exactly once");
        assertEquals(touchedValues.size(), repo._test_idToValue().size(), "inverse value map should have matching cardinality");
    }

    @Test
    void invoke_branch_and_return_info_are_covered() {
        /*
         * Target: repository exposes invoke/branch/return metadata when applicable.
         * Design: iterate statements and for each stmt:
         *  - if textual form contains "invoke": expect `invokeInfo` present, with args and receiver
         *  - if stmt is a `return`: expect `returnInfo` present (void returns produce empty returnedValue)
         *  - if the stmt has multiple successors in the View: expect `branchInfo` with branch targets
         * This verifies the repo surfaces higher-level semantic info derived from the View.
         */
        List<Ids.StmtId> ids = repo.statementsOf(methodId);
        Map<Ids.StmtId, Stmt> idToStmt = repo._test_idToStmt();

        for (int i = 0; i < stmts.size(); i++) {
            Stmt expectedStmt = stmts.get(i);
            Ids.StmtId stmtId = ids.get(i);
            String text = expectedStmt.toString().trim();

            Optional<InvokeInfo> invokeInfo = repo.invokeInfo(stmtId);
            Optional<BranchInfo> branchInfo = repo.branchInfo(stmtId);
            Optional<ReturnInfo> returnInfo = repo.returnInfo(stmtId);

            if (text.contains("invoke")) {
                assertTrue(invokeInfo.isPresent(), "invoke statement should expose invokeInfo");
                InvokeInfo info = invokeInfo.orElseThrow();
                assertFalse(info.arguments().isEmpty(), "invokeInfo should carry arguments");
                assertTrue(info.receiver().isPresent(), "invokeInfo should carry a receiver for virtual invokes");
            } else {
                assertTrue(invokeInfo.isEmpty(), "non-invoke statements should not expose invokeInfo");
            }

            if (text.startsWith("return")) {
                assertTrue(returnInfo.isPresent(), "return statement should expose returnInfo");
                assertTrue(returnInfo.orElseThrow().returnedValue().isEmpty(), "void return should not carry a returned value");
            } else {
                assertTrue(returnInfo.isEmpty(), "non-return statements should not expose returnInfo");
            }

            if (graph.successors(expectedStmt).size() > 1) {
                assertTrue(branchInfo.isPresent(), "multi-successor statements should expose branchInfo");
                assertEquals(graph.successors(expectedStmt), branchInfo.orElseThrow().branchTargets().stream().map(idToStmt::get).collect(Collectors.toList()),
                        "branch targets should follow the internal View projection");
            } else {
                assertTrue(branchInfo.isEmpty(), "single-successor statements should not expose branchInfo in this sample");
            }
        }
    }

    @Test
    void mappings_remain_bijective_after_multiple_queries() {
        /*
         * Target: stability and bijectivity of lazy mappings across repeated queries.
         * Design: call `statementsOf` twice and assert results are equal and that stmt/value maps
         * maintain equal cardinality in both directions. This guards against non-deterministic
         * id allocation or accidental remapping on repeated accesses.
         */
        List<Ids.StmtId> first = repo.statementsOf(methodId);
        List<Ids.StmtId> second = repo.statementsOf(methodId);
        assertEquals(first, second, "lazy stmt mapping should be stable across repeated calls");

        assertEquals(repo._test_stmtToId().size(), repo._test_idToStmt().size(), "stmt mappings should remain bijective");
        assertEquals(repo._test_valueToId().size(), repo._test_idToValue().size(), "value mappings should remain bijective");
    }

    private static String typeName(Object value) {
        if (value == null) {
            return "";
        }
        try {
            Method getType = value.getClass().getMethod("getType");
            Object type = getType.invoke(value);
            return type == null ? "" : type.toString();
        } catch (Exception ignored) {
            return value.getClass().getSimpleName();
        }
    }

    private static boolean expectedIsConstant(Object value) {
        String text = value == null ? "" : value.toString();
        return value != null && (value.getClass().getSimpleName().contains("Constant")
                || text.startsWith("\"")
                || text.matches("-?\\d+(\\.\\d+)?([fFdDlL])?"));
    }

    private static boolean expectedIsParameter(Object value) {
        String text = value == null ? "" : value.toString();
        return value != null && (text.startsWith("@parameter") || value.getClass().getSimpleName().contains("ParameterRef"));
    }
}
