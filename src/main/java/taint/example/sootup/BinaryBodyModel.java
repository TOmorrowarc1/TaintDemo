package taint.example.sootup;

import java.util.List;
import java.util.Optional;

public interface BinaryBodyModel {
    Ids.MethodId methodId();

    List<Ids.StmtId> statements();

    List<Ids.StmtId> entryStatements();

    Optional<StmtView> statement(Ids.StmtId stmtId);

    List<Ids.StmtId> predecessors(Ids.StmtId stmtId);

    List<Ids.StmtId> successors(Ids.StmtId stmtId);

    Optional<ValueView> value(Ids.ValueId valueId);
}
