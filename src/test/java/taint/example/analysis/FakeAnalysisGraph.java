package taint.example.analysis;

import java.util.*;
import java.util.stream.Collectors;

import taint.example.sootup.BranchInfo;
import taint.example.sootup.InvokeInfo;
import taint.example.sootup.ReturnInfo;
import taint.example.sootup.Ids;

/**
 * Simple in-memory fake for analysis tests.
 */
public final class FakeAnalysisGraph implements AnalysisGraph {
    private final Ids.MethodId methodId;
    private final List<Ids.StmtId> stmts = new ArrayList<>();
    private final Map<Ids.StmtId, List<Ids.StmtId>> succ = new HashMap<>();
    private final Map<Ids.StmtId, List<Ids.ValueId>> uses = new HashMap<>();
    private final Map<Ids.StmtId, List<Ids.ValueId>> defs = new HashMap<>();
    private final Map<Ids.StmtId, BranchInfo> branchInfos = new HashMap<>();

    public FakeAnalysisGraph(Ids.MethodId methodId) {
        this.methodId = methodId;
    }

    public void setStatements(List<Ids.StmtId> s) { stmts.clear(); stmts.addAll(s); }
    public void setSuccessors(Ids.StmtId s, List<Ids.StmtId> targets) { succ.put(s, new ArrayList<>(targets)); }
    public void setUses(Ids.StmtId s, List<Ids.ValueId> v) { uses.put(s, new ArrayList<>(v)); }
    public void setDefs(Ids.StmtId s, List<Ids.ValueId> v) { defs.put(s, new ArrayList<>(v)); }
    public void setBranchInfo(Ids.StmtId s, BranchInfo info) { branchInfos.put(s, info); }

    @Override public List<Ids.MethodId> allMethods() { return List.of(methodId); }
    @Override public Optional<Ids.MethodId> findMethod(String className, String methodName, String subSignature) { return Optional.of(methodId); }

    @Override public List<Ids.StmtId> statementsOf(Ids.MethodId methodId) { return List.copyOf(stmts); }
    @Override public Ids.StmtId entryOf(Ids.MethodId methodId) { return stmts.isEmpty() ? new Ids.StmtId(0) : stmts.get(0); }

    @Override public List<Ids.StmtId> successors(Ids.StmtId stmtId) { return succ.getOrDefault(stmtId, List.of()); }
    @Override public List<Ids.StmtId> predecessors(Ids.StmtId stmtId) {
        return stmts.stream().filter(s -> succ.getOrDefault(s, List.of()).contains(stmtId)).collect(Collectors.toList());
    }

    @Override public List<Ids.ValueId> usesOf(Ids.StmtId stmtId) { return uses.getOrDefault(stmtId, List.of()); }
    @Override public List<Ids.ValueId> defsOf(Ids.StmtId stmtId) { return defs.getOrDefault(stmtId, List.of()); }

    @Override public Optional<InvokeInfo> invokeInfo(Ids.StmtId stmtId) { return Optional.empty(); }
    @Override public Optional<BranchInfo> branchInfo(Ids.StmtId stmtId) { return Optional.ofNullable(branchInfos.get(stmtId)); }
    @Override public Optional<ReturnInfo> returnInfo(Ids.StmtId stmtId) { return Optional.empty(); }

    @Override public String inputLocation() { return "fake"; }
}
