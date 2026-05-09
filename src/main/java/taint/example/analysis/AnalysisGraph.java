package taint.example.analysis;

import java.util.List;
import java.util.Optional;

import taint.example.sootup.BranchInfo;
import taint.example.sootup.InvokeInfo;
import taint.example.sootup.ReturnInfo;
import taint.example.sootup.Ids;

/**
 * Minimal port that the analysis layer depends on.
 * Implementations adapt external repos (e.g. SootUp) to this API.
 */
public interface AnalysisGraph {
    List<Ids.MethodId> allMethods();
    Optional<Ids.MethodId> findMethod(String className, String methodName, String subSignature);

    List<Ids.StmtId> statementsOf(Ids.MethodId methodId);
    Ids.StmtId entryOf(Ids.MethodId methodId);

    List<Ids.StmtId> successors(Ids.StmtId stmtId);
    List<Ids.StmtId> predecessors(Ids.StmtId stmtId);

    List<Ids.ValueId> usesOf(Ids.StmtId stmtId);
    List<Ids.ValueId> defsOf(Ids.StmtId stmtId);

    Optional<InvokeInfo> invokeInfo(Ids.StmtId stmtId);
    Optional<BranchInfo> branchInfo(Ids.StmtId stmtId);
    Optional<ReturnInfo> returnInfo(Ids.StmtId stmtId);

    String inputLocation();
}
