package taint.example.sootup;

import java.util.List;
import java.util.Optional;

/**
 * Minimal invoke information exposed on demand.
 */
public interface InvokeInfo {
    Optional<Ids.MethodId> resolvedCallee();

    List<Ids.ValueId> arguments();

    Optional<Ids.ValueId> receiver();
}
