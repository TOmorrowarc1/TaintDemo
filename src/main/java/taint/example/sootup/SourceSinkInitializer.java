package taint.example.sootup;

import java.nio.file.Path;
import taint.example.api.DataValue;

/**
 * Optional extension allowing the analysis to allocate ids for sources and sinks
 * and initialize the adapter view before analysis runs.
 */
public interface SourceSinkInitializer {
    /**
     * Initialize the adapter/view using the path to the program binary or classes root.
     * Called once before analysis starts.
     * @param binaryPath path to the binary or classes root
     */
    void initialize(Path binaryPath);

    /**
     * Register a source DataValue with allocated id and return the updated DataValue with id.
     * @param source source DataValue (may or may not have id)
     * @return source with allocated id
     */
    DataValue registerSource(DataValue source);

    /**
     * Register a sink DataValue with allocated id and return the updated DataValue with id.
     * @param sink sink DataValue (may or may not have id)
     * @return sink with allocated id
     */
    DataValue registerSink(DataValue sink);
}
