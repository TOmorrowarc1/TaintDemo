package taint.example.sootup;

import taint.example.api.DataValue;

/**
 * Optional extension allowing the analysis to allocate ids for sources and sinks
 * at the beginning of analysis. Adapter may implement this to coordinate
 * id allocation between the analysis and the repository.
 */
public interface SourceSinkRegistrar {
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
