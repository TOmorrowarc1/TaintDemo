package taint.example.sootup;

import java.util.Optional;

public interface ValueView {
    Ids.ValueId valueId();

    String displayText();

    Optional<String> typeName();

    boolean isLocal();

    boolean isConstant();
}
