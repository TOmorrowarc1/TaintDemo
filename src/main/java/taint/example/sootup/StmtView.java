package taint.example.sootup;

import java.util.List;
import java.util.Optional;

public interface StmtView {
    Ids.StmtId stmtId();

    StmtKind kind();

    String displayText();

    List<Ids.ValueId> uses();

    Optional<Ids.ValueId> def();

    List<Ids.ValueId> conditionUses();

    Optional<InvokeView> invoke();
}
