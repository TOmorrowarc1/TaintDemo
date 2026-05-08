package taint.example.sootup;

import java.util.List;
import java.util.Optional;

/**
 * Id-centric repository providing flat, id-based queries for program
 * structure and metadata. Adapter implementations should provide efficient
 * lookup and may implement optional extension interfaces such as
 * {@link ControlDependenceProvider}.
 */
public interface IdRepository {
    String inputLocation();

    List<Ids.MethodId> allMethods();

    Optional<Ids.MethodId> findMethod(Ids.MethodId methodId);

    Optional<Ids.MethodId> findMethod(String className, String methodName, String subSignature);

    Optional<Ids.ClassId> classOf(Ids.MethodId methodId);

    List<Ids.StmtId> statementsOf(Ids.MethodId methodId);

    Ids.StmtId entryOf(Ids.MethodId methodId);

    List<Ids.StmtId> predecessors(Ids.StmtId stmtId);

    List<Ids.StmtId> successors(Ids.StmtId stmtId);

    List<Ids.ValueId> usesOf(Ids.StmtId stmtId);

    List<Ids.ValueId> defsOf(Ids.StmtId stmtId);

    Optional<ValueInfo> valueInfo(Ids.ValueId valueId);

    Optional<InvokeInfo> invokeInfo(Ids.StmtId stmtId);

    Optional<BranchInfo> branchInfo(Ids.StmtId stmtId);

    Optional<ReturnInfo> returnInfo(Ids.StmtId stmtId);
}
