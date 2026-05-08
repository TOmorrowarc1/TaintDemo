package taint.example.api;

import taint.example.model.SinkKind;

public interface Sink {
    SinkKind kind();

    String className();

    String methodName();

    default int parameterIndex() {
        return -1;
    }
}
