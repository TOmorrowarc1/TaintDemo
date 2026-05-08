package taint.example.sootup;

import java.util.List;
import java.util.Optional;

public interface InvokeView {
    String calleeClassName();

    String calleeMethodName();

    String calleeSubSignature();

    List<Ids.ValueId> arguments();

    Optional<Ids.ValueId> receiver();
}
