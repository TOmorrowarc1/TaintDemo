package taint.example.sootup;

import java.util.Optional;

/**
 * Lightweight metadata for a value id.
 */
public interface ValueInfo {
    Ids.ValueId valueId();

    Optional<String> typeName();

    boolean isConstant();

    boolean isParameter();
}
