package taint.example.sootup;

import sootup.core.inputlocation.AnalysisInputLocation;
import sootup.java.bytecode.inputlocation.JavaClassPathAnalysisInputLocation;
import sootup.core.views.View;
import sootup.java.core.views.JavaView;
import sootup.core.model.SootClass;
import sootup.core.model.SootMethod;
import sootup.core.model.Body;
import sootup.core.jimple.common.stmt.Stmt;
import sootup.core.jimple.common.expr.AbstractInvokeExpr;
import sootup.core.jimple.common.expr.AbstractInstanceInvokeExpr;
import sootup.core.graph.StmtGraph;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

import taint.example.api.DataValue;

/**
 * SootUp-backed IdRepository.
 *
 * - maintains lazy, deterministic id mappings for classes/methods/statements/values
 * - scans the input `target/classes` for .class files to discover methods
 * - mappings are created on first access
 */
public final class SootUpIdRepository implements taint.example.analysis.AnalysisGraph {
    private String inputLocation;
    private View view;

    private final Ids.MethodIdAllocator methodAlloc = new Ids.MethodIdAllocator();
    private final Ids.StmtIdAllocator stmtAlloc = new Ids.StmtIdAllocator();
    private final Ids.ValueIdAllocator valueAlloc = new Ids.ValueIdAllocator();

    private final Map<SootMethod, Ids.MethodId> methodToId = new HashMap<>();
    private final Map<Ids.MethodId, SootMethod> idToMethod = new HashMap<>();
    private final Map<Ids.MethodId, String> methodClassName = new HashMap<>();

    private final Map<Stmt, Ids.StmtId> stmtToId = new HashMap<>();
    private final Map<Ids.StmtId, Stmt> idToStmt = new HashMap<>();
    private final Map<Stmt, Body> stmtBody = new HashMap<>();

    private final Map<Object, Ids.ValueId> valueToId = new HashMap<>();
    private final Map<Ids.ValueId, Object> idToValue = new HashMap<>();

    // --- Test-only accessors (package-private) ---
    Map<Stmt, Ids.StmtId> _test_stmtToId() { return stmtToId; }
    Map<Ids.StmtId, Stmt> _test_idToStmt() { return idToStmt; }
    Map<Object, Ids.ValueId> _test_valueToId() { return valueToId; }
    Map<Ids.ValueId, Object> _test_idToValue() { return idToValue; }
    Map<Ids.MethodId, SootMethod> _test_idToMethod() { return idToMethod; }
    Map<SootMethod, Ids.MethodId> _test_methodToId() { return methodToId; }
    Map<Stmt, Body> _test_stmtBody() { return stmtBody; }
    View _test_view() { return view; }

    public String inputLocation() {
        return inputLocation;
    }

    public List<Ids.MethodId> allMethods() {
        return List.copyOf(idToMethod.keySet().stream().collect(Collectors.toList()));
    }

    public Optional<Ids.MethodId> findMethod(Ids.MethodId methodId) {
        return Optional.ofNullable(idToMethod.containsKey(methodId) ? methodId : null);
    }

    public Optional<Ids.MethodId> findMethod(String className, String methodName, String subSignature) {
        // attempt to find via SootMethod signature match
        for (Map.Entry<Ids.MethodId, SootMethod> e : idToMethod.entrySet()) {
            SootMethod m = e.getValue();
            String cname = methodClassName.get(e.getKey());
            String sig = m.toString();
            if (className.equals(cname)
                    && sig.contains(methodName)
                    && (subSignature == null || subSignature.isBlank() || sig.contains(subSignature))) {
                return Optional.of(e.getKey());
            }
        }
        return Optional.empty();
    }

    public Optional<Ids.ClassId> classOf(Ids.MethodId methodId) {
        String cname = methodClassName.get(methodId);
        return cname == null ? Optional.empty() : Optional.of(new Ids.ClassId(cname.hashCode()));
    }

    public List<Ids.StmtId> statementsOf(Ids.MethodId methodId) {
        SootMethod m = idToMethod.get(methodId);
        if (m == null) return List.of();
        Body body = m.getBody();
        List<Stmt> stmts = body.getStmts();
        List<Ids.StmtId> out = new ArrayList<>();
        for (Stmt s : stmts) {
            stmtBody.put(s, body);
            out.add(mapStmt(s));
        }
        return out;
    }

    public Ids.StmtId entryOf(Ids.MethodId methodId) {
        List<Ids.StmtId> stmts = statementsOf(methodId);
        return stmts.isEmpty() ? stmtAlloc.nextId() : stmts.get(0);
    }

    public List<Ids.StmtId> predecessors(Ids.StmtId stmtId) {
        Stmt s = idToStmt.get(stmtId);
        if (s == null) return List.of();
        Body b = stmtBody.get(s);
        if (b == null) return List.of();
        StmtGraph<?> g = b.getStmtGraph();
        return g.predecessors(s).stream().map(this::mapStmt).collect(Collectors.toList());
    }

    public List<Ids.StmtId> successors(Ids.StmtId stmtId) {
        Stmt s = idToStmt.get(stmtId);
        if (s == null) return List.of();
        Body b = stmtBody.get(s);
        if (b == null) return List.of();
        StmtGraph<?> g = b.getStmtGraph();
        return g.successors(s).stream().map(this::mapStmt).collect(Collectors.toList());
    }

    public List<Ids.ValueId> usesOf(Ids.StmtId stmtId) {
        Stmt s = idToStmt.get(stmtId);
        if (s == null) return List.of();
        List<Object> uses = s.getUses().collect(Collectors.toList());
        return uses.stream().map(this::mapValue).collect(Collectors.toList());
    }

    public List<Ids.ValueId> defsOf(Ids.StmtId stmtId) {
        Stmt s = idToStmt.get(stmtId);
        if (s == null) return List.of();
        Optional<Object> def = Optional.ofNullable(s.getDef().orElse(null));
        return def.map(d -> List.of(mapValue(d))).orElse(List.of());
    }

    public Optional<ValueInfo> valueInfo(Ids.ValueId valueId) {
        Object v = idToValue.get(valueId);
        if (v == null) return Optional.empty();
        String text = v.toString();
        String type = "";
        try {
            var t = v.getClass().getMethod("getType").invoke(v);
            if (t != null) type = t.toString();
        } catch (Exception ignored) {}
        boolean isParameter = text.startsWith("@parameter") || v.getClass().getSimpleName().contains("ParameterRef");
        boolean isConstant = v.getClass().getSimpleName().contains("Constant")
                || text.startsWith("\"")
                || text.matches("-?\\d+(\\.\\d+)?([fFdDlL])?");
        return Optional.of(new SimpleValueInfo(valueId, Optional.ofNullable(type), isConstant, isParameter));
    }

    public Optional<InvokeInfo> invokeInfo(Ids.StmtId stmtId) {
        Stmt stmt = idToStmt.get(stmtId);
        if (stmt == null) return Optional.empty();
        Optional<Object> invokeExpr = reflectInvokeExpr(stmt);
        if (invokeExpr.isEmpty()) return Optional.empty();

        Object expr = invokeExpr.orElseThrow();
        List<Ids.ValueId> args = reflectValueList(expr, "getArgs");
        Optional<Ids.ValueId> receiver = reflectOptionalValue(expr, "getBase");
        Optional<Ids.MethodId> resolved = resolveMethodFromInvokeExpr(expr);
        return Optional.of(new SimpleInvokeInfo(resolved, args, receiver));
    }

    public Optional<BranchInfo> branchInfo(Ids.StmtId stmtId) {
        Stmt stmt = idToStmt.get(stmtId);
        if (stmt == null) return Optional.empty();
        List<Ids.StmtId> targets = successors(stmtId);
        if (targets.size() <= 1) {
            return Optional.empty();
        }
        return Optional.of(new SimpleBranchInfo(usesOf(stmtId), targets));
    }

    public Optional<ReturnInfo> returnInfo(Ids.StmtId stmtId) {
        Stmt stmt = idToStmt.get(stmtId);
        if (stmt == null) return Optional.empty();
        String text = stmt.toString().trim();
        if (!text.startsWith("return")) {
            return Optional.empty();
        }
        List<Ids.ValueId> uses = usesOf(stmtId);
        Optional<Ids.ValueId> returned = uses.isEmpty() ? Optional.empty() : Optional.of(uses.get(0));
        return Optional.of(new SimpleReturnInfo(returned));
    }

    // initialize (previously SourceSinkInitializer)
    public void initialize(Path binaryPath) {
        this.inputLocation = binaryPath.toString();
        AnalysisInputLocation il = new JavaClassPathAnalysisInputLocation(inputLocation);
        this.view = new JavaView(il);
        // scan .class files under binaryPath and register methods
        try {
            Files.walk(binaryPath)
                    .filter(p -> p.toString().endsWith(".class"))
                    .forEach(p -> {
                        String rel = binaryPath.relativize(p).toString();
                        String cls = rel.replace(".class", "").replace('/', '.').replace('\\', '.');
                        try {
                            var ct = view.getIdentifierFactory().getClassType(cls);
                            view.getClass(ct).ifPresent(sc -> registerClass(sc));
                        } catch (Exception ignored) {}
                    });
        } catch (Exception ignored) {
        }
    }

    public DataValue registerSource(String className, String methodName, int parameterIndex) {
        Ids.MethodId mid = findMethod(className, methodName, null)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Method not found: " + className + "." + methodName));
        SootMethod method = idToMethod.get(mid);
        Object paramLocal = findParameterLocal(method, parameterIndex);
        if (paramLocal == null) {
            throw new IllegalArgumentException(
                    "Parameter " + parameterIndex + " not found in " + className + "." + methodName);
        }
        Ids.ValueId valueId = mapValue(paramLocal);
        return new DataValue(valueId, className, methodName, parameterIndex);
    }

    public DataValue registerSink(String className, String methodName, int parameterIndex) {
        return registerSource(className, methodName, parameterIndex);
    }

    private Object findParameterLocal(SootMethod method, int parameterIndex) {
        Body body = method.getBody();
        for (Stmt stmt : body.getStmts()) {
            if (!stmt.getDef().isPresent()) continue;
            Object def = stmt.getDef().get();
            for (Object use : stmt.getUses().collect(Collectors.toList())) {
                if (isParameterRefAtIndex(use, parameterIndex)) {
                    return def;
                }
            }
        }
        return null;
    }

    private static boolean isParameterRefAtIndex(Object value, int index) {
        String name = value.getClass().getSimpleName();
        if (!name.equals("JParameterRef")) return false;
        try {
            int idx = (int) value.getClass().getMethod("getIndex").invoke(value);
            return idx == index;
        } catch (Exception e) {
            return false;
        }
    }

    private void registerClass(SootClass sc) {
        for (SootMethod m : sc.getMethods()) {
            if (!methodToId.containsKey(m)) {
                Ids.MethodId mid = methodAlloc.nextId();
                methodToId.put(m, mid);
                idToMethod.put(mid, m);
                methodClassName.put(mid, sc.getName());
            }
        }
    }

    private Ids.StmtId mapStmt(Stmt s) {
        return stmtToId.computeIfAbsent(s, k -> {
            Ids.StmtId id = stmtAlloc.nextId();
            idToStmt.put(id, k);
            return id;
        });
    }

    private Ids.ValueId mapValue(Object v) {
        return valueToId.computeIfAbsent(v, k -> {
            Ids.ValueId id = valueAlloc.nextId();
            idToValue.put(id, k);
            return id;
        });
    }

    private Optional<Object> reflectInvokeExpr(Stmt stmt) {
        try {
            // Prefer direct API call for performance and type-safety when available.
            if (!stmt.containsInvokeExpr()) return Optional.empty();
            return Optional.ofNullable(stmt.getInvokeExpr());
        } catch (NoSuchMethodError | AbstractMethodError e) {
            // Fallback: if the runtime Stmt implementation doesn't expose the methods,
            // return empty rather than crashing. This keeps behavior conservative.
            return Optional.empty();
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private List<Ids.ValueId> reflectValueList(Object target, String methodName) {
        try {
            // Prefer direct API when target is an InvokeExpr
            if ("getArgs".equals(methodName) && target instanceof AbstractInvokeExpr) {
                AbstractInvokeExpr ie = (AbstractInvokeExpr) target;
                Collection<?> raw = ie.getArgs();
                List<Ids.ValueId> out = new ArrayList<>();
                for (Object v : raw) out.add(mapValue(v));
                return out;
            }
            // Fallback to reflection for other/runtime variants
            Object raw = target.getClass().getMethod(methodName).invoke(target);
            if (raw instanceof Collection<?>) {
                Collection<?> c = (Collection<?>) raw;
                List<Ids.ValueId> out = new ArrayList<>();
                for (Object v : c) {
                    out.add(mapValue(v));
                }
                return out;
            }
        } catch (NoSuchMethodError | AbstractMethodError e) {
            return List.of();
        } catch (Exception ignored) {
        }
        return List.of();
    }

    private Optional<Ids.ValueId> reflectOptionalValue(Object target, String methodName) {
        try {
            if ("getBase".equals(methodName) && target instanceof AbstractInstanceInvokeExpr) {
                AbstractInstanceInvokeExpr ie = (AbstractInstanceInvokeExpr) target;
                Object raw = ie.getBase();
                return Optional.ofNullable(raw).map(this::mapValue);
            }
            Object raw = target.getClass().getMethod(methodName).invoke(target);
            return Optional.ofNullable(raw).map(this::mapValue);
        } catch (NoSuchMethodError | AbstractMethodError e) {
            return Optional.empty();
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private Optional<Ids.MethodId> resolveMethodFromInvokeExpr(Object invokeExpr) {
        try {
            Object methodObj = null;
            if (invokeExpr instanceof AbstractInvokeExpr) {
                AbstractInvokeExpr ie = (AbstractInvokeExpr) invokeExpr;
                methodObj = ie.getMethodSignature();
            } else {
                methodObj = invokeExpr.getClass().getMethod("getMethod").invoke(invokeExpr);
            }
            if (methodObj == null) return Optional.empty();
            String sig = methodObj.toString();
            for (Map.Entry<Ids.MethodId, SootMethod> e : idToMethod.entrySet()) {
                if (e.getValue().toString().equals(sig) || e.getValue().toString().contains(sig)) {
                    return Optional.of(e.getKey());
                }
            }
        } catch (NoSuchMethodError | AbstractMethodError e) {
            return Optional.empty();
        } catch (Exception ignored) {
        }
        return Optional.empty();
    }

    private static final class SimpleValueInfo implements ValueInfo {
        private final Ids.ValueId id;
        private final Optional<String> t;
        private final boolean konst;
        private final boolean param;

        SimpleValueInfo(Ids.ValueId id, Optional<String> t, boolean konst, boolean param) {
            this.id = id; this.t = t; this.konst = konst; this.param = param;
        }

        @Override public Ids.ValueId valueId() { return id; }
        @Override public Optional<String> typeName() { return t; }
        @Override public boolean isConstant() { return konst; }
        @Override public boolean isParameter() { return param; }
    }

    private static final class SimpleInvokeInfo implements InvokeInfo {
        private final Optional<Ids.MethodId> callee;
        private final List<Ids.ValueId> args;
        private final Optional<Ids.ValueId> receiver;

        SimpleInvokeInfo(Optional<Ids.MethodId> callee, List<Ids.ValueId> args, Optional<Ids.ValueId> receiver) {
            this.callee = callee;
            this.args = List.copyOf(args);
            this.receiver = receiver;
        }

        @Override public Optional<Ids.MethodId> resolvedCallee() { return callee; }
        @Override public List<Ids.ValueId> arguments() { return args; }
        @Override public Optional<Ids.ValueId> receiver() { return receiver; }
    }

    private static final class SimpleBranchInfo implements BranchInfo {
        private final List<Ids.ValueId> conditionUses;
        private final List<Ids.StmtId> branchTargets;

        SimpleBranchInfo(List<Ids.ValueId> conditionUses, List<Ids.StmtId> branchTargets) {
            this.conditionUses = List.copyOf(conditionUses);
            this.branchTargets = List.copyOf(branchTargets);
        }

        @Override public List<Ids.ValueId> conditionUses() { return conditionUses; }
        @Override public List<Ids.StmtId> branchTargets() { return branchTargets; }
    }

    private static final class SimpleReturnInfo implements ReturnInfo {
        private final Optional<Ids.ValueId> returnedValue;

        SimpleReturnInfo(Optional<Ids.ValueId> returnedValue) { this.returnedValue = returnedValue; }

        @Override public Optional<Ids.ValueId> returnedValue() { return returnedValue; }
    }
}
