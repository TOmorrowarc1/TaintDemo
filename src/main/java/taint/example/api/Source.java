package taint.example.api;

import taint.example.model.SourceKind;

public interface Source {
    SourceKind kind();

    String className();

    String methodName();

    default int parameterIndex() {
        return -1;
    }

    default String typeName() {
        return "";
    }
}
