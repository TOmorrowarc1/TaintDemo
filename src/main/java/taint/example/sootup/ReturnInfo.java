package taint.example.sootup;

import java.util.Optional;

/**
 * Minimal return information for statements that return a value.
 */
public interface ReturnInfo {
    Optional<Ids.ValueId> returnedValue();
}
